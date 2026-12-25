package com.mioo.dao.data.local

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.data.model.UiStyle
import org.junit.Assert.assertEquals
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
    }

    @Test
    fun settingsJsonMemoReusesParsedCollectionsWhenUnrelatedKeysChange() {
        val memo = SettingsJsonMemo()
        val prefs1 = mutablePreferencesOf(
            SettingsDataStore.KEY_COOKIES_LIST to "c1,c2",
            SettingsDataStore.KEY_BLOCKED_THREADS to "[\"100\",\"200\"]",
            SettingsDataStore.KEY_BLOCKED_KEYWORDS to "[\"spam\"]",
            SettingsDataStore.KEY_THEME_COLOR to "classic",
            SettingsDataStore.KEY_UI_STYLE to "MIUIX"
        )
        val first = decodeUserSettings(prefs1, memo)
        assertEquals(listOf("c1", "c2"), first.cookiesList)
        assertEquals(UiStyle.MIUIX, decodeStartupBootstrap(prefs1).uiStyle)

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
}
