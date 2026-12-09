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

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Returns the platform dynamic color scheme (e.g. Android 12+ Monet) when available,
 * or null on platforms without native dynamic wallpaper theming.
 */
@Composable
expect fun platformDynamicColorScheme(darkTheme: Boolean): ColorScheme?

/**
 * Extracts the platform dynamic wallpaper seed color (e.g. Android 12+ `system_accent1_500`)
 * so MaterialKolor palette styles (Tonal Spot, Vibrant, Expressive, Neutral, Monochrome)
 * can be applied dynamically on top of the user's Monet wallpaper accent.
 */
@Composable
expect fun platformDynamicSeedColor(): Color?

expect fun isPlatformDynamicColorSupported(): Boolean
