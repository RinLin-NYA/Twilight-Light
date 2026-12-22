/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import moe.asahinahotaru.twilight.light.protocol.chatroom.LockedToken
import moe.asahinahotaru.twilight.light.protocol.chatroom.MAX_CHAT_MESSAGE_UTF16
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageReactionGroup
import moe.asahinahotaru.twilight.light.protocol.chatroom.ReactionProtocol
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogIndex
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightLoadingIndicator
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.action_save
import twilight_light.shared.generated.resources.chat_action_add_reaction
import twilight_light.shared.generated.resources.chat_edit_hint
import twilight_light.shared.generated.resources.chat_edit_locked_embed
import twilight_light.shared.generated.resources.chat_edit_locked_file
import twilight_light.shared.generated.resources.chat_edit_locked_image
import twilight_light.shared.generated.resources.chat_edit_locked_reply
import twilight_light.shared.generated.resources.chat_edit_locked_sticker
import twilight_light.shared.generated.resources.chat_edit_placeholder
import twilight_light.shared.generated.resources.reaction_view_who

@Composable
internal fun ReactionEmojiGlyph(
    shortcode: String,
    emojiCatalog: EmojiCatalogIndex,
    size: Dp = 18.dp,
) {
    val entry = remember(shortcode, emojiCatalog) { emojiCatalog.resolve(shortcode) }
    if (entry != null) {
        AsyncImage(
            model = entry.url,
            contentDescription = ":${entry.shortcode}:",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size),
        )
    } else {
        Text(
            text = ":$shortcode:",
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun MessageReactionBar(
    reactions: List<MessageReactionGroup>,
    emojiCatalog: EmojiCatalogIndex,
    currentUserId: String?,
    canReact: Boolean,
    onToggleReaction: (String) -> Unit,
    onOpenPicker: () -> Unit,
    onOpenDetails: (initialEmoji: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = remember(reactions) { reactions.filter { it.count > 0 } }
    if (visible.isEmpty()) return
    val colorScheme = MaterialTheme.colorScheme

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        FlowRow(
            modifier = modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            for (group in visible) {
                val active = !currentUserId.isNullOrBlank() && group.users.any { it.id == currentUserId }
                Surface(
                    shape = CircleShape,
                    color = if (active) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                    contentColor = if (active) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                    border = if (active) {
                        BorderStroke(1.dp, colorScheme.primary)
                    } else {
                        BorderStroke(1.dp, colorScheme.outlineVariant)
                    },
                    modifier = Modifier
                        .heightIn(min = 28.dp)
                        .clip(CircleShape)
                        .handCursor()
                        .pointerInput(group.emoji) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                        onOpenDetails(group.emoji)
                                    }
                                }
                            }
                        }
                        .combinedClickable(
                            onClick = {
                                if (canReact) {
                                    onToggleReaction(group.emoji)
                                } else {
                                    onOpenDetails(group.emoji)
                                }
                            },
                            onLongClick = { onOpenDetails(group.emoji) },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 28.dp)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        ReactionEmojiGlyph(
                            shortcode = group.emoji,
                            emojiCatalog = emojiCatalog,
                            size = 16.dp,
                        )
                        Text(
                            text = group.count.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            if (canReact) {
                Surface(
                    onClick = onOpenPicker,
                    shape = CircleShape,
                    color = colorScheme.surfaceContainerHigh,
                    contentColor = colorScheme.onSurfaceVariant,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = 28.dp)
                        .handCursor(),
                ) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 28.dp)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = TwilightIcons.Add,
                            contentDescription = stringResource(Res.string.chat_action_add_reaction),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Surface(
                onClick = { onOpenDetails(null) },
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh,
                contentColor = colorScheme.onSurfaceVariant,
                border = BorderStroke(1.dp, colorScheme.outlineVariant),
                modifier = Modifier
                    .heightIn(min = 28.dp)
                    .handCursor(),
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 28.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = TwilightIcons.People,
                        contentDescription = stringResource(Res.string.reaction_view_who),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Full-width quick reaction strip displayed at the top of the mobile message action sheet.
 */
@Composable
fun QuickReactionStrip(
    recentEmojis: List<String>,
    emojiCatalog: EmojiCatalogIndex,
    activeEmoji: String?,
    onSelectEmoji: (String) -> Unit,
    onOpenFullPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val quickCodes = remember(recentEmojis, emojiCatalog) {
        ReactionProtocol.frequentShortcodes(recentEmojis, emojiCatalog, limit = 5)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (code in quickCodes) {
            val selected = activeEmoji != null && activeEmoji.equals(code, ignoreCase = true)
            Surface(
                onClick = { onSelectEmoji(code) },
                shape = CircleShape,
                color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerHighest,
                border = if (selected) BorderStroke(1.5.dp, colorScheme.primary) else null,
                modifier = Modifier
                    .weight(1f)
                    .handCursor(),
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ReactionEmojiGlyph(
                        shortcode = code,
                        emojiCatalog = emojiCatalog,
                        size = 24.dp,
                    )
                }
            }
        }
        Surface(
            onClick = onOpenFullPicker,
            shape = CircleShape,
            color = colorScheme.surfaceContainerHighest,
            contentColor = colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .handCursor(),
        ) {
            Box(
                modifier = Modifier.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = TwilightIcons.Add,
                    contentDescription = stringResource(Res.string.chat_action_add_reaction),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * Unified in-place inline message editor rendered inside the message bubble on BOTH Desktop
 * and Mobile, with read-only pill chips for locked replies/stickers/attachments between
 * editable text gap inputs.
 */
@Composable
fun InlineMessageEditor(
    prefix: String,
    parts: List<String>,
    locks: List<LockedToken>,
    error: String?,
    busy: Boolean,
    isTouchPlatform: Boolean,
    onPartChange: (index: Int, value: String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val totalUtf16 = remember(prefix, parts, locks) {
        prefix.length + parts.sumOf { it.length } + locks.sumOf { it.raw.length }
    }
    val overLimit = totalUtf16 > MAX_CHAT_MESSAGE_UTF16
    val emptyBody = parts.joinToString("").trim().isEmpty()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        color = colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, if (overLimit || error != null) colorScheme.error else colorScheme.primary),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            parts.forEachIndexed { idx, partText ->
                val showGapField = parts.size == 1 || partText.isNotEmpty() || idx == parts.lastIndex || idx == 0
                if (showGapField) {
                    OutlinedTextField(
                        value = partText,
                        onValueChange = { onPartChange(idx, it) },
                        enabled = !busy,
                        placeholder = {
                            if (idx == 0 || idx == parts.lastIndex) {
                                Text(
                                    text = stringResource(Res.string.chat_edit_placeholder),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        },
                        shape = MaterialTheme.shapes.small,
                        minLines = 1,
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when {
                                    keyEvent.key == Key.Escape -> {
                                        onCancel()
                                        true
                                    }
                                    keyEvent.key == Key.Enter && (keyEvent.isCtrlPressed || keyEvent.isMetaPressed) -> {
                                        if (!busy && !overLimit && !emptyBody) onSave()
                                        true
                                    }
                                    else -> false
                                }
                            },
                    )
                }

                if (idx < locks.size) {
                    LockedTokenPill(lock = locks[idx])
                }
            }

            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    color = colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$totalUtf16 / $MAX_CHAT_MESSAGE_UTF16",
                        color = if (overLimit) colorScheme.error else colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (overLimit) FontWeight.Bold else FontWeight.Medium,
                    )
                    if (!isTouchPlatform) {
                        Text(
                            text = stringResource(Res.string.chat_edit_hint),
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                TextButton(
                    onClick = onCancel,
                    enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.action_cancel))
                }
                Button(
                    onClick = onSave,
                    enabled = !busy && !overLimit && !emptyBody,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.handCursor(),
                ) {
                    if (busy) {
                        TwilightLoadingIndicator(size = 14.dp, color = colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(stringResource(Res.string.action_save))
                }
            }
        }
    }
}

@Composable
private fun LockedTokenPill(lock: LockedToken) {
    val colorScheme = MaterialTheme.colorScheme
    val typeLabel = when (lock.type) {
        "reply", "re" -> stringResource(Res.string.chat_edit_locked_reply)
        "stamp", "sticker" -> stringResource(Res.string.chat_edit_locked_sticker)
        "img", "image" -> stringResource(Res.string.chat_edit_locked_image)
        "file", "files", "audio", "music" -> stringResource(Res.string.chat_edit_locked_file)
        "embed" -> stringResource(Res.string.chat_edit_locked_embed)
        else -> lock.type
    }
    val display = if (lock.name.isNotBlank() && !lock.name.equals(lock.type, ignoreCase = true) && lock.name != "Sticker") {
        "$typeLabel: ${lock.name}"
    } else {
        typeLabel
    }
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = colorScheme.secondaryContainer,
        contentColor = colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = TwilightIcons.Lock,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = display,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
