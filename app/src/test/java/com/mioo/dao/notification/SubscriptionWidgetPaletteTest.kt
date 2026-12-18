package com.mioo.dao.notification

import androidx.compose.ui.graphics.toArgb
import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.ui.theme.resolveFixedColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionWidgetPaletteTest {

    private fun resolveForTest(
        themeColor: String,
        themeMode: ThemeMode,
        isApi31Plus: Boolean,
        scheduledDark: Boolean = false
    ): WidgetThemeSpec = resolveWidgetThemeSpec(
        themeColor = themeColor,
        themeMode = themeMode,
        isApi31Plus = isApi31Plus,
        scheduledDark = scheduledDark,
        schemeProvider = { dark -> resolveFixedColorScheme(themeColor, dark) }
    )

    @Test
    fun `dynamic with system mode uses system xml only on api 31 plus`() {
        val api31Spec = resolveForTest("dynamic", ThemeMode.SYSTEM, isApi31Plus = true)
        assertTrue(api31Spec.useSystemDynamicXml)

        val api29Spec = resolveForTest("dynamic", ThemeMode.SYSTEM, isApi31Plus = false)
        assertFalse(api29Spec.useSystemDynamicXml)

        val lightForcedSpec = resolveForTest("dynamic", ThemeMode.LIGHT, isApi31Plus = true)
        assertFalse(lightForcedSpec.useSystemDynamicXml)

        val darkForcedSpec = resolveForTest("dynamic", ThemeMode.DARK, isApi31Plus = true)
        assertFalse(darkForcedSpec.useSystemDynamicXml)
    }

    @Test
    fun `fixed palettes produce distinct accent and surface colors matching Theme`() {
        val classic = resolveForTest("classic", ThemeMode.SYSTEM, isApi31Plus = true)
        val teal = resolveForTest("teal", ThemeMode.SYSTEM, isApi31Plus = true)
        val pink = resolveForTest("pink", ThemeMode.SYSTEM, isApi31Plus = true)
        val green = resolveForTest("green", ThemeMode.SYSTEM, isApi31Plus = true)
        val greenIsland = resolveForTest("green_island", ThemeMode.SYSTEM, isApi31Plus = true)
        val webClassic = resolveForTest("web_classic", ThemeMode.SYSTEM, isApi31Plus = true)

        assertFalse(classic.useSystemDynamicXml)
        assertFalse(teal.useSystemDynamicXml)
        assertEquals(resolveFixedColorScheme("teal", false).primary.toArgb(), teal.light.accent)
        assertEquals(resolveFixedColorScheme("teal", true).primary.toArgb(), teal.dark.accent)
        assertEquals(resolveFixedColorScheme("pink", false).primary.toArgb(), pink.light.accent)
        assertEquals(resolveFixedColorScheme("green", false).primary.toArgb(), green.light.accent)
        assertEquals(resolveFixedColorScheme("green_island", false).primary.toArgb(), greenIsland.light.accent)
        assertEquals(resolveFixedColorScheme("web_classic", false).primary.toArgb(), webClassic.light.accent)

        val distinctAccents = setOf(
            classic.light.accent,
            teal.light.accent,
            pink.light.accent,
            green.light.accent,
            greenIsland.light.accent,
            webClassic.light.accent
        )
        assertEquals(6, distinctAccents.size)
    }

    @Test
    fun `theme mode system produces distinct light and dark sets while light and dark lock both`() {
        val systemSpec = resolveForTest("teal", ThemeMode.SYSTEM, isApi31Plus = true)
        assertNotEquals(systemSpec.light.surface, systemSpec.dark.surface)
        assertNotEquals(systemSpec.light.accent, systemSpec.dark.accent)

        val lightSpec = resolveForTest("teal", ThemeMode.LIGHT, isApi31Plus = true)
        assertEquals(lightSpec.light, lightSpec.dark)
        assertEquals(systemSpec.light, lightSpec.light)

        val darkSpec = resolveForTest("teal", ThemeMode.DARK, isApi31Plus = true)
        assertEquals(darkSpec.light, darkSpec.dark)
        assertEquals(systemSpec.dark, darkSpec.dark)
    }

    @Test
    fun `amoled dark uses pure black surface and dark itemSurface`() {
        val amoledDark = resolveForTest("amoled", ThemeMode.DARK, isApi31Plus = true)
        assertFalse(amoledDark.useSystemDynamicXml)
        assertEquals(0xFF000000.toInt(), amoledDark.dark.surface)
        assertEquals(0xFF1A1A1E.toInt(), amoledDark.dark.itemSurface)
        assertEquals(amoledDark.light, amoledDark.dark)
    }

    @Test
    fun `theme mode scheduled locks both light and dark sets according to scheduledDark`() {
        val systemSpec = resolveForTest("teal", ThemeMode.SYSTEM, isApi31Plus = true)

        val scheduledLightSpec = resolveForTest("teal", ThemeMode.SCHEDULED, isApi31Plus = true, scheduledDark = false)
        assertFalse(scheduledLightSpec.useSystemDynamicXml)
        assertEquals(scheduledLightSpec.light, scheduledLightSpec.dark)
        assertEquals(systemSpec.light, scheduledLightSpec.light)

        val scheduledDarkSpec = resolveForTest("teal", ThemeMode.SCHEDULED, isApi31Plus = true, scheduledDark = true)
        assertFalse(scheduledDarkSpec.useSystemDynamicXml)
        assertEquals(scheduledDarkSpec.light, scheduledDarkSpec.dark)
        assertEquals(systemSpec.dark, scheduledDarkSpec.dark)
    }
}
