package com.mioo.dao

import org.junit.Assert.assertEquals
import org.junit.Test

class MainActivityRefreshRateTest {

    @Test
    fun selectHighestSameResolutionMode_picksHighestRefreshRateForCurrentResolution() {
        val current = DisplayModeCandidate(modeId = 1, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 60f)
        val supported = listOf(
            current,
            DisplayModeCandidate(modeId = 2, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 90f),
            DisplayModeCandidate(modeId = 3, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 120f)
        )

        val selected = selectHighestSameResolutionMode(current = current, supported = supported)

        assertEquals(3, selected.modeId)
        assertEquals(120f, selected.refreshRate)
    }

    @Test
    fun selectHighestSameResolutionMode_ignoresHigherRefreshRateAtDifferentResolution() {
        val current = DisplayModeCandidate(modeId = 1, physicalWidth = 1440, physicalHeight = 3200, refreshRate = 60f)
        val supported = listOf(
            current,
            DisplayModeCandidate(modeId = 2, physicalWidth = 1440, physicalHeight = 3200, refreshRate = 90f),
            DisplayModeCandidate(modeId = 3, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 120f)
        )

        val selected = selectHighestSameResolutionMode(current = current, supported = supported)

        assertEquals(2, selected.modeId)
        assertEquals(90f, selected.refreshRate)
    }

    @Test
    fun selectHighestSameResolutionMode_fallsBackToCurrentWhenSupportedIsEmpty() {
        val current = DisplayModeCandidate(modeId = 7, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 60f)

        val selected = selectHighestSameResolutionMode(current = current, supported = emptyList())

        assertEquals(current, selected)
    }
}
