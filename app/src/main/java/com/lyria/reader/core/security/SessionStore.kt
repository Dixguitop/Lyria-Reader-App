package com.lyria.reader.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Guarda el JWT cifrado (Android Keystore). Lecturas síncronas rápidas para el interceptor de OkHttp. */
class SessionStore(context: Context) {
    private val prefs: SharedPreferences by lazy {
        val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context, "lyria_session", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun token(): String? = prefs.getString(KEY_TOKEN, null)
    fun save(token: String) = prefs.edit().putString(KEY_TOKEN, token).apply()
    fun clear() = prefs.edit().remove(KEY_TOKEN).apply()

    private companion object { const val KEY_TOKEN = "jwt" }
}
