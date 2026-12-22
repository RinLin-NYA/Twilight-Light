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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.voice.VoicePresenceSnapshot
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceProtocol
import kotlin.random.Random
import kotlin.time.Clock

const val MAX_CHAT_MESSAGE_UTF16 = 256

@Serializable
data class ChatUserProfile(
    val id: String = "",
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val authenticated: Boolean = false,
    val avatarUrl: String? = null,
    val isMobile: Boolean = false,
    val online: Boolean = false,
)

@Serializable
data class GuestJoinFrame(
    val name: String,
    val isMobile: Boolean,
    val revisions: Boolean = true,
    val reactions: Boolean = true,
)

@Serializable
data class AuthenticatedJoinFrame(
    val accessToken: String,
    val isMobile: Boolean,
    val history: Boolean = true,
    val after: Long? = null,
    val revisions: Boolean = true,
    val reactions: Boolean = true,
)

@Serializable
data class AuthRenewalFrame(
    val type: String = "auth",
    val accessToken: String,
)

@Serializable
data class RoomHistoryRequestFrame(
    val type: String = "room:history",
    val requestId: String,
    val before: Long? = null,
    val after: Long? = null,
)

@Serializable
data class SendChatMessageFrame(
    val message: String,
    val clientMessageId: String,
    val replyVersion: Int? = null,
    val replyVersions: Map<Long, Int>? = null,
    val answerTo: Long? = null,
)

@Serializable
data class RoomRevisionRequestFrame(
    val type: String = "room:revision",
    val requestId: String,
    val target: Long,
    val action: String,
    val operationId: String? = null,
    val version: Int? = null,
    val parts: List<String>? = null,
)

@Serializable
data class RoomReactionRequestFrame(
    val type: String = "room:reaction",
    val requestId: String,
    val target: Long,
    val emoji: String,
)

data class PublicMessageChange(
    val timestamp: Long,
    val message: String? = null,
    val senderName: String? = null,
    val user: ChatUserProfile? = null,
    val version: Int = 0,
    val editedAt: Long? = null,
    val recalled: Boolean = false,
    val unverified: Boolean = false,
    val forwardedAs: String? = null,
    val questionId: Long? = null,
    val questionAt: Long? = null,
    val reactions: List<MessageReactionGroup> = emptyList(),
)

@Serializable
data class RoomVisibilityFrame(
    val type: String = "room:visibility",
    val requestId: String,
    val visibility: String,
)

@Serializable
data class VoiceTicketRequestFrame(
    val type: String = "voice:ticket",
    val requestId: String,
)

@Serializable
data class PushAttentionFrame(
    val type: String = "push:attention",
    val requestId: String? = null,
    val device: String,
    val viewing: Boolean,
)

sealed interface ChatRoomServerEvent {
    data object SessionReset : ChatRoomServerEvent

    data class SessionEstablished(
        val user: ChatUserProfile,
        val authExpiresAt: Long,
        val guestExpiresAt: Long,
        val visibility: String,
    ) : ChatRoomServerEvent

    data class Ready(
        val user: ChatUserProfile,
        val authExpiresAt: Long,
        val guestExpiresAt: Long,
    ) : ChatRoomServerEvent

    data class MessageReceived(
        val senderName: String,
        val message: String,
        val timestamp: Long,
        val user: ChatUserProfile,
        val repeated: Boolean = false,
        val clientMessageId: String? = null,
        val version: Int = 0,
        val editedAt: Long? = null,
        val recalled: Boolean = false,
        val unverified: Boolean = false,
        val replyVersion: Int? = null,
        val replyVersions: Map<Long, Int> = emptyMap(),
        val questionId: Long? = null,
        val questionAt: Long? = null,
        val forwardedAs: String? = null,
        val reactions: List<MessageReactionGroup> = emptyList(),
    ) : ChatRoomServerEvent

    data class MembersSnapshot(
        val users: List<ChatUserProfile>,
    ) : ChatRoomServerEvent

    data class MemberJoined(
        val name: String,
        val user: ChatUserProfile?,
    ) : ChatRoomServerEvent

    data class MemberLeft(
        val name: String,
        val user: ChatUserProfile?,
    ) : ChatRoomServerEvent

    data class MemberProfileUpdated(
        val user: ChatUserProfile,
    ) : ChatRoomServerEvent

    data class HistoryPage(
        val requestId: String?,
        val initial: Boolean,
        val direction: String,
        val messages: List<MessageReceived>,
        val hasMore: Boolean,
        val oldestTimestamp: Long,
        val latestTimestamp: Long,
        val truncated: Boolean,
        val errorCode: String? = null,
    ) : ChatRoomServerEvent

