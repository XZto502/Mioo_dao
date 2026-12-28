package com.mioo.dao.data.repository

import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.Thread
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FloorLocatorTest {
    private fun page(threadId: Long, number: Int, replyCount: Int, promo: Boolean = true): Thread {
        val start = number * 100L
        val replies = (1..19).map { Reply(id = start + it, resto = threadId) }.toMutableList()
        if (promo) replies.add(Reply(id = 9999999L, resto = threadId))
        return Thread(id = threadId, replyCount = replyCount, replies = replies)
    }

    @Test
    fun locatesPageThreeFromPageEightyWithinEightRequests() = runBlocking {
        val requests = mutableListOf<Int>()
        val result = findFloorPage(FloorDestination("77", 305, page = 80), 80) { n ->
            requests += n
            page(77, n, 80 * 19)
        }

        assertEquals(3, result?.page)
        assertEquals("305", result?.postId)
        assertEquals(listOf(80, 40, 20, 10, 5, 2, 3), requests)
        assertTrue(requests.size <= 8)
    }

    @Test
    fun rejectsWrongThreadAndRepeatedPromotionId() = runBlocking {
        var requests = 0
        val wrongThread = findFloorPage(FloorDestination("77", 105), 1) { n ->
            requests++
            page(88, n, 19)
        }
        assertNull(wrongThread)
        assertEquals(1, requests)

        val promotion = findFloorPage(FloorDestination("77", 9999999), 1) { n -> page(77, n, 19) }
        assertNull(promotion)
    }

    @Test
    fun deletedFloorAndEmptyPageDoNotGuess() = runBlocking {
        val missing = findFloorPage(FloorDestination("77", 305), 3) { n ->
            when (n) {
                2 -> page(77, 2, 57)
                1 -> page(77, 1, 57)
                else -> page(77, 3, 57).copy(replies = page(77, 3, 57).replies.orEmpty().filterNot { it.id == 305L })
            }
        }
        assertNull(missing)

        val empty = findFloorPage(FloorDestination("77", 500), 5) { n ->
            if (n == 3) page(77, 3, 95).copy(replies = emptyList()) else page(77, n, 95)
        }
        assertNull(empty)
    }

    @Test
    fun stalePageHintIsOnlyHintAndFindsShiftedFloorOnNormalPages() = runBlocking {
        val requests = mutableListOf<Int>()
        val result = findFloorPage(FloorDestination("77", 305, page = 2), 3) { n ->
            requests += n
            // After a deletion, this exact floor is now on normal page 3. Page 2 is not a hit.
            page(77, n, 57)
        }
        assertEquals(3, result?.page)
        assertEquals("305", result?.postId)
        assertTrue(requests.contains(3))
    }

    @Test
    fun unreadJumpFromNineteenthReplyFindsFirstReplyOnNextPage() = runBlocking {
        val requests = mutableListOf<Int>()
        val result = findFloorPage(FloorDestination("77", 119, page = 1, readCount = 19), 2) { n ->
            requests += n
            page(77, n, 38)
        }
        assertEquals(2, result?.page)
        assertEquals("201", result?.postId)
        assertEquals(listOf(1, 2), requests)
    }

    @Test
    fun oldCountUsesNineteenReplyPageEstimateAndSkipsPromo() = runBlocking {
        val result = findFloorPage(FloorDestination("77", postId = 0, readCount = 19), 2) { n ->
            page(77, n, 38)
        }
        assertEquals(2, result?.page)
        assertEquals("201", result?.postId)
    }

    @Test
    fun cancellationPropagatesAndDoesNotContinueFetching() = runBlocking {
        var requests = 0
        var cancelled = false
        try {
            findFloorPage(FloorDestination("77", 305), 3) { n ->
                requests++
                if (requests == 2) throw CancellationException("cancelled")
                page(77, n, 57)
            }
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
        assertEquals(2, requests)
    }

    @Test
    fun rejectsCrossPageOutOfOrderRangesAndStopsAtEightPageBudget() = runBlocking {
        val unordered = findFloorPage(FloorDestination("77", 305), 3) { n ->
            when (n) {
                2 -> page(77, 2, 57)
                3 -> page(77, 3, 57).copy(replies = (1..19).map { Reply(id = 101L + it) })
                else -> page(77, n, 57)
            }
        }
        assertNull(unordered)

        var requests = 0
        val overBudget = findFloorPage(FloorDestination("77", 89005), 900, fetch = { n ->
            requests++
            page(77, n, 900 * 19)
        })
        assertNull(overBudget)
        assertEquals(8, requests)
    }
}
