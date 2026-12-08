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

sealed interface OAuthBrowserResult {
    data class CallbackUri(val uri: String) : OAuthBrowserResult
    data object Cancelled : OAuthBrowserResult
    data class Failed(val reason: String) : OAuthBrowserResult
}

/**
 * Platform bridge that prepares the OAuth redirect URI, opens the system browser / Custom Tab,
 * and suspends until the callback URI arrives.
 */
interface OAuthPlatformLauncher {
    suspend fun authenticate(
        authorizeUrlBuilder: (redirectUri: String) -> String,
    ): OAuthBrowserResult
}

expect fun createOAuthPlatformLauncher(): OAuthPlatformLauncher
