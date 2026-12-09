/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightFloatAsState

/**
 * Circular user avatar that renders the remote SEKAI Pass avatar image via Coil when available,
 * smoothly crossfading over a monogram initial fallback while loading or for guests.
 */
@Composable
fun UserAvatar(
    displayName: String,
    avatarUrl: String?,
    size: Dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    contentAlpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val initial = displayName.trim().take(1).uppercase().ifEmpty { "?" }
    var imageLoaded by remember(avatarUrl) { mutableStateOf(false) }
    val imageAlpha by animateTwilightFloatAsState(
        targetValue = if (imageLoaded) 1f else 0f,
        fast = true,
    )

    Box(
        modifier = modifier
            .size(size)
            .alpha(contentAlpha)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        if (!imageLoaded || imageAlpha < 0.99f) {
            Text(
                text = initial,
                color = contentColor,
                style = when {
                    size >= 36.dp -> MaterialTheme.typography.titleSmall
                    size >= 24.dp -> MaterialTheme.typography.labelMedium
                    else -> MaterialTheme.typography.labelSmall
                },
                fontWeight = FontWeight.Bold,
            )
        }
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                onSuccess = { imageLoaded = true },
                onError = { imageLoaded = false },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(imageAlpha)
                    .clip(CircleShape),
            )
        }
    }
}
