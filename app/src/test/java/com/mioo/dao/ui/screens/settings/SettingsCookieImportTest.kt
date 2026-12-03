package com.mioo.dao.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsCookieImportTest {
    @Test
    fun parseImportedCookieAcceptsValidJsonAndRejectsEmptyOrMalformedJson() {
        val withCookie = """{"cookie":"abc12345","userhash":"AbCdEfG"}"""
        val withUserhashOnly = """{"userhash":"AbCdEfG"}"""
        assertEquals(withCookie, parseImportedCookie("  $withCookie  "))
        assertEquals(withUserhashOnly, parseImportedCookie(withUserhashOnly))
        assertNull(parseImportedCookie("""{"cookie":"","userhash":"  "}"""))
        assertNull(parseImportedCookie("""{"other":"value"}"""))
        assertNull(parseImportedCookie("{not valid json"))
    }

    @Test
    fun parseImportedCookieValidatesRawCookieBoundsWhitespaceAndUrls() {
        assertNull(parseImportedCookie(null))
        assertNull(parseImportedCookie("   "))
        assertNull(parseImportedCookie("1234567"))
        assertEquals("12345678", parseImportedCookie(" 12345678 "))
        assertEquals("a".repeat(512), parseImportedCookie("a".repeat(512)))
        assertNull(parseImportedCookie("a".repeat(513)))
        assertNull(parseImportedCookie("hello world"))
        assertNull(parseImportedCookie("http://example.com/cookie"))
        assertNull(parseImportedCookie("HTTPS://example.com/cookie"))
    }

    @Test
    fun cookieSixCharIdExtractsUserhashFromJsonOnly() {
        assertEquals("AbCdEfG", cookieSixCharId("""{"cookie":"xyz","userhash":"AbCdEfG"}"""))
        assertEquals("", cookieSixCharId("""{"cookie":"xyz"}"""))
        assertEquals("", cookieSixCharId("""{"userhash":"   "}"""))
        assertEquals("", cookieSixCharId("raw-cookie-hash"))
        assertEquals("", cookieSixCharId("{broken"))
    }
}
