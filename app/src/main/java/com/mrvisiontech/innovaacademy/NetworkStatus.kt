package com.mrvisiontech.innovaacademy

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

// Observe only while the dashboard is composed. No background polling service.
@Composable internal fun rememberValidatedNetwork(): Boolean {
 val context = LocalContext.current.applicationContext
 val manager = remember(context) { context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
 fun connected(): Boolean = runCatching {
  manager.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
 }.getOrDefault(true)
 var online by remember(manager) { mutableStateOf(connected()) }
 DisposableEffect(manager) {
  val handler = Handler(Looper.getMainLooper())
  val update = Runnable { online = connected() }
  val callback = object : ConnectivityManager.NetworkCallback() {
   override fun onAvailable(network: Network) { handler.post(update) }
   override fun onLost(network: Network) { handler.post(update) }
   override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) { handler.post(update) }
  }
  val registered = runCatching { manager.registerDefaultNetworkCallback(callback) }.isSuccess
  online = connected()
  onDispose {
   if(registered) runCatching { manager.unregisterNetworkCallback(callback) }
   handler.removeCallbacks(update)
  }
 }
 return online
}
