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
import moe.asahinahotaru.twilight.light.core.crypto.EncodingUtils
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionProtocol
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomsClient
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiMessageParser
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel

enum class AlertKind {
    MENTION,
    REPLY,
    EVERYONE,
    DIRECT_MESSAGE,
    MESSAGE,
    PRESENCE_ONLINE,
    PRESENCE_OFFLINE,
}

enum class AlertLevel {
    ALL,
    MENTIONS_ONLY,
    MUTED,
}

@Serializable
enum class MessageAlertMode {
    OFF,
    AWAY,
    ALWAYS,
}

@Serializable
enum class PresenceWatchScope {
    OFF,
    FOLLOWED,
    ALL,
}

@Serializable
data class FollowedMemberEntry(
    val userId: String,
    val displayName: String,
    val online: Boolean = true,
    val offline: Boolean = true,
)

@Serializable
enum class SendShortcutMode {
    ENTER_TO_SEND,
    CTRL_ENTER_TO_SEND,
}

@Serializable
enum class TimestampFormatMode {
    SMART_RELATIVE,
    HOUR_24,
    HOUR_12,
    FULL_DATE_TIME,
}

@Serializable
enum class DoubleTapMessageAction {
    NONE,
    REPLY,
    COPY,
}

@Serializable
data class ChatDisplayPreferences(
    val foldLongMessages: Boolean = true,
    val collapseCodeBlocksByDefault: Boolean = false,
    val maskSpoilersByDefault: Boolean = true,
    val sendShortcut: SendShortcutMode = SendShortcutMode.ENTER_TO_SEND,
    val timestampFormat: TimestampFormatMode = TimestampFormatMode.SMART_RELATIVE,
    val autoSpaceCjk: Boolean = false,
    val autoLoadHistoryOnTop: Boolean = true,
    val rememberReadingPosition: Boolean = true,
    val swipeToReplyEnabled: Boolean = true,
    val doubleTapAction: DoubleTapMessageAction = DoubleTapMessageAction.NONE,
    val expandFormatToolbarByDefault: Boolean = false,
    val mediaAutoAnimate: Boolean = true,
    val nakoStreamingEnabled: Boolean = true,
)

