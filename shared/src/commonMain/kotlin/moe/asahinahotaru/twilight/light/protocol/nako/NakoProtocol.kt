/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.nako

import moe.asahinahotaru.twilight.light.protocol.chatroom.MAX_CHAT_MESSAGE_UTF16

/**
 * Supported Nako AI personas matching Nightcord's persona registry.
 */
enum class NakoPersona(
    val id: String,
    val displayName: String,
    val mentionName: String,
    val commandName: String,
) {
    NAKO(id = "nako", displayName = "Nako", mentionName = "Nako", commandName = "nako"),
    ASAGI(id = "asagi", displayName = "Asagi", mentionName = "Asagi", commandName = "asagi"),
    MIKU(id = "miku", displayName = "Miku", mentionName = "Miku", commandName = "miku"),
    YUI(id = "yui", displayName = "汤川唯", mentionName = "汤川唯", commandName = "yui"),
    ;

    companion object {
        fun fromId(raw: String?): NakoPersona =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: NAKO

        fun fromDisplayName(name: String?): NakoPersona? =
            entries.firstOrNull { it.displayName.equals(name?.trim(), ignoreCase = true) }

        val allDisplayNames: Set<String> = entries.map { it.displayName }.toSet()
    }
}

enum class NakoTriggerKind {
    COMMAND,
    MENTION_TOKEN,
    MENTION_TEXT,
}

data class NakoTrigger(
    val persona: NakoPersona,
    val prompt: String,
    val kind: NakoTriggerKind,
)

data class DecodedAiMessage(
    val persona: NakoPersona,
    val body: String,
)

/**
 * Clean-room Nightcord Nako AI command detection, forwarding wire encoding, and chunking.
 */
object NakoProtocol {
    private val CLEAR_COMMAND_REGEX = Regex("^/clear$", RegexOption.IGNORE_CASE)
    private val AI_MENTION_TOKEN_REGEX = Regex("<\\\$SEKAI:Mention:(?:type=ai(?:;[^:>]*)*|ai):([^>\\s]+)>", RegexOption.IGNORE_CASE)

    fun isClearCommand(input: String): Boolean = CLEAR_COMMAND_REGEX.matches(input.trim())

    fun detectTrigger(input: String): NakoTrigger? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        // 1. Slash command: /nako <prompt>, /asagi <prompt>, /miku <prompt>, /yui <prompt>
        for (persona in NakoPersona.entries) {
            val regex = Regex("^/${persona.commandName}(?:\\s+([\\s\\S]*))?$", RegexOption.IGNORE_CASE)
            val match = regex.matchEntire(trimmed)
            if (match != null) {
                val prompt = stripMentionTokens(match.groupValues.getOrElse(1) { "" }).trim()
                return NakoTrigger(persona = persona, prompt = prompt, kind = NakoTriggerKind.COMMAND)
            }
        }

        // 2. SEKAI v2 AI mention token: <$SEKAI:Mention:ai:nako>
        val tokenMatch = AI_MENTION_TOKEN_REGEX.find(trimmed)
        if (tokenMatch != null) {
            val target = tokenMatch.groupValues[1].trim()
            val persona = NakoPersona.entries.firstOrNull {
                it.id.equals(target, ignoreCase = true) || it.mentionName.equals(target, ignoreCase = true)
            }
            if (persona != null) {
                val cleaned = trimmed.replace(tokenMatch.value, " ").trim()
                return NakoTrigger(
                    persona = persona,
                    prompt = stripMentionTokens(cleaned).trim(),
                    kind = NakoTriggerKind.MENTION_TOKEN,
                )
            }
        }

