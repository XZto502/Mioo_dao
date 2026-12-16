package com.mioo.dao.ui.screens.thread

import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.XdResponse
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class LatestRepliesPageTest(private val scenario: Scenario) {
    data class Scenario(
        val name: String,
        val cachedReplyCount: Int,
        val networkReplyCount: Int?,
        val expectedPage: Int,
        val hasCachedTail: Boolean = true
    ) {
        override fun toString(): String = name
    }

    @Test
    fun opensTheSettledLatestPage() = runBlocking {
        val requestedPages = mutableListOf<Int>()
        val cachedFirst = Thread(id = 123, replyCount = scenario.cachedReplyCount)
        val freshFirst = scenario.networkReplyCount?.let { cachedFirst.copy(replyCount = it) }
        val cachedTail = (freshFirst ?: cachedFirst).copy(replies = listOf(Reply(id = 234)))
            .takeIf { scenario.hasCachedTail }
        val freshTail = freshFirst?.copy(replies = listOf(Reply(id = 234), Reply(id = 235)))

        val result = resolveLatestRepliesPage("123") { page ->
            requestedPages += page
            when (page) {
                1 -> pageResponses(cachedFirst, freshFirst)
                scenario.expectedPage -> pageResponses(cachedTail, freshTail)
                else -> error("Unexpected page $page")
            }
        }

        val expectedRequests = listOf(1, scenario.expectedPage).distinct()
        val expectedThread = if (scenario.expectedPage == 1) {
            freshFirst ?: cachedFirst
        } else {
            freshTail ?: requireNotNull(cachedTail)
        }
        assertEquals(expectedRequests, requestedPages)
        assertEquals(scenario.expectedPage to XdResponse.Success(expectedThread), result)
    }

    private fun pageResponses(cached: Thread?, network: Thread?) =
        listOfNotNull(cached, network?.takeUnless { it == cached })
            .map { XdResponse.Success(it) }
            .asFlow()

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun scenarios() = listOf(
            Scenario("one page gains replies", 1, 2, 1),
            Scenario("crosses the first page boundary", 19, 20, 2),
            Scenario("grows from three to seven pages", 57, 120, 7, hasCachedTail = false),
            Scenario("reaches an exact page boundary", 40, 57, 3),
            Scenario("reply count stays unchanged", 42, 42, 3),
            Scenario("shrinks to an earlier tail", 120, 39, 3),
            Scenario("shrinks to a single page", 42, 7, 1),
            Scenario("offline with a cached tail", 42, null, 3)
        )
    }
}
