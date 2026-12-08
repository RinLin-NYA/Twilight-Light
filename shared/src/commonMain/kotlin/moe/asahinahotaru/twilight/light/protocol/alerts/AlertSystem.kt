/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.alerts

import kotlinx.serialization.Serializable
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionProtocol
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiMessageParser
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel

enum class AlertKind {
    MENTION,
    REPLY,
    EVERYONE,
    DIRECT_MESSAGE,
    MESSAGE,
}

enum class AlertLevel {
    ALL,
    MENTIONS_ONLY,
    MUTED,
}

@Serializable
data class AlertPreferences(
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.7f,
    val voiceSoundsEnabled: Boolean = true,
    val dndUntilMs: Long = 0L,
    val defaultLevel: AlertLevel = AlertLevel.MENTIONS_ONLY,
    val roomOverrides: Map<String, AlertLevel> = emptyMap(),
) {
    fun isDndActive(nowMs: Long): Boolean = dndUntilMs > nowMs

    fun effectiveLevelFor(channelKey: String): AlertLevel = roomOverrides[channelKey] ?: defaultLevel

    fun shouldAlert(kind: AlertKind, channelKey: String, nowMs: Long): Boolean {
        if (isDndActive(nowMs)) return false
        return when (effectiveLevelFor(channelKey)) {
            AlertLevel.MUTED -> false
            AlertLevel.MENTIONS_ONLY -> kind != AlertKind.MESSAGE
            AlertLevel.ALL -> true
        }
    }
}

data class InboxAlertItem(
    val id: String,
    val kind: AlertKind,
    val channelKind: String,
    val channelId: String,
    val channelLabel: String,
    val messageId: String,
    val senderName: String,
    val preview: String,
    val timestampMs: Long,
    val unread: Boolean = true,
)

object MessageAlertClassifier {
    private val CODE_FENCE_REGEX = Regex("```[\\s\\S]*?```")
    private val INLINE_CODE_REGEX = Regex("`[^`\\n]+`")

    fun classify(
        content: String,
        senderId: String?,
        senderName: String,
        currentUserId: String?,
        currentDisplayName: String,
        isDirectMessage: Boolean,
        repeated: Boolean = false,
        replyTargetIsSelf: Boolean = false,
    ): AlertKind? {
        if (repeated) return null
        val isSelf = (!currentUserId.isNullOrBlank() && senderId == currentUserId) ||
            (currentUserId.isNullOrBlank() && currentDisplayName.isNotBlank() &&
                senderName.equals(currentDisplayName, ignoreCase = true))
        if (isSelf) return null
        if (isDirectMessage) return AlertKind.DIRECT_MESSAGE

        val stripped = content
            .replace(CODE_FENCE_REGEX, " ")
            .replace(INLINE_CODE_REGEX, " ")

        if (MentionProtocol.isMentioningMe(stripped, currentUserId, currentDisplayName)) {
            val isEveryoneOnly = stripped.contains("@everyone", ignoreCase = true) ||
                stripped.contains("type=all", ignoreCase = true)
            val directMention = (!currentUserId.isNullOrBlank() && stripped.contains(currentUserId)) ||
                (currentDisplayName.isNotBlank() && stripped.contains("@$currentDisplayName", ignoreCase = true))
            return if (directMention || !isEveryoneOnly) AlertKind.MENTION else AlertKind.EVERYONE
        }
        if (replyTargetIsSelf) return AlertKind.REPLY
        return AlertKind.MESSAGE
    }

    fun isReplyingToSelf(
        content: String,
        messagesByTs: Map<Long, CachedMessageModel>,
        messagesBySeq: Map<Long, CachedMessageModel>,
        currentUserId: String?,
        currentDisplayName: String,
    ): Boolean {
        val parsed = SekaiMessageParser.parse(content)
        val replies = parsed.segments.filterIsInstance<MessageSegment.ReplyRef>()
        if (replies.isEmpty()) return false
        return replies.any { ref ->
            val target = if (ref.isSeq) messagesBySeq[ref.timestampMs] else messagesByTs[ref.timestampMs]
            if (target == null) {
                false
            } else if (!currentUserId.isNullOrBlank()) {
                target.senderId == currentUserId
            } else {
                currentDisplayName.isNotBlank() && target.senderName.equals(currentDisplayName, ignoreCase = true)
            }
        }
    }

    fun plainPreview(rawContent: String, maxLen: Int = 96): String {
        val cleaned = rawContent
            .replace(Regex("<\\\$SEKAI:Reply:[^>]*>\\s*"), "")
            .replace(Regex("<\\\$SEKAI:Mention:[^:>]*display=([^;>]+)[^>]*:[^>]*>"), "@$1")
            .replace(Regex("<\\\$SEKAI:Image:[^>]*>"), "[Image]")
            .replace(Regex("<\\\$SEKAI:Files:[^>]*>"), "[File]")
            .replace(Regex("<\\\$SEKAI:Stamp:[^>]*:([^>]+)>"), "[$1]")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.length > maxLen) cleaned.take(maxLen - 1) + "…" else cleaned
    }
}

object MessageFoldPolicy {
    private const val MAX_LINES_UNFOLDED = 8
    private const val MAX_CHARS_UNFOLDED = 360

    fun shouldFold(content: String): Boolean {
        if (content.startsWith("<\$SEKAI:Image:") || content.startsWith("<\$SEKAI:Files:")) return false
        val body = content.replace(Regex("^<\\\$SEKAI:Reply:[^>]*>\\s*"), "")
        if (body.length > MAX_CHARS_UNFOLDED) return true
        var lineBreaks = 0
        for (ch in body) {
            if (ch == '\n') {
                lineBreaks++
                if (lineBreaks >= MAX_LINES_UNFOLDED) return true
            }
        }
        return false
    }
}
