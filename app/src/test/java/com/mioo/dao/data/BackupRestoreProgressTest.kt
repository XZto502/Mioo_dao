package com.mioo.dao.data

import com.mioo.dao.data.local.HistoryType
import com.mioo.dao.data.repository.BackupRestoreProgress
import com.mioo.dao.data.repository.PartialBackupRestoreException
import com.mioo.dao.data.repository.PostActionBackupCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class BackupRestoreProgressTest {
    @Test
    fun malformedHistoryAttachmentFailsValidation() {
        val corrupt = """{"type":"REPLY","threadId":"101","content":"saved","imageBase64":"not valid!"}"""
        assertThrows(IllegalArgumentException::class.java) {
            PostActionBackupCodec.validate(corrupt, HistoryType.REPLY)
        }
        val valid = """{"type":"REPLY","threadId":"101","content":"saved","imageBase64":"AQID"}"""
        PostActionBackupCodec.validate(valid, HistoryType.REPLY)
    }

    @Test
    fun interruptedRestoreReportsOnlyPreviouslyCompletedSections() {
        val io = IOException("disk full")
        val failure = assertThrows(PartialBackupRestoreException::class.java) {
            runBlocking {
                val progress = BackupRestoreProgress()
                progress.applySection("发言饼干") { 1 }
                progress.applySection("发言历史") { throw io }
            }
        }
        assertEquals(listOf("发言饼干"), failure.completedSections)
        assertEquals("发言历史", failure.interruptedSection)
        assertSame(io, failure.cause)
    }

    @Test
    fun canceledRestorePropagatesCancellation() {
        val cancellation = CancellationException("test")
        val failure = assertThrows(CancellationException::class.java) {
            runBlocking {
                BackupRestoreProgress().applySection("草稿箱") { throw cancellation }
            }
        }
        assertSame(cancellation, failure)
    }
}
