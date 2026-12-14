package com.lyria.reader.core.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NetState(val online: Boolean, val unmetered: Boolean) {
    /** ¿Se puede descargar con esta red según la preferencia "solo Wi-Fi"? */
    fun allows(wifiOnly: Boolean) = online && (!wifiOnly || unmetered)
}

/** Estado de conectividad en vivo (red por defecto del sistema, con validación de internet). */
class NetworkMonitor(context: Context) {
    private val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<NetState> = _state.asStateFlow()

    init {
        runCatching {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { _state.value = read() }
                override fun onLost(network: Network) { _state.value = read() }
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { _state.value = read() }
            })
        }
    }

    private fun read(): NetState {
        val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
            ?: return NetState(online = false, unmetered = false)
        val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return NetState(online, caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
    }
}
