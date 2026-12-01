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
}
