package com.mioo.dao.ui.screens.thread

import com.mioo.dao.data.model.Reply
import com.mioo.dao.ui.components.ReplyDisplayItem
import com.mioo.dao.utils.KeywordMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadDisplayCacheAndIncrementalTest {

    @Test
    fun repeatedPromoOnlyRebuildsTheIncomingPageEvenBeyondTheDisplayCache() {
        val previous = listOf(reply(9999999, content = "old")) +
            (10_000_001L..10_010_000L).map { reply(it) }
        val incoming = listOf(reply(9999999, content = "new")) +
            (10_010_001L..10_010_019L).map { reply(it) }
        val merged = mergePosts(ThreadLoadMode.APPEND, previous, incoming)
        assertEquals(listOf(incoming.first()) + previous.drop(1) + incoming.drop(1), merged)
        for (word in listOf("", "old", "new")) {
            val filter = DisplayFilterSnapshot("po", false, false, "", emptySet(),
                if (word.isEmpty()) KeywordMatcher.EMPTY else KeywordMatcher.build(listOf(word)))
            fun display(posts: List<Reply>) = buildDisplayItemsList(
                posts, filter.poUserHash, filter.blockedUsers, filter.keywordMatcher,
                showImagesOnly = false, searchQuery = "", quoteIdExtractor = { emptyList() }
            )
            val old = display(previous)
            var parsed = 0
            val updated = buildDisplayItemsIncremental(
                ThreadLoadMode.APPEND, previous, old, filter, merged, incoming, filter,
                quoteIdExtractor = { parsed++; emptyList() }
            )
            assertEquals(display(merged), updated)
            assertEquals(if (word == "new") 19 else 20, parsed)
            assertSame(old.last(), updated[updated.lastIndex - 19])
        }
    }

    private fun reply(
        id: Long,
        userHash: String = "user_$id",
        content: String = "body $id",
        img: String? = null,
        ext: String? = null,
        title: String? = null,
        name: String? = null
    ): Reply = Reply(
        id = id,
        now = "2026-05-01 12:00:00",
        userHash = userHash,
        name = name,
        title = title,
        content = content,
        img = img,
        ext = ext
    )

    private fun linearPageLocalIndex(
        displayItems: List<ReplyDisplayItem>,
        replyPages: Map<String, Int>,
        postId: String
    ): Int {
        val actualPage = replyPages[postId] ?: return 0
        var pageIndex = 0
        for (item in displayItems) {
            if (replyPages[item.idStr] != actualPage) continue
            pageIndex++
            if (item.idStr == postId) return pageIndex
        }
        return 0
    }

    @Test
    fun incrementalAppendAndPrepend_matchFullRebuildAndSkipRebuildingExistingItems() {
        val page1 = (101L..110L).map {
            reply(
                id = it,
                userHash = if (it % 3L == 0L) "po_hash" else if (it == 104L) "blocked_user" else "u_$it",
                content = if (it == 105L) "spoiler keyword here" else ">>No.100 msg $it",
                img = if (it % 2L == 0L) "img_$it" else null,
                ext = if (it % 2L == 0L) ".jpg" else null
            )
        }
        val page2 = (111L..120L).map {
            reply(
                id = it,
                userHash = if (it % 3L == 0L) "po_hash" else "u_$it",
                content = "msg $it",
                img = if (it % 2L == 0L) "img_$it" else null,
                ext = if (it % 2L == 0L) ".png" else null
            )
        }
        val page0 = (91L..100L).map {
            reply(
                id = it,
                userHash = if (it % 3L == 0L) "po_hash" else "u_$it",
                content = "msg $it"
            )
        }

        val filter = DisplayFilterSnapshot(
            poUserHash = "po_hash",
            showPoOnly = false,
            showImagesOnly = false,
            searchQuery = "",
            blockedUsers = setOf("blocked_user"),
            keywordMatcher = KeywordMatcher.build(listOf("spoiler"))
        )
        val cache = ThreadDisplayCache()
        val initialItems = buildDisplayItemsList(
            posts = page1,
            poUserHash = filter.poUserHash,
            blockedUsers = filter.blockedUsers,
            keywordMatcher = filter.keywordMatcher,
            showImagesOnly = filter.showImagesOnly,
            searchQuery = filter.searchQuery,
            displayCache = cache
        )

        // Append page 2: extractor should only run on page 2 items
        val extractedOnAppend = mutableListOf<String>()
        val combinedAppend = mergePosts(ThreadLoadMode.APPEND, page1, page2)
        val appendedItems = buildDisplayItemsIncremental(
            mode = ThreadLoadMode.APPEND,
            previousPosts = page1,
            previousDisplayItems = initialItems,
            previousFilter = filter,
            combinedPosts = combinedAppend,
            newPosts = page2,
            currentFilter = filter,
            displayCache = cache,
            quoteIdExtractor = { content ->
                extractedOnAppend.add(content)
                emptyList()
            }
        )
        val fullAfterAppend = buildDisplayItemsList(
            posts = combinedAppend,
            poUserHash = filter.poUserHash,
            blockedUsers = filter.blockedUsers,
            keywordMatcher = filter.keywordMatcher,
            showImagesOnly = filter.showImagesOnly,
            searchQuery = filter.searchQuery
        )
        assertEquals(fullAfterAppend, appendedItems)
        assertEquals(page2.size, extractedOnAppend.size)
        for (i in initialItems.indices) {
            assertSame(initialItems[i], appendedItems[i])
        }

        // Prepend page 0: extractor should only run on page 0 items
        val extractedOnPrepend = mutableListOf<String>()
        val combinedPrepend = mergePosts(ThreadLoadMode.PREPEND, combinedAppend, page0)
        val prependedItems = buildDisplayItemsIncremental(
            mode = ThreadLoadMode.PREPEND,
            previousPosts = combinedAppend,
            previousDisplayItems = appendedItems,
            previousFilter = filter,
            combinedPosts = combinedPrepend,
            newPosts = page0,
            currentFilter = filter,
            displayCache = cache,
            quoteIdExtractor = { content ->
                extractedOnPrepend.add(content)
                emptyList()
            }
        )
        val fullAfterPrepend = buildDisplayItemsList(
            posts = combinedPrepend,
            poUserHash = filter.poUserHash,
            blockedUsers = filter.blockedUsers,
            keywordMatcher = filter.keywordMatcher,
            showImagesOnly = filter.showImagesOnly,
            searchQuery = filter.searchQuery
        )
        assertEquals(fullAfterPrepend, prependedItems)
        assertEquals(page0.size, extractedOnPrepend.size)
    }

    @Test
    fun incrementalBuild_fallsBackCorrectlyOnOverlapAndFilterChanges() {
        val base = (1L..5L).map {
            reply(
                id = it,
                userHash = if (it == 1L) "po" else "u_$it",
                content = "hello $it",
                img = if (it % 2L == 1L) "img_$it" else null,
                ext = if (it % 2L == 1L) ".jpg" else null
            )
        }
        val overlappingUpdated = listOf(
            reply(id = 4L, userHash = "u_4", content = "updated hello 4", img = "img_4", ext = ".jpg"),
            reply(id = 6L, userHash = "po", content = "hello 6", img = "img_6", ext = ".jpg")
        )
        val baseFilter = DisplayFilterSnapshot(
            poUserHash = "po",
            showPoOnly = false,
            showImagesOnly = true,
            searchQuery = "hello",
            blockedUsers = emptySet(),
            keywordMatcher = KeywordMatcher.EMPTY
        )
        val cache = ThreadDisplayCache()
        val initial = buildDisplayItemsList(
            posts = base,
            poUserHash = baseFilter.poUserHash,
            blockedUsers = baseFilter.blockedUsers,
            keywordMatcher = baseFilter.keywordMatcher,
            showImagesOnly = baseFilter.showImagesOnly,
            searchQuery = baseFilter.searchQuery,
            displayCache = cache
        )

        // Overlapping append updates id=4 and keeps order
        val mergedOverlap = mergePosts(ThreadLoadMode.APPEND, base, overlappingUpdated)
        val overlapResult = buildDisplayItemsIncremental(
            mode = ThreadLoadMode.APPEND,
            previousPosts = base,
            previousDisplayItems = initial,
            previousFilter = baseFilter,
            combinedPosts = mergedOverlap,
            newPosts = overlappingUpdated,
            currentFilter = baseFilter,
            displayCache = cache
        )
        val expectedOverlap = buildDisplayItemsList(
            posts = mergedOverlap,
            poUserHash = baseFilter.poUserHash,
            blockedUsers = baseFilter.blockedUsers,
            keywordMatcher = baseFilter.keywordMatcher,
            showImagesOnly = baseFilter.showImagesOnly,
            searchQuery = baseFilter.searchQuery
        )
        assertEquals(expectedOverlap, overlapResult)
        assertTrue(overlapResult.any { it.id == 4L && it.rawContent == "updated hello 4" })

        // Filter change (searchQuery changed) forces full rebuild
        val newFilter = baseFilter.copy(searchQuery = "6", showImagesOnly = false)
        val disjointNext = listOf(reply(id = 7L, userHash = "u_7", content = "other 7"))
        val mergedFilterChange = mergePosts(ThreadLoadMode.APPEND, mergedOverlap, disjointNext)
        val filterChangedResult = buildDisplayItemsIncremental(
            mode = ThreadLoadMode.APPEND,
            previousPosts = mergedOverlap,
            previousDisplayItems = overlapResult,
            previousFilter = baseFilter,
            combinedPosts = mergedFilterChange,
            newPosts = disjointNext,
            currentFilter = newFilter,
            displayCache = cache
        )
        assertEquals(listOf(6L), filterChangedResult.map { it.id })
        assertTrue(filterChangedResult.single().postData.isPo)
    }

    @Test
    fun displayCache_doesNotThrashPast512RepliesAndRespectsHardCap() {
        val cache = ThreadDisplayCache(minCapacity = 2048, maxCapacity = 2500)
        val replies = (1L..700L).map { reply(id = it, userHash = "u_$it", content = "reply $it") }

        var builds = 0
        val firstPass = buildDisplayItemsList(
            posts = replies,
            poUserHash = "u_1",
            blockedUsers = emptySet(),
            keywordMatcher = KeywordMatcher.EMPTY,
            displayCache = cache,
            quoteIdExtractor = {
                builds++
                emptyList()
            }
        )
        assertEquals(700, builds)
        assertEquals(700, cache.size())

        // Re-running a full pass with an extra reply appended should hit cache for all 700 existing items
        val repliesPlusOne = replies + reply(id = 701L, userHash = "u_701", content = "reply 701")
        builds = 0
        val secondPass = buildDisplayItemsList(
            posts = repliesPlusOne,
            poUserHash = "u_1",
            blockedUsers = emptySet(),
            keywordMatcher = KeywordMatcher.EMPTY,
            displayCache = cache,
            quoteIdExtractor = {
                builds++
                emptyList()
            }
        )
        assertEquals(1, builds)
        for (i in firstPass.indices) {
            assertSame(firstPass[i], secondPass[i])
        }

        // Cache remains bounded at maxCapacity on extreme threads
        val extreme = (1L..2700L).map { reply(id = it, userHash = "u_$it", content = "reply $it") }
        buildDisplayItemsList(
            posts = extreme,
            poUserHash = null,
            blockedUsers = emptySet(),
            keywordMatcher = KeywordMatcher.EMPTY,
            displayCache = cache,
            quoteIdExtractor = { emptyList() }
        )
        assertEquals(2500, cache.size())
    }

    @Test
    fun buildDisplayIndexMaps_matchesLinearLookupIncludingPromoAndMultiPage() {
        val replies = listOf(
            reply(id = 9999999L, userHash = "promo"),
            reply(id = 60000001L),
            reply(id = 60000002L),
            reply(id = 60000003L),
            reply(id = 60000004L),
            reply(id = 60000005L)
        )
        val replyPages = mapOf(
            "9999999" to 3,
            "60000001" to 2,
            "60000002" to 2,
            "60000003" to 3,
            "60000004" to 3,
            "60000005" to 3
        )
        val displayItems = buildDisplayItemsList(
            posts = replies,
            poUserHash = null,
            blockedUsers = setOf("user_60000004"),
            keywordMatcher = KeywordMatcher.EMPTY
        )
        val maps = buildDisplayIndexMaps(displayItems, replyPages)

        for (i in displayItems.indices) {
            val idStr = displayItems[i].idStr
            assertEquals(i, maps.replyIndexById[idStr])
            assertEquals(
                linearPageLocalIndex(displayItems, replyPages, idStr),
                maps.replyPageLocalIndexById[idStr]
            )
        }
        assertFalse(maps.replyIndexById.containsKey("60000004"))
        assertEquals(1, maps.firstDisplayIndexByPage[2])
        assertEquals(0, maps.firstDisplayIndexByPage[3])
        // For postId=60000005 on page 3, promo(9999999) is index 1 on page 3, 60000003 is 2, 60000005 is 3
        assertEquals(3, maps.replyPageLocalIndexById["60000005"])
    }
}