@Serializable
data class AlertPreferences(
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.7f,
    val voiceSoundsEnabled: Boolean = true,
    val awayOnly: Boolean = false,
    val dndUntilMs: Long = 0L,
    val defaultLevel: AlertLevel = AlertLevel.MENTIONS_ONLY,
    val roomOverrides: Map<String, AlertLevel> = emptyMap(),
    val messageNoticeMode: MessageAlertMode = MessageAlertMode.AWAY,
    val messageSoundMode: MessageAlertMode = MessageAlertMode.AWAY,
    val replyNotice: Boolean = true,
    val replySound: Boolean = true,
    val mentionNotice: Boolean = true,
    val mentionSound: Boolean = true,
    val everyoneNotice: Boolean = true,
    val everyoneSound: Boolean = false,
    val presenceScope: PresenceWatchScope = PresenceWatchScope.FOLLOWED,
    val onlineNotice: Boolean = true,
    val onlineSound: Boolean = true,
    val offlineNotice: Boolean = true,
    val offlineSound: Boolean = false,
    val followedMembers: Map<String, FollowedMemberEntry> = emptyMap(),
    val hideNotificationContent: Boolean = false,
) {
    fun isDndActive(nowMs: Long): Boolean = dndUntilMs > nowMs

    fun isDndPermanent(): Boolean = dndUntilMs >= DND_PERMANENT_MS

    fun effectiveLevelFor(channelKey: String): AlertLevel = roomOverrides[channelKey] ?: defaultLevel

    fun shouldAlert(kind: AlertKind, channelKey: String, nowMs: Long): Boolean {
        if (isDndActive(nowMs)) return false
        return when (effectiveLevelFor(channelKey)) {
            AlertLevel.MUTED -> false
            AlertLevel.MENTIONS_ONLY -> kind != AlertKind.MESSAGE
            AlertLevel.ALL -> true
        }
    }

    fun shouldShowNotice(
        kind: AlertKind,
        channelKey: String,
        nowMs: Long,
        isActivelyViewingChannel: Boolean,
    ): Boolean {
        if (!shouldAlert(kind, channelKey, nowMs)) return false
        return when (kind) {
            AlertKind.MESSAGE -> when (messageNoticeMode) {
                MessageAlertMode.OFF -> false
                MessageAlertMode.AWAY -> !isActivelyViewingChannel
                MessageAlertMode.ALWAYS -> true
            }
            AlertKind.REPLY -> replyNotice
            AlertKind.MENTION -> mentionNotice
            AlertKind.EVERYONE -> everyoneNotice
            AlertKind.DIRECT_MESSAGE -> !isActivelyViewingChannel || !awayOnly
            AlertKind.PRESENCE_ONLINE -> onlineNotice
            AlertKind.PRESENCE_OFFLINE -> offlineNotice
        }
    }

    fun shouldPlaySound(
        kind: AlertKind,
        channelKey: String,
        nowMs: Long,
        isActivelyViewingChannel: Boolean,
    ): Boolean {
        if (!soundEnabled || soundVolume <= 0.01f) return false
        if (!shouldAlert(kind, channelKey, nowMs)) return false
        if (awayOnly && isActivelyViewingChannel) return false
        return when (kind) {
            AlertKind.MESSAGE -> when (messageSoundMode) {
                MessageAlertMode.OFF -> false
                MessageAlertMode.AWAY -> !isActivelyViewingChannel
                MessageAlertMode.ALWAYS -> true
            }
            AlertKind.REPLY -> replySound
            AlertKind.MENTION -> mentionSound
            AlertKind.EVERYONE -> everyoneSound
            AlertKind.DIRECT_MESSAGE -> true
            AlertKind.PRESENCE_ONLINE -> onlineSound
            AlertKind.PRESENCE_OFFLINE -> offlineSound
        }
    }

    fun shouldAlertPresence(
        userId: String,
        online: Boolean,
        nowMs: Long,
    ): Pair<Boolean, Boolean> {
        if (isDndActive(nowMs) || presenceScope == PresenceWatchScope.OFF) return false to false
        val follow = followedMembers[userId]
        val matchesScope = when (presenceScope) {
            PresenceWatchScope.OFF -> false
            PresenceWatchScope.ALL -> true
            PresenceWatchScope.FOLLOWED -> follow != null && (if (online) follow.online else follow.offline)
        }
        if (!matchesScope) return false to false
        val showNotice = if (online) onlineNotice else offlineNotice
        val playSound = soundEnabled && soundVolume > 0.01f && (if (online) onlineSound else offlineSound)
        return showNotice to playSound
    }

    companion object {
        const val DND_PERMANENT_MS: Long = 4_102_444_800_000L // 2100-01-01T00:00:00Z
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

enum class RoomInputKind {
    PUBLIC_OR_PRIVATE_ROOM,
    MANAGED_INVITE,
    UNKNOWN,
}

object RoomLinkParser {
    private val PUBLIC_SLUG_REGEX = Regex("^[a-z0-9-]{1,32}$")
    private val PRIVATE_HEX_REGEX = Regex("^[a-f0-9]{64}$", RegexOption.IGNORE_CASE)

    fun parsePublicRoomInput(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (PUBLIC_SLUG_REGEX.matches(trimmed) || PRIVATE_HEX_REGEX.matches(trimmed)) {
            return trimmed
        }
        if (trimmed.contains("://") || trimmed.contains("?chat=") || trimmed.contains("&chat=")) {
            val params = EncodingUtils.parseQueryParams(trimmed)
            val chat = params["chat"]?.trim()
            if (!chat.isNullOrEmpty() && (PUBLIC_SLUG_REGEX.matches(chat) || PRIVATE_HEX_REGEX.matches(chat))) {
                return chat
            }
        }
        return null
    }

    fun detectInputKind(raw: String): RoomInputKind {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return RoomInputKind.UNKNOWN
        if (ManagedRoomsClient.parseInviteInput(trimmed) != null) return RoomInputKind.MANAGED_INVITE
        if (parsePublicRoomInput(trimmed) != null) return RoomInputKind.PUBLIC_OR_PRIVATE_ROOM
        return RoomInputKind.UNKNOWN
    }
}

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

    fun plainPreview(
        rawContent: String,
        maxLen: Int = 96,
        spoilerPlaceholder: String = SekaiMessageParser.SPOILER_PLACEHOLDER,
        maskSpoilers: Boolean = true,
        imagePlaceholder: String = "[Image]",
        filePlaceholder: String = "[File]",
        codePlaceholder: String = "[Code]",
    ): String {
        val prepared = if (maskSpoilers) {
            SekaiMessageParser.maskSpoilers(rawContent, spoilerPlaceholder)
        } else {
            unwrapSpoilersForPreview(rawContent)
        }
        val cleaned = prepared
            .replace(Regex("<\\\$SEKAI:Reply:[^>]*>\\s*"), "")
            .replace(Regex("<\\\$SEKAI:Mention:[^:>]*display=([^;>]+)[^>]*:[^>]*>"), "@$1")
            .replace(Regex("<\\\$SEKAI:Mention:[^:>]*:([^>]+)>"), "@$1")
            .replace(Regex("<\\\$SEKAI:Image:[^>]*>"), imagePlaceholder)
            .replace(Regex("<\\\$SEKAI:Files:[^>]*>"), filePlaceholder)
            .replace(Regex("<\\\$SEKAI:Stamp:[^>]*:([^>]+)>"), "[$1]")
            .replace(Regex("<\\\$SEKAI:Format:([^:>]*):([^>]*)>")) { m ->
                val desc = m.groupValues[1]
                val payload = m.groupValues[2]
                if (desc.contains("enc=base64", ignoreCase = true)) {
                    EncodingUtils.decodeBase64ToString(payload) ?: payload
                } else {
                    payload
                }
            }
            .replace(Regex("<\\\$SEKAI:Code:[^>]*>\\r?\\n[\\s\\S]*?^<&SEKAI>\\s*$", RegexOption.MULTILINE), codePlaceholder)
            .replace(Regex("<\\\$SEKAI:Code:[^>]*>"), codePlaceholder)
            .replace(Regex("<\\\$SEKAI:Embed:[^>]*:([^>]+)>"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.length > maxLen) cleaned.take(maxLen - 1) + "…" else cleaned
    }

    private fun unwrapSpoilersForPreview(raw: String): String =
        raw.replace(Regex("\\|\\|([^|\\n]+)\\|\\|"), "$1")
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