    data class ServerError(
        val message: String,
        val code: String? = null,
        val retryAfterSeconds: Int? = null,
    ) : ChatRoomServerEvent

    data class VoiceTicketResult(
        val requestId: String,
        val ticket: String?,
        val code: String?,
    ) : ChatRoomServerEvent

    data class VoiceStateChanged(
        val snapshot: VoicePresenceSnapshot,
    ) : ChatRoomServerEvent

    data class VisibilityUpdated(
        val requestId: String,
        val visibility: String?,
        val code: String?,
    ) : ChatRoomServerEvent

    data class RoomChanges(
        val verifiedAt: Long? = null,
        val oldest: Long? = null,
        val floor: Long? = null,
        val changes: List<PublicMessageChange>,
    ) : ChatRoomServerEvent

    data class RevisionResult(
        val requestId: String,
        val current: PublicMessageChange? = null,
        val changes: List<PublicMessageChange> = emptyList(),
        val versions: List<MessageVersionEntry>? = null,
        val code: String? = null,
        val errorMessage: String? = null,
    ) : ChatRoomServerEvent

    data class ReactionBroadcast(
        val target: Long,
        val reactions: List<MessageReactionGroup>,
    ) : ChatRoomServerEvent

    data class ReactionResult(
        val requestId: String,
        val target: Long? = null,
        val emoji: String? = null,
        val active: Boolean? = null,
        val reactions: List<MessageReactionGroup>? = null,
        val code: String? = null,
        val errorMessage: String? = null,
    ) : ChatRoomServerEvent

    data class ReactionsSnapshot(
        val oldest: Long,
        val reactions: Map<Long, List<MessageReactionGroup>>,
    ) : ChatRoomServerEvent

    data class Ignored(val rawType: String?) : ChatRoomServerEvent
}

object ChatRoomProtocol {
    private val ID_ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-".toCharArray()
    private val GUEST_SUFFIX_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray()
    private val VALID_CLIENT_ID = Regex("^[a-zA-Z0-9_-]{16,80}$")

    const val GUEST_NICKNAME_PREFIX = "Twilight#"
    const val GUEST_SUFFIX_LENGTH = 6

    fun generateDefaultGuestNickname(random: Random = Random.Default): String {
        val suffix = CharArray(GUEST_SUFFIX_LENGTH) {
            GUEST_SUFFIX_ALPHABET[random.nextInt(GUEST_SUFFIX_ALPHABET.size)]
        }.concatToString()
        return "$GUEST_NICKNAME_PREFIX$suffix"
    }

    fun utf16Length(text: String): Int = text.length

    fun isValidMessage(text: String): Boolean =
        text.isNotBlank() && text.length <= MAX_CHAT_MESSAGE_UTF16

    fun isValidClientMessageId(id: String): Boolean = VALID_CLIENT_ID.matches(id)

    fun generateClientMessageId(
        nowMs: Long = Clock.System.now().toEpochMilliseconds(),
        random: Random = Random.Default,
    ): String {
        val sb = StringBuilder(28)
        sb.append("tl_")
        sb.append(nowMs.toString(36))
        sb.append('_')
        while (sb.length < 28) {
            sb.append(ID_ALPHABET[random.nextInt(ID_ALPHABET.size)])
        }
        return sb.toString()
    }