        // 3. Plain @Persona mention (at start or after whitespace, followed by whitespace or end)
        for (persona in NakoPersona.entries) {
            val escaped = Regex.escape(persona.mentionName)
            val mentionRegex = Regex("(?:^|\\s)@$escaped(?:\\s|$)", RegexOption.IGNORE_CASE)
            val found = mentionRegex.find(trimmed)
            if (found != null) {
                val withoutMention = trimmed.replaceFirst(
                    Regex("@$escaped", RegexOption.IGNORE_CASE),
                    "",
                ).trim()
                return NakoTrigger(
                    persona = persona,
                    prompt = stripMentionTokens(withoutMention).trim(),
                    kind = NakoTriggerKind.MENTION_TEXT,
                )
            }
        }

        return null
    }

    fun decodeForwardedMessage(rawMessage: String): DecodedAiMessage? {
        for (persona in NakoPersona.entries) {
            val prefix = "[${persona.displayName}]"
            if (rawMessage.startsWith(prefix)) {
                return DecodedAiMessage(
                    persona = persona,
                    body = rawMessage.removePrefix(prefix),
                )
            }
        }
        return null
    }

    /**
     * Encodes an AI reply for forwarding into a public Nightcord room using `[Persona]content`.
     * Because ChatRoom enforces a 256 UTF-16 code unit limit per frame, long replies are split
     * safely into sequential chunks without breaking `[sticker]` tokens or UTF-16 surrogate pairs.
     */
    fun encodeForwardedChunks(
        persona: NakoPersona,
        response: String,
        maxUtf16: Int = MAX_CHAT_MESSAGE_UTF16,
    ): List<String> {
        val clean = response.trim()
        if (clean.isEmpty()) return emptyList()
        val prefix = "[${persona.displayName}]"
        val budget = (maxUtf16 - prefix.length).coerceAtLeast(16)
        if (clean.length <= budget) {
            return listOf("$prefix$clean")
        }

        val chunks = mutableListOf<String>()
        var cursor = 0
        while (cursor < clean.length) {
            val remaining = clean.length - cursor
            if (remaining <= budget) {
                val tail = clean.substring(cursor).trim()
                if (tail.isNotEmpty()) chunks += "$prefix$tail"
                break
            }

            var splitAt = cursor + budget
            // Avoid splitting inside a UTF-16 surrogate pair
            if (splitAt < clean.length && clean[splitAt - 1].isHighSurrogate()) {
                splitAt -= 1
            }

            // Avoid splitting inside a `[...]` bracket token (e.g., sticker code)
            val openBracket = clean.lastIndexOf('[', splitAt - 1)
            if (openBracket > cursor) {
                val closeBracket = clean.indexOf(']', openBracket)
                if (closeBracket == -1 || closeBracket >= splitAt) {
                    splitAt = openBracket
                }
            }

            // Prefer natural break points (newline, sentence punctuation, space)
            val windowStart = (cursor + (budget / 2)).coerceAtMost(splitAt)
            val preferred = findBreakPoint(clean, windowStart, splitAt)
            val finalSplit = if (preferred > cursor) preferred else splitAt.coerceAtLeast(cursor + 1)

            val part = clean.substring(cursor, finalSplit).trim()
            if (part.isNotEmpty()) {
                chunks += "$prefix$part"
            }
            cursor = finalSplit
            while (cursor < clean.length && clean[cursor].isWhitespace()) {
                cursor++
            }
        }
        return chunks
    }

    private fun findBreakPoint(text: String, minIndex: Int, maxIndex: Int): Int {
        for (i in (maxIndex - 1) downTo minIndex) {
            val ch = text[i]
            if (ch == '\n') return i + 1
        }
        for (i in (maxIndex - 1) downTo minIndex) {
            val ch = text[i]
            if (ch == '。' || ch == '！' || ch == '？' || ch == '.' || ch == '!' || ch == '?') {
                return i + 1
            }
        }
        for (i in (maxIndex - 1) downTo minIndex) {
            if (text[i] == ' ') return i + 1
        }
        return -1
    }

    private fun stripMentionTokens(text: String): String =
        AI_MENTION_TOKEN_REGEX.replace(text, " ").replace(Regex("\\s+"), " ")
}
