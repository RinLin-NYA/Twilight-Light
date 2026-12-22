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

import kotlinx.serialization.Serializable
import moe.asahinahotaru.twilight.light.core.crypto.EncodingUtils
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState

data class LockedToken(
    val raw: String,
    val type: String,
    val name: String,
    val id: String? = null,
)

data class MessageLayout(
    val parts: List<String>,
    val locks: List<LockedToken>,
    val prefix: String,
    val isAi: Boolean,
)

sealed interface EditValidationResult {
    data class Valid(val text: String) : EditValidationResult
    data class Invalid(val code: String) : EditValidationResult
}

@Serializable
data class MessageVersionEntry(
    val version: Int,
    val text: String,
    val timestamp: Long,
)

/**
 * Deterministic client-side mirror of Nightcord's `MessagePolicy` for message editing,
 * recall time-windows, immutable locked token preservation, and monotonic revision merging.
 */
object MessageRevisionPolicy {
    const val EDIT_MS: Long = 15L * 60_000L
    const val RECALL_MS: Long = 5L * 60_000L
    const val EDIT_LIMIT: Int = 5
    const val MAX_LENGTH: Int = MAX_CHAT_MESSAGE_UTF16

    private const val OPEN_PREFIX = "<\$SEKAI:"
    private const val CLOSE_LINE = "<&SEKAI>"

    private val TYPE_REGEX = Regex("^[A-Za-z][A-Za-z0-9-]*$")
    private val PREFIX_REGEX = Regex("""^\[(?:角色:[^\[\]\r\n]+|Nako|Asagi|Miku|汤川唯)]""")
    private val AI_COMMAND_REGEX = Regex("""^/(?:nako|asagi|miku|yui)(?:\s|$)""", RegexOption.IGNORE_CASE)
    private val CODE_AND_URL_REGEX = Regex("""```[\s\S]*?(?:```|$)|`[^`\n]*`|https?://[^\s<>]+""")
    private val AI_MENTION_REGEX = Regex("""(?:^|[\s\p{P}\p{S}])@(?:Nako|Asagi|Miku|汤川唯)(?![\p{L}\p{N}_-])""", RegexOption.IGNORE_CASE)
    private val PROSE_MENTION_REGEX = Regex("""(?:^|[\s\p{P}\p{S}])@([\p{L}\p{N}_-]+)""")
    private val LEGACY_STICKER_REGEX = Regex("""\[(?:stamp\d+|[a-z0-9]+_[^\]\n]+)]""", RegexOption.IGNORE_CASE)
    private val V1_TOKEN_REGEX = Regex("""\[([a-zA-Z]+):([^\]\n]+)]""")
    private val CLEAR_COMMAND_REGEX = Regex("""^/clear$""", RegexOption.IGNORE_CASE)

    private val LOCKED_TYPES = setOf(
        "reply", "re", "stamp", "sticker", "img", "image", "file", "files", "audio", "music", "embed",
    )

    private val KNOWN_V1_TYPES = setOf(
        "reply", "re", "stamp", "sticker", "img", "image", "file", "files", "audio", "music", "embed",
        "link", "color", "truecolor", "code",
    )

    private sealed interface PolicyToken {
        val raw: String
        data class Text(override val raw: String) : PolicyToken
        data class Sekai(
            override val raw: String,
            val sekaiType: String,
            val desc: Map<String, String>,
            val payload: String,
            val metadata: List<String> = emptyList(),
        ) : PolicyToken
    }

