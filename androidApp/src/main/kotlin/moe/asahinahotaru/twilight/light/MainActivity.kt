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
import moe.asahinahotaru.twilight.light.core.platform.AndroidFilePickerBridge
import moe.asahinahotaru.twilight.light.core.platform.AndroidPlatformContext
import moe.asahinahotaru.twilight.light.core.platform.PickedFile
import moe.asahinahotaru.twilight.light.core.voice.AndroidAudioPermissionBridge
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
        initTwilightKoin()
        dispatchOAuthIntent(intent)

        setContent {
            App()
        }
    }

    override fun onDestroy() {
        AndroidFilePickerBridge.unregisterLauncher()
        AndroidAudioPermissionBridge.unregisterLauncher()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchOAuthIntent(intent)
    }

    private fun dispatchOAuthIntent(intent: Intent?) {
        val uri = intent?.dataString ?: return
        if (uri.startsWith("moe.asahinahotaru.twilight.light:")) {
            OAuthCallbackBus.emitCallbackUri(uri)
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
