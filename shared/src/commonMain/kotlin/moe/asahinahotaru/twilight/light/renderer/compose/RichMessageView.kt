/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.renderer.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.media.PlatformAudioPlayer
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertClassifier
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiMessageParser
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiResourceResolver
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButtonStyle
import moe.asahinahotaru.twilight.light.ui.kit.TwilightLoadingIndicator
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import moe.asahinahotaru.twilight.light.ui.theme.parseHexColorArgb
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_copy
import twilight_light.shared.generated.resources.audio_pause
import twilight_light.shared.generated.resources.audio_play
import twilight_light.shared.generated.resources.chat_preview_code
import twilight_light.shared.generated.resources.chat_preview_file
import twilight_light.shared.generated.resources.chat_preview_image
import twilight_light.shared.generated.resources.chat_preview_spoiler
import twilight_light.shared.generated.resources.chat_recalled_placeholder
import twilight_light.shared.generated.resources.chat_reply_unknown
import twilight_light.shared.generated.resources.chat_spoiler_tap
import twilight_light.shared.generated.resources.image_download
import twilight_light.shared.generated.resources.message_fold_collapse
import twilight_light.shared.generated.resources.message_fold_expand

/**
 * Timeline-scoped map tracking which message IDs currently have spoilers revealed,
 * keeping inline spoilers and reply quote chips referencing the same message in sync.
 */