    /**
     * Splits [text] into an optional roleplay/AI [MessageLayout.prefix], immutable [MessageLayout.locks]
     * (replies, stickers, images, files, audio, embeds), editable text gaps [MessageLayout.parts]
     * (`parts.size == locks.size + 1`), and whether the message is AI-bound ([MessageLayout.isAi]).
     */
    fun layout(text: String, plain: Boolean = false): MessageLayout {
        val locks = mutableListOf<LockedToken>()
        val parts = mutableListOf("")
        val prefix = if (plain) "" else PREFIX_REGEX.find(text)?.value.orEmpty()
        val source = text.substring(prefix.length)
        if (plain) {
            return MessageLayout(parts = listOf(source), locks = emptyList(), prefix = "", isAi = false)
        }

        var isAi = (prefix.isNotEmpty() && !prefix.startsWith("[角色:")) ||
            AI_COMMAND_REGEX.containsMatchIn(source)

        for (token in tokenize(source)) {
            when (token) {
                is PolicyToken.Sekai -> {
                    val lower = token.sekaiType.lowercase()
                    if (lower == "mention" && token.desc["type"].equals("ai", ignoreCase = true)) {
                        isAi = true
                    }
                    if (lower in LOCKED_TYPES) {
                        val name = token.desc["name"]?.takeIf { it.isNotBlank() }
                            ?: token.metadata.firstOrNull()?.takeIf { it.isNotBlank() }
                            ?: lower
                        locks += LockedToken(
                            raw = token.raw,
                            type = lower,
                            name = name,
                            id = token.payload.ifBlank { null },
                        )
                        parts += ""
                    } else {
                        parts[parts.lastIndex] += token.raw
                    }
                }
                is PolicyToken.Text -> {
                    val prose = token.raw.replace(CODE_AND_URL_REGEX, "")
                    if (AI_MENTION_REGEX.containsMatchIn(prose)) {
                        isAi = true
                    }
                    var cursor = 0
                    for (m in LEGACY_STICKER_REGEX.findAll(token.raw)) {
                        if (m.range.first > cursor) {
                            parts[parts.lastIndex] += token.raw.substring(cursor, m.range.first)
                        }
                        locks += LockedToken(raw = m.value, type = "sticker", name = "Sticker")
                        parts += ""
                        cursor = m.range.last + 1
                    }
                    if (cursor < token.raw.length) {
                        parts[parts.lastIndex] += token.raw.substring(cursor)
                    }
                }
            }
        }
        return MessageLayout(parts = parts, locks = locks, prefix = prefix, isAi = isAi)
    }

    /**
     * Collects all mention targets (both structured `<$SEKAI:Mention:...>` and prose `@name` outside
     * code blocks and URLs) as a multiset list for anti-new-mention edit enforcement.
     */
    fun targets(text: String): List<String> {
        val out = mutableListOf<String>()
        for (token in tokenize(text)) {
            when (token) {
                is PolicyToken.Sekai -> {
                    if (token.sekaiType.equals("mention", ignoreCase = true)) {
                        out += "token:${token.raw}"
                    }
                }
                is PolicyToken.Text -> {
                    val prose = token.raw.replace(CODE_AND_URL_REGEX, " ")
                    for (m in PROSE_MENTION_REGEX.findAll(prose)) {
                        out += "@${m.groupValues[1].lowercase()}"
                    }
                }
            }
        }
        return out
    }

    /**
     * Validates and reassembles an edited message from editable gap [parts] against [original].
     * Mirrors Nightcord's `MessagePolicy.edit` error codes verbatim.
     */
    fun validateEdit(
        original: String,
        parts: List<String>,
        plain: Boolean = false,
    ): EditValidationResult {
        val base = layout(original, plain)
        if (base.isAi || base.parts.joinToString("").trim().isEmpty()) {
            return EditValidationResult.Invalid("not_editable")
        }
        if (parts.size != base.parts.size) {
            return EditValidationResult.Invalid("invalid_parts")
        }
        if (parts.joinToString("").trim().isEmpty()) {
            return EditValidationResult.Invalid("empty_message")
        }
        val next = buildString {
            append(base.prefix)
            for (i in parts.indices) {
                append(parts[i])
                if (i < base.locks.size) {
                    append(base.locks[i].raw)
                }
            }
        }
        if (next.length > MAX_LENGTH) {
            return EditValidationResult.Invalid("message_too_long")
        }
        val nextLayout = layout(next, plain)
        if (nextLayout.isAi ||
            nextLayout.prefix != base.prefix ||
            nextLayout.locks != base.locks ||
            (!plain && CLEAR_COMMAND_REGEX.matches(next.trim()))
        ) {
            return EditValidationResult.Invalid("invalid_parts")
        }
        if (plain) return EditValidationResult.Valid(next)

        val allowed = targets(original).toMutableList()
        for (target in targets(next)) {
            val idx = allowed.indexOf(target)
            if (idx < 0) return EditValidationResult.Invalid("new_mention")
            allowed.removeAt(idx)
        }
        return EditValidationResult.Valid(next)
    }

