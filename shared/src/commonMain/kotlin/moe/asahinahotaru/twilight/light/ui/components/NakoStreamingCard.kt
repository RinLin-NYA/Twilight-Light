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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.domain.state.NakoStreamingState
import moe.asahinahotaru.twilight.light.renderer.compose.RichMessageView
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.nako_ai_badge
import twilight_light.shared.generated.resources.nako_reasoning_label
import twilight_light.shared.generated.resources.nako_stop_generating
import twilight_light.shared.generated.resources.nako_streaming_status

@Composable
fun NakoStreamingCard(
    streaming: NakoStreamingState,
    serverProfile: ServerProfile,
    onStop: () -> Unit,
    onOpenImage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTwilightColors.current
    var showReasoning by remember(streaming.persona) { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.elevatedBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        UserAvatar(
            displayName = streaming.persona.displayName,
            avatarUrl = null,
            size = 36.dp,
            containerColor = palette.sidebarBg,
            contentColor = palette.accent,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = streaming.persona.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold,
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = palette.accentMuted,
                ) {
                    Text(
                        text = stringResource(Res.string.nako_ai_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                Text(
                    text = stringResource(Res.string.nako_streaming_status, streaming.persona.displayName),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onStop) {
                    Text(
                        text = stringResource(Res.string.nako_stop_generating),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.danger,
                    )
                }
            }

            if (streaming.reasoning.isNotBlank()) {
                val toggleText = if (showReasoning) "▾ " else "▸ "
                Text(
                    text = toggleText + stringResource(Res.string.nako_reasoning_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { showReasoning = !showReasoning }
                        .padding(vertical = 2.dp),
                )
                if (showReasoning) {
                    Text(
                        text = streaming.reasoning,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.sidebarBg)
                            .padding(8.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }

            if (streaming.content.isNotBlank()) {
                RichMessageView(
                    rawContent = streaming.content,
                    serverProfile = serverProfile,
                    lookupReplyMessage = { null },
                    onImageClick = onOpenImage,
                )
            }
        }
    }
}
