package com.roselens.app.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * True while the phone has a working internet connection (Wi-Fi or mobile data that
 * Android has checked actually reaches the internet). Updates as networks come and go.
 *
 * Callbacks are only trusted while the app is visible: a background app can be frozen
 * and miss them (e.g. airplane mode turned on while it was away). So the state is read
 * afresh every time the app comes back to the foreground, and the callback is
 * registered only between start and stop.
 */
@Composable
fun rememberOnline(): State<Boolean> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cm = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    val online = remember { mutableStateOf(cm.isOnline()) }

    DisposableEffect(cm, lifecycleOwner) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                online.value = caps.hasInternet()
            }

            // Losing one network may hand over to another (Wi-Fi to mobile data), so
            // ask what is active now rather than assuming nothing is.
            override fun onLost(network: Network) {
                online.value = cm.isOnline()
            }
        }
        var registered = false
        fun start() {
            online.value = cm.isOnline()
            if (!registered) {
                cm.registerDefaultNetworkCallback(callback)
                registered = true
            }
        }
        fun stop() {
            if (registered) {
                cm.unregisterNetworkCallback(callback)
                registered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> start()
                Lifecycle.Event.ON_STOP -> stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer) // replays ON_START if already started
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stop()
        }
    }
    return online
}

private fun ConnectivityManager.isOnline(): Boolean = getNetworkCapabilities(activeNetwork).hasInternet()

private fun NetworkCapabilities?.hasInternet(): Boolean =
    this != null &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
