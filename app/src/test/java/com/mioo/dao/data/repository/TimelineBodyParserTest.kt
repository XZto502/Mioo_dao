package com.mioo.dao.data.repository

import com.mioo.dao.data.model.Thread
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TimelineBodyParserTest {

    private val moshi = Moshi.Builder().build()
    private val adapter = moshi.adapter<List<Thread>>(
        Types.newParameterizedType(List::class.java, Thread::class.java)
    )

    @Test
    fun parseTimelineBodyThrowsBusinessErrorForCookieEnvelope() {
        val raw = """{"success":false,"error":"必须登入领取饼干后才可以访问"}"""
        try {
            parseTimelineBody(raw, adapter)
            fail("Expected ApiBusinessException")
        } catch (e: ApiBusinessException) {
            assertEquals("必须登入领取饼干后才可以访问", e.message)
        }
    }

    @Test
    fun parseTimelineBodyParsesValidThreadArray() {
        val raw = """[{"id":"69478974","fid":"56","ReplyCount":1,"now":"2026-09-20","user_hash":"abc","name":"无名氏","title":"无标题","content":"测试"}]"""
        val result = parseTimelineBody(raw, adapter)
        assertEquals(1, result.size)
        assertEquals(69478974L, result.first().id)
        assertEquals(56L, result.first().fid)
        assertTrue(result.first().content.contains("测试"))
    }
}
