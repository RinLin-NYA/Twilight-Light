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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionKind
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.member_guest_badge
import twilight_light.shared.generated.resources.mention_everyone_desc
import twilight_light.shared.generated.resources.mention_popup_header
import twilight_light.shared.generated.resources.visibility_offline
import twilight_light.shared.generated.resources.visibility_online

@Composable
fun MentionAutocompletePopup(
    candidates: List<MentionCandidate>,
    selectedIndex: Int,
    onSelect: (MentionCandidate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.elevatedBg,
        tonalElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(10.dp)),
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp)) {
            Text(
                text = stringResource(Res.string.mention_popup_header),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(
                    items = candidates,
                    key = { _, c -> "${c.kind.name}:${c.id}:${c.displayName}" },
                ) { index, candidate ->
                    val highlighted = index == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (highlighted) colors.accentMuted else colors.elevatedBg)
                            .clickable { onSelect(candidate) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (candidate.kind == MentionKind.ALL) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "@",
                                    color = colors.onAccent,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else {
                            UserAvatar(
                                displayName = candidate.displayName,
                                avatarUrl = candidate.avatarUrl,
                                size = 26.dp,
                                containerColor = colors.sidebarBg,
                                contentColor = colors.accent,
                                contentAlpha = if (candidate.isOnline) 1f else 0.55f,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "@${candidate.displayName}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = when {
                                candidate.kind == MentionKind.ALL -> stringResource(Res.string.mention_everyone_desc)
                                !candidate.authenticated -> stringResource(Res.string.member_guest_badge)
                                candidate.id.isNotBlank() -> candidate.id
                                else -> ""
                            }
                            if (subtitle.isNotBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (candidate.kind == MentionKind.USER) {
                            val statusText = if (candidate.isOnline) {
                                stringResource(Res.string.visibility_online)
                            } else {
                                stringResource(Res.string.visibility_offline)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (candidate.isOnline) colors.online else colors.textMuted),
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (candidate.isOnline) colors.online else colors.textMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
