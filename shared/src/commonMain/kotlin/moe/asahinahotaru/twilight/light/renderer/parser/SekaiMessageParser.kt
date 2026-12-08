/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.renderer.parser

import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.crypto.EncodingUtils
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogRegistry
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.ast.ParsedMessage

/**
 * Parses Nightcord messages combining SEKAI v2 tokens, Markdown formatting, and legacy v1 stickers.
 */
object SekaiMessageParser {
    private const val OPEN_PREFIX = "<\$SEKAI:"
    private const val CLOSE_LINE = "<&SEKAI>"

    private val TYPE_REGEX = Regex("^[A-Za-z][A-Za-z0-9-]*$")
    private val NUMERIC_STAMP_REGEX = Regex("^stamp[_-]?\\d+$", RegexOption.IGNORE_CASE)
    private val FENCED_CODE_REGEX = Regex("```([A-Za-z0-9_+.#-]*)\\n([\\s\\S]*?)```")
    private val INLINE_REGEX = Regex(
        pattern = """(\*\*([^*]+)\*\*)|(~~([^~]+)~~)|(\|\|([^|\n]+)\|\|)|(`([^`\n]+)`)|(\[([^\]]+)\]\((https?://[^\s)]+)\))|(\*([^*\n]+)\*)|(\[([^\]\n]+)\])|(https?://[^\s<>()\[\]]+)|(:([A-Za-z0-9_+\-\u4E00-\u9FFF]+):)""",
    )

    fun parse(raw: String): ParsedMessage {
        if (raw.isEmpty()) return ParsedMessage(emptyList())

        val segments = mutableListOf<MessageSegment>()
        var cursor = 0

        while (cursor < raw.length) {
            val nextSekai = raw.indexOf(OPEN_PREFIX, startIndex = cursor)
            if (nextSekai < 0) {
                parseMarkdownAndLegacy(raw.substring(cursor), segments)
                break
            }

            if (nextSekai > cursor) {
                parseMarkdownAndLegacy(raw.substring(cursor, nextSekai), segments)
            }

            val parsedToken = tryParseSekaiToken(raw, nextSekai)
            if (parsedToken != null) {
                segments.add(parsedToken.segment)
                cursor = parsedToken.endIndex
                if (parsedToken.segment is MessageSegment.ReplyRef && cursor < raw.length && raw[cursor] == ' ') {
                    cursor++
                }
            } else {
                // Malformed token: emit literal prefix and advance to avoid infinite loop.
                segments.add(MessageSegment.PlainText(OPEN_PREFIX))
                cursor = nextSekai + OPEN_PREFIX.length
            }
        }

        // Apply §4.3 standalone stamp rule when message only contains a single stamp + whitespace.
        val meaningful = segments.filterNot { it is MessageSegment.PlainText && it.text.isBlank() }
        if (meaningful.size == 1 && meaningful.first() is MessageSegment.Stamp) {
            val stamp = meaningful.first() as MessageSegment.Stamp
            return ParsedMessage(listOf(stamp.copy(standalone = true)))
        }

        return ParsedMessage(segments)
    }

    private data class TokenMatch(val segment: MessageSegment, val endIndex: Int)

    private fun tryParseSekaiToken(raw: String, startIndex: Int): TokenMatch? {
        val afterPrefix = startIndex + OPEN_PREFIX.length
        val firstColon = raw.indexOf(':', afterPrefix)
        if (firstColon < 0) return null

        val type = raw.substring(afterPrefix, firstColon)
        if (!TYPE_REGEX.matches(type)) return null

        val closeAngle = raw.indexOf('>', firstColon + 1)
        if (closeAngle < 0) return null

        val headerRemainder = raw.substring(firstColon + 1, closeAngle)
        val secondColonInHeader = headerRemainder.indexOf(':')

        val isMultiLine = secondColonInHeader < 0 &&
            closeAngle + 1 < raw.length &&
            raw[closeAngle + 1] == '\n'

        if (isMultiLine) {
            val bodyStart = closeAngle + 2
            val closeMatch = findClosingLine(raw, bodyStart) ?: return null
            val descriptions = parseDescriptions(headerRemainder)
            val rawPayload = raw.substring(bodyStart, closeMatch.bodyEnd)
            val segment = buildSekaiSegment(
                type = type,
                descriptions = descriptions,
                rawPayload = rawPayload,
                rawToken = raw.substring(startIndex, closeMatch.nextIndex),
            )
            return TokenMatch(segment, closeMatch.nextIndex)
        }

        if (secondColonInHeader < 0) return null
        val descStr = headerRemainder.substring(0, secondColonInHeader)
        val rawPayload = headerRemainder.substring(secondColonInHeader + 1)
        val descriptions = parseDescriptions(descStr)
        val segment = buildSekaiSegment(
            type = type,
            descriptions = descriptions,
            rawPayload = rawPayload,
            rawToken = raw.substring(startIndex, closeAngle + 1),
        )
        return TokenMatch(segment, closeAngle + 1)
    }

