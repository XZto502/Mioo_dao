package com.mioo.dao.data.repository

import com.mioo.dao.data.model.XdResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Bounded access-ordered in-memory LRU cache and in-flight request deduplicator for fetched
 * reference posts (`Success` responses only).
 */
internal class RefPostMemoryCache<T>(
    private val scope: CoroutineScope,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val flowContext: CoroutineContext = EmptyCoroutineContext,
    private val maxErrorEntries: Int = DEFAULT_MAX_ENTRIES,
    private val shouldCacheError: (XdResponse.Error) -> Boolean = { false }
) {
    init {
        require(maxEntries >= 0) { "maxEntries must be non-negative" }
        require(maxErrorEntries >= 0) { "maxErrorEntries must be non-negative" }
    }

    private val lock = Any()
    private var generation = 0L
    private val cache = object : LinkedHashMap<String, T>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, T>?): Boolean {
            return size > maxEntries
        }
    }
    private val errorCache = object : LinkedHashMap<String, String>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
            return size > maxErrorEntries
        }
    }
    private val inFlight = HashMap<String, Deferred<XdResponse<T>>>()

    fun getOrFetch(
        id: String,
        fetcher: suspend (String) -> XdResponse<T>
    ): Flow<XdResponse<T>> = flow {
        val (hit, cachedError, deferred) = synchronized(lock) {
            val cached = cache[id]
            if (cached != null) {
                Triple(cached, null, null)
            } else {
                val err = errorCache[id]
                if (err != null) {
                    Triple(null, err, null)
                } else {
                    val existing = inFlight[id]
                    if (existing != null) {
                        Triple(null, null, existing)
                    } else {
                        val fetchGeneration = generation
                        lateinit var job: Deferred<XdResponse<T>>
                        job = scope.async(start = CoroutineStart.LAZY) {
                            try {
                                val result = fetcher(id)
                                when {
                                    result is XdResponse.Success -> {
                                        synchronized(lock) {
                                            if (generation == fetchGeneration) {
                                                if (maxEntries > 0) {
                                                    cache[id] = result.data
                                                }
                                                errorCache.remove(id)
                                            }
                                        }
                                    }
                                    result is XdResponse.Error && shouldCacheError(result) -> {
                                        synchronized(lock) {
                                            if (generation == fetchGeneration && maxErrorEntries > 0) {
                                                errorCache[id] = result.message
                                            }
                                        }
                                    }
                                }
                                result
                            } finally {
                                synchronized(lock) {
                                    if (inFlight[id] === job) {
                                        inFlight.remove(id)
                                    }
                                }
                            }
                        }
                        inFlight[id] = job
                        Triple(null, null, job)
                    }
                }
            }
        }

        if (hit != null) {
            emit(XdResponse.Success(hit))
            return@flow
        }
        if (cachedError != null) {
            emit(XdResponse.Error(message = cachedError))
            return@flow
        }
        emit(deferred!!.await())
    }.let { flow ->
        if (flowContext == EmptyCoroutineContext) flow else flow.flowOn(flowContext)
    }

    fun peek(id: String): T? = synchronized(lock) { cache[id] }

    fun peekError(id: String): String? = synchronized(lock) { errorCache[id] }

    fun clear() {
        synchronized(lock) {
            generation++
            cache.clear()
            errorCache.clear()
        }
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 256
    }
}
