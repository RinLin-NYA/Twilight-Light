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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class TwilightBannerTone {
    INFO,
    WARNING,
    ERROR,
}

/**
 * Material 3 Expressive SnackbarHost for transient notifications, error feedback, and actionable
 * incoming alert jumps.
 */
@Composable
fun TwilightSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { data ->
        Snackbar(
            snackbarData = data,
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            actionColor = MaterialTheme.colorScheme.inversePrimary,
            dismissActionContentColor = MaterialTheme.colorScheme.inverseOnSurface,
        )
    }
}

/**
 * Unified Material 3 Expressive tonal inline banner reserved strictly for persistent contextual
 * states (reconnecting, pending DM friend requests, archived read-only notice).
 */
@Composable
fun TwilightInlineBanner(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: TwilightBannerTone = TwilightBannerTone.INFO,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val containerColor: Color
    val contentColor: Color
    when (tone) {
        TwilightBannerTone.INFO -> {
            containerColor = colorScheme.secondaryContainer
            contentColor = colorScheme.onSecondaryContainer
        }

        TwilightBannerTone.WARNING -> {
            containerColor = colorScheme.tertiaryContainer
            contentColor = colorScheme.onTertiaryContainer
        }

        TwilightBannerTone.ERROR -> {
            containerColor = colorScheme.errorContainer
            contentColor = colorScheme.onErrorContainer
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (actions != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    content = actions,
                )
            }
        }
    }
}

/**
 * Material 3 Expressive morphing [LoadingIndicator] / [ContainedLoadingIndicator].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TwilightLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    contained: Boolean = false,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    if (contained) {
        ContainedLoadingIndicator(
            modifier = modifier.size(size),
            indicatorColor = color,
        )
    } else {
        LoadingIndicator(
            modifier = modifier.size(size),
            color = color,
        )
    }
}
