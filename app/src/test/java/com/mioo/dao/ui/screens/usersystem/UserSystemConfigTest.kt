package com.mioo.dao.ui.screens.usersystem

import okio.ByteString.Companion.encodeUtf8
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class UserSystemConfigTest {

    @Test
    fun classifyUserSystemUrlHandlesAllowCloseAndBlock() {
        assertEquals(
            UserSystemUrlDecision.ALLOW_IN_WEBVIEW,
            classifyUserSystemUrl("https://www.nmbxd1.com/Member/User/Index/login.html")
        )
        assertEquals(
            UserSystemUrlDecision.ALLOW_IN_WEBVIEW,
            classifyUserSystemUrl("https://www.nmbxd1.com/Member/User/Cookie/index.html")
        )
        assertEquals(
            UserSystemUrlDecision.ALLOW_IN_WEBVIEW,
            classifyUserSystemUrl("about:blank")
        )
        assertEquals(
            UserSystemUrlDecision.CLOSE_TO_APP,
            classifyUserSystemUrl("https://www.nmbxd1.com/")
        )
        assertEquals(
            UserSystemUrlDecision.CLOSE_TO_APP,
            classifyUserSystemUrl("https://www.nmbxd.com/f/%E7%BB%BC%E5%90%88%E7%89%881")
        )
        assertEquals(
            UserSystemUrlDecision.BLOCK_EXTERNAL,
            classifyUserSystemUrl("https://example.com/Member/User/Index/login.html")
        )
        assertEquals(
            UserSystemUrlDecision.BLOCK_EXTERNAL,
            classifyUserSystemUrl("javascript:alert(1)")
        )
        assertEquals(
            UserSystemUrlDecision.BLOCK_EXTERNAL,
            classifyUserSystemUrl("file:///etc/passwd")
        )
        assertEquals(
            UserSystemUrlDecision.BLOCK_EXTERNAL,
            classifyUserSystemUrl(null)
        )
    }

    @Test
    fun detectUserSystemPageKindIdentifiesKnownRoutes() {
        assertEquals(
            UserSystemPageKind.LOGIN,
            detectUserSystemPageKind("https://www.nmbxd1.com/Member/User/Index/login.html")
        )
        assertEquals(
            UserSystemPageKind.DASHBOARD,
            detectUserSystemPageKind("https://www.nmbxd1.com/Member/User/Index/index.html")
        )
        assertEquals(
            UserSystemPageKind.COOKIE_LIST,
            detectUserSystemPageKind("https://www.nmbxd1.com/Member/User/Cookie/index.html")
        )
        assertEquals(
            UserSystemPageKind.COOKIE_EXPORT,
            detectUserSystemPageKind("https://www.nmbxd1.com/Member/User/Cookie/export/id/123.html")
        )
        assertEquals(
            UserSystemPageKind.COOKIE_APPLY,
            detectUserSystemPageKind("https://www.nmbxd1.com/Member/User/Cookie/apply.html")
        )
        assertEquals(
            UserSystemPageKind.OTHER,
            detectUserSystemPageKind("https://www.nmbxd1.com/Member/User/Authentication/mobile.html")
        )
    }

    @Test
    fun decodeExportQrPayloadDecodesValidBase64JsonAndRejectsInvalid() {
        val rawJson = """{"cookie":"abc%2B123","name":"TestId7"}"""
        val b64 = rawJson.encodeUtf8().base64()
        val encoded = URLEncoder.encode(b64, StandardCharsets.UTF_8.name())
        val qrSrc = "http://publicapi.ovear.info/qrcode.php?w=500&text=$encoded&base64=1"

        val parsed = decodeExportQrPayload(qrSrc)
        assertNotNull(parsed)
        assertEquals("abc%2B123", parsed!!.cookie)
        assertEquals("TestId7", parsed.name)
        assertEquals(rawJson, parsed.rawJson)

        assertNull(decodeExportQrPayload(null))
        assertNull(decodeExportQrPayload("http://publicapi.ovear.info/qrcode.php?w=500"))
        assertNull(decodeExportQrPayload("http://publicapi.ovear.info/qrcode.php?text=not-base64"))
        val emptyCookieB64 = URLEncoder.encode("""{"name":"NoCookie"}""".encodeUtf8().base64(), "UTF-8")
        assertNull(decodeExportQrPayload("http://publicapi.ovear.info/qrcode.php?text=$emptyCookieB64"))
    }

    @Test
    fun extractSwitchToCookieIdAndBuildExportUrl() {
        assertEquals(
            "42",
            extractSwitchToCookieId("https://www.nmbxd1.com/Member/User/Cookie/switchTo/id/42.html")
        )
        assertEquals(
            "abc123",
            extractSwitchToCookieId("https://www.nmbxd.com/member/user/cookie/switchto/id/abc123")
        )
        assertNull(extractSwitchToCookieId("https://example.com/Member/User/Cookie/switchTo/id/42.html"))
        assertNull(extractSwitchToCookieId("https://www.nmbxd1.com/Member/User/Cookie/export/id/42.html"))
        assertNull(extractSwitchToCookieId(null))

        assertEquals(
            "https://www.nmbxd.com/Member/User/Cookie/export/id/42.html",
            buildCookieExportUrl("https://www.nmbxd.com/Member/User/Cookie/switchTo/id/42.html", "42")
        )
        assertEquals(
            "https://www.nmbxd1.com/Member/User/Cookie/export/id/7.html",
            buildCookieExportUrl("https://evil.example/foo", "7")
        )
    }

    @Test
    fun extractExportQrSrcFromHtmlHandlesQuotesEntitiesAndMissing() {
        val doubleQuoted = """<div><img alt="qr" src="http://publicapi.ovear.info/qrcode.php?w=500&amp;text=YWJj&amp;base64=1"></div>"""
        assertEquals(
            "http://publicapi.ovear.info/qrcode.php?w=500&text=YWJj&base64=1",
            extractExportQrSrcFromHtml(doubleQuoted)
        )
        val singleQuoted = """<img src='https://publicapi.ovear.info/qrcode.php?text=XYZ'>"""
        assertEquals(
            "https://publicapi.ovear.info/qrcode.php?text=XYZ",
            extractExportQrSrcFromHtml(singleQuoted)
        )
        val fallbackOnly = "raw url: http://publicapi.ovear.info/qrcode.php?w=500&amp;text=ZZZ"
        assertEquals(
            "http://publicapi.ovear.info/qrcode.php?w=500&text=ZZZ",
            extractExportQrSrcFromHtml(fallbackOnly)
        )
        assertNull(extractExportQrSrcFromHtml("<html><body>no qr here</body></html>"))
        assertNull(extractExportQrSrcFromHtml(null))
    }

    @Test
    fun extractCookieHashAndNamePureSupportJsonAndRaw() {
        assertEquals("hash1", extractCookieHashPure("""{"cookie":"hash1","name":"IdOne"}"""))
        assertEquals("uh2", extractCookieHashPure("""{"userhash":"uh2","name":"IdTwo"}"""))
        assertEquals("rawHash123", extractCookieHashPure("  rawHash123  "))
        assertNull(extractCookieHashPure(""))
        assertNull(extractCookieHashPure("""{"name":"MissingHash"}"""))

        assertEquals("IdOne", extractCookieNamePure("""{"cookie":"hash1","name":"IdOne"}"""))
        assertEquals("uh2", extractCookieNamePure("""{"userhash":"uh2"}"""))
        assertEquals("rawHas", extractCookieNamePure("rawHash123"))
        assertEquals("", extractCookieNamePure("   "))
    }

    @Test
    fun mergeImportedCookiesDeduplicatesPreservesExistingAndResolvesSelection() {
        // Empty existing -> auto-select 0
        val first = mergeImportedCookies(
            existingCookies = emptyList(),
            incomingCookies = listOf(
                """{"cookie":"h1","name":"A"}""",
                """{"cookie":"h1","name":"A-dup"}""",
                """{"cookie":"h2","name":"B"}"""
            ),
            currentSelectedIndex = 0
        )
        assertEquals(2, first.addedCount)
        assertEquals(1, first.skippedCount)
        assertEquals(0, first.selectedIndex)
        assertEquals(2, first.mergedCookies.size)

        // Existing raw hash preserved when incoming JSON has same hash
        val second = mergeImportedCookies(
            existingCookies = listOf("h1", """{"cookie":"h2","name":"B"}"""),
            incomingCookies = listOf(
                """{"cookie":"h1","name":"ShouldNotOverwriteRaw"}""",
                """{"cookie":"h3","name":"C"}"""
            ),
            currentSelectedIndex = 1,
            selectTargetHash = "h3"
        )
        assertEquals(1, second.addedCount)
        assertEquals(1, second.skippedCount)
        assertEquals("h1", second.mergedCookies[0])
        assertEquals(2, second.selectedIndex)

        // selectTargetHash on existing cookie switches active index without adding
        val third = mergeImportedCookies(
            existingCookies = listOf("h1", """{"cookie":"h2","name":"B"}"""),
            incomingCookies = listOf("""{"cookie":"h1","name":"A"}"""),
            currentSelectedIndex = 1,
            selectTargetHash = "h1"
        )
        assertEquals(0, third.addedCount)
        assertEquals(1, third.skippedCount)
        assertEquals(0, third.selectedIndex)
    }

    @Test
    fun userSystemPageSubtitleAndEscapeJsString() {
        assertEquals("登录账号", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Index/login.html"))
        assertEquals("注册账号", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Index/sendRegister.html"))
        assertEquals("找回密码", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Index/sendForgotPassword.html"))
        assertEquals("用户首页", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Index/index.html"))
        assertEquals("饼干列表", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Cookie/index.html"))
        assertEquals("导出饼干", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Cookie/export/id/1.html"))
        assertEquals("领取饼干", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Cookie/apply.html"))
        assertEquals("手机绑定", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Authentication/mobile.html"))
        assertEquals("修改绑定手机", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Authentication/changeMobileInit.html"))
        assertEquals("修改密码", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Index/changePassword.html"))
        assertEquals("修改邮箱", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Setting/sendChangeEmailCode.html"))
        assertEquals("注销账号", userSystemPageSubtitle("https://www.nmbxd1.com/Member/User/Disable/index.html"))
        assertEquals("用户系统", userSystemPageSubtitle(null))

        val escaped = escapeJsString("a\"b\\c\n<script>")
        assertEquals("\"a\\\"b\\\\c\\n\\u003Cscript\\u003E\"", escaped)
    }
}
