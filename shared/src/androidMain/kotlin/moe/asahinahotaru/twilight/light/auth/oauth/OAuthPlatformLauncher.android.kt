/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.auth.oauth

import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.core.platform.AndroidPlatformContext

private const val ANDROID_CALLBACK_TIMEOUT_MS = 5 * 60 * 1000L

private class AndroidCustomTabsOAuthLauncher : OAuthPlatformLauncher {
    override suspend fun authenticate(
        authorizeUrlBuilder: (redirectUri: String) -> String,
    ): OAuthBrowserResult {
        val context = AndroidPlatformContext.requireContext()
        val redirectUri = OfficialServerPresets.MOBILE_REDIRECT_URI
        val authorizeUrl = authorizeUrlBuilder(redirectUri)

        val launched = withContext(Dispatchers.Main) {
            runCatching {
                val customTabs = CustomTabsIntent.Builder().build()
                customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                customTabs.launchUrl(context, Uri.parse(authorizeUrl))
                true
            }.recoverCatching {
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(authorizeUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
        if (!launched) {
            return OAuthBrowserResult.Failed("Unable to launch browser for OAuth sign-in")
        }

        val callback = withTimeoutOrNull(ANDROID_CALLBACK_TIMEOUT_MS) {
            OAuthCallbackBus.callbacks.first { it.startsWith("moe.asahinahotaru.twilight.light:") }
        }
        return if (callback != null) {
            OAuthBrowserResult.CallbackUri(callback)
        } else {
            OAuthBrowserResult.Cancelled
        }
    }
}

actual fun createOAuthPlatformLauncher(): OAuthPlatformLauncher = AndroidCustomTabsOAuthLauncher()
