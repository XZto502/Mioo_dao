package com.mioo.dao.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeKeyPagingTest {

    @Test
    fun noRegisteredHandlerPassesVolumeKeysThrough() {
        val dispatcher = VolumeKeyDispatcher()

        assertFalse(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyDispatcher.ACTION_DOWN,
                repeatCount = 0,
                eventTimeMs = 100L
            )
        )
        assertFalse(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyDispatcher.ACTION_UP,
                repeatCount = 0,
                eventTimeMs = 150L
            )
        )
    }

    @Test
    fun activeHandlerMapsDownToNextAndUpToPreviousAndConsumesBothEdges() {
        val dispatcher = VolumeKeyDispatcher()
        val actions = mutableListOf<VolumeKeyAction>()
        val token = Any()
        dispatcher.register(token = token, reversed = false) { actions.add(it) }

        assertTrue(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyDispatcher.ACTION_DOWN,
                repeatCount = 0,
                eventTimeMs = 100L
            )
        )
        assertTrue(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyDispatcher.ACTION_UP,
                repeatCount = 0,
                eventTimeMs = 140L
            )
        )
        assertTrue(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_UP,
                action = VolumeKeyDispatcher.ACTION_DOWN,
                repeatCount = 0,
                eventTimeMs = 200L
            )
        )
        assertTrue(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_UP,
                action = VolumeKeyDispatcher.ACTION_UP,
                repeatCount = 0,
                eventTimeMs = 240L
            )
        )
        // Unrelated keys still pass through.
        assertFalse(
            dispatcher.handleKeyEvent(
                keyCode = 4, // KEYCODE_BACK
                action = VolumeKeyDispatcher.ACTION_DOWN,
                repeatCount = 0,
                eventTimeMs = 250L
            )
        )

        assertEquals(
            listOf(VolumeKeyAction.NEXT_PAGE, VolumeKeyAction.PREVIOUS_PAGE),
            actions
        )
    }

    @Test
    fun reversedModeFlipsVolumeDirections() {
        val dispatcher = VolumeKeyDispatcher()
        val actions = mutableListOf<VolumeKeyAction>()
        dispatcher.register(token = Any(), reversed = true) { actions.add(it) }

        assertTrue(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyDispatcher.ACTION_DOWN,
                repeatCount = 0,
                eventTimeMs = 100L
            )
        )
        assertTrue(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_UP,
                action = VolumeKeyDispatcher.ACTION_DOWN,
                repeatCount = 0,
                eventTimeMs = 200L
            )
        )

        assertEquals(
            listOf(VolumeKeyAction.PREVIOUS_PAGE, VolumeKeyAction.NEXT_PAGE),
            actions
        )
    }

    @Test
    fun repeatKeyThrottlingSuppressesRapidRepeatsWhileStillConsumingEvents() {
        val dispatcher = VolumeKeyDispatcher(repeatThrottleMs = 220L)
        val actions = mutableListOf<VolumeKeyAction>()
        dispatcher.register(token = Any(), reversed = false) { actions.add(it) }

        // Initial press at t=1000
        assertTrue(dispatcher.handleKeyEvent(VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN, VolumeKeyDispatcher.ACTION_DOWN, 0, 1000L))
        // Rapid repeats within 220ms are consumed but do not fire page turns
        assertTrue(dispatcher.handleKeyEvent(VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN, VolumeKeyDispatcher.ACTION_DOWN, 1, 1100L))
        assertTrue(dispatcher.handleKeyEvent(VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN, VolumeKeyDispatcher.ACTION_DOWN, 2, 1219L))
        // Repeat at >= 220ms fires again
        assertTrue(dispatcher.handleKeyEvent(VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN, VolumeKeyDispatcher.ACTION_DOWN, 3, 1220L))
        // Another rapid repeat after t=1220 is suppressed
        assertTrue(dispatcher.handleKeyEvent(VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN, VolumeKeyDispatcher.ACTION_DOWN, 4, 1300L))
        assertTrue(dispatcher.handleKeyEvent(VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN, VolumeKeyDispatcher.ACTION_UP, 0, 1350L))

        assertEquals(2, actions.size)
        assertEquals(listOf(VolumeKeyAction.NEXT_PAGE, VolumeKeyAction.NEXT_PAGE), actions)
    }

    @Test
    fun releasingConsumedKeyAfterUnregisterConsumesUpWithoutLeakingToSystemVolume() {
        val dispatcher = VolumeKeyDispatcher()
        val actions = mutableListOf<VolumeKeyAction>()
        val token = Any()
        dispatcher.register(token = token, reversed = false) { actions.add(it) }

        assertTrue(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyDispatcher.ACTION_DOWN,
                repeatCount = 0,
                eventTimeMs = 500L
            )
        )

        // Reader closes while the physical key is still held down.
        dispatcher.unregister(token)

        // First ACTION_UP must still be consumed so system volume HUD does not appear.
        assertTrue(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyDispatcher.ACTION_UP,
                repeatCount = 0,
                eventTimeMs = 560L
            )
        )

        // Subsequent press/release passes through normally.
        assertFalse(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyDispatcher.ACTION_DOWN,
                repeatCount = 0,
                eventTimeMs = 700L
            )
        )
        assertFalse(
            dispatcher.handleKeyEvent(
                keyCode = VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyDispatcher.ACTION_UP,
                repeatCount = 0,
                eventTimeMs = 740L
            )
        )
        assertEquals(listOf(VolumeKeyAction.NEXT_PAGE), actions)
    }

    @Test
    fun topmostRegistrationWinsAndUnregisterRestoresPrevious() {
        val dispatcher = VolumeKeyDispatcher()
        val firstActions = mutableListOf<VolumeKeyAction>()
        val secondActions = mutableListOf<VolumeKeyAction>()
        val firstToken = Any()
        val secondToken = Any()

        dispatcher.register(firstToken, reversed = false) { firstActions.add(it) }
        dispatcher.register(secondToken, reversed = true) { secondActions.add(it) }

        assertTrue(dispatcher.handleKeyEvent(VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN, VolumeKeyDispatcher.ACTION_DOWN, 0, 100L))
        assertTrue(dispatcher.handleKeyEvent(VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN, VolumeKeyDispatcher.ACTION_UP, 0, 120L))

        dispatcher.unregister(secondToken)

        assertTrue(dispatcher.handleKeyEvent(VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN, VolumeKeyDispatcher.ACTION_DOWN, 0, 200L))
        assertTrue(dispatcher.handleKeyEvent(VolumeKeyDispatcher.KEYCODE_VOLUME_DOWN, VolumeKeyDispatcher.ACTION_UP, 0, 220L))

        assertEquals(listOf(VolumeKeyAction.PREVIOUS_PAGE), secondActions)
        assertEquals(listOf(VolumeKeyAction.NEXT_PAGE), firstActions)
    }
}
