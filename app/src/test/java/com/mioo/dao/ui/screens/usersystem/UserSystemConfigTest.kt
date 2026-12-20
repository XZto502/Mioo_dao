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
}
