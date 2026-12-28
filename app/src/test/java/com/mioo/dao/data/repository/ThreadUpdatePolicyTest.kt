package com.mioo.dao.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadUpdatePolicyTest {
    @Test
    fun manualPageJumpMustNotReadSkippedPages() {
        assertFalse(ThreadUpdatePolicy.reachesUnreadPage(18, 2))
        assertFalse(ThreadUpdatePolicy.reachesUnreadPage(19, 80))
        assertTrue(ThreadUpdatePolicy.reachesUnreadPage(19, 2))
        assertTrue(ThreadUpdatePolicy.reachesUnreadPage(19, 1))
    }

    @Test
    fun staleCardCannotMoveReadCursorBackAndBatchReadIsCapped() {
        assertEquals(19, ThreadUpdatePolicy.cappedRead(requested = 19, current = 12, knownUpperBound = 19))
        assertEquals(12, ThreadUpdatePolicy.cappedRead(requested = 40, current = 12, knownUpperBound = 12))
        assertEquals(15, ThreadUpdatePolicy.cappedRead(requested = 5, current = 15, knownUpperBound = 19))
    }

    @Test
    fun poUpdateRequiresMatchingKnownAuthorAndUnreadPost() {
        assertTrue(ThreadUpdatePolicy.isVerifiedPoReply("po-hash", "po-hash", 101L, 100L))
        assertFalse(ThreadUpdatePolicy.isVerifiedPoReply("other", "po-hash", 101L, 100L))
        assertFalse(ThreadUpdatePolicy.isVerifiedPoReply("po-hash", "", 101L, 100L))
        assertFalse(ThreadUpdatePolicy.isVerifiedPoReply("po-hash", "po-hash", 100L, 100L))
        assertFalse(ThreadUpdatePolicy.isNewPoReply(19, 19, "po-hash", "po-hash", 101L, 100L))
        assertTrue(ThreadUpdatePolicy.isNewPoReply(20, 19, "po-hash", "po-hash", 101L, 100L))
    }
}
