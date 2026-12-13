package com.lyria.reader.data

import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.SingleFlightCache
import com.lyria.reader.core.common.TtlCache
import com.lyria.reader.core.common.safeApiCall
import com.lyria.reader.core.network.LyriaApi
import com.lyria.reader.domain.Work

data class CatalogQuery(
    val title: String = "",
    /** ko | ja | zh */
    val origin: String? = null,
    /** ongoing | completed | hiatus | cancelled */
    val status: String? = null,
    val demographic: String? = null,
    /** followedCount | latest | rating | createdAt | title */
    val sort: String = "followedCount",
    val limit: Int = 60,
)

data class CatalogPage(val items: List<Work>, val total: Int)

class CatalogRepository(private val api: LyriaApi) {
    /** Ficha en memoria 5 min: la comparten la ficha y el lector, y evita pedirla dos veces a la vez. */
    private val workCache = SingleFlightCache(TtlCache<String, Work>(maxSize = 30, ttlMs = 5 * 60_000L))

    /** Caché corta: lo precargado en la intro lo reutiliza el inicio. */
    private val searchCache = SingleFlightCache(TtlCache<CatalogQuery, CatalogPage>(maxSize = 20, ttlMs = 60_000L))

    suspend fun search(q: CatalogQuery): ApiResult<CatalogPage> = searchCache.get(q) { fetch(q) }

    private suspend fun fetch(q: CatalogQuery): ApiResult<CatalogPage> = safeApiCall {
        val r = api.catalog(
            title = q.title.trim().ifEmpty { null }, origin = q.origin, status = q.status,
            demographic = q.demographic, sort = q.sort, limit = q.limit.coerceIn(1, 200),
        )
        CatalogPage(r.data.map { it.toWork() }, r.total)
    }

    suspend fun work(id: String): ApiResult<Work> = workCache.get(id) { safeApiCall { api.work(id).toWork() } }
}
