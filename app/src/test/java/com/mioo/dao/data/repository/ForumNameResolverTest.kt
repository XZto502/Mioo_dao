package com.mioo.dao.data.repository

import com.mioo.dao.data.model.Forum
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.TimelineItem
import com.mioo.dao.data.model.XdResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ForumNameResolverTest {

    private class FakeForumRepository(
        private val response: XdResponse<List<ForumGroup>>
    ) : ForumRepository {
        var listCalls = 0
        override fun getForumList(): Flow<XdResponse<List<ForumGroup>>> = flow {
            listCalls++
            emit(response)
        }
        override fun getTimelineList(): Flow<XdResponse<List<TimelineItem>>> = flow {}
    }

    @Test
    fun lookupHandlesBlankCachesResultAndFallsBack() = runBlocking {
        val fake = FakeForumRepository(
            XdResponse.Success(
                listOf(
                    ForumGroup(
                        id = "g1",
                        name = "综合",
                        forums = listOf(Forum(id = "4", name = "综合版1"))
                    )
                )
            )
        )
        val resolver = ForumNameResolver(fake)

        assertEquals("板块", resolver.lookup(null))
        assertEquals("板块", resolver.lookup("  "))
        assertEquals(0, fake.listCalls)

        assertEquals("板块", resolver.cachedOrFallback(null))
        assertEquals("板块 4", resolver.cachedOrFallback("4"))
        assertEquals(0, fake.listCalls)

        assertEquals("综合版1", resolver.lookup("4"))
        assertEquals("综合版1", resolver.lookup("4"))
        assertEquals(1, fake.listCalls)
        assertEquals("综合版1", resolver.cachedOrFallback("4"))
        assertEquals("板块 999", resolver.lookup("999"))
    }

    @Test
    fun lookupFallsBackOnErrorWithoutCrashing() = runBlocking {
        val fake = FakeForumRepository(XdResponse.Error(message = "offline"))
        val resolver = ForumNameResolver(fake)

        assertEquals("板块 4", resolver.lookup("4"))
        assertEquals("板块 4", resolver.cachedOrFallback("4"))
    }
}
