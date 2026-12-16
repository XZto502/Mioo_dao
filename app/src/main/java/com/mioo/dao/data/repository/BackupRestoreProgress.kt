package com.mioo.dao.data.repository

import kotlinx.coroutines.CancellationException
import java.io.IOException

/** DataStore, Room and attached files cannot share a single transaction. */
internal class PartialBackupRestoreException(
    val completedSections: List<String>,
    val interruptedSection: String,
    cause: Exception
) : IOException("恢复未完成：$interruptedSection", cause)

internal class BackupRestoreProgress {
    private val completed = mutableListOf<String>()

    suspend fun <T> applySection(label: String, write: suspend () -> T): T {
        val result = try {
            write()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PartialBackupRestoreException(completed.toList(), label, e)
        }
        completed += label
        return result
    }
}
