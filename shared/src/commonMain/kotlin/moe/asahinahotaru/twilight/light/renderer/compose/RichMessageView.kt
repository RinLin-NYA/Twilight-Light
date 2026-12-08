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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiMessageParser
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiResourceResolver
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.chat_reply_unknown
import twilight_light.shared.generated.resources.chat_spoiler_tap

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RichMessageView(
    rawContent: String,
    serverProfile: ServerProfile,
    lookupReplyMessage: (Long) -> CachedMessageModel?,
    currentUserId: String? = null,
    currentDisplayName: String? = null,
    onMentionClick: ((MessageSegment.Mention) -> Unit)? = null,
    onImageClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val parsed = remember(rawContent) { SekaiMessageParser.parse(rawContent) }
    val colors = LocalTwilightColors.current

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
            val referenced = lookupReplyMessage(reply.timestampMs)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.sidebarBg)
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
                -> {
                    flushInline()
                    RenderBlockSegment(seg, serverProfile, onImageClick)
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
            )
        }
        is MessageSegment.FormattedText -> {
            var revealed by remember(segment) { mutableStateOf(!segment.spoiler) }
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
) {
    val colors = LocalTwilightColors.current
    when (segment) {
        is MessageSegment.ImageItem -> {
            var revealed by remember(segment) { mutableStateOf(!segment.spoiler) }
            val url = remember(serverProfile, segment) {
                SekaiResourceResolver.resolveImageUrl(serverProfile, segment.uuid)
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
                    model = url,
                    contentDescription = segment.alt ?: segment.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.elevatedBg)
                        .clickable { onImageClick(url) },
                )
            }
        }
        is MessageSegment.FileItem -> {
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
        is MessageSegment.EmbedCard -> {
            val stripeColor = parseHexColor(segment.colorHex) ?: colors.accent
            Row(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.elevatedBg),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 72.dp)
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
                if (header.isNotBlank()) {
                    Text(
                        text = header,
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Text(
                    text = segment.code,
                    color = colors.textPrimary,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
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
