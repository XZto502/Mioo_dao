package com.mioo.dao.ui.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGlassSourceTest {
    @Test
    fun staysActiveWhileOnMiuixHomeRegardlessOfDockScrollSlide() {
        assertTrue(
            shouldKeepHomeGlassSource(
                isMiuixHome = true,
                glassEnabled = true,
                homeDockVisible = true,
                isHomeTopRoute = true
            )
        )
    }

    @Test
    fun turnsOffWhenLeavingHomeDisablingGlassSwitchingToMaterialOrOpeningOverlay() {
        assertFalse(
            shouldKeepHomeGlassSource(
                isMiuixHome = true,
                glassEnabled = true,
                homeDockVisible = true,
                isHomeTopRoute = false
            )
        )
        assertFalse(
            shouldKeepHomeGlassSource(
                isMiuixHome = true,
                glassEnabled = false,
                homeDockVisible = true,
                isHomeTopRoute = true
            )
        )
        assertFalse(
            shouldKeepHomeGlassSource(
                isMiuixHome = false,
                glassEnabled = true,
                homeDockVisible = true,
                isHomeTopRoute = true
            )
        )
        assertFalse(
            shouldKeepHomeGlassSource(
                isMiuixHome = true,
                glassEnabled = true,
                homeDockVisible = false,
                isHomeTopRoute = true
            )
        )
    }
}
