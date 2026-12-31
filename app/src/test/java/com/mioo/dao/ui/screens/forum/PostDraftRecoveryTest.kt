package com.mioo.dao.ui.screens.forum

import com.mioo.dao.data.local.PostDraftContent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostDraftRecoveryTest {
    private val original = PostDraftContent("标题", "名称", "原文").toDraft("4", "版面").copy(id = 21)
    private val entries = mutableMapOf(original.id to original)
    private val ready = CompletableDeferred<Unit>()
    private val recovery = PostDraftRecovery(
        scope = CoroutineScope(Dispatchers.Unconfined),
        save = { draft ->
            ready.await()
            val id = draft.id.takeIf { it > 0 } ?: 42L
            entries[id] = draft.copy(id = id)
            id
        },
        delete = { entries.remove(it) },
        onError = { throw AssertionError(it) }
    )

    @Test fun recoverEditsWithoutReplacingOriginalAndOnlyKeepOneCopy() {
        ready.complete(Unit)
        val edited = original.copy(content = "未发送\n🐱", targetId = "5", targetName = "新板块")
        recovery.update(edited)
        assertEquals(edited.copy(id = 42), entries[42L])
        recovery.update(edited.copy(content = "最后编辑"))
        assertEquals("最后编辑", entries[42L]?.content)
        assertEquals(original, entries[21L])
        assertEquals(2, entries.size)
        recovery.update(null)
        assertNull(recovery.id)
        assertEquals(listOf(original), entries.values.toList())
    }

    @Test fun discardOrSuccessfulSendDuringInsertCannotResurrectWork() {
        recovery.update(original.copy(content = "正在写入"))
        recovery.update(original.copy(content = "下一版"))
        recovery.finish()
        ready.complete(Unit)
        recovery.update(original.copy(content = "退出动画期间的生命周期事件"))
        assertTrue(entries.keys == setOf(original.id))
        assertNull(recovery.id)
    }
}
