package com.algions.schoolmanagement.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

data class ConnectivityStatus(
    val isOnline: Boolean,
    val refresh: () -> Unit,
)

/**
 * Tracks whether the device currently has a network interface capable of
 * reaching servers (including local/emulator/LAN backends without public
 * internet validation). Dispatches updates to the main looper.
 */
@Composable
fun rememberConnectivityStatus(): ConnectivityStatus {
    val context = LocalContext.current.applicationContext
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val isOnline = remember { mutableStateOf(currentlyOnline(context)) }

    DisposableEffect(Unit) {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

        if (connectivityManager == null) {
            return@DisposableEffect onDispose {}
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                mainHandler.post { isOnline.value = true }
            }

            override fun onLost(network: Network) {
                mainHandler.post { isOnline.value = currentlyOnline(context, excluding = network) }
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                val usable = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                mainHandler.post {
                    isOnline.value = usable || currentlyOnline(context, excluding = network)
                }
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        connectivityManager.registerNetworkCallback(request, callback)

        onDispose {
            connectivityManager.unregisterNetworkCallback(callback)
            mainHandler.removeCallbacksAndMessages(null)
        }
    }

    return ConnectivityStatus(
        isOnline = isOnline.value,
        refresh = { isOnline.value = currentlyOnline(context) },
    )
}

private fun currentlyOnline(context: Context, excluding: Network? = null): Boolean {
    val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val active = connectivityManager.activeNetwork
    if (active != null && active != excluding) {
        val caps = connectivityManager.getNetworkCapabilities(active)
        if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return true
        }
    }
    return false
}
