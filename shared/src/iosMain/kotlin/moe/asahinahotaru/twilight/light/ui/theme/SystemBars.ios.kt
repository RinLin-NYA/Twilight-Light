/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.theme

import androidx.compose.runtime.Composable

@Composable
actual fun ConfigureSystemBars(isDark: Boolean) {
    // iOS edge-to-edge status bar contrast is managed by UIKit / ComposeUIViewController.
}

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    // iOS uses swipe-back navigation.
}
