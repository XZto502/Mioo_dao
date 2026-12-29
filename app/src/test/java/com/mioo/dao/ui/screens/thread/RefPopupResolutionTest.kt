package com.mioo.dao.ui.screens.thread

import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.repository.isDefinitiveMissingRefMessage
import com.mioo.dao.data.repository.parseRefPostErrorMessage
import com.mioo.dao.ui.components.PostData
import com.mioo.dao.ui.components.referenceTarget
import com.mioo.dao.ui.navigation.Screen
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RefPopupResolutionTest {

    private fun Reply.popupTarget(local: Boolean = false): String? =
        PostData(id = idStr, userId = "", createdAt = "", content = "短",
            resto = referenceThreadId("100", local)).referenceTarget(idStr)

    @Test
    fun crossThreadUsesTheExplicitParentOrFallsBackToTheQuotedNumber() {
        val main = makeReply(64787396L, resto = 0)
        val reply = makeReply(64787413L, resto = 64787396L)
        for (post in listOf(main, reply)) {
            assertEquals("thread/64787396", Screen.Thread.createRoute(checkNotNull(post.popupTarget())))
        }
        val adapter = Moshi.Builder().build().adapter(Reply::class.java)
        for (json in listOf("""{"id":62410207}""", """{"id":70005339,"resto":null}""")) {
            val ref = checkNotNull(adapter.fromJson(json))
            assertEquals(ref.idStr, ref.popupTarget())
        }
    }

    @Test
    fun mainPostAndKnownRepliesKeepSameThreadLocation() {
        assertEquals("100", makeReply(100).popupTarget())
        assertEquals("100", makeReply(205).popupTarget(local = true))
        assertEquals("100", makeReply(205, resto = 100).popupTarget())
    }

    @Test
    fun pendingInvalidOrMismatchedPostsNeverOfferNavigation() {
        val post = PostData(id = "205", userId = "", createdAt = "", content = "")
        assertNull(post.copy(isQuotePlaceholder = true).referenceTarget("205"))
        assertNull(post.referenceTarget("206"))
        for (id in listOf("", "0", "-1", "9999999", "not-a-number")) {
            assertNull(post.copy(id = id).referenceTarget(id))
        }
    }

    private fun makeThread(id: Long = 100L) = Thread(
        id = id,
        fid = 4L,
        now = "2026-01-01 00:00:00",
        userHash = "poHash",
        name = "PO",
        title = "Main Title",
        content = "Main content"
    )

    private fun makeReply(id: Long, content: String = "reply-$id", resto: Long? = null) = Reply(
        id = id,
        fid = 4L,
        now = "2026-01-01 00:01:00",
        userHash = "user-$id",
        content = content,
        resto = resto
    )

    @Test
    fun `quoteReplies takes highest priority over mainThread, rawPosts, and cache`() {
        val fromQuoteMap = makeReply(100L, content = "from-quote-map", resto = 100L)
        val mainThread = makeThread(100L)
        val rawReply = makeReply(100L, content = "from-raw")
        val cachedReply = makeReply(100L, content = "from-cache")

        val resolved = resolveCachedRefReply(
            postId = "100",
            threadId = "100",
            quoteReplies = mapOf("100" to fromQuoteMap),
            mainThread = mainThread,
            rawPosts = listOf(rawReply),
            getCachedRefPost = { cachedReply }
        )

        assertEquals(fromQuoteMap, resolved)
    }

    @Test
    fun `mainThread resolves as placeholder before rawPosts and cache`() {
        val mainThread = makeThread(100L)
        val rawReply = makeReply(100L, content = "from-raw")
        val cachedReply = makeReply(100L, content = "from-cache")

        val resolved = resolveCachedRefReply(
            postId = "100",
            threadId = "100",
            quoteReplies = emptyMap(),
            mainThread = mainThread,
            rawPosts = listOf(rawReply),
            getCachedRefPost = { cachedReply }
        )

        assertEquals(100L, resolved?.id)
        assertEquals("Main content", resolved?.content)
        assertEquals("poHash", resolved?.userHash)
        assertNull(resolved?.resto)
    }

    @Test
    fun `rawPosts resolves before cache and sets resto to threadIdLong`() {
        val mainThread = makeThread(100L)
        val rawReply = makeReply(205L, content = "from-raw", resto = null)
        val cachedReply = makeReply(205L, content = "from-cache", resto = 999L)

        val resolved = resolveCachedRefReply(
            postId = "205",
            threadId = "100",
            quoteReplies = emptyMap(),
            mainThread = mainThread,
            rawPosts = listOf(rawReply),
            getCachedRefPost = { cachedReply }
        )

        assertEquals("from-raw", resolved?.content)
        assertEquals(100L, resolved?.resto)
    }

    @Test
    fun `cachedRefPost resolves when missing from quoteReplies, mainThread, and rawPosts`() {
        val mainThread = makeThread(100L)
        val cachedReply = makeReply(309L, content = "from-cache", resto = 88L)

        val resolved = resolveCachedRefReply(
            postId = "309",
            threadId = "100",
            quoteReplies = emptyMap(),
            mainThread = mainThread,
            rawPosts = listOf(makeReply(205L)),
            getCachedRefPost = { id -> if (id == "309") cachedReply else null }
        )

        assertEquals(cachedReply, resolved)
    }

    @Test
    fun `uncached cross-thread tap does not scan or stringify every reply`() {
        var reads = 0
        val posts = object : AbstractList<Reply>() {
            override val size = 65_536
            override fun get(index: Int): Reply {
                reads++
                return makeReply(id = 200L + 2L * index)
            }
        }
        var cacheKey: String? = null
        val resolved = resolveCachedRefReply(
            postId = "65537",
            threadId = "100",
            quoteReplies = emptyMap(),
            mainThread = makeThread(),
            rawPosts = posts,
            getCachedRefPost = { id -> cacheKey = id; null }
        )
        assertNull(resolved)
        assertEquals("65537", cacheKey)
        assertTrue("Read $reads replies on a miss", reads <= 17)
    }

    @Test
    fun `returns null when all in-memory sources miss`() {
        val resolved = resolveCachedRefReply(
            postId = "404",
            threadId = "100",
            quoteReplies = emptyMap(),
            mainThread = makeThread(100L),
            rawPosts = listOf(makeReply(205L)),
            getCachedRefPost = { null }
        )

        assertNull(resolved)
    }

    @Test
    fun `parseRefPostErrorMessage decodes json error object and leaves valid reply json as null`() {
        val missingJson = """{"success":false,"error":"\u8be5\u4e32\u4e0d\u5b58\u5728"}"""
        assertEquals("该串不存在", parseRefPostErrorMessage(missingJson))
        assertEquals("该引用不存在或已被删除", parseRefPostErrorMessage("   "))

        val validReplyJson = """{"id":12345,"fid":4,"now":"2026-01-01 00:00:00","userHash":"abc","content":"hello"}"""
        assertNull(parseRefPostErrorMessage(validReplyJson))
    }

    @Test
    fun `isDefinitiveMissingRefMessage distinguishes definitive missing messages from transient errors`() {
        assertTrue(isDefinitiveMissingRefMessage("该串不存在"))
        assertTrue(isDefinitiveMissingRefMessage("该引用不存在或已被删除"))
        assertTrue(isDefinitiveMissingRefMessage("帖子已删除"))
        assertTrue(isDefinitiveMissingRefMessage("找不到对应内容"))
        assertFalse(isDefinitiveMissingRefMessage("需要登录饼干后才可以访问"))
        assertFalse(isDefinitiveMissingRefMessage("timeout"))
    }
}
