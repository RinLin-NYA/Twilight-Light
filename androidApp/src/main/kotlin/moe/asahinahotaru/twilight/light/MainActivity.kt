/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthCallbackBus
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.platform.AndroidFilePickerBridge
import moe.asahinahotaru.twilight.light.core.platform.AndroidKeepAliveBridge
import moe.asahinahotaru.twilight.light.core.platform.AndroidNotificationExtras
import moe.asahinahotaru.twilight.light.core.platform.AndroidPlatformContext
import moe.asahinahotaru.twilight.light.core.platform.NotificationNavTarget
import moe.asahinahotaru.twilight.light.core.platform.NotificationNavigationBus
import moe.asahinahotaru.twilight.light.core.platform.PickedFile
import moe.asahinahotaru.twilight.light.core.voice.AndroidAudioPermissionBridge
import moe.asahinahotaru.twilight.light.di.getTwilightAppStore
import moe.asahinahotaru.twilight.light.di.initTwilightKoin

class MainActivity : ComponentActivity() {
    private val openDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) {
            AndroidFilePickerBridge.onFilePicked(null)
            return@registerForActivityResult
        }
        val picked = runCatching {
            val mime = contentResolver.getType(uri) ?: "application/octet-stream"
            val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: "attachment"
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            PickedFile(name = name, mimeType = mime, bytes = bytes)
        }.getOrNull()
        AndroidFilePickerBridge.onFilePicked(picked)
    }

    private val recordAudioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        AndroidAudioPermissionBridge.onPermissionResult(granted)
    }

    private val postNotificationsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        TwilightLogBuffer.info("Notify", "POST_NOTIFICATIONS permission result: granted=$granted")
    }

    @Volatile
    private var notificationPermissionRequested = false

    private fun requestPostNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        if (notificationPermissionRequested) return
        notificationPermissionRequested = true
        runCatching {
            postNotificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun syncConnectionService(enabled: Boolean, connectedCount: Int, isSessionActive: Boolean) {
        val serviceIntent = Intent(applicationContext, TwilightConnectionService::class.java).apply {
            putExtra(TwilightConnectionService.EXTRA_CONNECTED_COUNT, connectedCount)
        }
        if (enabled && isSessionActive) {
            if (TwilightConnectionService.isRunning) return
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    applicationContext.startForegroundService(serviceIntent)
                } else {
                    applicationContext.startService(serviceIntent)
                }
            }.onFailure { e ->
                TwilightLogBuffer.warn("KeepAlive", "Unable to start TwilightConnectionService: ${e.message}")
            }
        } else {
            if (!TwilightConnectionService.isRunning) return
            runCatching {
                applicationContext.stopService(serviceIntent)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        AndroidPlatformContext.init(applicationContext)
        AndroidFilePickerBridge.registerLauncher {
            openDocumentLauncher.launch(arrayOf("*/*"))
        }
        AndroidAudioPermissionBridge.registerLauncher {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        AndroidKeepAliveBridge.onSyncService = { enabled, connectedCount, isSessionActive ->
            syncConnectionService(enabled, connectedCount, isSessionActive)
        }
        AndroidKeepAliveBridge.onRequestNotificationPermission = {
            runOnUiThread { requestPostNotificationsIfNeeded() }
        }
        initTwilightKoin()
        AndroidKeepAliveBridge.onUserStoppedKeepAlive = {
            runCatching { getTwilightAppStore().setBackgroundKeepAliveEnabled(false) }
        }
        requestPostNotificationsIfNeeded()
        dispatchIncomingIntent(intent)

        setContent {
            App()
        }
    }

    override fun onDestroy() {
        AndroidFilePickerBridge.unregisterLauncher()
        AndroidAudioPermissionBridge.unregisterLauncher()
        AndroidKeepAliveBridge.onRequestNotificationPermission = null
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchIncomingIntent(intent)
    }

    private fun dispatchIncomingIntent(intent: Intent?) {
        val uri = intent?.dataString
        if (uri != null && uri.startsWith("moe.asahinahotaru.twilight.light:")) {
            OAuthCallbackBus.emitCallbackUri(uri)
        }
        val channelKind = intent?.getStringExtra(AndroidNotificationExtras.CHANNEL_KIND)
        val channelId = intent?.getStringExtra(AndroidNotificationExtras.CHANNEL_ID)
        if (!channelKind.isNullOrBlank() && !channelId.isNullOrBlank()) {
            val messageId = intent.getStringExtra(AndroidNotificationExtras.MESSAGE_ID).orEmpty()
            NotificationNavigationBus.emit(
                NotificationNavTarget(
                    channelKind = channelKind,
                    channelId = channelId,
                    messageId = messageId,
                ),
            )
            intent.removeExtra(AndroidNotificationExtras.CHANNEL_KIND)
            intent.removeExtra(AndroidNotificationExtras.CHANNEL_ID)
            intent.removeExtra(AndroidNotificationExtras.MESSAGE_ID)
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
