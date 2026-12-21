/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.platform

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer

private object AndroidNetworkMonitor : NetworkMonitor {
    private val _isOnline = MutableStateFlow(true)
    override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    @Volatile
    private var registered = false

    fun ensureRegistered() {
        if (registered) return
        val context = AndroidPlatformContext.getContextOrNull() ?: return
        val manager = runCatching {
            context.getSystemService(ConnectivityManager::class.java)
        }.getOrNull() ?: return

        synchronized(this) {
            if (registered) return
            _isOnline.value = hasInternet(manager)
            runCatching {
                manager.registerDefaultNetworkCallback(
                    object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            _isOnline.value = hasInternet(manager)
                        }

                        override fun onLost(network: Network) {
                            _isOnline.value = hasInternet(manager)
                        }

                        override fun onUnavailable() {
                            _isOnline.value = false
                        }

                        override fun onCapabilitiesChanged(
                            network: Network,
                            networkCapabilities: NetworkCapabilities,
                        ) {
                            _isOnline.value = networkCapabilities.hasCapability(
                                NetworkCapabilities.NET_CAPABILITY_INTERNET,
                            )
                        }

                        override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
                            _isOnline.value = !blocked && hasInternet(manager)
                        }
                    },
                )
            }.onFailure { e ->
                TwilightLogBuffer.warn("Network", "Failed to register ConnectivityManager callback: ${e.message}")
            }
            registered = true
        }
    }

    private fun hasInternet(manager: ConnectivityManager): Boolean {
        val active = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

actual fun createNetworkMonitor(): NetworkMonitor {
    AndroidNetworkMonitor.ensureRegistered()
    return AndroidNetworkMonitor
}
