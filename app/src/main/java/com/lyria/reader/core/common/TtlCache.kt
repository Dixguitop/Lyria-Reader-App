package com.lyria.reader.core.common

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/** Caché en memoria con tamaño máximo (LRU) y caducidad. */
class TtlCache<K : Any, V : Any>(
    private val maxSize: Int,
    private val ttlMs: Long,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val map = object : LinkedHashMap<K, Pair<Long, V>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, Pair<Long, V>>?): Boolean = size > maxSize
    }

    @Synchronized fun get(key: K): V? {
        val e = map[key] ?: return null
        if (now() - e.first > ttlMs) { map.remove(key); return null }
        return e.second
    }

    @Synchronized fun put(key: K, value: V) { map[key] = now() to value }
    @Synchronized fun invalidate(key: K) { map.remove(key) }
}

/** Evita solicitudes duplicadas: llamadas simultáneas a la misma clave comparten una sola carga. Solo cachea éxitos. */
class SingleFlightCache<K : Any, V : Any>(private val cache: TtlCache<K, V>) {
    private val locks = ConcurrentHashMap<K, Mutex>()

    suspend fun get(key: K, loader: suspend () -> ApiResult<V>): ApiResult<V> {
        cache.get(key)?.let { return ApiResult.Success(it) }
        return locks.getOrPut(key) { Mutex() }.withLock {
            cache.get(key)?.let { return@withLock ApiResult.Success(it) }
            val r = loader()
            if (r is ApiResult.Success) cache.put(key, r.data)
            r
        }
    }

    fun invalidate(key: K) = cache.invalidate(key)
}
