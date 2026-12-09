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

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class TwilightIconButtonStyle {
    STANDARD,
    TONAL,
    FILLED,
    DESTRUCTIVE_TONAL,
}

enum class TwilightTooltipPosition {
    ABOVE,
    BELOW,
    START,
    END,
}

/**
 * Wraps [content] with a Material 3 [TooltipBox] + [PlainTooltip] on non-touch desktop platforms
 * whenever [tooltip] is provided.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TwilightTooltip(
    tooltip: String?,
    modifier: Modifier = Modifier,
    position: TwilightTooltipPosition = TwilightTooltipPosition.ABOVE,
    content: @Composable () -> Unit,
) {
    val density = LocalUiDensity.current
    if (tooltip.isNullOrBlank() || density.isTouch) {
        content()
        return
    }
    val anchorPosition = when (position) {
        TwilightTooltipPosition.ABOVE -> TooltipAnchorPosition.Above
        TwilightTooltipPosition.BELOW -> TooltipAnchorPosition.Below
        TwilightTooltipPosition.START -> TooltipAnchorPosition.Start
        TwilightTooltipPosition.END -> TooltipAnchorPosition.End
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(positioning = anchorPosition),
        tooltip = {
            PlainTooltip {
                Text(text = tooltip)
            }
        },
        state = rememberTooltipState(),
        modifier = modifier,
        content = content,
    )
}

/**
 * Unified Material 3 Expressive icon button built strictly on official [IconButton] /
 * [FilledTonalIconButton] / [FilledIconButton] primitives.
 *
 * Automatically provides:
 * - Desktop `handCursor()` and Material 3 [TooltipBox]
 * - Platform-aware sizing (compact on desktop, 48dp minimum touch target on touch via [LocalUiDensity])
 * - Authentic M3 state layers and ripples
 */
@Composable
fun TwilightIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tooltip: String? = contentDescription,
    style: TwilightIconButtonStyle = TwilightIconButtonStyle.STANDARD,
    compact: Boolean = false,
    enabled: Boolean = true,
    tint: Color? = null,
    containerColor: Color? = null,
    iconSize: Dp? = null,
) {
    val density = LocalUiDensity.current
    val buttonSize = if (compact) density.compactIconButtonSize else density.iconButtonSize
    val resolvedIconSize = iconSize ?: if (compact) 17.dp else 20.dp
    val colorScheme = MaterialTheme.colorScheme
    val buttonModifier = modifier
        .size(buttonSize)
        .then(if (enabled) Modifier.handCursor() else Modifier)

    TwilightTooltip(tooltip = tooltip) {
        when (style) {
            TwilightIconButtonStyle.STANDARD -> {
                IconButton(
                    onClick = onClick,
                    enabled = enabled,
                    modifier = buttonModifier,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = containerColor ?: Color.Transparent,
                        contentColor = tint ?: colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(resolvedIconSize),
                    )
                }
            }

            TwilightIconButtonStyle.TONAL -> {
                FilledTonalIconButton(
                    onClick = onClick,
                    enabled = enabled,
                    modifier = buttonModifier,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = containerColor ?: colorScheme.surfaceContainerHighest,
                        contentColor = tint ?: colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(resolvedIconSize),
                    )
                }
            }

            TwilightIconButtonStyle.FILLED -> {
                FilledIconButton(
                    onClick = onClick,
                    enabled = enabled,
                    modifier = buttonModifier,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = containerColor ?: colorScheme.primary,
                        contentColor = tint ?: colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(resolvedIconSize),
                    )
                }
            }

            TwilightIconButtonStyle.DESTRUCTIVE_TONAL -> {
                FilledTonalIconButton(
                    onClick = onClick,
                    enabled = enabled,
                    modifier = buttonModifier,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = containerColor ?: colorScheme.errorContainer,
                        contentColor = tint ?: colorScheme.onErrorContainer,
                    ),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(resolvedIconSize),
                    )
                }
            }
        }
    }
}

/**
 * Unified Material 3 icon toggle button backed by [IconToggleButton] or [FilledTonalIconToggleButton].
 */
@Composable
fun TwilightIconToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    checkedIcon: ImageVector = icon,
    tooltip: String? = contentDescription,
    tonal: Boolean = false,
    destructiveWhenChecked: Boolean = false,
    compact: Boolean = false,
    enabled: Boolean = true,
    iconSize: Dp? = null,
) {
    val density = LocalUiDensity.current
    val buttonSize = if (compact) density.compactIconButtonSize else density.iconButtonSize
    val resolvedIconSize = iconSize ?: if (compact) 17.dp else 20.dp
    val colorScheme = MaterialTheme.colorScheme
    val buttonModifier = modifier
        .size(buttonSize)
        .then(if (enabled) Modifier.handCursor() else Modifier)

    TwilightTooltip(tooltip = tooltip) {
        if (tonal || destructiveWhenChecked) {
            FilledTonalIconToggleButton(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                modifier = buttonModifier,
                colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                    containerColor = colorScheme.surfaceContainerHigh,
                    contentColor = colorScheme.onSurfaceVariant,
                    checkedContainerColor = if (destructiveWhenChecked) {
                        colorScheme.errorContainer
                    } else {
                        colorScheme.secondaryContainer
                    },
                    checkedContentColor = if (destructiveWhenChecked) {
                        colorScheme.onErrorContainer
                    } else {
                        colorScheme.onSecondaryContainer
                    },
                ),
            ) {
                Icon(
                    imageVector = if (checked) checkedIcon else icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(resolvedIconSize),
                )
            }
        } else {
            IconToggleButton(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                modifier = buttonModifier,
                colors = IconButtonDefaults.iconToggleButtonColors(
                    contentColor = colorScheme.onSurfaceVariant,
                    checkedContentColor = colorScheme.primary,
                ),
            ) {
                Icon(
                    imageVector = if (checked) checkedIcon else icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(resolvedIconSize),
                )
            }
        }
    }
}
