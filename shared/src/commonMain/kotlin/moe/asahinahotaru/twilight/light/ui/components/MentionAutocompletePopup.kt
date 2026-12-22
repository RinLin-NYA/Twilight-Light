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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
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
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSelectableSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.member_guest_badge
import twilight_light.shared.generated.resources.mention_everyone_desc
import twilight_light.shared.generated.resources.mention_popup_header
import twilight_light.shared.generated.resources.status_offline
import twilight_light.shared.generated.resources.visibility_online

/**
 * Unified floating Material 3 Expressive popup container shared by `@mention`, `:emoji`,
 * and `[sticker` inline composer autocomplete overlays.
 */
@Composable
fun TwilightAutocompletePopupShell(
    modifier: Modifier = Modifier,
    headerTitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colorScheme.surfaceContainerHigh,
        contentColor = colorScheme.onSurface,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!headerTitle.isNullOrBlank()) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MentionAutocompletePopup(
    candidates: List<MentionCandidate>,
    selectedIndex: Int,
    onSelect: (MentionCandidate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current

    TwilightAutocompletePopupShell(
        modifier = modifier,
        headerTitle = stringResource(Res.string.mention_popup_header),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            itemsIndexed(
                items = candidates,
                key = { _, c -> "${c.kind.name}:${c.id}:${c.displayName}" },
            ) { index, candidate ->
                val highlighted = index == selectedIndex
                val subtitle = when {
                    candidate.kind == MentionKind.ALL -> stringResource(Res.string.mention_everyone_desc)
                    !candidate.authenticated -> stringResource(Res.string.member_guest_badge)
                    candidate.username.isNotBlank() &&
                        !candidate.username.equals(candidate.displayName, ignoreCase = true) -> "@${candidate.username}"
                    else -> ""
                }

                TwilightSelectableSegmentedListItem(
                    index = index,
                    count = candidates.size,
                    selected = highlighted,
                    onClick = { onSelect(candidate) },
                    containerColor = colorScheme.surfaceContainer,
                    leadingContent = {
                        if (candidate.kind == MentionKind.ALL) {
                            Surface(
                                modifier = Modifier.size(28.dp),
                                shape = CircleShape,
                                color = colorScheme.primary,
                                contentColor = colorScheme.onPrimary,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = TwilightIcons.AlternateEmail,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        } else {
                            UserAvatar(
                                displayName = candidate.displayName,
                                avatarUrl = candidate.avatarUrl,
                                size = 28.dp,
                                containerColor = colorScheme.primaryContainer,
                                contentColor = colorScheme.onPrimaryContainer,
                                contentAlpha = if (candidate.isOnline) 1f else 0.55f,
                            )
                        }
                    },
                    headlineContent = {
                        Text(
                            text = "@${candidate.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    supportingContent = if (subtitle.isNotBlank()) {
                        {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        null
                    },
                    trailingContent = if (candidate.kind == MentionKind.USER) {
                        {
                            val statusText = if (candidate.isOnline) {
                                stringResource(Res.string.visibility_online)
                            } else {
                                stringResource(Res.string.status_offline)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (candidate.isOnline) extended.online else colorScheme.outline),
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (candidate.isOnline) extended.online else colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
