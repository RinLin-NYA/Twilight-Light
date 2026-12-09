/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.rooms

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import kotlin.math.min
import kotlin.time.Clock

@Serializable
data class ManagedRoomMessage(
    val seq: Long = 0L,
    val senderId: String = "",
    val senderName: String = "",
    val senderAvatarUrl: String? = null,
    val kind: String = "text",
    val text: String = "",
    val replyTo: Long? = null,
    val clientMessageId: String? = null,
    val timestamp: Long = 0L,
)

data class VisibilityConsentRequirement(
    val room: ManagedRoomSummary,
    val currentVisibility: String,
    val requiredPolicy: String,
) {
    val allowedChoices: List<String>
        get() = when (requiredPolicy) {
            "online" -> listOf("online")
            "offline" -> listOf("online", "offline")
            else -> listOf("online", "offline", "hidden")
        }
}

sealed interface ManagedRoomEvent {
    data class Ready(
        val room: ManagedRoomSummary,
        val role: String,
        val user: ChatUserProfile,
        val visibility: String,
        val authExpiresAt: Long,
        val onlineIds: Set<String>,
        val members: List<ChatUserProfile>,
        val messages: List<ManagedRoomMessage>,
        val hasMoreHistory: Boolean,
        val latestSeq: Long,
    ) : ManagedRoomEvent

    data class VisibilityRequired(
        val requirement: VisibilityConsentRequirement,
        val authExpiresAt: Long,
    ) : ManagedRoomEvent

    data class MessageReceived(val message: ManagedRoomMessage) : ManagedRoomEvent
    data class HistoryLoaded(val messages: List<ManagedRoomMessage>, val hasMore: Boolean) : ManagedRoomEvent
    data class PresenceUpdated(val onlineIds: Set<String>, val members: List<ChatUserProfile>?) : ManagedRoomEvent
    data class RoomChanged(val room: ManagedRoomSummary) : ManagedRoomEvent
    data class VisibilityConfirmed(val visibility: String) : ManagedRoomEvent
    data class Error(val code: String) : ManagedRoomEvent
}

@Serializable
private data class ManagedAuthFrame(
    val type: String = "auth",
    val requestId: String,
    val accessToken: String,
)

@Serializable
private data class ManagedSendFrame(
    val type: String = "send",
    val requestId: String,
    val kind: String = "text",
    val text: String,
    val clientMessageId: String,
    val replyTo: Long? = null,
)

@Serializable
private data class ManagedVisibilityConfirmFrame(
    val type: String = "room:visibility",
    val requestId: String,
    val visibility: String,
    val confirmPolicy: String? = null,
)

@Serializable
private data class ManagedHistoryRequestFrame(
    val type: String = "history",
    val requestId: String,
    val beforeSeq: Long? = null,
    val afterSeq: Long? = null,
)

data class ManagedRoomEventEnvelope(
    val roomId: String,
    val event: ManagedRoomEvent,
)

/**
 * Single-active WebSocket client for Nightcord Managed Rooms (/api/rooms/{r_xxx}/websocket).
 * Supports 4-minute lease renewal and blocking room:visibility-required consent.
 */
