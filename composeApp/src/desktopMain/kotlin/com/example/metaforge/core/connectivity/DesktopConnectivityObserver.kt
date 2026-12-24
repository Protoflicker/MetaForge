package com.example.metaforge.core.connectivity

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * Java is told nothing when a cable is pulled, so this looks every few seconds: is there a network,
 * and does the statistics service have an address in it?
 */
class DesktopConnectivityObserver : ConnectivityObserver {
    private val _isConnected = MutableStateFlow(true)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            var asked = 0L
            while (true) {
                val hasNetwork = hasNetwork()
                val now = System.nanoTime() / 1_000_000_000
                // Asking for the address leaves the computer, so once a minute is enough while all is well.
                if (!hasNetwork) _isConnected.value = false
                else if (!_isConnected.value || now - asked >= 60) { _isConnected.value = findsService(); asked = now }
                delay(5_000)
            }
        }
    }

    private fun hasNetwork(): Boolean = try {
        NetworkInterface.getNetworkInterfaces().asSequence().any { net ->
            net.isUp && !net.isLoopback && net.inetAddresses.asSequence().any { !it.isLinkLocalAddress && !it.isLoopbackAddress }
        }
    } catch (_: IOException) { false }

    private fun findsService(): Boolean = try { InetAddress.getByName("arena.rone.dev") != null } catch (_: IOException) { false }
}
