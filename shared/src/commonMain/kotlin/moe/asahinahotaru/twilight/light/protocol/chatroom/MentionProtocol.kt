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

import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiMessageParser

enum class MentionKind(val wireType: String) {
    ALL("all"),
    USER("user"),
}

data class MentionCandidate(
    val kind: MentionKind,
    val id: String,
    val displayName: String,
    val username: String = "",
    val avatarUrl: String? = null,
    val isOnline: Boolean = false,
    val authenticated: Boolean = false,
)

data class ActiveMentionQuery(
    val atIndex: Int,
    val query: String,
    val replaceEndExclusive: Int,
)

/**
 * Clean-room Nightcord SEKAI v2 `@` mention formatting, autocomplete matching, and highlight detection.
 */
object MentionProtocol {
    private val CODE_OR_URL_REGEX = Regex("""```[\s\S]*?(?:```|$)|`[^`\n]*`|https?://[^\s<>]+""")
    private val HEX = "0123456789ABCDEF".toCharArray()

    /**
     * Formats a mention candidate into Nightcord's exact SEKAI v2 wire token:
     * - `ALL` -> `<$SEKAI:Mention:type=all:>`
     * - `USER` with non-blank ID -> `<$SEKAI:Mention:type=user;display=<encoded>:<id>>`
     * - `USER` without ID -> `@<displayName>`
     */
    fun formatToken(kind: MentionKind, id: String, displayName: String): String {
        if (id.any { it == '<' || it == '>' || it == '\r' || it == '\n' }) {
            return "@$displayName"
        }
        return when (kind) {
            MentionKind.ALL -> "<\$SEKAI:Mention:type=all:>"
            MentionKind.USER -> {
                if (id.isBlank()) {
                    "@$displayName"
                } else {
                    val encodedDisplay = encodeDisplayName(displayName)
                    val displayPart = if (encodedDisplay.isNotEmpty()) ";display=$encodedDisplay" else ""
                    "<\$SEKAI:Mention:type=user$displayPart:$id>"
                }
            }
        }
    }

    fun formatCandidate(candidate: MentionCandidate): String =
        formatToken(candidate.kind, candidate.id, candidate.displayName)

