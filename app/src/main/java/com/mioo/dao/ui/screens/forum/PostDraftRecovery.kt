package com.mioo.dao.ui.screens.forum

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mioo.dao.data.local.DraftEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * One recovery copy per editor. It becomes a regular draft if Android kills the process.
 * Never use the id of the draft the user opened: discarding edits must leave it intact.
 */
internal class PostDraftRecovery(
    private val scope: CoroutineScope,
    private val save: suspend (DraftEntity) -> Long,
    private val delete: suspend (Long) -> Unit,
    private val onError: (Exception) -> Unit
) {
    var id by mutableStateOf<Long?>(null)
        private set
    private val writes = Mutex()
    private var lastSaved: DraftEntity? = null
    private var closed = false
    private var version = 0L

    fun update(snapshot: DraftEntity?) {
        if (closed) return
        val request = ++version
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            // A close during the first insert must wait for its generated id before deleting.
            withContext(NonCancellable) {
                writes.withLock {
                    if (request != version || snapshot == lastSaved) return@withLock
                    try {
                        if (snapshot == null) {
                            id?.let { delete(it) }
                            id = null
                        } else {
                            id = save(snapshot.copy(id = id ?: 0))
                        }
                        lastSaved = snapshot
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        onError(e)
                    }
                }
            }
        }
    }

    fun finish() {
        update(null)
        closed = true
    }
}
