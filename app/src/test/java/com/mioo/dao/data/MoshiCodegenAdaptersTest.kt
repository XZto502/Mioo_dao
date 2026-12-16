package com.mioo.dao.data

import com.mioo.dao.data.model.Feed
import com.mioo.dao.data.model.Forum
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.GithubAsset
import com.mioo.dao.data.model.GithubRelease
import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.repository.CachedThreadSearchPreview
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class MoshiCodegenAdaptersTest {
    private val moshi = Moshi.Builder().build()

    @Test
    fun resolvesAndRoundTripsAllCodegenModelsWithoutReflectionFactory() {
        val threadJson = """
            {
              "id": 69884724,
              "fid": 4,
              "ReplyCount": 2,
              "img": "2026-12-04/abc",
              "ext": ".jpg",
              "now": "2026-12-04(五)12:00:00",
              "user_hash": "PO123",
              "name": "无名氏",
              "title": "测试标题",
              "content": "主楼内容",
              "sage": 0,
              "admin": 0,
              "Replies": [
                {
                  "id": 69884725,
                  "fid": 4,
                  "now": "2026-12-04(五)12:01:00",
                  "user_hash": "USER1",
                  "name": "无名氏",
                  "title": "无标题",
                  "content": "回复内容",
                  "sage": 0,
                  "admin": 0
                }
              ]
            }
        """.trimIndent()
        val threadAdapter = moshi.adapter(Thread::class.java)
        val parsedThread = threadAdapter.fromJson(threadJson)
        assertNotNull(parsedThread)
        assertEquals(69884724L, parsedThread!!.id)
        assertEquals("主楼内容", parsedThread.content)
        assertEquals(1, parsedThread.replies?.size)
        assertEquals(69884725L, parsedThread.replies!![0].id)
        val reserializedThread = threadAdapter.fromJson(threadAdapter.toJson(parsedThread))
        assertEquals(parsedThread, reserializedThread)

        val threadListAdapter = moshi.adapter<List<Thread>>(
            Types.newParameterizedType(List::class.java, Thread::class.java)
        )
        assertEquals(listOf(parsedThread), threadListAdapter.fromJson("[$threadJson]"))

        val replyAdapter = moshi.adapter(Reply::class.java)
        val reply = parsedThread.replies!![0]
        assertEquals(reply, replyAdapter.fromJson(replyAdapter.toJson(reply)))

        val forumGroupAdapter = moshi.adapter<List<ForumGroup>>(
            Types.newParameterizedType(List::class.java, ForumGroup::class.java)
        )
        val group = ForumGroup(
            id = "4",
            name = "综合",
            forums = listOf(Forum(id = "4", fgroup = "4", name = "综合版1", showName = "综合版1"))
        )
        assertEquals(listOf(group), forumGroupAdapter.fromJson(forumGroupAdapter.toJson(listOf(group))))

        val feedAdapter = moshi.adapter(Feed::class.java)
        val feed = Feed(id = "1", tid = "69884724", fid = "4", category = "默认", thread = parsedThread)
        assertEquals(feed, feedAdapter.fromJson(feedAdapter.toJson(feed)))

        val releaseAdapter = moshi.adapter(GithubRelease::class.java)
        val release = GithubRelease(
            tagName = "v1.1.8",
            name = "1.1.8",
            body = "notes",
            htmlUrl = "https://github.com/XZto502/Mioo_dao/releases/tag/v1.1.8",
            assets = listOf(GithubAsset(name = "app-release.apk", browserDownloadUrl = "https://example.com/a.apk", size = 1234L)),
            prerelease = false
        )
        assertEquals(release, releaseAdapter.fromJson(releaseAdapter.toJson(release)))

        val previewAdapter = moshi.adapter(CachedThreadSearchPreview::class.java)
        val preview = previewAdapter.fromJson(threadJson)
        assertNotNull(preview)
        assertEquals(69884724L, preview!!.id)
        assertEquals("主楼内容", preview.content)

        val stringListAdapter = moshi.adapter<List<String>>(
            Types.newParameterizedType(List::class.java, String::class.java)
        )
        assertEquals(listOf("a", "b"), stringListAdapter.fromJson("""["a","b"]"""))
        assertNotNull(moshi.adapter(Any::class.java).fromJson("""{"ok":true}"""))
    }
}