    fun canEdit(
        message: CachedMessageModel,
        actorId: String?,
        nowMs: Long,
        plain: Boolean = false,
        roomWritable: Boolean = true,
    ): Boolean {
        if (!roomWritable) return false
        if (actorId.isNullOrBlank() || message.senderId != actorId) return false
        if (message.deliveryState != DeliveryState.SENT) return false
        if (message.recalled || message.unverified) return false
        if (message.version >= EDIT_LIMIT) return false
        if (message.questionId != null) return false
        val originTs = message.questionAt ?: message.createdAtMs
        if (nowMs - originTs >= EDIT_MS) return false
        val body = layout(message.content, plain)
        if (body.isAi || body.parts.joinToString("").trim().isEmpty()) return false
        return true
    }

    fun canRecall(
        message: CachedMessageModel,
        actorId: String?,
        nowMs: Long,
        roomWritable: Boolean = true,
    ): Boolean {
        if (!roomWritable) return false
        if (actorId.isNullOrBlank() || message.senderId != actorId) return false
        if (message.deliveryState != DeliveryState.SENT) return false
        if (message.recalled || message.unverified) return false
        val originTs = message.questionAt ?: message.createdAtMs
        return nowMs - originTs < RECALL_MS
    }

    /**
     * Monotonic reconciliation rule mirroring Nightcord `MessagePolicy.newer`:
     * - `recalled` is irreversible (nothing overwrites a recalled message).
     * - `unverified` is only superseded by `recalled` (prevents stale caches from hiding history gaps).
     * - Otherwise newer if incoming is `recalled`, `unverified`, or has strictly higher `version`.
     */
    fun isNewer(current: CachedMessageModel?, incoming: CachedMessageModel): Boolean {
        if (current == null) return true
        if (current.recalled) return false
        if (current.unverified) return incoming.recalled
        return incoming.recalled || incoming.unverified || incoming.version > current.version
    }

    /**
     * Extracts reply target IDs (timestamps or seqs) referenced via `<$SEKAI:Reply::id>` or `[re:id]`.
     */
    fun extractReplyTargetIds(text: String): List<Long> {
        val ids = linkedSetOf<Long>()
        for (lock in layout(text).locks) {
            if (lock.type == "reply" || lock.type == "re") {
                val id = lock.id?.trim()?.toLongOrNull()
                if (id != null && id > 0L) ids += id
            }
        }
        return ids.toList()
    }

    fun friendlyErrorMessage(code: String?): String = when (code) {
        "not_editable" -> "This message cannot be edited."
        "invalid_parts" -> "Edit violates locked attachments or message structure."
        "empty_message" -> "Message cannot be empty."
        "message_too_long" -> "Edited message exceeds 256 characters."
        "new_mention" -> "Adding new @mentions during edit is not allowed."
        "not_sender" -> "You can only edit or recall your own messages."
        "message_recalled" -> "This message has already been recalled."
        "version_conflict" -> "Message was updated elsewhere; please retry."
        "operation_expired" -> "The time window for this action has expired."
        "edit_limit" -> "Maximum edit limit ($EDIT_LIMIT) reached."
        "history_unavailable" -> "Edit history is unavailable."
        "room_archived" -> "This room is archived."
        "room_capacity", "conversation_full" -> "Storage capacity is full."
        "rate_limited" -> "Too many requests — please wait a moment."
        else -> code ?: "Operation failed."
    }

    private fun tokenize(source: String): List<PolicyToken> {
        if (source.isEmpty()) return emptyList()
        val tokens = mutableListOf<PolicyToken>()
        var cursor = 0
        while (cursor < source.length) {
            val nextV2 = source.indexOf(OPEN_PREFIX, startIndex = cursor)
            if (nextV2 < 0) {
                tokenizeV1(source.substring(cursor), tokens)
                break
            }
            if (nextV2 > cursor) {
                tokenizeV1(source.substring(cursor, nextV2), tokens)
            }
            val v2 = tryParseV2(source, nextV2)
            if (v2 != null) {
                tokens += v2.first
                cursor = v2.second
            } else {
                tokens += PolicyToken.Text(OPEN_PREFIX)
                cursor = nextV2 + OPEN_PREFIX.length
            }
        }
        return tokens
    }