    /**
     * Percent-encodes only SEKAI v2 description delimiters (`%`, `:`, `;`, `=`, `<`, `>`, `+`, whitespace)
     * so Unicode display names remain compact within the 256 UTF-16 budget.
     */
    fun encodeDisplayName(name: String): String {
        val sb = StringBuilder(name.length)
        for (ch in name) {
            if (ch == '%' || ch == ':' || ch == ';' || ch == '=' ||
                ch == '<' || ch == '>' || ch == '+' || ch.isWhitespace()
            ) {
                val bytes = ch.toString().encodeToByteArray()
                for (b in bytes) {
                    val v = b.toInt() and 0xFF
                    sb.append('%')
                    sb.append(HEX[v ushr 4])
                    sb.append(HEX[v and 0x0F])
                }
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Detects an active `@query` mention trigger immediately before [cursorIndex].
     * Returns null when inside an email address, a SEKAI token, or when whitespace intervenes.
     */
    fun findActiveQuery(text: String, cursorIndex: Int = text.length): ActiveMentionQuery? {
        val safeCursor = cursorIndex.coerceIn(0, text.length)
        if (safeCursor == 0) return null

        var i = safeCursor - 1
        while (i >= 0) {
            val ch = text[i]
            if (ch == '@') {
                // Must be at start or preceded by whitespace or opening punctuation (not alphanumeric email)
                if (i > 0) {
                    val prev = text[i - 1]
                    if (prev.isLetterOrDigit() || prev == '_' || prev == '-' || prev == '.') {
                        return null
                    }
                }
                // Do not trigger inside an unclosed `<$SEKAI:...` token
                val lastOpenAngle = text.lastIndexOf('<', i)
                val lastCloseAngle = text.lastIndexOf('>', i)
                if (lastOpenAngle > lastCloseAngle) {
                    return null
                }
                val query = text.substring(i + 1, safeCursor)
                return ActiveMentionQuery(
                    atIndex = i,
                    query = query,
                    replaceEndExclusive = safeCursor,
                )
            }
            if (ch.isWhitespace() || ch == '<' || ch == '>' || ch == '\n' || ch == '\r') {
                return null
            }
            i--
        }
        return null
    }

    /**
     * Replaces the active `@query` span with the formatted mention token plus a trailing space.
     * Returns the updated text and new cursor index.
     */
    fun applyCandidate(
        text: String,
        activeQuery: ActiveMentionQuery,
        candidate: MentionCandidate,
    ): Pair<String, Int> {
        val token = formatCandidate(candidate) + " "
        val start = activeQuery.atIndex.coerceIn(0, text.length)
        val end = activeQuery.replaceEndExclusive.coerceIn(start, text.length)
        val next = text.substring(0, start) + token + text.substring(end)
        return next to (start + token.length)
    }

    fun buildCandidates(
        onlineMembers: List<ChatUserProfile>,
        offlineMembers: List<ChatUserProfile>,
        recentSenders: List<ChatUserProfile> = emptyList(),
        allowEveryone: Boolean = true,
        query: String = "",
    ): List<MentionCandidate> {
        val needle = query.trim().lowercase()
        val result = mutableListOf<MentionCandidate>()

        if (allowEveryone) {
            val everyoneMatches = needle.isEmpty() ||
                "everyone".startsWith(needle) ||
                "all".startsWith(needle) ||
                "所有人".contains(needle)
            if (everyoneMatches) {
                result += MentionCandidate(
                    kind = MentionKind.ALL,
                    id = "",
                    displayName = "everyone",
                    isOnline = true,
                    authenticated = true,
                )
            }
        }

        val seenKeys = HashSet<String>()
        fun addUser(profile: ChatUserProfile, online: Boolean) {
            val name = profile.displayName.trim()
            if (name.isEmpty()) return
            val dedupKey = profile.id.takeIf { it.isNotBlank() } ?: "name:${name.lowercase()}"
            if (!seenKeys.add(dedupKey)) return
            if (needle.isNotEmpty()) {
                val matchesName = name.lowercase().contains(needle)
                val matchesUsername = profile.username.isNotBlank() && profile.username.lowercase().contains(needle)
                val matchesId = profile.id.lowercase().contains(needle)
                if (!matchesName && !matchesUsername && !matchesId) return
            }
            result += MentionCandidate(
                kind = MentionKind.USER,
                id = profile.id,
                displayName = name,
                username = profile.username.trim(),
                avatarUrl = profile.avatarUrl,
                isOnline = online,
                authenticated = profile.authenticated,
            )
        }

        for (m in onlineMembers) addUser(m, online = true)
        for (m in offlineMembers) addUser(m, online = false)
        for (m in recentSenders) addUser(m, online = false)

        return result.take(20)
    }

    /**
     * Returns true if [rawContent] mentions `@everyone` or the current user (either via a structured
     * SEKAI v2 `Mention` token or plain `@displayName` outside code blocks and URLs).
     */
    fun isMentioningMe(
        rawContent: String,
        currentUserId: String?,
        currentDisplayName: String?,
    ): Boolean {
        val parsed = SekaiMessageParser.parse(rawContent)
        for (segment in parsed.segments) {
            when (segment) {
                is MessageSegment.Mention -> {
                    val type = segment.mentionType.lowercase()
                    if (type == "all") return true
                    if (type == "user" && !currentUserId.isNullOrBlank() && segment.payload == currentUserId) {
                        return true
                    }
                    if (type == "user" && !currentDisplayName.isNullOrBlank() &&
                        segment.display?.equals(currentDisplayName, ignoreCase = true) == true
                    ) {
                        return true
                    }
                }
                is MessageSegment.PlainText -> {
                    if (containsPlainMention(segment.text, "everyone")) return true
                    if (!currentDisplayName.isNullOrBlank() &&
                        containsPlainMention(segment.text, currentDisplayName)
                    ) {
                        return true
                    }
                }
                else -> Unit
            }
        }
        return false
    }

    private fun containsPlainMention(text: String, targetName: String): Boolean {
        if (targetName.isBlank() || !text.contains('@')) return false
        val stripped = CODE_OR_URL_REGEX.replace(text, " ")
        val escaped = Regex.escape(targetName)
        val regex = Regex("""(?:^|[\s\p{P}\p{S}])@$escaped(?![\p{L}\p{N}_-])""", RegexOption.IGNORE_CASE)
        return regex.containsMatchIn(stripped)
    }
}
