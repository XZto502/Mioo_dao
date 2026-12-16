package com.mioo.dao.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkErrorEasterEggTest {

    @Test
    fun `isTimeoutErrorMessage matches timeout keywords`() {
        assertTrue(isTimeoutErrorMessage("连接超时，请稍后再试"))
        assertTrue(isTimeoutErrorMessage("SocketTimeoutException: timeout"))
        assertTrue(isTimeoutErrorMessage("Request Timed Out"))
        assertFalse(isTimeoutErrorMessage("HTTP 502 Bad Gateway"))
        assertFalse(isTimeoutErrorMessage(""))
    }

    @Test
    fun `default provider returns null`() {
        val context = NetworkErrorEasterEggContext(
            scene = NetworkErrorScene.FORUM,
            errorMessage = "连接超时",
            retryCount = 5,
            iconTapCount = 10
        )
        assertNull(DefaultNetworkErrorEasterEggProvider.resolve(context))
    }

    @Test
    fun `custom provider receives scene timeout retry and icon tap counts`() {
        val provider = NetworkErrorEasterEggProvider { ctx ->
            if (ctx.scene == NetworkErrorScene.THREAD && ctx.isTimeout && ctx.retryCount >= 2 && ctx.iconTapCount >= 3) {
                NetworkErrorEasterEggState(
                    badgeText = "彩蛋",
                    footnote = "已重试 ${ctx.retryCount} 次",
                    retryLabelOverride = "再试一次"
                )
            } else {
                null
            }
        }

        val beforeThreshold = provider.resolve(
            NetworkErrorEasterEggContext(
                scene = NetworkErrorScene.THREAD,
                errorMessage = "连接超时",
                retryCount = 1,
                iconTapCount = 3
            )
        )
        assertNull(beforeThreshold)

        val matched = provider.resolve(
            NetworkErrorEasterEggContext(
                scene = NetworkErrorScene.THREAD,
                errorMessage = "连接超时",
                retryCount = 2,
                iconTapCount = 3
            )
        )
        assertNotNull(matched)
        assertEquals("彩蛋", matched?.badgeText)
        assertEquals("已重试 2 次", matched?.footnote)
        assertEquals("再试一次", matched?.retryLabelOverride)
    }

    @Test
    fun `extractHttpStatusCode parses HTTP codes without matching arbitrary thread ids`() {
        assertEquals(502, extractHttpStatusCode("HTTP 502 Bad Gateway"))
        assertEquals(404, extractHttpStatusCode("请求失败：状态码 404"))
        assertEquals(429, extractHttpStatusCode("接口限流/异常(429)，已进入冷却"))
        assertEquals(503, extractHttpStatusCode("503 Service Unavailable"))
        assertNull(extractHttpStatusCode("串号 40412345 加载失败"))
        assertNull(extractHttpStatusCode("请检查网络连接后重试"))
    }

    @Test
    fun `inferNetworkErrorKind classifies timeout offline http and unknown`() {
        assertEquals(
            NetworkErrorKind.TIMEOUT,
            inferNetworkErrorKind("连接超时，请稍后再试", httpStatusCode = null, isTimeout = true)
        )
        assertEquals(
            NetworkErrorKind.TIMEOUT,
            inferNetworkErrorKind("HTTP 504 Gateway Timeout", httpStatusCode = 504, isTimeout = false)
        )
        assertEquals(
            NetworkErrorKind.OFFLINE,
            inferNetworkErrorKind("请检查网络连接后重试", httpStatusCode = null, isTimeout = false)
        )
        assertEquals(
            NetworkErrorKind.OFFLINE,
            inferNetworkErrorKind("UnknownHostException: h.nimingban.com", httpStatusCode = null, isTimeout = false)
        )
        assertEquals(
            NetworkErrorKind.HTTP,
            inferNetworkErrorKind("HTTP 403 Forbidden", httpStatusCode = 403, isTimeout = false)
        )
        assertEquals(
            NetworkErrorKind.UNKNOWN,
            inferNetworkErrorKind("发生未知错误", httpStatusCode = null, isTimeout = false)
        )
    }

    @Test
    fun `fumo provider resolves bundled offline timeout and unbundled remote codes`() {
        val disabled = FumoNetworkErrorEasterEggProvider(enabled = false, allowThirdPartyServices = true)
        assertNull(
            disabled.resolve(
                NetworkErrorEasterEggContext(
                    scene = NetworkErrorScene.FORUM,
                    errorMessage = "HTTP 404 Not Found"
                )
            )
        )

        val providerWithRemote = FumoNetworkErrorEasterEggProvider(enabled = true, allowThirdPartyServices = true)
        val offlineState = providerWithRemote.resolve(
            NetworkErrorEasterEggContext(
                scene = NetworkErrorScene.FEED,
                errorMessage = "请检查网络连接后重试"
            )
        )
        assertEquals("HTTP 599", offlineState?.badgeText)
        assertEquals("file:///android_asset/fumo/599.jpg", offlineState?.fumoEasterEgg?.localAssetPath)
        assertEquals("Network Connect Timeout Error", offlineState?.fumoEasterEgg?.englishReason)
        assertNull(offlineState?.fumoEasterEgg?.remoteUrl)

        val notFoundState = providerWithRemote.resolve(
            NetworkErrorEasterEggContext(
                scene = NetworkErrorScene.THREAD,
                errorMessage = "该串不存在"
            )
        )
        assertEquals("HTTP 404", notFoundState?.badgeText)
        assertEquals("file:///android_asset/fumo/404.jpg", notFoundState?.fumoEasterEgg?.localAssetPath)
        assertEquals("Not Found", notFoundState?.fumoEasterEgg?.englishReason)
        assertTrue(notFoundState?.footnote?.contains("404 · Not Found") == true)

        val timeoutState = providerWithRemote.resolve(
            NetworkErrorEasterEggContext(
                scene = NetworkErrorScene.THREAD,
                errorMessage = "请求超时"
            )
        )
        assertEquals("HTTP 408", timeoutState?.badgeText)
        assertEquals("file:///android_asset/fumo/408.jpg", timeoutState?.fumoEasterEgg?.localAssetPath)

        val unbundled418 = providerWithRemote.resolve(
            NetworkErrorEasterEggContext(
                scene = NetworkErrorScene.THREAD,
                errorMessage = "HTTP 418 I'm a teapot"
            )
        )
        assertEquals("HTTP 418", unbundled418?.badgeText)
        assertEquals("file:///android_asset/fumo/404.jpg", unbundled418?.fumoEasterEgg?.localAssetPath)
        assertEquals("https://http-fumos.smalllqiang.workers.dev/418.jpg", unbundled418?.fumoEasterEgg?.remoteUrl)
        assertTrue(unbundled418?.footnote?.contains(FumoHttpCatalog.HTTP_418_GAG_LABEL) == true)

        val providerLocalOnly = FumoNetworkErrorEasterEggProvider(enabled = true, allowThirdPartyServices = false)
        val localOnly418 = providerLocalOnly.resolve(
            NetworkErrorEasterEggContext(
                scene = NetworkErrorScene.THREAD,
                errorMessage = "HTTP 418 I'm a teapot"
            )
        )
        assertNull(localOnly418?.fumoEasterEgg?.remoteUrl)
        assertEquals("file:///android_asset/fumo/404.jpg", localOnly418?.fumoEasterEgg?.localAssetPath)
        assertTrue(localOnly418?.footnote?.contains(FumoHttpCatalog.HTTP_418_GAG_LABEL) == true)
    }

    @Test
    fun `specForCode and collectionProgress handle 418 and third-party pool`() {
        val remote418 = FumoHttpCatalog.specForCode(418, allowThirdPartyServices = true)
        assertEquals(418, remote418.statusCode)
        assertEquals("I'm a teapot", remote418.englishReason)
        assertEquals(FumoHttpCatalog.HTTP_418_GAG_LABEL, remote418.label)
        assertEquals("https://http-fumos.smalllqiang.workers.dev/418.jpg", remote418.remoteUrl)
        assertEquals("file:///android_asset/fumo/404.jpg", remote418.localAssetPath)

        val local418 = FumoHttpCatalog.specForCode(418, allowThirdPartyServices = false)
        assertNull(local418.remoteUrl)
        assertEquals(FumoHttpCatalog.HTTP_418_GAG_LABEL, local418.label)

        val seen = setOf(404, 418, 599, 999)
        val localProgress = FumoHttpCatalog.collectionProgress(seen, allowThirdPartyServices = false)
        assertEquals(2, localProgress.seenCount)
        assertEquals(FumoHttpCatalog.BUNDLED_CODES.size, localProgress.totalCount)

        val remoteProgress = FumoHttpCatalog.collectionProgress(seen, allowThirdPartyServices = true)
        assertEquals(3, remoteProgress.seenCount)
        assertEquals(FumoHttpCatalog.SUPPORTED_REMOTE_CODES.size, remoteProgress.totalCount)
    }

    @Test
    fun `randomSpec respects local-only pool excludeCode and 2xx 3xx labels`() {
        val fixedZero = kotlin.random.Random(0)
        val localOnly = FumoHttpCatalog.randomSpec(
            allowThirdPartyServices = false,
            preferLocalOnly = false,
            random = fixedZero
        )
        assertTrue(localOnly.statusCode in FumoHttpCatalog.BUNDLED_CODES)
        assertNull(localOnly.remoteUrl)

        val preferLocal = FumoHttpCatalog.randomSpec(
            allowThirdPartyServices = true,
            preferLocalOnly = true,
            excludeCode = localOnly.statusCode,
            random = kotlin.random.Random(1)
        )
        assertTrue(preferLocal.statusCode in FumoHttpCatalog.BUNDLED_CODES)
        assertTrue(preferLocal.statusCode != localOnly.statusCode)
        assertNull(preferLocal.remoteUrl)

        val remoteSample = (0 until 20).asSequence()
            .map { seed ->
                FumoHttpCatalog.randomSpec(
                    allowThirdPartyServices = true,
                    preferLocalOnly = false,
                    random = kotlin.random.Random(seed)
                )
            }
            .firstOrNull { it.statusCode !in FumoHttpCatalog.BUNDLED_CODES }
        assertTrue(remoteSample != null)
        assertEquals(
            "https://http-fumos.smalllqiang.workers.dev/${remoteSample!!.statusCode}.jpg",
            remoteSample.remoteUrl
        )
        assertTrue(remoteSample.englishReason != "HTTP Error")
    }

    @Test
    fun `randomRemoteOnlySpec excludes bundled codes and honors excludeCode`() {
        val first = FumoHttpCatalog.randomRemoteOnlySpec(random = kotlin.random.Random(0))
        assertTrue(first.statusCode in (FumoHttpCatalog.SUPPORTED_REMOTE_CODES - FumoHttpCatalog.BUNDLED_CODES))
        assertEquals("https://http-fumos.smalllqiang.workers.dev/${first.statusCode}.jpg", first.remoteUrl)

        val second = FumoHttpCatalog.randomRemoteOnlySpec(
            excludeCode = first.statusCode,
            random = kotlin.random.Random(0)
        )
        assertTrue(second.statusCode in (FumoHttpCatalog.SUPPORTED_REMOTE_CODES - FumoHttpCatalog.BUNDLED_CODES))
        assertTrue(second.statusCode != first.statusCode)
    }
}
