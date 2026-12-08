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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

private const val IOS_CALLBACK_TIMEOUT_MS = 5 * 60 * 1000L

private class IosOAuthPlatformLauncher : OAuthPlatformLauncher {
    override suspend fun authenticate(
        authorizeUrlBuilder: (redirectUri: String) -> String,
    ): OAuthBrowserResult {
        val redirectUri = OfficialServerPresets.MOBILE_REDIRECT_URI
        val authorizeUrl = authorizeUrlBuilder(redirectUri)
        val nsUrl = NSURL.URLWithString(authorizeUrl)
            ?: return OAuthBrowserResult.Failed("Invalid OAuth authorization URL")

        val opened = withContext(Dispatchers.Main) {
            UIApplication.sharedApplication.openURL(
                url = nsUrl,
                options = emptyMap<Any?, Any>(),
                completionHandler = null,
            )
            true
        }
        if (!opened) {
            return OAuthBrowserResult.Failed("Unable to open Safari for OAuth sign-in")
        }

        val callback = withTimeoutOrNull(IOS_CALLBACK_TIMEOUT_MS) {
            OAuthCallbackBus.callbacks.first { it.startsWith("moe.asahinahotaru.twilight.light:") }
        }
        return if (callback != null) {
            OAuthBrowserResult.CallbackUri(callback)
        } else {
            OAuthBrowserResult.Cancelled
        }
    }
}

actual fun createOAuthPlatformLauncher(): OAuthPlatformLauncher = IosOAuthPlatformLauncher()
