package com.lyria.reader.core.network

import com.lyria.reader.BuildConfig

/** El servidor devuelve imágenes como "/api/manhwa/image?url=..." (relativas). La web las resuelve igual (assets.js). */
object AssetUrls {
    fun resolve(src: String?, apiBase: String = BuildConfig.API_BASE_URL): String? {
        if (src.isNullOrBlank()) return null
        return when {
            src.startsWith("http://") || src.startsWith("https://") -> src
            src.startsWith("/api/") -> apiBase.trimEnd('/') + src.removePrefix("/api")
            else -> src
        }
    }
}
