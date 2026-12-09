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

/**
 * Synchronizes platform system bars (status bar & navigation bar) with the active theme polarity
 * for seamless edge-to-edge immersive rendering on mobile platforms.
 */
@Composable
expect fun ConfigureSystemBars(isDark: Boolean)

/**
 * Intercepts platform hardware/gesture back navigation (Android) when an in-app overlay,
 * drawer, or nested settings detail view is active.
 */
@Composable
expect fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
)
