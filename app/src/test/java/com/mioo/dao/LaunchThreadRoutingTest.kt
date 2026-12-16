package com.mioo.dao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchThreadRoutingTest {

    @Test
    fun `widget or notification launch with EXTRA_THREAD_ID keeps Home in back stack`() {
        val routing = resolveLaunchThreadRouting(
            isActionView = true,
            extraThreadId = "12345678",
            parsedThreadId = "12345678",
            jumpToLatest = true
        )

        assertNull(routing.initialExternalThreadId)
        assertEquals("12345678", routing.pendingThreadId)
        assertTrue(routing.pendingJumpToLatest)
    }

    @Test
    fun `external ACTION_VIEW link without EXTRA_THREAD_ID launches as direct external thread`() {
        val routing = resolveLaunchThreadRouting(
            isActionView = true,
            extraThreadId = null,
            parsedThreadId = "12345678",
            jumpToLatest = false
        )

        assertEquals("12345678", routing.initialExternalThreadId)
        assertNull(routing.pendingThreadId)
        assertFalse(routing.pendingJumpToLatest)
    }

    @Test
    fun `internal or non-VIEW launch pushes onto Home stack`() {
        val routing = resolveLaunchThreadRouting(
            isActionView = false,
            extraThreadId = null,
            parsedThreadId = "12345678",
            jumpToLatest = true
        )

        assertNull(routing.initialExternalThreadId)
        assertEquals("12345678", routing.pendingThreadId)
        assertTrue(routing.pendingJumpToLatest)
    }

    @Test
    fun `normal launcher launch returns empty routing`() {
        val routing = resolveLaunchThreadRouting(
            isActionView = false,
            extraThreadId = null,
            parsedThreadId = null,
            jumpToLatest = false
        )

        assertNull(routing.initialExternalThreadId)
        assertNull(routing.pendingThreadId)
        assertFalse(routing.pendingJumpToLatest)
    }

    @Test
    fun `recreated activity suppresses stale pending thread from EXTRA_THREAD_ID or ACTION_SEND`() {
        val extraRecreated = resolveLaunchThreadRouting(
            isActionView = false,
            extraThreadId = "69869985",
            parsedThreadId = "69869985",
            jumpToLatest = true,
            isRecreated = true
        )
        assertNull(extraRecreated.initialExternalThreadId)
        assertNull(extraRecreated.pendingThreadId)
        assertFalse(extraRecreated.pendingJumpToLatest)

        val externalViewRecreated = resolveLaunchThreadRouting(
            isActionView = true,
            extraThreadId = null,
            parsedThreadId = "69869985",
            jumpToLatest = false,
            isRecreated = true
        )
        assertEquals("69869985", externalViewRecreated.initialExternalThreadId)
        assertNull(externalViewRecreated.pendingThreadId)
    }
}
