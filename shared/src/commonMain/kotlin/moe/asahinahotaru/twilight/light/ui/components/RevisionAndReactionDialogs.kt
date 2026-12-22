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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.protocol.alerts.TimestampFormatMode
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageVersionEntry
import moe.asahinahotaru.twilight.light.protocol.chatroom.ReactionProtocol
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogIndex
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.ui.chat.ReactionEmojiGlyph
import moe.asahinahotaru.twilight.light.ui.chat.formatTimestamp
import moe.asahinahotaru.twilight.light.ui.chat.resolvePeerAvatarUrl
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightButtonDefaults
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightLoadingIndicator
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListGroup
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.action_clear
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.chat_recall_confirm_action
import twilight_light.shared.generated.resources.chat_recall_confirm_body
import twilight_light.shared.generated.resources.chat_recall_confirm_title
import twilight_light.shared.generated.resources.chat_revision_history_empty
import twilight_light.shared.generated.resources.chat_revision_history_subtitle
import twilight_light.shared.generated.resources.chat_revision_history_title
import twilight_light.shared.generated.resources.chat_revision_version_current
import twilight_light.shared.generated.resources.chat_revision_version_n
import twilight_light.shared.generated.resources.chat_revision_version_original
import twilight_light.shared.generated.resources.reaction_category_frequent
import twilight_light.shared.generated.resources.reaction_details_all
import twilight_light.shared.generated.resources.reaction_details_title
import twilight_light.shared.generated.resources.reaction_picker_empty
import twilight_light.shared.generated.resources.reaction_picker_title
import twilight_light.shared.generated.resources.reaction_search_hint