val LocalRevealedSpoilerMessages = staticCompositionLocalOf<SnapshotStateMap<String, Boolean>?> { null }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RichMessageView(
    rawContent: String,
    serverProfile: ServerProfile,
    lookupReplyMessage: (Long) -> CachedMessageModel?,
    lookupReplyBySeq: (Long) -> CachedMessageModel? = { null },
    onJumpToReply: ((String) -> Unit)? = null,
    currentUserId: String? = null,
    currentDisplayName: String? = null,
    onMentionClick: ((MessageSegment.Mention) -> Unit)? = null,
    onImageClick: (String) -> Unit = {},
    collapseCodeBlocksByDefault: Boolean = false,
    maskSpoilersByDefault: Boolean = true,
    messageId: String? = null,
    modifier: Modifier = Modifier,
) {
    val parsed = remember(rawContent) { SekaiMessageParser.parse(rawContent) }
    val colorScheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    val sharedSpoilerReveals = LocalRevealedSpoilerMessages.current
    val openExternalUrl: (String) -> Unit = { url ->
        if (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) {
            try {
                uriHandler.openUri(url)
            } catch (_: Exception) {
                // Ignore malformed or unhandled system URI schemes
            }
        }
    }

    if (parsed.isStandaloneStampsOnly) {
        val stamps = parsed.segments.filterIsInstance<MessageSegment.Stamp>()
        if (stamps.size == 1) {
            val stamp = stamps.first()
            val url = remember(serverProfile, stamp) {
                SekaiResourceResolver.resolveStampUrl(serverProfile, stamp.code, stamp.custom)
            }
            AsyncImage(
                model = url,
                contentDescription = stamp.code,
                contentScale = ContentScale.Fit,
                modifier = modifier
                    .size(128.dp)
                    .clip(MaterialTheme.shapes.small),
            )
        } else {
            FlowRow(
                modifier = modifier,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (stamp in stamps) {
                    val url = remember(serverProfile, stamp) {
                        SekaiResourceResolver.resolveStampUrl(serverProfile, stamp.code, stamp.custom)
                    }
                    AsyncImage(
                        model = url,
                        contentDescription = stamp.code,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(116.dp)
                            .clip(MaterialTheme.shapes.small),
                    )
                }
            }
        }
        return
    }

    val replyRefs = parsed.segments.filterIsInstance<MessageSegment.ReplyRef>()
    val bodySegments = parsed.segments.filterNot { it is MessageSegment.ReplyRef }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (replyRefs.isNotEmpty()) {
            val imagePlaceholder = stringResource(Res.string.chat_preview_image)
            val filePlaceholder = stringResource(Res.string.chat_preview_file)
            val codePlaceholder = stringResource(Res.string.chat_preview_code)
            val spoilerPlaceholder = stringResource(Res.string.chat_preview_spoiler)
            val recalledPlaceholder = stringResource(Res.string.chat_recalled_placeholder)

            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                for (reply in replyRefs) {
                    val referenced = if (reply.isSeq) {
                        lookupReplyBySeq(reply.timestampMs)
                    } else {
                        lookupReplyMessage(reply.timestampMs)
                    }
                    val referencedHasSpoiler = remember(referenced?.messageId, referenced?.content, referenced?.recalled) {
                        referenced != null &&
                            !referenced.recalled &&
                            SekaiMessageParser.maskSpoilers(referenced.content) != referenced.content
                    }
                    val referencedRevealed = !maskSpoilersByDefault ||
                        (referenced != null && sharedSpoilerReveals?.get(referenced.messageId) == true)
                    val replyContent: @Composable () -> Unit = {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 28.dp)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 3.dp, height = 14.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primary),
                            )
                            when {
                                referenced == null -> {
                                    Text(
                                        text = stringResource(Res.string.chat_reply_unknown),
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                referenced.recalled -> {
                                    Text(
                                        text = "${referenced.senderName}: [$recalledPlaceholder]",
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                referencedHasSpoiler && !referencedRevealed -> {
                                    Text(
                                        text = "${referenced.senderName}:",
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = stringResource(Res.string.chat_spoiler_tap),
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.extraSmall)
                                            .background(colorScheme.surfaceContainerHighest)
                                            .handCursor()
                                            .clickable {
                                                sharedSpoilerReveals?.put(referenced.messageId, true)
                                            }
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "${referenced.senderName}: ${
                                            MessageAlertClassifier.plainPreview(
                                                rawContent = referenced.content,
                                                maxLen = 50,
                                                spoilerPlaceholder = spoilerPlaceholder,
                                                maskSpoilers = !referencedRevealed,
                                                imagePlaceholder = imagePlaceholder,
                                                filePlaceholder = filePlaceholder,
                                                codePlaceholder = codePlaceholder,
                                            )
                                        }",
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (referenced != null && onJumpToReply != null) {
                        Surface(
                            onClick = { onJumpToReply(referenced.messageId) },
                            shape = MaterialTheme.shapes.extraSmall,
                            color = colorScheme.surfaceContainer,
                            modifier = Modifier.handCursor(),
                            content = replyContent,
                        )
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = colorScheme.surfaceContainer,
                            content = replyContent,
                        )
                    }
                }
            }
        }

        // Group consecutive inline elements into FlowRow, and render block elements full-width.
        val inlineBuffer = mutableListOf<MessageSegment>()

        @Composable
        fun flushInline() {
            if (inlineBuffer.isEmpty()) return
            val snapshot = inlineBuffer.toList()
            inlineBuffer.clear()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (seg in snapshot) {
                    RenderInlineSegment(
                        segment = seg,
                        serverProfile = serverProfile,
                        currentUserId = currentUserId,
                        currentDisplayName = currentDisplayName,
                        onMentionClick = onMentionClick,
                        onOpenUrl = openExternalUrl,
                        maskSpoilersByDefault = maskSpoilersByDefault,
                        messageId = messageId,
                    )
                }
            }
        }

        for (seg in bodySegments) {
            when (seg) {
                is MessageSegment.ImageItem,
                is MessageSegment.FileItem,
                is MessageSegment.EmbedCard,
                is MessageSegment.CodeBlock,
                is MessageSegment.Blockquote,
                -> {
                    flushInline()
                    RenderBlockSegment(
                        segment = seg,
                        serverProfile = serverProfile,
                        onImageClick = onImageClick,
                        onOpenUrl = openExternalUrl,
                        collapseCodeBlocksByDefault = collapseCodeBlocksByDefault,
                        maskSpoilersByDefault = maskSpoilersByDefault,
                        messageId = messageId,
                    )
                }
                else -> inlineBuffer.add(seg)
            }
        }
        flushInline()
    }
}