    private data class ClosingLineMatch(val bodyEnd: Int, val nextIndex: Int)

    private fun findClosingLine(raw: String, fromIndex: Int): ClosingLineMatch? {
        var lineStart = fromIndex
        while (lineStart <= raw.length) {
            val nl = raw.indexOf('\n', lineStart)
            val lineEnd = if (nl < 0) raw.length else nl
            val line = raw.substring(lineStart, lineEnd)
            if (line.trim() == CLOSE_LINE) {
                val bodyEnd = if (lineStart > fromIndex && raw[lineStart - 1] == '\n') {
                    lineStart - 1
                } else {
                    lineStart
                }
                val nextIndex = if (nl < 0) raw.length else nl + 1
                return ClosingLineMatch(bodyEnd, nextIndex)
            }
            if (nl < 0) break
            lineStart = nl + 1
        }
        return null
    }

    private fun parseDescriptions(rawDesc: String): Map<String, String> {
        if (rawDesc.isBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (pair in rawDesc.split(';')) {
            if (pair.isBlank()) continue
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val key = pair.substring(0, eq).trim()
            val value = EncodingUtils.percentDecode(pair.substring(eq + 1))
            map[key] = value
        }
        return map
    }

    private fun buildSekaiSegment(
        type: String,
        descriptions: Map<String, String>,
        rawPayload: String,
        rawToken: String,
    ): MessageSegment {
        val payload = if (descriptions["enc"].equals("base64", ignoreCase = true)) {
            EncodingUtils.decodeBase64ToString(rawPayload) ?: rawPayload
        } else {
            rawPayload
        }

        return when (type) {
            "Format" -> MessageSegment.FormattedText(
                text = payload,
                colorHex = descriptions["color"]?.removePrefix("#")?.takeIf { it.isNotBlank() },
                spoiler = descriptions["spoiler"].equals("true", ignoreCase = true),
                preserveColor = descriptions["preserve"].equals("true", ignoreCase = true),
            )
            "Stamp" -> MessageSegment.Stamp(
                code = payload.trim(),
                custom = descriptions["custom"].equals("true", ignoreCase = true),
            )
            "Image" -> MessageSegment.ImageItem(
                uuid = payload.trim(),
                width = descriptions["w"]?.toIntOrNull(),
                height = descriptions["h"]?.toIntOrNull(),
                name = descriptions["name"] ?: "image",
                alt = descriptions["alt"],
                spoiler = descriptions["spoiler"].equals("true", ignoreCase = true),
            )
            "Files" -> MessageSegment.FileItem(
                uuid = payload.trim(),
                mimeType = descriptions["type"] ?: "application/octet-stream",
                name = descriptions["name"] ?: "file",
                sizeKb = descriptions["size"]?.toDoubleOrNull(),
                title = descriptions["title"],
                artist = descriptions["artist"],
                album = descriptions["album"],
                durationSec = descriptions["duration"]?.toDoubleOrNull(),
            )
            "Reply" -> {
                val id = payload.trim().toLongOrNull()
                val isSeq = descriptions["ref"].equals("seq", ignoreCase = true)
                if (id != null) MessageSegment.ReplyRef(id, isSeq = isSeq) else MessageSegment.UnknownToken(type, rawToken)
            }
            "Embed" -> MessageSegment.EmbedCard(
                url = payload.trim(),
                title = descriptions["title"],
                description = descriptions["desc"],
                domain = descriptions["domain"],
                thumb = descriptions["thumb"],
                colorHex = descriptions["color"]?.removePrefix("#"),
            )
            "Mention" -> MessageSegment.Mention(
                mentionType = descriptions["type"] ?: "user",
                payload = payload.trim(),
                display = descriptions["display"],
            )
            "Code" -> MessageSegment.CodeBlock(
                code = payload,
                language = descriptions["lang"] ?: "plain",
                fileName = descriptions["name"],
                highlightLines = descriptions["lines"],
                collapsed = descriptions["collapse"].equals("true", ignoreCase = true),
            )
            else -> MessageSegment.UnknownToken(type, rawToken)
        }
    }

    private fun parseMarkdownAndLegacy(text: String, out: MutableList<MessageSegment>) {
        if (text.isEmpty()) return
        var lastIndex = 0
        for (match in FENCED_CODE_REGEX.findAll(text)) {
            if (match.range.first > lastIndex) {
                parseBlocksAndInline(text.substring(lastIndex, match.range.first), out)
            }
            val lang = match.groupValues[1].ifBlank { "plain" }
            val code = match.groupValues[2].trimEnd('\n')
            out.add(MessageSegment.CodeBlock(code = code, language = lang))
            lastIndex = match.range.last + 1
        }
        if (lastIndex < text.length) {
            parseBlocksAndInline(text.substring(lastIndex), out)
        }
    }

    private fun parseBlocksAndInline(text: String, out: MutableList<MessageSegment>) {
        if (!text.contains('>')) {
            parseInline(text, out)
            return
        }
        val lines = text.split('\n')
        val normalBuf = StringBuilder()
        val quoteBuf = StringBuilder()

        fun flushNormal() {
            if (normalBuf.isNotEmpty()) {
                parseInline(normalBuf.toString(), out)
                normalBuf.clear()
            }
        }

        fun flushQuote() {
            if (quoteBuf.isNotEmpty()) {
                out.add(MessageSegment.Blockquote(quoteBuf.toString()))
                quoteBuf.clear()
            }
        }

        for (line in lines) {
            val isQuoteLine = line.startsWith("> ") || line == ">"
            if (isQuoteLine) {
                flushNormal()
                if (quoteBuf.isNotEmpty()) quoteBuf.append('\n')
                quoteBuf.append(if (line.startsWith("> ")) line.substring(2) else "")
            } else {
                flushQuote()
                if (normalBuf.isNotEmpty()) normalBuf.append('\n')
                normalBuf.append(line)
            }
        }
        flushQuote()
        flushNormal()
    }

    private fun parseInline(text: String, out: MutableList<MessageSegment>) {
        var lastIndex = 0
        for (match in INLINE_REGEX.findAll(text)) {
            if (match.range.first > lastIndex) {
                out.add(MessageSegment.PlainText(text.substring(lastIndex, match.range.first)))
            }
            when {
                match.groups[2] != null -> out.add(MessageSegment.Bold(match.groupValues[2]))
                match.groups[4] != null -> out.add(MessageSegment.Strikethrough(match.groupValues[4]))
                match.groups[6] != null -> out.add(
                    MessageSegment.FormattedText(text = match.groupValues[6], spoiler = true),
                )
                match.groups[8] != null -> out.add(MessageSegment.InlineCode(match.groupValues[8]))
                match.groups[10] != null -> out.add(
                    MessageSegment.Link(label = match.groupValues[10], url = match.groupValues[11]),
                )
                match.groups[13] != null -> out.add(MessageSegment.Italic(match.groupValues[13]))
                match.groups[15] != null -> {
                    val inner = match.groupValues[15]
                    val v1 = tryParseSekaiV1Bracket(inner)
                    when {
                        v1 != null -> out.add(v1)
                        isLikelyLegacySticker(inner) -> out.add(MessageSegment.Stamp(code = inner, custom = false))
                        else -> out.add(MessageSegment.PlainText(match.value))
                    }
                }
                match.groups[16] != null -> {
                    val url = match.groupValues[16]
                    out.add(MessageSegment.Link(label = url, url = url))
                }
                match.groups[18] != null -> {
                    val shortcode = match.groupValues[18]
                    val emoji = EmojiCatalogRegistry.current.resolve(shortcode)
                    if (emoji != null) {
                        out.add(
                            MessageSegment.Emoji(
                                shortcode = emoji.shortcode,
                                url = emoji.url,
                                unicode = emoji.unicode,
                            ),
                        )
                    } else {
                        out.add(MessageSegment.PlainText(match.value))
                    }
                }
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < text.length) {
            out.add(MessageSegment.PlainText(text.substring(lastIndex)))
        }
    }

    private fun tryParseSekaiV1Bracket(inner: String): MessageSegment? {
        val colon = inner.indexOf(':')
        if (colon <= 0 || colon >= inner.lastIndex) return null
        val kind = inner.substring(0, colon).trim().lowercase()
        val data = inner.substring(colon + 1)
        val parts = data.split('|')
        return when (kind) {
            "stamp" -> {
                val id = parts.first().trim()
                if (id.isNotEmpty() && id.all { it.isDigit() }) {
                    MessageSegment.Stamp(code = "stamp$id", custom = false)
                } else {
                    null
                }
            }
            "img", "sticker" -> {
                val url = parts.first().trim().takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: return null
                MessageSegment.ImageItem(
                    uuid = url,
                    name = if (kind == "sticker") "sticker" else "image",
                    alt = parts.getOrNull(1)?.takeIf { it.isNotBlank() },
                    directUrl = url,
                )
            }
            "file" -> {
                val url = parts.first().trim().takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: return null
                val name = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "file"
                val sizeKb = parts.getOrNull(2)?.toDoubleOrNull()
                MessageSegment.FileItem(
                    uuid = url,
                    mimeType = "application/octet-stream",
                    name = name,
                    sizeKb = sizeKb,
                    directUrl = url,
                )
            }
            "audio" -> {
                val url = parts.first().trim().takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: return null
                MessageSegment.FileItem(
                    uuid = url,
                    mimeType = "audio/mpeg",
                    name = "Audio",
                    durationSec = parts.getOrNull(1)?.toDoubleOrNull(),
                    directUrl = url,
                )
            }
            "music" -> {
                val url = parts.first().trim().takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: return null
                val title = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Music"
                val artist = parts.getOrNull(2)?.takeIf { it.isNotBlank() }
                val dur = parts.getOrNull(3)?.toDoubleOrNull()
                MessageSegment.FileItem(
                    uuid = url,
                    mimeType = "audio/mpeg",
                    name = title,
                    title = title,
                    artist = artist,
                    durationSec = dur,
                    directUrl = url,
                )
            }
            "link" -> {
                val url = parts.first().trim().takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: return null
                MessageSegment.EmbedCard(
                    url = url,
                    title = parts.getOrNull(1)?.takeIf { it.isNotBlank() },
                    description = parts.getOrNull(2)?.takeIf { it.isNotBlank() },
                )
            }
            "color", "truecolor" -> {
                if (parts.size < 2) return null
                val hex = parts[0].trim().removePrefix("#")
                val body = parts.drop(1).joinToString("|")
                MessageSegment.FormattedText(
                    text = body,
                    colorHex = hex.takeIf { it.isNotBlank() },
                    preserveColor = kind == "truecolor",
                )
            }
            "re" -> {
                val ts = parts.first().trim().toLongOrNull() ?: return null
                MessageSegment.ReplyRef(timestampMs = ts)
            }
            "code" -> {
                val lang = if (parts.size >= 2) parts[0].trim().ifBlank { "plain" } else "plain"
                val code = if (parts.size >= 2) parts.drop(1).joinToString("|") else data
                MessageSegment.CodeBlock(code = code, language = lang)
            }
            else -> null
        }
    }

    private fun isLikelyLegacySticker(code: String): Boolean {
        if (NUMERIC_STAMP_REGEX.matches(code)) return true
        val underscore = code.indexOf('_')
        if (underscore <= 0 || underscore >= code.lastIndex) return false
        val category = code.substring(0, underscore)
        return category.all { it.isLetterOrDigit() || it == '-' }
    }
}

object SekaiResourceResolver {
    private const val DEFAULT_MEDIA = "https://r2.nightcord.de5.net"
    private const val DEFAULT_STICKER = "https://sticker.nightcord.de5.net"
    private val NUMERIC_STAMP_REGEX = Regex("^stamp[_-]?(\\d+)$", RegexOption.IGNORE_CASE)
    private val DIGITS_ONLY_REGEX = Regex("^\\d+$")

    fun resolveImageUrl(server: ServerProfile, uuid: String, previewWidth: Int? = null): String {
        val base = (server.mediaBaseUrl ?: DEFAULT_MEDIA).trimEnd('/')
        val url = "$base/images/${EncodingUtils.urlEncodePathSegment(uuid)}"
        return if (previewWidth != null && previewWidth > 0) "$url?preview=1&w=$previewWidth" else url
    }

    fun resolveFileUrl(server: ServerProfile, uuid: String): String {
        val base = (server.mediaBaseUrl ?: DEFAULT_MEDIA).trimEnd('/')
        return "$base/files/${EncodingUtils.urlEncodePathSegment(uuid)}"
    }

    fun resolveStampUrl(server: ServerProfile, code: String, custom: Boolean): String {
        val trimmed = code.trim()
        if (custom) {
            val base = (server.mediaBaseUrl ?: DEFAULT_MEDIA).trimEnd('/')
            return "$base/stickers/${EncodingUtils.urlEncodePathSegment(trimmed)}"
        }
        val stickerRoot = (server.stickerBaseUrl ?: DEFAULT_STICKER).trimEnd('/') + "/stickers"
        val numericMatch = NUMERIC_STAMP_REGEX.matchEntire(trimmed)
        if (numericMatch != null) {
            return "$stickerRoot/stamp${numericMatch.groupValues[1]}.png"
        }
        if (DIGITS_ONLY_REGEX.matches(trimmed)) {
            return "$stickerRoot/stamp$trimmed.png"
        }
        val underscore = trimmed.indexOf('_')
        return if (underscore > 0 && underscore < trimmed.lastIndex) {
            val category = trimmed.substring(0, underscore).lowercase()
            val label = trimmed.substring(underscore + 1)
            "$stickerRoot/${EncodingUtils.urlEncodePathSegment(category)}/${EncodingUtils.urlEncodePathSegment(label)}.png"
        } else {
            "$stickerRoot/${EncodingUtils.urlEncodePathSegment(trimmed.lowercase())}.png"
        }
    }
}
