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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.media.PlatformAudioPlayer
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiMessageParser
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiResourceResolver
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_copy
import twilight_light.shared.generated.resources.chat_reply_unknown
import twilight_light.shared.generated.resources.chat_spoiler_tap
import twilight_light.shared.generated.resources.message_fold_collapse
import twilight_light.shared.generated.resources.message_fold_expand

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
    modifier: Modifier = Modifier,
) {
    val parsed = remember(rawContent) { SekaiMessageParser.parse(rawContent) }
    val colors = LocalTwilightColors.current
    val uriHandler = LocalUriHandler.current
    val openExternalUrl: (String) -> Unit = { url ->
        if (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) {
            try {
                uriHandler.openUri(url)
            } catch (_: Exception) {
                // Ignore malformed or unhandled system URI schemes
            }
        }
    }

    if (parsed.isSingleStandaloneStamp) {
        val stamp = parsed.segments.first() as MessageSegment.Stamp
        val url = remember(serverProfile, stamp) {
            SekaiResourceResolver.resolveStampUrl(serverProfile, stamp.code, stamp.custom)
        }
        AsyncImage(
            model = url,
            contentDescription = stamp.code,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(128.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
        return
    }

    val replyRefs = parsed.segments.filterIsInstance<MessageSegment.ReplyRef>()
    val bodySegments = parsed.segments.filterNot { it is MessageSegment.ReplyRef }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (reply in replyRefs) {
            val referenced = if (reply.isSeq) {
                lookupReplyBySeq(reply.timestampMs)
            } else {
                lookupReplyMessage(reply.timestampMs)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.sidebarBg)
                    .then(
                        if (referenced != null && onJumpToReply != null) {
                            Modifier.handCursor().clickable { onJumpToReply(referenced.messageId) }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.accent),
                )
                Text(
                    text = if (referenced != null) {
                        "${referenced.senderName}: ${referenced.content.take(50)}"
                    } else {
                        stringResource(Res.string.chat_reply_unknown)
                    },
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
) {
    val colors = LocalTwilightColors.current
    when (segment) {
        is MessageSegment.PlainText -> {
            Text(
                text = segment.text,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        is MessageSegment.Bold -> {
            Text(
                text = segment.text,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        is MessageSegment.Italic -> {
            Text(
                text = segment.text,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
            )
        }
        is MessageSegment.Strikethrough -> {
            Text(
                text = segment.text,
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = TextDecoration.LineThrough,
            )
        }
        is MessageSegment.InlineCode -> {
            Text(
                text = segment.code,
                color = colors.textPrimary,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.elevatedBg)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        is MessageSegment.Link -> {
            Text(
                text = segment.label,
                color = colors.accent,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .handCursor()
                    .clickable { onOpenUrl(segment.url) },
            )
        }
        is MessageSegment.FormattedText -> {
            var revealed by remember(segment, maskSpoilersByDefault) {
                mutableStateOf(!segment.spoiler || !maskSpoilersByDefault)
            }
            val textColor = parseHexColor(segment.colorHex) ?: colors.textPrimary
            if (revealed) {
                Text(
                    text = segment.text,
                    color = textColor,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = if (segment.spoiler) {
                        Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.elevatedBg)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    } else {
                        Modifier
                    },
                )
            } else {
                Text(
                    text = stringResource(Res.string.chat_spoiler_tap),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.elevatedBg)
                        .clickable { revealed = true }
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
                    .clip(RoundedCornerShape(4.dp)),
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
            val chipBg = if (isSelfMention) colors.idle.copy(alpha = 0.24f) else colors.accentMuted
            val chipFg = if (isSelfMention) colors.idle else colors.accent
            val clickableMod = if (onMentionClick != null && typeLower == "user") {
                Modifier.clickable { onMentionClick(segment) }
            } else {
                Modifier
            }
            Text(
                text = label,
                color = chipFg,
                fontWeight = if (isSelfMention) FontWeight.Bold else FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(chipBg)
                    .then(clickableMod)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        is MessageSegment.UnknownToken -> {
            Text(
                text = segment.raw,
                color = colors.textMuted,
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
) {
    val colors = LocalTwilightColors.current
    when (segment) {
        is MessageSegment.ImageItem -> {
            var revealed by remember(segment, maskSpoilersByDefault) {
                mutableStateOf(!segment.spoiler || !maskSpoilersByDefault)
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
                Box(
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .heightIn(min = 100.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.elevatedBg)
                        .handCursor()
                        .clickable { revealed = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.chat_spoiler_tap),
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelMedium,
                    )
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.elevatedBg)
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
                Row(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.elevatedBg)
                        .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                        .handCursor()
                        .clickable { onOpenUrl(downloadUrl) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = mimeEmoji(segment.mimeType),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = segment.title ?: segment.name,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = listOfNotNull(segment.artist, segment.mimeType, sizeLabel).joinToString(" · "),
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        is MessageSegment.EmbedCard -> {
            val stripeColor = parseHexColor(segment.colorHex) ?: colors.accent
            Row(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.elevatedBg)
                    .handCursor()
                    .clickable { onOpenUrl(segment.url) },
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
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Text(
                        text = segment.title ?: segment.url,
                        color = colors.accent,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    segment.description?.let { desc ->
                        Text(
                            text = desc,
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        is MessageSegment.CodeBlock -> {
            var isCollapsed by remember(segment, collapseCodeBlocksByDefault) {
                mutableStateOf(segment.collapsed || collapseCodeBlocksByDefault)
            }
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.railBg)
                    .border(1.dp, colors.divider, RoundedCornerShape(8.dp))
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
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (segment.collapsed || segment.code.count { it == '\n' } >= 4) {
                            Text(
                                text = if (isCollapsed) {
                                    stringResource(Res.string.message_fold_expand)
                                } else {
                                    stringResource(Res.string.message_fold_collapse)
                                },
                                color = colors.accent,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .handCursor()
                                    .clickable { isCollapsed = !isCollapsed },
                            )
                        }
                        Text(
                            text = stringResource(Res.string.action_copy),
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .handCursor()
                                .clickable { copyTextToPlatformClipboard(segment.code) },
                        )
                    }
                }
                if (!isCollapsed) {
                    Text(
                        text = segment.code,
                        color = colors.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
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
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.textMuted.copy(alpha = 0.65f)),
                )
                Text(
                    text = segment.text,
                    color = colors.textSecondary,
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
        6 -> clean
        8 -> clean
        else -> return null
    }
    val value = normalized.toLongOrNull(16) ?: return null
    return if (normalized.length == 6) {
        Color((0xFF000000L or value).toInt())
    } else {
        Color(value.toInt())
    }
}

private fun mimeEmoji(mime: String): String = when {
    mime.startsWith("audio/") -> "🎵"
    mime.startsWith("image/") -> "🖼"
    mime == "application/pdf" -> "📄"
    mime.contains("zip") || mime.contains("compressed") -> "📦"
    mime.startsWith("text/") || mime.contains("json") || mime.contains("javascript") -> "💻"
    else -> "📎"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InlineAudioPlayerCard(
    segment: MessageSegment.FileItem,
    audioUrl: String,
    downloadUrl: String,
    onOpenUrl: (String) -> Unit,
) {
    val colors = LocalTwilightColors.current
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

    Column(
        modifier = Modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.elevatedBg)
            .border(1.dp, if (isPlaying) colors.accent.copy(alpha = 0.55f) else colors.divider, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) colors.accent else colors.accentMuted)
                    .handCursor()
                    .clickable { PlatformAudioPlayer.togglePlayPause(audioUrl) },
                contentAlignment = Alignment.Center,
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.accent,
                    )
                } else {
                    Text(
                        text = if (isPlaying) "⏸" else "▶",
                        color = if (isPlaying) colors.onAccent else colors.accent,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = segment.title ?: segment.name,
                    color = colors.textPrimary,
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
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = "↓",
                color = colors.textSecondary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.sidebarBg)
                    .handCursor()
                    .clickable { onOpenUrl(downloadUrl) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        if (isThis && durationMs > 0L) {
            Slider(
                state = sliderState,
                onValueChange = { next ->
                    sliderState.value = next
                    PlatformAudioPlayer.seekTo((next * durationMs).toLong())
                },
                modifier = Modifier.fillMaxWidth().height(24.dp),
            )
        }

        if (isThis && !playback.error.isNullOrBlank()) {
            Text(
                text = playback.error.orEmpty(),
                color = colors.danger,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatAudioClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}