@Composable
fun RevisionHistoryDialog(
    target: CachedMessageModel,
    versions: List<MessageVersionEntry>,
    loading: Boolean,
    error: String?,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    TwilightAdaptiveModal(
        title = stringResource(Res.string.chat_revision_history_title),
        subtitle = stringResource(Res.string.chat_revision_history_subtitle),
        headerIcon = TwilightIcons.History,
        onDismiss = onDismiss,
        maxWidth = 500.dp,
        footer = {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss, modifier = Modifier.handCursor()) {
                Text(stringResource(Res.string.action_close))
            }
        },
    ) {
        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TwilightLoadingIndicator(size = 28.dp)
                }
            }
            !error.isNullOrBlank() -> {
                Text(
                    text = error,
                    color = colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            versions.isEmpty() -> {
                Text(
                    text = stringResource(Res.string.chat_revision_history_empty),
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            else -> {
                val maxVersion = versions.maxOfOrNull { it.version } ?: target.version
                TwilightSegmentedListGroup {
                    versions.forEachIndexed { idx, entry ->
                        val label = when {
                            entry.version == maxVersion && entry.version > 0 ->
                                stringResource(Res.string.chat_revision_version_current, entry.version)
                            entry.version == 0 ->
                                stringResource(Res.string.chat_revision_version_original)
                            else ->
                                stringResource(Res.string.chat_revision_version_n, entry.version)
                        }
                        TwilightSegmentedListItem(
                            index = idx,
                            count = versions.size,
                            onClick = { copyTextToPlatformClipboard(entry.text) },
                            containerColor = colorScheme.surfaceContainer,
                            headlineContent = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = label,
                                        color = if (entry.version == maxVersion) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = formatTimestamp(entry.timestamp, TimestampFormatMode.FULL_DATE_TIME),
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            },
                            supportingContent = {
                                Text(
                                    text = entry.text,
                                    color = colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecallConfirmDialog(
    message: CachedMessageModel,
    busy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    TwilightModalDialog(
        title = stringResource(Res.string.chat_recall_confirm_title),
        headerIcon = TwilightIcons.Delete,
        onDismiss = { if (!busy) onDismiss() },
        maxWidth = 420.dp,
        footer = {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.handCursor(),
            ) {
                Text(stringResource(Res.string.action_cancel))
            }
            Button(
                onClick = onConfirm,
                enabled = !busy,
                colors = TwilightButtonDefaults.destructiveColors(),
                shape = CircleShape,
                modifier = Modifier.handCursor(),
            ) {
                if (busy) {
                    TwilightLoadingIndicator(size = 14.dp, color = colorScheme.onError)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(stringResource(Res.string.chat_recall_confirm_action))
            }
        },
    ) {
        Text(
            text = stringResource(Res.string.chat_recall_confirm_body),
            color = colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (message.content.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = colorScheme.surfaceContainer,
            ) {
                Text(
                    text = message.content.take(140),
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReactionPickerDialog(
    target: CachedMessageModel,
    recentEmojis: List<String>,
    emojiCatalog: EmojiCatalogIndex,
    currentUserId: String?,
    onSelectEmoji: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var searchQuery by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf("frequent") }
    val currentReaction = remember(target.reactions, currentUserId) {
        ReactionProtocol.currentReactionOf(target.reactions, currentUserId)
    }
    val frequentCodes = remember(recentEmojis, emojiCatalog) {
        ReactionProtocol.frequentShortcodes(recentEmojis, emojiCatalog, limit = 18)
    }
    val categories = remember(emojiCatalog) {
        listOf("frequent") + emojiCatalog.categories
    }
    val displayCodes = remember(searchQuery, activeCategory, frequentCodes, emojiCatalog) {
        val q = searchQuery.trim()
        if (q.isNotEmpty()) {
            emojiCatalog.search(q, limit = 80).map { it.shortcode }
        } else if (activeCategory == "frequent") {
            frequentCodes
        } else {
            emojiCatalog.entriesInCategory(activeCategory).take(96).map { it.shortcode }
        }
    }

    TwilightAdaptiveModal(
        title = stringResource(Res.string.reaction_picker_title),
        headerIcon = TwilightIcons.AddReaction,
        onDismiss = onDismiss,
        maxWidth = 460.dp,
    ) {
        // Quick frequent row at top
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (code in frequentCodes.take(6)) {
                val selected = currentReaction != null && currentReaction.equals(code, ignoreCase = true)
                Surface(
                    onClick = { onSelectEmoji(code) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
                    border = if (selected) BorderStroke(1.dp, colorScheme.primary) else null,
                    modifier = Modifier
                        .weight(1f)
                        .handCursor(),
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ReactionEmojiGlyph(shortcode = code, emojiCatalog = emojiCatalog, size = 24.dp)
                    }
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(Res.string.reaction_search_hint)) },
            leadingIcon = { Icon(TwilightIcons.Search, contentDescription = null) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    TwilightIconButton(
                        onClick = { searchQuery = "" },
                        icon = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_clear),
                        compact = true,
                    )
                }
            } else {
                null
            },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (searchQuery.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (cat in categories) {
                    val selected = cat == activeCategory
                    val label = if (cat == "frequent") {
                        stringResource(Res.string.reaction_category_frequent)
                    } else {
                        EmojiCatalogIndex.categoryDisplayLabel(cat)
                    }
                    Surface(
                        onClick = { activeCategory = cat },
                        shape = CircleShape,
                        color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
                        contentColor = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                        modifier = Modifier.handCursor(),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        if (displayCodes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(Res.string.reaction_picker_empty),
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (code in displayCodes) {
                        val selected = currentReaction != null && currentReaction.equals(code, ignoreCase = true)
                        Surface(
                            onClick = { onSelectEmoji(code) },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
                            border = if (selected) BorderStroke(1.dp, colorScheme.primary) else null,
                            modifier = Modifier
                                .size(42.dp)
                                .handCursor(),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ReactionEmojiGlyph(shortcode = code, emojiCatalog = emojiCatalog, size = 24.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReactionDetailsDialog(
    target: CachedMessageModel,
    initialEmoji: String?,
    emojiCatalog: EmojiCatalogIndex,
    state: TwilightUiState,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val groups = remember(target.reactions) { target.reactions.filter { it.count > 0 } }
    var filter by remember(target.messageId, initialEmoji, groups) {
        val validInitial = initialEmoji?.takeIf { e -> groups.any { it.emoji == e } }
        mutableStateOf(validInitial)
    }
    val totalCount = remember(groups) { groups.sumOf { it.count } }
    val visibleEntries = remember(groups, filter) {
        if (filter == null) {
            groups.flatMap { g -> g.users.map { it to g.emoji } }
        } else {
            groups.firstOrNull { it.emoji == filter }?.users?.map { it to filter!! }.orEmpty()
        }
    }

    TwilightAdaptiveModal(
        title = stringResource(Res.string.reaction_details_title),
        headerIcon = TwilightIcons.People,
        onDismiss = onDismiss,
        maxWidth = 440.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                onClick = { filter = null },
                shape = CircleShape,
                color = if (filter == null) colorScheme.primaryContainer else colorScheme.surfaceContainer,
                contentColor = if (filter == null) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                modifier = Modifier.handCursor(),
            ) {
                Text(
                    text = "${stringResource(Res.string.reaction_details_all)} $totalCount",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (filter == null) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            for (group in groups) {
                val selected = filter == group.emoji
                Surface(
                    onClick = { filter = group.emoji },
                    shape = CircleShape,
                    color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
                    contentColor = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                    modifier = Modifier.handCursor(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        ReactionEmojiGlyph(shortcode = group.emoji, emojiCatalog = emojiCatalog, size = 16.dp)
                        Text(
                            text = group.count.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }

        TwilightSegmentedListGroup {
            visibleEntries.forEachIndexed { idx, (user, emoji) ->
                val displayName = user.name.ifBlank { user.id }
                val resolvedAvatarUrl = remember(
                    user.id,
                    displayName,
                    state.onlineMembers,
                    state.offlineMembers,
                    state.friends,
                    state.messages,
                    state.currentUser,
                    state.activeAccountRecord,
                ) {
                    val isSelf = user.id.isNotBlank() &&
                        (user.id == state.currentUser?.id || user.id == state.activeSlot.accountKey)
                    resolvePeerAvatarUrl(
                        peer = ChatUserProfile(id = user.id, displayName = displayName),
                        state = state,
                    ) ?: if (isSelf) {
                        state.currentUser?.avatarUrl?.takeIf { it.isNotBlank() }
                            ?: state.activeAccountRecord?.avatarUrl?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                }
                TwilightSegmentedListItem(
                    index = idx,
                    count = visibleEntries.size,
                    onClick = {},
                    containerColor = colorScheme.surfaceContainer,
                    leadingContent = {
                        UserAvatar(
                            displayName = displayName,
                            avatarUrl = resolvedAvatarUrl,
                            size = 32.dp,
                            containerColor = colorScheme.secondaryContainer,
                            contentColor = colorScheme.onSecondaryContainer,
                        )
                    },
                    headlineContent = {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingContent = if (filter == null) {
                        {
                            ReactionEmojiGlyph(shortcode = emoji, emojiCatalog = emojiCatalog, size = 18.dp)
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
