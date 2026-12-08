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

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthCallbackBus
import moe.asahinahotaru.twilight.light.core.platform.AndroidPlatformContext
import moe.asahinahotaru.twilight.light.di.initTwilightKoin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        AndroidPlatformContext.init(applicationContext)
        initTwilightKoin()
        dispatchOAuthIntent(intent)

        setContent {
            App()
        }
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