class ManagedRoomSocketClient(
    private val scope: CoroutineScope,
) {
    private val _connectionState = MutableStateFlow(RoomConnectionState.DISCONNECTED)
    val connectionState: StateFlow<RoomConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<ManagedRoomEventEnvelope>(extraBufferCapacity = 128)
    val events: SharedFlow<ManagedRoomEventEnvelope> = _events.asSharedFlow()

    private var connectionJob: Job? = null
    private var leaseJob: Job? = null
    private var activeSession: DefaultClientWebSocketSession? = null

    fun connect(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
    ) {
        disconnect()
        connectionJob = scope.launch {
            var attempt = 0
            var forceRefresh = false
            while (isActive) {
                _connectionState.value = if (attempt == 0) {
                    RoomConnectionState.CONNECTING
                } else {
                    RoomConnectionState.RECONNECTING
                }

                val token = try {
                    accessTokenProvider(forceRefresh).also { forceRefresh = false }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _connectionState.value = RoomConnectionState.ERROR
                    _events.tryEmit(ManagedRoomEventEnvelope(roomId, ManagedRoomEvent.Error(e.message ?: "auth_required")))
                    delay(backoffMs(attempt++))
                    continue
                }

                val wsUrl = "${server.wsBaseUrl}/api/rooms/$roomId/websocket"
                try {
                    httpClient.webSocket(urlString = wsUrl) {
                        activeSession = this
                        send(
                            Frame.Text(
                                TwilightJson.encodeToString(
                                    ManagedAuthFrame.serializer(),
                                    ManagedAuthFrame(
                                        requestId = ChatRoomProtocol.generateClientMessageId(),
                                        accessToken = token,
                                    ),
                                ),
                            ),
                        )

                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            val parsed = parseFrame(frame.readText()) ?: continue
                            when (parsed) {
                                is ManagedRoomEvent.Ready -> {
                                    attempt = 0
                                    _connectionState.value = RoomConnectionState.CONNECTED
                                    scheduleLeaseRenewal(this, parsed.authExpiresAt, accessTokenProvider)
                                }
                                is ManagedRoomEvent.VisibilityRequired -> {
                                    attempt = 0
                                    _connectionState.value = RoomConnectionState.CONNECTED
                                    scheduleLeaseRenewal(this, parsed.authExpiresAt, accessTokenProvider)
                                }
                                is ManagedRoomEvent.Error -> {
                                    if (parsed.code == "login_required") forceRefresh = true
                                }
                                else -> Unit
                            }
                            _events.emit(ManagedRoomEventEnvelope(roomId, parsed))
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _events.tryEmit(ManagedRoomEventEnvelope(roomId, ManagedRoomEvent.Error(e.message ?: "ws_error")))
                } finally {
                    leaseJob?.cancel()
                    leaseJob = null
                    activeSession = null
                }

                if (!isActive) break
                _connectionState.value = RoomConnectionState.RECONNECTING
                delay(backoffMs(attempt++))
            }
        }
    }

    suspend fun sendMessage(
        text: String,
        clientMessageId: String,
        replyToSeq: Long? = null,
        kind: String = "text",
    ): Boolean {
        val session = activeSession ?: return false
        if (kind == "text" && !ChatRoomProtocol.isValidMessage(text)) return false
        val frame = ManagedSendFrame(
            requestId = ChatRoomProtocol.generateClientMessageId(),
            kind = kind,
            text = text,
            clientMessageId = clientMessageId,
            replyTo = replyToSeq,
        )
        return runCatching {
            session.send(Frame.Text(TwilightJson.encodeToString(ManagedSendFrame.serializer(), frame)))
            true
        }.getOrDefault(false)
    }

    suspend fun confirmVisibility(visibility: String, confirmPolicy: String?): Boolean {
        val session = activeSession ?: return false
        val frame = ManagedVisibilityConfirmFrame(
            requestId = ChatRoomProtocol.generateClientMessageId(),
            visibility = visibility,
            confirmPolicy = confirmPolicy,
        )
        return runCatching {
            session.send(
                Frame.Text(TwilightJson.encodeToString(ManagedVisibilityConfirmFrame.serializer(), frame)),
            )
            true
        }.getOrDefault(false)
    }

    suspend fun requestOlderHistory(beforeSeq: Long): Boolean {
        val session = activeSession ?: return false
        val frame = ManagedHistoryRequestFrame(
            requestId = ChatRoomProtocol.generateClientMessageId(),
            beforeSeq = beforeSeq,
        )
        return runCatching {
            session.send(
                Frame.Text(TwilightJson.encodeToString(ManagedHistoryRequestFrame.serializer(), frame)),
            )
            true
        }.getOrDefault(false)
    }

    suspend fun requestNewerHistory(afterSeq: Long): Boolean {
        val session = activeSession ?: return false
        val frame = ManagedHistoryRequestFrame(
            requestId = ChatRoomProtocol.generateClientMessageId(),
            afterSeq = afterSeq,
        )
        return runCatching {
            session.send(
                Frame.Text(TwilightJson.encodeToString(ManagedHistoryRequestFrame.serializer(), frame)),
            )
            true
        }.getOrDefault(false)
    }

    fun disconnect() {
        leaseJob?.cancel()
        leaseJob = null
        connectionJob?.cancel()
        connectionJob = null
        activeSession = null
        _connectionState.value = RoomConnectionState.DISCONNECTED
    }

    private fun scheduleLeaseRenewal(
        session: DefaultClientWebSocketSession,
        authExpiresAtMs: Long,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
    ) {
        if (authExpiresAtMs <= 0L) return
        leaseJob?.cancel()
        leaseJob = scope.launch {
            val now = Clock.System.now().toEpochMilliseconds()
            val waitMs = (authExpiresAtMs - now - 30_000L).coerceAtLeast(10_000L)
            delay(waitMs)
            if (activeSession !== session) return@launch
            try {
                val fresh = accessTokenProvider(false)
                session.send(
                    Frame.Text(
                        TwilightJson.encodeToString(
                            ManagedAuthFrame.serializer(),
                            ManagedAuthFrame(
                                requestId = ChatRoomProtocol.generateClientMessageId(),
                                accessToken = fresh,
                            ),
                        ),
                    ),
                )
            } catch (_: Exception) {
                // Reconnect loop handles lease renewal failure
            }
        }
    }

    private fun backoffMs(attempt: Int): Long = min(15_000L, 1_000L shl min(attempt, 4))

    companion object {
        fun parseFrame(rawJson: String): ManagedRoomEvent? {
            val obj = runCatching { TwilightJson.parseToJsonElement(rawJson).jsonObject }.getOrNull()
                ?: return null
            return when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                "ready" -> {
                    val room = obj["room"]?.let {
                        runCatching { TwilightJson.decodeFromJsonElement<ManagedRoomSummary>(it) }.getOrNull()
                    } ?: return null
                    val user = obj["user"]?.let {
                        runCatching { TwilightJson.decodeFromJsonElement<ChatUserProfile>(it) }.getOrNull()
                    } ?: ChatUserProfile()
                    val onlineIds = obj["online"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        ?.toSet()
                        .orEmpty()
                    val members = parseMembers(obj)
                    val messages = parseMessages(obj)
                    ManagedRoomEvent.Ready(
                        room = room,
                        role = obj["role"]?.jsonPrimitive?.contentOrNull ?: "member",
                        user = user,
                        visibility = obj["visibility"]?.jsonPrimitive?.contentOrNull ?: "online",
                        authExpiresAt = obj["authExpiresAt"]?.jsonPrimitive?.longOrNull
                            ?: obj["expiresAt"]?.jsonPrimitive?.longOrNull
                            ?: 0L,
                        onlineIds = onlineIds,
                        members = members,
                        messages = messages,
                        hasMoreHistory = obj["more"]?.jsonPrimitive?.booleanOrNull == true,
                        latestSeq = obj["latestSeq"]?.jsonPrimitive?.longOrNull ?: 0L,
                    )
                }
                "room:visibility-required" -> {
                    val room = obj["room"]?.let {
                        runCatching { TwilightJson.decodeFromJsonElement<ManagedRoomSummary>(it) }.getOrNull()
                    } ?: return null
                    ManagedRoomEvent.VisibilityRequired(
                        requirement = VisibilityConsentRequirement(
                            room = room,
                            currentVisibility = obj["visibility"]?.jsonPrimitive?.contentOrNull ?: "hidden",
                            requiredPolicy = room.visibilityPolicy,
                        ),
                        authExpiresAt = obj["authExpiresAt"]?.jsonPrimitive?.longOrNull
                            ?: obj["expiresAt"]?.jsonPrimitive?.longOrNull
                            ?: 0L,
                    )
                }
                "message", "ack" -> {
                    val msgObj = obj["message"]?.let { runCatching { it.jsonObject }.getOrNull() }
                        ?: return null
                    parseSingleMessage(msgObj)?.let { ManagedRoomEvent.MessageReceived(it) }
                }
                "history" -> {
                    ManagedRoomEvent.HistoryLoaded(
                        messages = parseMessages(obj),
                        hasMore = obj["more"]?.jsonPrimitive?.booleanOrNull == true,
                    )
                }
                "presence" -> {
                    val onlineIds = obj["online"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        ?.toSet()
                        .orEmpty()
                    val members = if (obj.containsKey("members")) parseMembers(obj) else null
                    ManagedRoomEvent.PresenceUpdated(onlineIds, members)
                }
                "changed" -> {
                    val room = obj["room"]?.let {
                        runCatching { TwilightJson.decodeFromJsonElement<ManagedRoomSummary>(it) }.getOrNull()
                    } ?: return null
                    ManagedRoomEvent.RoomChanged(room)
                }
                "room:visibility" -> {
                    val vis = obj["visibility"]?.jsonPrimitive?.contentOrNull ?: return null
                    ManagedRoomEvent.VisibilityConfirmed(vis)
                }
                "error" -> {
                    val code = obj["code"]?.jsonPrimitive?.contentOrNull ?: "unknown_error"
                    ManagedRoomEvent.Error(code)
                }
                else -> null
            }
        }

        private fun parseMembers(obj: JsonObject): List<ChatUserProfile> {
            val arr = obj["members"]?.jsonArray ?: return emptyList()
            return arr.mapNotNull { elem ->
                val item = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
                val profileElem = item["profile"] ?: item["user"] ?: elem
                runCatching { TwilightJson.decodeFromJsonElement<ChatUserProfile>(profileElem) }.getOrNull()
            }
        }

        private fun parseMessages(obj: JsonObject): List<ManagedRoomMessage> {
            val arr = obj["messages"]?.jsonArray ?: return emptyList()
            return arr.mapNotNull { elem ->
                runCatching { elem.jsonObject }.getOrNull()?.let { parseSingleMessage(it) }
            }
        }

        private fun parseSingleMessage(obj: JsonObject): ManagedRoomMessage? {
            val text = obj["text"]?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
                ?: return null
            val senderObj = obj["sender"]?.let { runCatching { it.jsonObject }.getOrNull() }
                ?: obj["user"]?.let { runCatching { it.jsonObject }.getOrNull() }
            val senderId = obj["senderId"]?.jsonPrimitive?.contentOrNull
                ?: senderObj?.get("id")?.jsonPrimitive?.contentOrNull
                ?: ""
            val senderName = senderObj?.get("displayName")?.jsonPrimitive?.contentOrNull
                ?: obj["senderName"]?.jsonPrimitive?.contentOrNull
                ?: senderId.removePrefix("sekai:").ifBlank { "Member" }
            val avatar = senderObj?.get("avatarUrl")?.jsonPrimitive?.contentOrNull
            val kind = obj["kind"]?.jsonPrimitive?.contentOrNull ?: "text"
            val normalizedText = if (kind == "sticker" && '/' in text) {
                "[${text.replace('/', '_')}]"
            } else {
                text
            }
            return ManagedRoomMessage(
                seq = obj["seq"]?.jsonPrimitive?.longOrNull ?: 0L,
                senderId = senderId,
                senderName = senderName,
                senderAvatarUrl = avatar,
                kind = kind,
                text = normalizedText,
                replyTo = obj["replyTo"]?.jsonPrimitive?.longOrNull,
                clientMessageId = obj["clientMessageId"]?.jsonPrimitive?.contentOrNull,
                timestamp = obj["timestamp"]?.jsonPrimitive?.longOrNull
                    ?: Clock.System.now().toEpochMilliseconds(),
            )
        }
    }
}