@Composable
private fun RenderInlineSegment(
    segment: MessageSegment,
    serverProfile: ServerProfile,
    currentUserId: String?,
    currentDisplayName: String?,
    onMentionClick: ((MessageSegment.Mention) -> Unit)?,
    onOpenUrl: (String) -> Unit,
    maskSpoilersByDefault: Boolean,
    messageId: String? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val sharedSpoilerReveals = LocalRevealedSpoilerMessages.current
    when (segment) {
        is MessageSegment.PlainText -> {
            Text(
                text = segment.text,
                color = colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        is MessageSegment.Bold -> {
            Text(
                text = segment.text,
                color = colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        is MessageSegment.Italic -> {
            Text(
                text = segment.text,
                color = colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
            )
        }
        is MessageSegment.Strikethrough -> {
            Text(
                text = segment.text,
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = TextDecoration.LineThrough,
            )
        }
        is MessageSegment.InlineCode -> {
            Text(
                text = segment.code,
                color = colorScheme.onSurface,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        is MessageSegment.Link -> {
            Text(
                text = segment.label,
                color = colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .handCursor()
                    .clickable { onOpenUrl(segment.url) },
            )
        }
        is MessageSegment.FormattedText -> {
            var localRevealed by remember(segment, maskSpoilersByDefault) {
                mutableStateOf(!segment.spoiler || !maskSpoilersByDefault)
            }
            val revealed = if (!segment.spoiler) {
                true
            } else if (messageId != null && sharedSpoilerReveals != null) {
                sharedSpoilerReveals[messageId] ?: !maskSpoilersByDefault
            } else {
                localRevealed
            }
            val setRevealed: (Boolean) -> Unit = { next ->
                localRevealed = next
                if (segment.spoiler && messageId != null && sharedSpoilerReveals != null) {
                    sharedSpoilerReveals[messageId] = next
                }
            }
            val textColor = parseHexColor(segment.colorHex) ?: colorScheme.onSurface
            if (revealed) {
                if (segment.children.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = if (segment.spoiler) {
                            Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(colorScheme.surfaceContainerHigh)
                                .handCursor()
                                .clickable { setRevealed(false) }
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        } else {
                            Modifier
                        },
                    ) {
                        for (child in segment.children) {
                            if (segment.colorHex != null && child is MessageSegment.PlainText) {
                                Text(
                                    text = child.text,
                                    color = textColor,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (segment.preserveColor) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            } else {
                                RenderInlineSegment(
                                    segment = child,
                                    serverProfile = serverProfile,
                                    currentUserId = currentUserId,
                                    currentDisplayName = currentDisplayName,
                                    onMentionClick = onMentionClick,
                                    onOpenUrl = onOpenUrl,
                                    maskSpoilersByDefault = false,
                                    messageId = messageId,
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = segment.text,
                        color = textColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (segment.preserveColor && segment.colorHex != null) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = if (segment.spoiler) {
                            Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(colorScheme.surfaceContainerHigh)
                                .handCursor()
                                .clickable { setRevealed(false) }
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        } else {
                            Modifier
                        },
                    )
                }
            } else {
                Text(
                    text = stringResource(Res.string.chat_spoiler_tap),
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(colorScheme.surfaceContainerHighest)
                        .handCursor()
                        .clickable { setRevealed(true) }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        is MessageSegment.Stamp -> {
            val url = remember(serverProfile, segment) {
                SekaiResourceResolver.resolveStampUrl(serverProfile, segment.code, segment.custom)
            }
            AsyncImage(
                model = url,
                contentDescription = segment.code,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(28.dp)
                    .clip(MaterialTheme.shapes.extraSmall),
            )
        }
        is MessageSegment.Emoji -> {
            AsyncImage(
                model = segment.url,
                contentDescription = ":${segment.shortcode}:",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(22.dp),
            )
        }
        is MessageSegment.Mention -> {
            val typeLower = segment.mentionType.lowercase()
            val label = when {
                typeLower == "all" -> "@everyone"
                !segment.display.isNullOrBlank() -> "@${segment.display}"
                else -> "@${segment.payload}"
            }
            val isSelfMention = typeLower == "all" ||
                (typeLower == "user" && !currentUserId.isNullOrBlank() && segment.payload == currentUserId) ||
                (typeLower == "user" && !currentDisplayName.isNullOrBlank() &&
                    segment.display?.equals(currentDisplayName, ignoreCase = true) == true)
            val chipBg = if (isSelfMention) extended.mentionContainer else colorScheme.primaryContainer
            val chipFg = if (isSelfMention) extended.mentionIndicator else colorScheme.onPrimaryContainer
            val clickableMod = if (onMentionClick != null && typeLower == "user") {
                Modifier
                    .handCursor()
                    .clickable { onMentionClick(segment) }
            } else {
                Modifier
            }
            Text(
                text = label,
                color = chipFg,
                fontWeight = if (isSelfMention) FontWeight.Bold else FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(chipBg)
                    .then(clickableMod)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        is MessageSegment.UnknownToken -> {
            Text(
                text = segment.raw,
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        else -> Unit
    }
}

@Composable
private fun RenderBlockSegment(
    segment: MessageSegment,
    serverProfile: ServerProfile,
    onImageClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    collapseCodeBlocksByDefault: Boolean,
    maskSpoilersByDefault: Boolean,
    messageId: String? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val sharedSpoilerReveals = LocalRevealedSpoilerMessages.current
    when (segment) {
        is MessageSegment.ImageItem -> {
            var localRevealed by remember(segment, maskSpoilersByDefault) {
                mutableStateOf(!segment.spoiler || !maskSpoilersByDefault)
            }
            val revealed = if (!segment.spoiler) {
                true
            } else if (messageId != null && sharedSpoilerReveals != null) {
                sharedSpoilerReveals[messageId] ?: !maskSpoilersByDefault
            } else {
                localRevealed
            }
            val setRevealed: (Boolean) -> Unit = { next ->
                localRevealed = next
                if (segment.spoiler && messageId != null && sharedSpoilerReveals != null) {
                    sharedSpoilerReveals[messageId] = next
                }
            }
            val thumbUrl = remember(serverProfile, segment) {
                segment.directUrl ?: SekaiResourceResolver.resolveImageUrl(serverProfile, segment.uuid, previewWidth = 960)
            }
            val fullUrl = remember(serverProfile, segment) {
                segment.directUrl ?: SekaiResourceResolver.resolveImageUrl(serverProfile, segment.uuid)
            }
            val ratio = if (segment.width != null && segment.height != null && segment.height > 0) {
                (segment.width.toFloat() / segment.height.toFloat()).coerceIn(0.5f, 2.5f)
            } else {
                16f / 9f
            }
            if (!revealed) {
                Surface(
                    onClick = { setRevealed(true) },
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .heightIn(min = 100.dp)
                        .handCursor(),
                    shape = MaterialTheme.shapes.small,
                    color = colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(Res.string.chat_spoiler_tap),
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            } else {
                AsyncImage(
                    model = thumbUrl,
                    contentDescription = segment.alt ?: segment.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .clip(MaterialTheme.shapes.small)
                        .background(colorScheme.surfaceContainer)
                        .handCursor()
                        .clickable { onImageClick(fullUrl) },
                )
            }
        }
        is MessageSegment.FileItem -> {
            val rawUrl = remember(serverProfile, segment.uuid, segment.directUrl) {
                segment.directUrl ?: SekaiResourceResolver.resolveFileUrl(serverProfile, segment.uuid)
            }
            val downloadUrl = remember(rawUrl, segment.directUrl) {
                if (segment.directUrl != null) rawUrl else "$rawUrl?download=1"
            }
            if (segment.mimeType.startsWith("audio/", ignoreCase = true)) {
                InlineAudioPlayerCard(
                    segment = segment,
                    audioUrl = rawUrl,
                    downloadUrl = downloadUrl,
                    onOpenUrl = onOpenUrl,
                )
            } else {
                val sizeLabel = segment.sizeKb?.let { kb ->
                    if (kb >= 1024.0) "${((kb / 1024.0) * 10).toInt() / 10.0} MB" else "${kb.toInt()} kB"
                }
                Surface(
                    onClick = { onOpenUrl(downloadUrl) },
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .handCursor(),
                    shape = MaterialTheme.shapes.small,
                    color = colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = mimeIcon(segment.mimeType),
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = segment.title ?: segment.name,
                                color = colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOfNotNull(segment.artist, segment.mimeType, sizeLabel).joinToString(" · "),
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = TwilightIcons.Download,
                            contentDescription = stringResource(Res.string.image_download),
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        is MessageSegment.EmbedCard -> {
            val stripeColor = parseHexColor(segment.colorHex) ?: colorScheme.primary
            Surface(
                onClick = { onOpenUrl(segment.url) },
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .handCursor(),
                shape = MaterialTheme.shapes.small,
                color = colorScheme.surfaceContainer,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(stripeColor),
                    )
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        segment.domain?.let { domain ->
                            Text(
                                text = domain,
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Text(
                            text = segment.title ?: segment.url,
                            color = colorScheme.primary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        segment.description?.let { desc ->
                            Text(
                                text = desc,
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        is MessageSegment.CodeBlock -> {
            var isCollapsed by remember(segment, collapseCodeBlocksByDefault) {
                mutableStateOf(segment.collapsed || collapseCodeBlocksByDefault)
            }
            Surface(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val header = listOfNotNull(segment.fileName, segment.language.takeIf { it != "plain" })
                        .joinToString(" · ")
                        .ifBlank { "code" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = header,
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (segment.collapsed || segment.code.count { it == '\n' } >= 4) {
                                TwilightCompactActionChip(
                                    label = if (isCollapsed) {
                                        stringResource(Res.string.message_fold_expand)
                                    } else {
                                        stringResource(Res.string.message_fold_collapse)
                                    },
                                    onClick = { isCollapsed = !isCollapsed },
                                )
                            }
                            TwilightCompactActionChip(
                                label = stringResource(Res.string.action_copy),
                                icon = TwilightIcons.ContentCopy,
                                onClick = { copyTextToPlatformClipboard(segment.code) },
                            )
                        }
                    }
                    TwilightAnimatedVisibility(
                        visible = !isCollapsed,
                        expandVertically = true,
                        fast = true,
                    ) {
                        Text(
                            text = segment.code,
                            color = colorScheme.onSurface,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        is MessageSegment.Blockquote -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(vertical = 1.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(colorScheme.outline.copy(alpha = 0.7f)),
                )
                Text(
                    text = segment.text,
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        else -> Unit
    }
}

private fun parseHexColor(hex: String?): Color? {
    val clean = hex?.removePrefix("#")?.trim() ?: return null
    val normalized = when (clean.length) {
        3 -> clean.map { "$it$it" }.joinToString("")
        6, 8 -> clean
        else -> return null
    }
    val argb = parseHexColorArgb(normalized) ?: return null
    return Color(argb.toInt())
}

@Composable
private fun mimeIcon(mime: String): ImageVector = when {
    mime.startsWith("audio/", ignoreCase = true) -> TwilightIcons.AudioFile
    mime.startsWith("video/", ignoreCase = true) -> TwilightIcons.VideoFile
    mime.startsWith("image/", ignoreCase = true) -> TwilightIcons.Image
    mime == "application/pdf" -> TwilightIcons.Description
    mime.contains("zip", ignoreCase = true) || mime.contains("compressed", ignoreCase = true) ->
        TwilightIcons.FolderZip
    mime.startsWith("text/", ignoreCase = true) ||
        mime.contains("json", ignoreCase = true) ||
        mime.contains("javascript", ignoreCase = true) -> TwilightIcons.Terminal
    else -> TwilightIcons.AttachFile
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InlineAudioPlayerCard(
    segment: MessageSegment.FileItem,
    audioUrl: String,
    downloadUrl: String,
    onOpenUrl: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val playback by PlatformAudioPlayer.state.collectAsState()
    val isThis = playback.activeUrl == audioUrl
    val isPlaying = isThis && playback.isPlaying
    val isBuffering = isThis && playback.isBuffering
    val durationMs = when {
        isThis && playback.durationMs > 0L -> playback.durationMs
        segment.durationSec != null && segment.durationSec > 0.0 -> (segment.durationSec * 1000.0).toLong()
        else -> 0L
    }
    val positionMs = if (isThis) playback.positionMs else 0L
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val sliderState = remember { SliderState(value = progress, steps = 0, trackRange = 0f..1f) }
    LaunchedEffect(progress) {
        sliderState.value = progress
    }

    Surface(
        modifier = Modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isPlaying) colorScheme.primary.copy(alpha = 0.55f) else colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isBuffering) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        TwilightLoadingIndicator(
                            size = 24.dp,
                            color = colorScheme.onPrimaryContainer,
                        )
                    }
                } else {
                    TwilightIconButton(
                        onClick = { PlatformAudioPlayer.togglePlayPause(audioUrl) },
                        icon = if (isPlaying) TwilightIcons.Pause else TwilightIcons.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) Res.string.audio_pause else Res.string.audio_play,
                        ),
                        style = if (isPlaying) TwilightIconButtonStyle.FILLED else TwilightIconButtonStyle.TONAL,
                        containerColor = if (isPlaying) colorScheme.primary else colorScheme.primaryContainer,
                        tint = if (isPlaying) colorScheme.onPrimary else colorScheme.onPrimaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = segment.title ?: segment.name,
                        color = colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        segment.artist,
                        if (durationMs > 0L) "${formatAudioClock(positionMs)} / ${formatAudioClock(durationMs)}" else null,
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                TwilightIconButton(
                    onClick = { onOpenUrl(downloadUrl) },
                    icon = TwilightIcons.Download,
                    contentDescription = stringResource(Res.string.image_download),
                    style = TwilightIconButtonStyle.TONAL,
                    compact = true,
                )
            }

            if (isThis && durationMs > 0L) {
                Slider(
                    state = sliderState,
                    onValueChange = { next ->
                        sliderState.value = next
                        PlatformAudioPlayer.seekTo((next * durationMs).toLong())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = colorScheme.primary,
                        activeTrackColor = colorScheme.primary,
                        inactiveTrackColor = colorScheme.surfaceContainerHighest,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp),
                )
            }

            if (isThis && !playback.error.isNullOrBlank()) {
                Text(
                    text = playback.error.orEmpty(),
                    color = colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun formatAudioClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}
