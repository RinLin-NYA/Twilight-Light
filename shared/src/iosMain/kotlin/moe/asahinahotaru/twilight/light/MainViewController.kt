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

import androidx.compose.ui.window.ComposeUIViewController
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthCallbackBus
import moe.asahinahotaru.twilight.light.di.initTwilightKoin

fun MainViewController() = ComposeUIViewController {
    initTwilightKoin()
    App()
}

fun handleOAuthCallbackUrl(url: String) {
    if (url.startsWith("moe.asahinahotaru.twilight.light:")) {
        OAuthCallbackBus.emitCallbackUri(url)
    }
}
