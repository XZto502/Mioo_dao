package com.mioo.dao.data.api

import com.mioo.dao.data.model.UserSettings
import com.squareup.moshi.Moshi
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetAddress

class CookieInterceptorTest {

    private val moshiAdapter = Moshi.Builder().build().adapter(Any::class.java)

    private fun testJsonParser(raw: String): String? {
        return try {
            val map = moshiAdapter.fromJson(raw) as? Map<*, *> ?: return raw
            val cookie = (map["cookie"] as? String).orEmpty()
            cookie.ifEmpty { (map["userhash"] as? String).orEmpty() }.ifEmpty { null }
        } catch (_: Exception) {
            raw
        }
    }

    @Test
    fun extractHashHandlesNullBlankAndPlainStringsWithoutJsonParsing() {
        assertNull(CookieInterceptor.extractHash(null))
        assertNull(CookieInterceptor.extractHash(""))
        assertNull(CookieInterceptor.extractHash("   "))
        assertEquals("plain-userhash", CookieInterceptor.extractHash("plain-userhash"))
    }

    @Test
    fun hashCacheAvoidsReparsingSameJsonAndRetainsActivePlusAuthEntries() {
        val cache = CookieHashCache()
        var parseCalls = 0
        val countingParser: (String) -> String? = { raw ->
            parseCalls++
            testJsonParser(raw)
        }

        assertNull(cache.getOrParse(null, countingParser))
        assertNull(cache.getOrParse("  ", countingParser))
        assertEquals("raw-hash", cache.getOrParse("raw-hash", countingParser))
        assertEquals(0, parseCalls)

        val activeJson = """{"cookie":"active-hash-1","userhash":"id1"}"""
        val authJson = """{"cookie":"auth-hash-2"}"""

        assertEquals("active-hash-1", cache.getOrParse(activeJson, countingParser))
        assertEquals(1, parseCalls)
        assertEquals("active-hash-1", cache.getOrParse(activeJson, countingParser))
        assertEquals(1, parseCalls)

        // Alternating active + auth JSON cookies should stay cached in the 2-entry cache.
        repeat(10) {
            assertEquals("auth-hash-2", cache.getOrParse(authJson, countingParser))
            assertEquals("active-hash-1", cache.getOrParse(activeJson, countingParser))
        }
        assertEquals(2, parseCalls)

        // Null extraction result from JSON without cookie/userhash is also cached.
        val emptyJson = """{"other":"value"}"""
        assertNull(cache.getOrParse(emptyJson, countingParser))
        assertNull(cache.getOrParse(emptyJson, countingParser))
        assertEquals(3, parseCalls)
    }

    @Test
    fun interceptAttachesHeadersWithCachedJsonParsingAndSkipsImageHosts() {
        val server = MockWebServer()
        server.start()
        var parseCalls = 0
        val settings = UserSettings(
            cookiesList = listOf("""{"cookie":"active-from-list"}""", "unused"),
            selectedCookieIndex = 0,
            cookie = "fallback-cookie",
            authCookie = """{"cookie":"auth-from-json"}"""
        )
        val interceptor = CookieInterceptor(
            settingsProvider = { settings },
            jsonHashParser = { raw ->
                parseCalls++
                testJsonParser(raw)
            },
            hashCache = CookieHashCache()
        )
        val client = OkHttpClient.Builder()
            .dns(object : Dns {
                override fun lookup(hostname: String) = listOf(InetAddress.getByName("127.0.0.1"))
            })
            .addInterceptor(interceptor)
            .build()
        try {
            repeat(3) {
                server.enqueue(MockResponse().setBody("ok"))
            }
            val apiUrl = server.url("/api/getForumList").newBuilder()
                .host(CompatibilityDns.API_HOST)
                .build()

            repeat(2) {
                val request = Request.Builder()
                    .url(apiUrl)
                    .header("X-Mioo-Cookie", "")
                    .build()
                client.newCall(request).execute().use { response ->
                    assertEquals(200, response.code)
                }
                val recorded = server.takeRequest()
                assertEquals("HavfunClient-Android", recorded.getHeader("User-Agent"))
                assertEquals("userhash=active-from-list; auth=auth-from-json", recorded.getHeader("Cookie"))
                assertNull(recorded.getHeader("X-Mioo-Cookie"))
            }
            // Two distinct JSON strings parsed once across two requests.
            assertEquals(2, parseCalls)

            // Image host must not receive User-Agent override or Cookie headers.
            val imageUrl = server.url("/pic.jpg").newBuilder()
                .host("image.nmb.best")
                .build()
            client.newCall(Request.Builder().url(imageUrl).build()).execute().use { response ->
                assertEquals(200, response.code)
            }
            val imageRecorded = server.takeRequest()
            assertNull(imageRecorded.getHeader("Cookie"))

            // X-Mioo-Cookie override takes precedence over settings cookies.
            server.enqueue(MockResponse().setBody("ok"))
            val overrideRequest = Request.Builder()
                .url(apiUrl)
                .header("X-Mioo-Cookie", "thread-override-hash")
                .build()
            client.newCall(overrideRequest).execute().use { response ->
                assertEquals(200, response.code)
            }
            val overrideRecorded = server.takeRequest()
            assertEquals("userhash=thread-override-hash; auth=auth-from-json", overrideRecorded.getHeader("Cookie"))
            assertNull(overrideRecorded.getHeader("X-Mioo-Cookie"))
        } finally {
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdown()
            server.shutdown()
        }
    }
}
