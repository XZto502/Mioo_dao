package com.mioo.dao.data.local

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.mioo.dao.data.model.ImageCacheLimit
import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.data.model.UiStyle
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsDecodePerfTest {

    @Test
    fun decodeEmptyPreferencesReturnsDefaults() {
        val memo = SettingsJsonMemo()
        val settings = decodeUserSettings(emptyPreferences(), memo)
        val boot = decodeStartupBootstrap(emptyPreferences())

        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertEquals("dynamic", settings.themeColor)
        assertEquals(1.0f, settings.fontSizeScale, 0.0001f)
        assertTrue(settings.glassEffectEnabled)
        assertTrue(settings.cookiesList.isEmpty())
        assertEquals(UiStyle.MATERIAL, boot.uiStyle)
        assertEquals(ImageCacheLimit.DEFAULT_MB, boot.imageCacheLimitMb)
    }

    @Test
    fun settingsJsonMemoReusesParsedCollectionsWhenUnrelatedKeysChange() {
        val memo = SettingsJsonMemo()
        val prefs1 = mutablePreferencesOf(
            SettingsDataStore.KEY_COOKIES_LIST to "c1,c2",
            SettingsDataStore.KEY_BLOCKED_THREADS to "[\"100\",\"200\"]",
            SettingsDataStore.KEY_BLOCKED_KEYWORDS to "[\"spam\"]",
            SettingsDataStore.KEY_THEME_COLOR to "classic",
            SettingsDataStore.KEY_UI_STYLE to "MIUIX",
            SettingsDataStore.KEY_CACHE_LIMIT_MB to 2048
        )
        val first = decodeUserSettings(prefs1, memo)
        assertEquals(listOf("c1", "c2"), first.cookiesList)
        val boot1 = decodeStartupBootstrap(prefs1)
        assertEquals(UiStyle.MIUIX, boot1.uiStyle)
        assertEquals(2048, boot1.imageCacheLimitMb)

        val prefs2 = prefs1.toMutablePreferences().apply {
            set(SettingsDataStore.KEY_FONT_SIZE_SCALE, 1.15f)
        }
        val second = decodeUserSettings(prefs2, memo)
        assertEquals(1.15f, second.fontSizeScale, 0.0001f)
        assertSame(first.cookiesList, second.cookiesList)
        assertSame(first.blockedThreads, second.blockedThreads)
        assertSame(first.blockedKeywords, second.blockedKeywords)
        assertSame(first.cookieNotes, second.cookieNotes)
    }

    @Test
    fun mapDistinctKeySkipsRedundantMappingWhenUnrelatedKeysChange() = runBlocking {
        val prefs1 = mutablePreferencesOf(
            SettingsDataStore.KEY_THEME_COLOR to "dynamic",
            SettingsDataStore.KEY_FONT_SIZE_SCALE to 1.0f
        )
        val prefs2 = prefs1.toMutablePreferences().apply {
            set(SettingsDataStore.KEY_FONT_SIZE_SCALE, 1.25f)
        }
        val prefs3 = prefs2.toMutablePreferences().apply {
            set(SettingsDataStore.KEY_LINE_HEIGHT_SCALE, 1.4f)
        }
        val prefs4 = prefs3.toMutablePreferences().apply {
            set(SettingsDataStore.KEY_THEME_COLOR, "green_island")
        }

        var mapCalls = 0
        val emitted = flowOf(prefs1, prefs2, prefs3, prefs4)
            .mapDistinctKey(
                keySelector = { it[SettingsDataStore.KEY_THEME_COLOR] },
                mapper = { prefs ->
                    mapCalls++
                    prefs[SettingsDataStore.KEY_THEME_COLOR] ?: "dynamic"
                }
            )
            .toList()

        assertEquals(listOf("dynamic", "green_island"), emitted)
        assertEquals(2, mapCalls)
    }

    @Test
    fun mapDistinctKeySuppressesDuplicateOutputWhenDefaultMatchesExplicitValue() = runBlocking {
        val prefsAbsent = emptyPreferences()
        val prefsExplicitDefault = mutablePreferencesOf(
            SettingsDataStore.KEY_THEME_COLOR to "dynamic"
        )
        var mapCalls = 0
        val emitted = flowOf(prefsAbsent, prefsExplicitDefault)
            .mapDistinctKey(
                keySelector = { it[SettingsDataStore.KEY_THEME_COLOR] },
                mapper = { prefs ->
                    mapCalls++
                    prefs[SettingsDataStore.KEY_THEME_COLOR] ?: "dynamic"
                }
            )
            .toList()

        assertEquals(listOf("dynamic"), emitted)
        assertEquals(2, mapCalls)
    }

    @Test
    fun threadPrefMapCacheAvoidsRepeatedParsingAndEnforces500Cap() {
        val cache = ThreadPrefMapCache()
        assertFalse(cache.isInitialized())
        assertNull(cache.snapshotOrNull())

        var parseCount = 0
        cache.initializeIfAbsent("seed") {
            parseCount++
            linkedMapOf("100" to "cookieA", "200" to "cookieB")
        }
        // Second initializeIfAbsent is a no-op
        cache.initializeIfAbsent("ignored") {
            parseCount++
            linkedMapOf()
        }
        assertEquals(1, parseCount)
        assertTrue(cache.isInitialized())

        val snap1 = cache.snapshotOrNull()!!
        val snap2 = cache.snapshotOrNull()!!
        assertSame(snap1, snap2)
        assertEquals("cookieA", snap1["100"])

        var serializedSize = 0
        for (i in 1..499) {
            cache.putAndSerialize("t$i", "c$i") { map ->
                serializedSize = map.size
                ""
            }
        }
        // 2 initial entries + 499 new = 501 -> evicts oldest 100 entries, leaving 401
        assertEquals(401, serializedSize)
        val afterEvict = cache.snapshotOrNull()!!
        assertEquals(401, afterEvict.size)
        assertNull(afterEvict["100"])
        assertNull(afterEvict["200"])
        assertNull(afterEvict["t98"])
        assertEquals("c99", afterEvict["t99"])
        assertEquals("c499", afterEvict["t499"])
    }
}