    private fun tokenizeV1(segment: String, out: MutableList<PolicyToken>) {
        if (segment.isEmpty()) return
        var cursor = 0
        for (m in V1_TOKEN_REGEX.findAll(segment)) {
            val typeLower = m.groupValues[1].lowercase()
            if (typeLower !in KNOWN_V1_TYPES) continue
            if (m.range.first > cursor) {
                out += PolicyToken.Text(segment.substring(cursor, m.range.first))
            }
            val data = m.groupValues[2]
            val parts = data.split('|')
            val payload = parts.firstOrNull().orEmpty()
            val metadata = if (parts.size > 1) parts.drop(1) else emptyList()
            out += PolicyToken.Sekai(
                raw = m.value,
                sekaiType = typeLower,
                desc = emptyMap(),
                payload = payload,
                metadata = metadata,
            )
            cursor = m.range.last + 1
        }
        if (cursor < segment.length) {
            out += PolicyToken.Text(segment.substring(cursor))
        }
    }

    private fun tryParseV2(raw: String, startIndex: Int): Pair<PolicyToken.Sekai, Int>? {
        val afterPrefix = startIndex + OPEN_PREFIX.length
        val firstColon = raw.indexOf(':', afterPrefix)
        if (firstColon < 0) return null
        val type = raw.substring(afterPrefix, firstColon)
        if (!TYPE_REGEX.matches(type)) return null

        val closeAngle = raw.indexOf('>', firstColon + 1)
        if (closeAngle < 0) return null

        val headerRemainder = raw.substring(firstColon + 1, closeAngle)
        val secondColon = headerRemainder.indexOf(':')
        val isMultiLine = secondColon < 0 &&
            closeAngle + 1 < raw.length &&
            (raw[closeAngle + 1] == '\n' || (raw[closeAngle + 1] == '\r' && closeAngle + 2 < raw.length && raw[closeAngle + 2] == '\n'))

        if (isMultiLine) {
            val bodyStart = if (raw[closeAngle + 1] == '\r') closeAngle + 3 else closeAngle + 2
            var lineStart = bodyStart
            while (lineStart <= raw.length) {
                val nl = raw.indexOf('\n', lineStart)
                val lineEnd = if (nl < 0) raw.length else nl
                val line = raw.substring(lineStart, lineEnd).trimEnd('\r')
                if (line.trim() == CLOSE_LINE) {
                    val bodyEnd = if (lineStart > bodyStart && raw[lineStart - 1] == '\n') {
                        val beforeNl = lineStart - 1
                        if (beforeNl > bodyStart && raw[beforeNl - 1] == '\r') beforeNl - 1 else beforeNl
                    } else {
                        lineStart
                    }
                    val nextIndex = if (nl < 0) raw.length else nl + 1
                    val desc = parseDesc(headerRemainder)
                    val payload = decodePayload(desc, raw.substring(bodyStart, bodyEnd))
                    return PolicyToken.Sekai(
                        raw = raw.substring(startIndex, nextIndex),
                        sekaiType = type.lowercase(),
                        desc = desc,
                        payload = payload,
                    ) to nextIndex
                }
                if (nl < 0) break
                lineStart = nl + 1
            }
            return null
        }

        if (secondColon < 0) return null
        val descStr = headerRemainder.substring(0, secondColon)
        val rawPayload = headerRemainder.substring(secondColon + 1)
        val desc = parseDesc(descStr)
        val payload = decodePayload(desc, rawPayload)
        return PolicyToken.Sekai(
            raw = raw.substring(startIndex, closeAngle + 1),
            sekaiType = type.lowercase(),
            desc = desc,
            payload = payload,
        ) to (closeAngle + 1)
    }

    private fun parseDesc(rawDesc: String): Map<String, String> {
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

    private fun decodePayload(desc: Map<String, String>, rawPayload: String): String =
        if (desc["enc"].equals("base64", ignoreCase = true)) {
            EncodingUtils.decodeBase64ToString(rawPayload) ?: rawPayload
        } else {
            rawPayload
        }
}