    fun parseServerFrame(rawJson: String): ChatRoomServerEvent {
        val obj = runCatching { TwilightJson.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return ChatRoomServerEvent.ServerError("Malformed server JSON frame")

        val type = obj["type"]?.jsonPrimitive?.contentOrNull
        if (type == "room:revision") {
            val requestId = obj["requestId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val current = obj["current"]?.let { runCatching { it.jsonObject }.getOrNull() }?.let { parsePublicChange(it) }
            val changes = obj["changes"]?.let { runCatching { it.jsonArray }.getOrNull() }?.mapNotNull { elem ->
                runCatching { elem.jsonObject }.getOrNull()?.let { parsePublicChange(it) }
            }.orEmpty()
            val versions = obj["versions"]?.let { runCatching { it.jsonArray }.getOrNull() }?.mapNotNull { elem ->
                runCatching { TwilightJson.decodeFromJsonElement<MessageVersionEntry>(elem) }.getOrNull()
            }
            return ChatRoomServerEvent.RevisionResult(
                requestId = requestId,
                current = current,
                changes = changes,
                versions = versions,
                code = obj["code"]?.jsonPrimitive?.contentOrNull,
                errorMessage = obj["error"]?.jsonPrimitive?.contentOrNull,
            )
        }
        if (type == "room:reaction") {
            val requestId = obj["requestId"]?.jsonPrimitive?.contentOrNull
            val target = obj["target"]?.jsonPrimitive?.longOrNull
            val reactions = ReactionProtocol.parseReactionGroups(obj["reactions"])
            if (!requestId.isNullOrBlank()) {
                return ChatRoomServerEvent.ReactionResult(
                    requestId = requestId,
                    target = target,
                    emoji = obj["emoji"]?.jsonPrimitive?.contentOrNull,
                    active = obj["active"]?.jsonPrimitive?.booleanOrNull,
                    reactions = if (obj.containsKey("reactions")) reactions else null,
                    code = obj["code"]?.jsonPrimitive?.contentOrNull,
                    errorMessage = obj["error"]?.jsonPrimitive?.contentOrNull,
                )
            }
            if (target != null) {
                return ChatRoomServerEvent.ReactionBroadcast(target = target, reactions = reactions)
            }
        }

        val errorMsg = obj["error"]?.jsonPrimitive?.contentOrNull
        if (errorMsg != null) {
            return ChatRoomServerEvent.ServerError(
                message = errorMsg,
                code = obj["code"]?.jsonPrimitive?.contentOrNull,
                retryAfterSeconds = obj["retryAfter"]?.jsonPrimitive?.intOrNull,
            )
        }

        if (obj["ready"]?.jsonPrimitive?.booleanOrNull == true) {
            val user = obj.decodeUser() ?: ChatUserProfile()
            return ChatRoomServerEvent.Ready(
                user = user,
                authExpiresAt = obj["authExpiresAt"]?.jsonPrimitive?.longOrNull ?: 0L,
                guestExpiresAt = obj["guestExpiresAt"]?.jsonPrimitive?.longOrNull ?: 0L,
            )
        }

        when (type) {
            "session" -> {
                val user = obj.decodeUser() ?: ChatUserProfile()
                return ChatRoomServerEvent.SessionEstablished(
                    user = user,
                    authExpiresAt = obj["authExpiresAt"]?.jsonPrimitive?.longOrNull ?: 0L,
                    guestExpiresAt = obj["guestExpiresAt"]?.jsonPrimitive?.longOrNull ?: 0L,
                    visibility = obj["visibility"]?.jsonPrimitive?.contentOrNull ?: "online",
                )
            }
            "room:members" -> {
                val users = obj["users"]?.jsonArray?.mapNotNull { elem ->
                    runCatching { TwilightJson.decodeFromJsonElement<ChatUserProfile>(elem) }.getOrNull()
                }.orEmpty()
                return ChatRoomServerEvent.MembersSnapshot(users)
            }
            "profile" -> {
                val user = obj.decodeUser()
                if (user != null) return ChatRoomServerEvent.MemberProfileUpdated(user)
            }
            "room:history" -> {
                val requestId = obj["requestId"]?.jsonPrimitive?.contentOrNull
                val code = obj["code"]?.jsonPrimitive?.contentOrNull
                val direction = obj["direction"]?.jsonPrimitive?.contentOrNull ?: "latest"
                val initial = obj["initial"]?.jsonPrimitive?.booleanOrNull == true
                val hasMore = obj["more"]?.jsonPrimitive?.booleanOrNull == true
                val oldestTs = obj["oldestTimestamp"]?.jsonPrimitive?.longOrNull ?: 0L
                val latestTs = obj["latestTimestamp"]?.jsonPrimitive?.longOrNull ?: 0L
                val truncated = obj["truncated"]?.jsonPrimitive?.booleanOrNull == true
                val messages = obj["messages"]?.jsonArray?.mapNotNull { elem ->
                    val msgObj = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
                    parseMessageReceived(msgObj, fallbackNow = false)
                }.orEmpty()
                return ChatRoomServerEvent.HistoryPage(
                    requestId = requestId,
                    initial = initial,
                    direction = direction,
                    messages = messages,
                    hasMore = hasMore,
                    oldestTimestamp = oldestTs,
                    latestTimestamp = latestTs,
                    truncated = truncated,
                    errorCode = code,
                )
            }
            "voice:ticket" -> {
                val requestId = obj["requestId"]?.jsonPrimitive?.contentOrNull.orEmpty()
                return ChatRoomServerEvent.VoiceTicketResult(
                    requestId = requestId,
                    ticket = obj["ticket"]?.jsonPrimitive?.contentOrNull,
                    code = obj["code"]?.jsonPrimitive?.contentOrNull,
                )
            }
            "voice:state" -> {
                val snapshotObj = runCatching { obj["snapshot"]?.jsonObject }.getOrNull()
                return ChatRoomServerEvent.VoiceStateChanged(
                    snapshot = VoiceProtocol.parsePresenceSnapshot(snapshotObj),
                )
            }
            "room:visibility" -> {
                return ChatRoomServerEvent.VisibilityUpdated(
                    requestId = obj["requestId"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    visibility = obj["visibility"]?.jsonPrimitive?.contentOrNull,
                    code = obj["code"]?.jsonPrimitive?.contentOrNull,
                )
            }
            "room:changes" -> {
                val changes = obj["changes"]?.let { runCatching { it.jsonArray }.getOrNull() }?.mapNotNull { elem ->
                    runCatching { elem.jsonObject }.getOrNull()?.let { parsePublicChange(it) }
                }.orEmpty()
                return ChatRoomServerEvent.RoomChanges(
                    verifiedAt = obj["verifiedAt"]?.jsonPrimitive?.longOrNull,
                    oldest = obj["oldest"]?.jsonPrimitive?.longOrNull,
                    floor = obj["floor"]?.jsonPrimitive?.longOrNull,
                    changes = changes,
                )
            }
            "room:reactions" -> {
                return ChatRoomServerEvent.ReactionsSnapshot(
                    oldest = obj["oldest"]?.jsonPrimitive?.longOrNull ?: 0L,
                    reactions = ReactionProtocol.parseReactionsSnapshot(obj["reactions"]),
                )
            }
        }

        val joined = obj["joined"]?.jsonPrimitive?.contentOrNull
        if (joined != null) {
            return ChatRoomServerEvent.MemberJoined(joined, obj.decodeUser())
        }

        val quit = obj["quit"]?.jsonPrimitive?.contentOrNull ?: obj["left"]?.jsonPrimitive?.contentOrNull
        if (quit != null) {
            return ChatRoomServerEvent.MemberLeft(quit, obj.decodeUser())
        }

        if (obj.containsKey("message")) {
            parseMessageReceived(obj, fallbackNow = true)?.let { return it }
        }

        return ChatRoomServerEvent.Ignored(type)
    }

    private fun parseMessageReceived(
        obj: JsonObject,
        fallbackNow: Boolean,
    ): ChatRoomServerEvent.MessageReceived? {
        val content = obj["message"]?.jsonPrimitive?.contentOrNull ?: return null
        val senderName = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val user = obj.decodeUser() ?: ChatUserProfile(displayName = senderName)
        val timestamp = obj["timestamp"]?.jsonPrimitive?.longOrNull
            ?: if (fallbackNow) Clock.System.now().toEpochMilliseconds() else return null
        val repeated = obj["repeated"]?.jsonPrimitive?.booleanOrNull == true
        return ChatRoomServerEvent.MessageReceived(
            senderName = senderName.ifBlank { user.displayName },
            message = content,
            timestamp = timestamp,
            user = user,
            repeated = repeated,
            clientMessageId = obj["clientMessageId"]?.jsonPrimitive?.contentOrNull,
            version = obj["version"]?.jsonPrimitive?.intOrNull ?: 0,
            editedAt = obj["editedAt"]?.jsonPrimitive?.longOrNull,
            recalled = obj["recalled"]?.jsonPrimitive?.booleanOrNull == true,
            unverified = obj["unverified"]?.jsonPrimitive?.booleanOrNull == true,
            replyVersion = obj["replyVersion"]?.jsonPrimitive?.intOrNull,
            replyVersions = parseReplyVersionsMap(obj["replyVersions"]),
            questionId = obj["questionId"]?.jsonPrimitive?.longOrNull,
            questionAt = obj["questionAt"]?.jsonPrimitive?.longOrNull,
            forwardedAs = obj["forwardedAs"]?.jsonPrimitive?.contentOrNull,
            reactions = ReactionProtocol.parseReactionGroups(obj["reactions"]),
        )
    }

    private fun parsePublicChange(obj: JsonObject): PublicMessageChange? {
        val timestamp = obj["timestamp"]?.jsonPrimitive?.longOrNull ?: return null
        return PublicMessageChange(
            timestamp = timestamp,
            message = obj["message"]?.jsonPrimitive?.contentOrNull,
            senderName = obj["name"]?.jsonPrimitive?.contentOrNull,
            user = obj.decodeUser(),
            version = obj["version"]?.jsonPrimitive?.intOrNull ?: 0,
            editedAt = obj["editedAt"]?.jsonPrimitive?.longOrNull,
            recalled = obj["recalled"]?.jsonPrimitive?.booleanOrNull == true,
            unverified = obj["unverified"]?.jsonPrimitive?.booleanOrNull == true,
            forwardedAs = obj["forwardedAs"]?.jsonPrimitive?.contentOrNull,
            questionId = obj["questionId"]?.jsonPrimitive?.longOrNull,
            questionAt = obj["questionAt"]?.jsonPrimitive?.longOrNull,
            reactions = ReactionProtocol.parseReactionGroups(obj["reactions"]),
        )
    }

    private fun parseReplyVersionsMap(elem: kotlinx.serialization.json.JsonElement?): Map<Long, Int> {
        val mapObj = elem as? JsonObject ?: return emptyMap()
        return buildMap {
            for ((k, v) in mapObj) {
                val id = k.toLongOrNull() ?: continue
                val ver = v.jsonPrimitive.intOrNull ?: continue
                put(id, ver)
            }
        }
    }

    private fun JsonObject.decodeUser(): ChatUserProfile? {
        val elem = this["user"] ?: return null
        return runCatching { TwilightJson.decodeFromJsonElement<ChatUserProfile>(elem) }.getOrNull()
    }
}

/**
 * Pure state machine tracking live online presence (`session` / `joined` / `quit` / `profile`)
 * separately from persisted historical verified room members (`room:members`).
 */
data class RoomPresenceState(
    val onlineByKey: Map<String, ChatUserProfile> = emptyMap(),
    val knownById: Map<String, ChatUserProfile> = emptyMap(),
) {
    val onlineMembers: List<ChatUserProfile>
        get() = onlineByKey.values
            .map { it.copy(online = true) }
            .sortedWith(
                compareByDescending<ChatUserProfile> { it.authenticated }
                    .thenBy { it.displayName.lowercase() },
            )

    val offlineMembers: List<ChatUserProfile>
        get() {
            val onlineIds = onlineByKey.values
                .mapNotNull { it.id.takeIf(String::isNotBlank) }
                .toSet()
            return knownById.values
                .filter { it.authenticated && it.id.isNotBlank() && it.id !in onlineIds }
                .map { it.copy(online = false) }
                .sortedBy { it.displayName.lowercase() }
        }

    fun onSessionEstablished(user: ChatUserProfile, visibility: String): RoomPresenceState {
        val key = memberKey(user)
        return if (visibility.isBlank() || visibility == "online") {
            copy(onlineByKey = onlineByKey + (key to user.copy(online = true)))
        } else {
            val nextKnown = if (visibility == "hidden" && user.id.isNotBlank()) {
                knownById - user.id
            } else {
                knownById
            }
            copy(onlineByKey = onlineByKey - key, knownById = nextKnown)
        }
    }

    fun onMemberJoined(name: String, user: ChatUserProfile?): RoomPresenceState {
        val base = user ?: ChatUserProfile(displayName = name)
        val normalized = if (base.displayName.isBlank()) base.copy(displayName = name) else base
        val onlineProfile = normalized.copy(online = true)
        return copy(onlineByKey = onlineByKey + (memberKey(onlineProfile) to onlineProfile))
    }

    fun onMemberLeft(name: String, user: ChatUserProfile?): RoomPresenceState {
        val targetId = user?.id?.takeIf(String::isNotBlank)
        val remaining = onlineByKey.filterValues { existing ->
            if (targetId != null && existing.id.isNotBlank()) {
                existing.id != targetId
            } else {
                existing.displayName != name
            }
        }
        return copy(onlineByKey = remaining)
    }

    fun onMemberProfileUpdated(user: ChatUserProfile): RoomPresenceState {
        val key = memberKey(user)
        val nextOnline = onlineByKey + (key to user.copy(online = true))
        val nextKnown = if (user.authenticated && user.id.isNotBlank() && user.id in knownById) {
            knownById + (user.id to user.copy(online = false))
        } else {
            knownById
        }
        return copy(onlineByKey = nextOnline, knownById = nextKnown)
    }

    fun onMembersSnapshot(users: List<ChatUserProfile>): RoomPresenceState {
        val verified = users
            .filter { it.authenticated && it.id.isNotBlank() }
            .associate { it.id to it.copy(online = false) }
        return copy(knownById = verified)
    }

    private fun memberKey(user: ChatUserProfile): String =
        user.id.ifBlank { "name:${user.displayName}" }
}
