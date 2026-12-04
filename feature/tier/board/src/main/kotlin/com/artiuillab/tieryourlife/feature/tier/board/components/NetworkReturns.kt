package com.artiuillab.tieryourlife.feature.tier.board.components

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import timber.log.Timber
import java.io.FileNotFoundException
import java.io.IOException

/** How many times the phone has come online while the board is shown: a picture that failed offline is asked for again on the next. */
val LocalNetworkReturns = compositionLocalOf { 0 }

/** The count for [LocalNetworkReturns], kept for as long as the caller is shown. */
@Composable
fun rememberNetworkReturns(): Int {
    val context = LocalContext.current
    var returns by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val manager = context.getSystemService<ConnectivityManager>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                returns++
            }
        }
        val request = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
        val registered = manager != null &&
            runCatching { manager.registerNetworkCallback(request, callback, Handler(Looper.getMainLooper())) }
                .onFailure { Timber.w(it, "Not told when the network returns") }
                .isSuccess
        onDispose { if (registered) runCatching { manager?.unregisterNetworkCallback(callback) } }
    }
    return returns
}

/** A picture that failed for want of a connection, not one its address no longer serves: worth asking for again once online (Codex AD34). */
fun Throwable.isOffline(): Boolean = this is IOException && this !is FileNotFoundException
