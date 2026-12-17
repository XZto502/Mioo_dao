package com.mioo.dao.data.repository

import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.local.CacheEntity
import com.mioo.dao.data.local.CachePostPreview
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backfills `cache_post_previews` for existing unindexed `api_cache` rows in the background.
 */
@Singleton
class PostIndexBackfiller @Inject constructor(
    private val cacheDao: CacheDao,
    moshi: Moshi
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val cacheSearchAdapter = moshi.adapter(CachedThreadSearchPreview::class.java)
    private val cacheSearchListAdapter = moshi.adapter<List<CachedThreadSearchPreview>>(
        Types.newParameterizedType(List::class.java, CachedThreadSearchPreview::class.java)
    )

    fun start() {
        scope.launch {
            if (!lock.tryLock()) return@launch
            try {
                var rowId = 0L
                val batch = ArrayList<Pair<CacheEntity, List<CachePostPreview>>>(16)
                while (true) {
                    val next = cacheDao.nextUnindexedPostCache(rowId) ?: break
                    val cache = next.cache
                    val posts = try {
                        if (cache.cacheKey.startsWith("feed_")) {
                            cacheSearchListAdapter.fromJson(cache.jsonResponse).orEmpty()
                        } else {
                            listOfNotNull(cacheSearchAdapter.fromJson(cache.jsonResponse))
                        }
                    } catch (_: java.io.IOException) {
                        emptyList()
                    } catch (_: com.squareup.moshi.JsonDataException) {
                        emptyList()
                    }
                    batch.add(cache to posts.map { it.toPreview(cache) })
                    rowId = next.rowId
                    if (batch.size == 16) {
                        cacheDao.indexExistingCaches(batch)
                        batch.clear()
                        delay(25)
                    }
                }
                if (batch.isNotEmpty()) cacheDao.indexExistingCaches(batch)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("ThreadRepository", "Failed to index existing post previews", e)
            } finally {
                lock.unlock()
            }
        }
    }
}
