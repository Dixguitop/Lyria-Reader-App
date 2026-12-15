package com.lyria.reader.core.network

import retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.lyria.reader.BuildConfig
import com.lyria.reader.core.security.SessionStore
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

object NetworkFactory {
    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    fun createApi(session: SessionStore): LyriaApi {
        val auth = Interceptor { chain ->
            val token = session.token()
            val req = if (token != null) {
                chain.request().newBuilder().header("Authorization", "Bearer $token").build()
            } else chain.request()
            chain.proceed(req)
        }
        val client = OkHttpClient.Builder()
            // Render (plan gratis) se duerme: la primera petición puede tardar. Timeouts generosos.
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(auth)
            .apply {
                if (BuildConfig.DEBUG) {
                    // Solo método y URL en debug: nunca cuerpos ni cabeceras (tokens, códigos, claves).
                    addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
                }
            }
            .build()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(LyriaApi::class.java)
    }

    /**
     * Cliente de Lyria AI: misma sesión. El chat responde por SSE y el servidor envía un latido cada ~8 s mientras el modelo
     * piensa, así que 60 s sin NINGÚN byte significa conexión muerta. connectTimeout largo: Render (plan gratis) se duerme
     * y la primera petición puede tardar ~1 min en despertarlo.
     */
    fun createAiClient(session: SessionStore): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val token = session.token()
            chain.proceed(if (token != null) chain.request().newBuilder().header("Authorization", "Bearer $token").build() else chain.request())
        }
        .build()

    /** Cliente para descargar imágenes: sin registro de peticiones y con timeouts de transferencia largos. */
    fun createDownloadClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
}
