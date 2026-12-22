/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.chatroom

enum class SpoilerIssue {
    UNCLOSED,
    MULTILINE,
}

data class PrepareSendResult(
    val text: String,
    val spoilerIssue: SpoilerIssue? = null,
    val emptyAfterCleanup: Boolean = false,
)

/**
 * Faithful port of Nightcord's `MessageCommands` send-side composer safeguards and
 * SEKAI v2 syntax auto-repair (code-span protection, full-width IME normalization,
 * single-colon shorthand repair, Embed URL missing-colon repair, multi-line closer repair,
 * empty `[]` cleanup, and unclosed/multiline `||` spoiler detection).
 */
object SekaiComposerRepair {
    private const val DEFAULT_TYPE_SOURCE = "[A-Za-z][A-Za-z0-9-]*"
    private val KNOWN_V2_TYPES = setOf("format", "image", "stamp", "files", "reply", "embed", "mention", "code")
    private val NO_SPACE_PAYLOAD_TYPES = setOf("reply", "stamp", "image", "files", "embed", "mention")

    private val UUID_REGEX = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE)
    private val UUID_PREFIX_REGEX = Regex("^[0-9a-f]{8}-[0-9a-f-]*$", RegexOption.IGNORE_CASE)
    private val OPENER_REGEX = Regex("""[<＜]\s*[$＄￥]\s*SEKAI\s*[:：]""", RegexOption.IGNORE_CASE)
    private val CLOSER_LINE_TYPO_REGEX = Regex("""^[ \t]*[<＜](?:&\s*sekai|/\s*\$?\s*sekai)[>＞][ \t]*$""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
    private val TYPE_REGEX = Regex("""^\s*($DEFAULT_TYPE_SOURCE)\s*([:：])""")
    private val CLOSE_LINE_REGEX = Regex("""^[ \t]*<&SEKAI>[ \t]*(?:\r?\n|$)""", RegexOption.MULTILINE)
    private val DESC_KEY_EQ_REGEX = Regex("""^[A-Za-z][A-Za-z0-9_-]*\s*[=＝]""")
    private val BASE64_DESC_REGEX = Regex("""(?:^|;)enc=base64(?:;|$)""", RegexOption.IGNORE_CASE)
    private val BASE64_PAYLOAD_REGEX = Regex("""^[A-Za-z0-9+/]+={0,2}$""")
    private val DIGITS_REGEX = Regex("""^\d+$""")
    private val URL_REGEX = Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE)
    private val EMBED_URL_REGEX = Regex("""^https?://[^\s/$.?#]\S*$""", RegexOption.IGNORE_CASE)
    private val RELATIVE_PATH_REGEX = Regex("""^[\w-]+(?:/[\w.-]+)+$""")
    private val WHITESPACE_REGEX = Regex("""\s""")

    private val FENCED_CODE_REGEX = Regex("""```[\s\S]*?(?:```|$)""")
    private val INLINE_CODE_REGEX = Regex("""`[^`\n]+`""")
    private val MULTILINE_SEKAI_REGEX = Regex("<\\\$SEKAI:$DEFAULT_TYPE_SOURCE:[^\\n>]*>\\r?\\n[\\s\\S]*?^<&SEKAI>\\s*$", RegexOption.MULTILINE)
    private val SINGLELINE_SEKAI_REGEX = Regex("<\\\$SEKAI:$DEFAULT_TYPE_SOURCE:[^>\\n]*>")
    private val V1_BRACKET_REGEX = Regex("""\[[A-Za-z0-9_]+:[^\]\n]+]""")
    private val INLINE_URL_REGEX = Regex("""https?://[^\s<>]+""")

    private val STAMP_UNDERSCORE_REGEX = Regex("""\[stamp_(\d+)]""", RegexOption.IGNORE_CASE)
    private val STAMP_COMPACT_REGEX = Regex("""\[stamp(\d+)]""", RegexOption.IGNORE_CASE)

    private class ProtectedText(
        val text: String,
        private val prefix: String,
        private val placeholders: List<String>,
    ) {
        fun restore(value: String): String {
            var out = value
            for (i in placeholders.indices.reversed()) {
                out = out.replace("$prefix${i}__", placeholders[i])
            }
            return out
        }
    }

    private fun protect(text: String, patterns: List<Regex>): ProtectedText {
        val placeholders = mutableListOf<String>()
        var prefix = "__NC_SAFE_"
        while (text.contains(prefix)) prefix = "_$prefix"
        var protectedText = text
        for (pattern in patterns) {
            protectedText = pattern.replace(protectedText) { match ->
                val idx = placeholders.size
                placeholders += match.value
                "$prefix${idx}__"
            }
        }
        return ProtectedText(protectedText, prefix, placeholders)
    }

    private fun normalizeDesc(rawDesc: String): String {
        val normalized = rawDesc.replace('；', ';').replace('＝', '=')
        if (normalized.isBlank()) return ""
        return normalized.split(';')
            .mapNotNull { part ->
                val trimmed = part.trim()
                if (trimmed.isEmpty()) return@mapNotNull null
                val eq = trimmed.indexOf('=')
                if (eq < 0) trimmed else "${trimmed.substring(0, eq).trim()}=${trimmed.substring(eq + 1).trim()}"
            }
            .joinToString(";")
    }

    private fun validUnclosedPayload(typeLower: String, desc: String, payload: String): Boolean {
        if (payload.isEmpty() || payload.any { it == '\r' || it == '\n' || it == '>' }) return false
        if (BASE64_DESC_REGEX.containsMatchIn(desc)) {
            return payload.length % 4 == 0 && BASE64_PAYLOAD_REGEX.matches(payload)
        }
        return when (typeLower) {
            "reply" -> DIGITS_REGEX.matches(payload)
            "stamp" -> !WHITESPACE_REGEX.containsMatchIn(payload) &&
                (!UUID_PREFIX_REGEX.matches(payload) || UUID_REGEX.matches(payload))
            "image", "files" -> {
                if (WHITESPACE_REGEX.containsMatchIn(payload)) {
                    false
                } else if (UUID_PREFIX_REGEX.matches(payload)) {
                    UUID_REGEX.matches(payload)
                } else {
                    URL_REGEX.matches(payload) || RELATIVE_PATH_REGEX.matches(payload)
                }
            }
            "embed" -> EMBED_URL_REGEX.matches(payload)
            "mention" -> !WHITESPACE_REGEX.containsMatchIn(payload)
            "format", "code" -> payload.trim().isNotEmpty()
            else -> false
        }
    }

    private fun splitSingleLineBody(typeLower: String, isKnown: Boolean, body: String): Pair<String, String>? {
        val sepIdx = body.indexOfFirst { it == ':' || it == '：' }
        if (sepIdx < 0) {
            val trimmed = body.trim()
            if (!isKnown || trimmed.isEmpty() || DESC_KEY_EQ_REGEX.containsMatchIn(trimmed)) return null
            return "" to body
        }
        val rawDesc = body.substring(0, sepIdx)
        val rawPayload = body.substring(sepIdx + 1)
        if (isKnown && (rawDesc.trim().equals("http", ignoreCase = true) || rawDesc.trim().equals("https", ignoreCase = true)) &&
            rawPayload.startsWith("//")
        ) {
            return "" to "${rawDesc.trim()}:$rawPayload"
        }
        return normalizeDesc(rawDesc) to rawPayload
    }

    private fun repairV2Scan(text: String): String {
        if (!OPENER_REGEX.containsMatchIn(text)) return text
        val source = CLOSER_LINE_TYPO_REGEX.replace(text, "<&SEKAI>")

        val out = StringBuilder(source.length)
        var cursor = 0
        while (cursor < source.length) {
            val match = OPENER_REGEX.find(source, startIndex = cursor)
            if (match == null) {
                out.append(source, cursor, source.length)
                break
            }
            val start = match.range.first
            val afterOpener = match.range.last + 1
            if (start > cursor) out.append(source, cursor, start)

            val typeMatch = TYPE_REGEX.find(source.substring(afterOpener))
            if (typeMatch == null) {
                out.append(match.value)
                cursor = afterOpener
                continue
            }

            val rawType = typeMatch.groupValues[1]
            val typeLower = rawType.lowercase()
            val isKnown = typeLower in KNOWN_V2_TYPES
            val bodyStart = afterOpener + typeMatch.value.length

            val nl = source.indexOf('\n', startIndex = bodyStart)
            val lineEnd = if (nl < 0) source.length else nl
            val rawLine = source.substring(bodyStart, lineEnd)
            val crTrimmed = if (rawLine.endsWith('\r')) rawLine.dropLast(1) else rawLine

            val closeIdx = crTrimmed.indexOfFirst { it == '>' || it == '＞' }
            if (closeIdx >= 0) {
                val beforeClose = crTrimmed.substring(0, closeIdx)
                val afterClose = crTrimmed.substring(closeIdx + 1)
                val hasColon = beforeClose.any { it == ':' || it == '：' }

                if (!hasColon && afterClose.trim().isEmpty() && lineEnd < source.length) {
                    val rest = source.substring(lineEnd + 1)
                    val closeLineMatch = CLOSE_LINE_REGEX.find(rest)
                    val normDesc = normalizeDesc(beforeClose)
                    if (closeLineMatch != null) {
                        val blockEnd = lineEnd + 1 + closeLineMatch.range.last + 1
                        val body = source.substring(lineEnd, blockEnd)
                        out.append("<\$SEKAI:").append(rawType).append(':').append(normDesc).append('>').append(body)
                        cursor = blockEnd
                        continue
                    }
                    if ((typeLower == "code" || typeLower == "format") && rest.trim().isNotEmpty() && !OPENER_REGEX.containsMatchIn(rest)) {
                        val newline = if (rawLine.endsWith('\r')) "\r\n" else "\n"
                        val body = source.substring(lineEnd)
                        out.append("<\$SEKAI:").append(rawType).append(':').append(normDesc).append('>').append(body)
                        if (!body.endsWith('\n')) out.append(newline)
                        out.append("<&SEKAI>")
                        cursor = source.length
                        continue
                    }
                }

                val split = splitSingleLineBody(typeLower, isKnown, beforeClose)
                if (split != null) {
                    out.append("<\$SEKAI:").append(rawType).append(':').append(split.first).append(':').append(split.second).append('>')
                    cursor = bodyStart + closeIdx + 1
                    continue
                }

                out.append(match.value)
                cursor = afterOpener
                continue
            }

            if (isKnown) {
                val split = splitSingleLineBody(typeLower, isKnown, crTrimmed)
                if (split != null) {
                    var payload = split.second
                    var trailing = ""
                    if (typeLower in NO_SPACE_PAYLOAD_TYPES) {
                        val spaceIdx = WHITESPACE_REGEX.find(payload)?.range?.first ?: -1
                        if (spaceIdx >= 0) {
                            trailing = payload.substring(spaceIdx)
                            payload = payload.substring(0, spaceIdx)
                        }
                    }
                    if (validUnclosedPayload(typeLower, split.first, payload)) {
                        out.append("<\$SEKAI:").append(rawType).append(':').append(split.first).append(':').append(payload).append('>').append(trailing)
                        cursor = bodyStart + crTrimmed.length
                        continue
                    }
                }
            }

            out.append(match.value)
            cursor = afterOpener
        }
        return out.toString()
    }

    /**
     * Repairs high-certainty SEKAI v2 syntax mistakes while preserving fenced and inline code spans verbatim.
     */
    fun repairSekaiV2(text: String): String {
        if (!OPENER_REGEX.containsMatchIn(text)) return text
        val protected = protect(text, listOf(FENCED_CODE_REGEX, INLINE_CODE_REGEX))
        return protected.restore(repairV2Scan(protected.text))
    }

    /**
     * Removes empty `[]` pairs outside code spans, SEKAI v2 tokens, and URLs.
     */
    fun stripEmptyBrackets(text: String): String {
        if (!text.contains("[]")) return text
        val protected = protect(
            text,
            listOf(FENCED_CODE_REGEX, INLINE_CODE_REGEX, MULTILINE_SEKAI_REGEX, SINGLELINE_SEKAI_REGEX, INLINE_URL_REGEX),
        )
        var cleaned = protected.text
        while (cleaned.contains("[]")) {
            cleaned = cleaned.replace(" [] ", " ").replace("[]", "")
        }
        return protected.restore(cleaned)
    }

    /**
     * Detects unclosed or cross-line `||` spoiler delimiters outside code spans, SEKAI tokens, and URLs.
     */
    fun unclosedSpoiler(text: String): SpoilerIssue? {
        if (!text.contains("||")) return null
        val stripped = text
            .replace(FENCED_CODE_REGEX, " ")
            .replace(INLINE_CODE_REGEX, " ")
            .replace(MULTILINE_SEKAI_REGEX, " ")
            .replace(SINGLELINE_SEKAI_REGEX, " ")
            .replace(V1_BRACKET_REGEX, " ")
            .replace(INLINE_URL_REGEX, " ")

        var oddLines = 0
        var totalMarkers = 0
        for (line in stripped.split(Regex("""\r?\n"""))) {
            val count = Regex("""\|\|""").findAll(line).count()
            totalMarkers += count
            if (count % 2 == 1) oddLines++
        }
        if (oddLines == 0) return null
        return if (totalMarkers % 2 == 0) SpoilerIssue.MULTILINE else SpoilerIssue.UNCLOSED
    }

    fun normalizeStampShorthand(text: String): String {
        if (!text.contains("[stamp", ignoreCase = true)) return text
        val protected = protect(text, listOf(FENCED_CODE_REGEX, INLINE_CODE_REGEX))
        val replaced = STAMP_COMPACT_REGEX.replace(
            STAMP_UNDERSCORE_REGEX.replace(protected.text, "[stamp:$1]"),
            "[stamp:$1]",
        )
        return protected.restore(replaced)
    }

    fun prepareForSend(input: String, plain: Boolean = false): PrepareSendResult {
        val raw = input.trim()
        if (raw.isEmpty()) return PrepareSendResult(text = "")
        if (plain) return PrepareSendResult(text = raw)
        var message = repairSekaiV2(raw)
        message = stripEmptyBrackets(message).trim()
        if (message.isEmpty()) return PrepareSendResult(text = "", emptyAfterCleanup = true)
        val spoilerIssue = unclosedSpoiler(message)
        if (spoilerIssue != null) {
            return PrepareSendResult(text = message, spoilerIssue = spoilerIssue)
        }
        message = normalizeStampShorthand(message)
        return PrepareSendResult(text = message)
    }
}
