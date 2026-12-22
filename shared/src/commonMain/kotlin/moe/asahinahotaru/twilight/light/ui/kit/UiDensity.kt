/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.kit

import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Platform interaction density contract:
 * - [COMPACT_DESKTOP]: High-density mouse/keyboard ergonomics (32–36dp visual controls, hand cursor, tooltips).
 * - [TOUCH]: Full Material 3 48dp minimum interactive touch targets with larger visual icon buttons.
 */
enum class UiDensity {
    COMPACT_DESKTOP,
    TOUCH,
    ;

    val isTouch: Boolean
        get() = this == TOUCH

    val iconButtonSize: Dp
        get() = if (isTouch) 40.dp else 36.dp

    val compactIconButtonSize: Dp
        get() = if (isTouch) 38.dp else 30.dp

    val composerButtonSize: Dp
        get() = if (isTouch) 40.dp else 36.dp

    val minInteractiveTouchSize: Dp
        get() = if (isTouch) 48.dp else 30.dp
}

val LocalUiDensity = staticCompositionLocalOf { UiDensity.COMPACT_DESKTOP }

/**
 * Whether the current viewport uses the expanded wide-screen / desktop layout
 * (Desktop `>= 600.dp` or Tablet/Foldable `>= 840.dp`).
 *
 * Adaptive overlays use this signal to choose between Material 3 Expressive
 * Modal Side Sheets (right-edge drawer on expanded screens) and Modal Bottom Sheets
 * (bottom drawer on compact mobile screens).
 */
val LocalUseExpandedLayout = staticCompositionLocalOf { false }

@Composable
fun ProvideUiDensity(
    isTouchPlatform: Boolean,
    content: @Composable () -> Unit,
) {
    val density = if (isTouchPlatform) UiDensity.TOUCH else UiDensity.COMPACT_DESKTOP
    CompositionLocalProvider(
        LocalUiDensity provides density,
        LocalMinimumInteractiveComponentSize provides density.minInteractiveTouchSize,
        content = content,
    )
}
