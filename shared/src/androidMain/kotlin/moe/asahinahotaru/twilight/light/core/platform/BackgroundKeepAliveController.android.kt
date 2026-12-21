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

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer

/**
 * Host bridge wired by `androidApp` (`MainActivity` / `TwilightConnectionService`).
 */
object AndroidKeepAliveBridge {
    @Volatile
    var onSyncService: ((enabled: Boolean, connectedRoomCount: Int, isSignedInOrConnected: Boolean) -> Unit)? = null

    @Volatile
    var onUserStoppedKeepAlive: (() -> Unit)? = null

    @Volatile
    var onRequestNotificationPermission: (() -> Unit)? = null
}

private object AndroidBackgroundKeepAliveController : BackgroundKeepAliveController {
    override val isSupported: Boolean = true

    override fun syncKeepAlive(
        enabled: Boolean,
        connectedRoomCount: Int,
        isSignedInOrConnected: Boolean,
    ) {
        if (enabled) {
            AndroidKeepAliveBridge.onRequestNotificationPermission?.invoke()
        }
        runCatching {
            AndroidKeepAliveBridge.onSyncService?.invoke(enabled, connectedRoomCount, isSignedInOrConnected)
        }.onFailure { e ->
            TwilightLogBuffer.warn("KeepAlive", "Failed to sync Android keep-alive service: ${e.message}")
        }
    }

    override fun openBatteryOptimizationSettings() {
        val context = AndroidPlatformContext.getContextOrNull() ?: return
        val launched = runCatching {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!launched) {
            runCatching {
                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            }.onFailure { e ->
                TwilightLogBuffer.warn("KeepAlive", "Unable to open battery optimization settings: ${e.message}")
            }
        }
    }
}

actual fun createBackgroundKeepAliveController(): BackgroundKeepAliveController = AndroidBackgroundKeepAliveController
