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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageReactionGroup
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageVersionEntry
import moe.asahinahotaru.twilight.light.protocol.chatroom.PushAttentionFrame
import moe.asahinahotaru.twilight.light.protocol.chatroom.ReactionProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ReactionUpdateItem
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.connection.TransientTransportErrorClassifier
import moe.asahinahotaru.twilight.light.storage.createPlatformDbLock
import moe.asahinahotaru.twilight.light.storage.withLock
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
    val version: Int = 0,
    val editedAt: Long? = null,
    val recalled: Boolean = false,
    val replyVersion: Int? = null,
    val replyVersions: Map<Long, Int> = emptyMap(),
    val reactions: List<MessageReactionGroup> = emptyList(),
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
        val hasMembersSnapshot: Boolean = true,
        val hasHistoryPayload: Boolean = true,
        val messages: List<ManagedRoomMessage>,
        val hasMoreHistory: Boolean,
        val latestSeq: Long,
        val syncedAfterSeq: Long? = null,
        val changes: List<ManagedRoomMessage> = emptyList(),
        val changeCursor: Long = 0L,
        val moreChanges: Boolean = false,
        val reactionUpdates: List<ReactionUpdateItem> = emptyList(),
        val reactionCursor: Long = 0L,
        val moreReactions: Boolean = false,
    ) : ManagedRoomEvent

    data class VisibilityRequired(
        val requirement: VisibilityConsentRequirement,
        val authExpiresAt: Long,
    ) : ManagedRoomEvent

    data class MessageReceived(val message: ManagedRoomMessage) : ManagedRoomEvent
    data class MessageChanged(val message: ManagedRoomMessage) : ManagedRoomEvent
    data class RevisionResult(
        val requestId: String? = null,
        val current: ManagedRoomMessage? = null,
        val changed: Boolean = false,
        val versions: List<MessageVersionEntry>? = null,
        val code: String? = null,
    ) : ManagedRoomEvent
    data class ReactionUpdated(
        val target: Long,
        val reactions: List<MessageReactionGroup>,
        val reactionCursor: Long = 0L,
    ) : ManagedRoomEvent
    data class ReactionResult(
        val requestId: String? = null,
        val target: Long? = null,
        val emoji: String? = null,
        val active: Boolean? = null,
        val reactions: List<MessageReactionGroup>? = null,
        val reactionCursor: Long = 0L,
        val code: String? = null,
    ) : ManagedRoomEvent
    data class HistoryLoaded(
        val messages: List<ManagedRoomMessage>,
        val hasMore: Boolean,
        val requestId: String? = null,
        val direction: String = "before",
        val changes: List<ManagedRoomMessage> = emptyList(),
        val changeCursor: Long = 0L,
        val moreChanges: Boolean = false,
        val reactionUpdates: List<ReactionUpdateItem> = emptyList(),
        val reactionCursor: Long = 0L,
        val moreReactions: Boolean = false,
    ) : ManagedRoomEvent
    data class PresenceUpdated(val onlineIds: Set<String>, val members: List<ChatUserProfile>?) : ManagedRoomEvent
    data class RoomChanged(val room: ManagedRoomSummary) : ManagedRoomEvent
    data class VisibilityConfirmed(val visibility: String) : ManagedRoomEvent
    data class Error(val code: String, val requestId: String? = null) : ManagedRoomEvent
}

@Serializable
internal data class ManagedAuthFrame(
    val type: String = "auth",
    val requestId: String,
    val accessToken: String,
    val afterSeq: Long? = null,
    val changesAfter: Long? = null,
    val reactionsAfter: Long? = null,
)

@Serializable
private data class ManagedSendFrame(
    val type: String = "send",
    val requestId: String,
    val kind: String = "text",
    val text: String,
    val clientMessageId: String,
    val replyTo: Long? = null,
    val replyVersion: Int? = null,
    val replyVersions: Map<Long, Int>? = null,
)

@Serializable
internal data class ManagedRevisionFrame(
    val type: String = "revision",
    val requestId: String,
    val target: Long,
    val action: String,
    val operationId: String? = null,
    val version: Int? = null,
    val parts: List<String>? = null,
)

@Serializable
internal data class ManagedReactionFrame(
    val type: String = "reaction",
    val requestId: String,
    val target: Long,
    val emoji: String,
)

@Serializable
private data class ManagedVisibilityConfirmFrame(
    val type: String = "room:visibility",
    val requestId: String,
    val visibility: String,
    val confirmPolicy: String? = null,
)

@Serializable
internal data class ManagedHistoryRequestFrame(
    val type: String = "history",
    val requestId: String,
    val beforeSeq: Long? = null,
    val afterSeq: Long? = null,
    val changesAfter: Long? = null,
    val reactionsAfter: Long? = null,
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

    private val wakeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var connectionJob: Job? = null
    private var leaseJob: Job? = null
    private var activeSession: DefaultClientWebSocketSession? = null
    private val directionLock = createPlatformDbLock()
    private val pendingHistoryDirections = mutableMapOf<String, String>()

    fun wakeReconnect() {
        wakeSignal.tryEmit(Unit)
    }

    private suspend fun delayOrWake(waitMs: Long): Boolean {
        if (waitMs <= 0L) return false
        return withTimeoutOrNull(waitMs) {
            wakeSignal.first()
            true
        } == true
    }

    fun connect(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
        initialAfterSeqProvider: suspend () -> Long? = { null },
        initialSyncCursorsProvider: suspend () -> Pair<Long?, Long?> = { null to null },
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
                    val waitMs = backoffMs(attempt++)
                    TwilightLogBuffer.warn("ManagedWS", "Room '$roomId' token error: ${e.message}; retrying in ${waitMs}ms")
                    if (TransientTransportErrorClassifier.isTransient(e)) {
                        _connectionState.value = RoomConnectionState.RECONNECTING
                    } else {
                        _connectionState.value = RoomConnectionState.ERROR
                        _events.tryEmit(ManagedRoomEventEnvelope(roomId, ManagedRoomEvent.Error(e.message ?: "auth_required")))
                    }
                    if (delayOrWake(waitMs)) attempt = 0
                    continue
                }

                val wsUrl = "${server.wsBaseUrl}/api/rooms/$roomId/websocket"
                val initialAfterSeq = runCatching { initialAfterSeqProvider() }.getOrNull()?.takeIf { it > 0L }
                val (initialChangesAfter, initialReactionsAfter) = runCatching { initialSyncCursorsProvider() }
                    .getOrDefault(null to null)
                TwilightLogBuffer.info(
                    "ManagedWS",
                    "Connecting managed room '$roomId' (attempt=$attempt, afterSeq=$initialAfterSeq, changesAfter=$initialChangesAfter, reactionsAfter=$initialReactionsAfter)",
                )
                try {
                    httpClient.webSocket(urlString = wsUrl) {
                        activeSession = this
                        var awaitingInitialReady = true
                        send(
                            Frame.Text(
                                TwilightJson.encodeToString(
                                    ManagedAuthFrame.serializer(),
                                    ManagedAuthFrame(
                                        requestId = ChatRoomProtocol.generateClientMessageId(),
                                        accessToken = token,
                                        afterSeq = initialAfterSeq,
                                        changesAfter = initialChangesAfter,
                                        reactionsAfter = initialReactionsAfter,
                                    ),
                                ),
                            ),
                        )

                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            val parsedRaw = parseFrame(frame.readText()) ?: continue
                            val parsed = when (parsedRaw) {
                                is ManagedRoomEvent.Ready -> {
                                    val syncedAfter = if (awaitingInitialReady) initialAfterSeq else null
                                    awaitingInitialReady = false
                                    parsedRaw.copy(syncedAfterSeq = syncedAfter)
                                }
                                is ManagedRoomEvent.HistoryLoaded -> {
                                    val trackedDir = parsedRaw.requestId?.let { rid ->
                                        directionLock.withLock { pendingHistoryDirections.remove(rid) }
                                    }
                                    if (trackedDir != null) parsedRaw.copy(direction = trackedDir) else parsedRaw
                                }
                                else -> parsedRaw
                            }
                            when (parsed) {
                                is ManagedRoomEvent.Ready -> {
                                    attempt = 0
                                    _connectionState.value = RoomConnectionState.CONNECTED
                                    TwilightLogBuffer.info(
                                        "ManagedWS",
                                        "Room '$roomId' ready (msgs=${parsed.messages.size}, more=${parsed.hasMoreHistory}, syncedAfterSeq=${parsed.syncedAfterSeq})",
                                    )
                                    scheduleLeaseRenewal(this, roomId, parsed.authExpiresAt, accessTokenProvider)
                                }
                                is ManagedRoomEvent.VisibilityRequired -> {
                                    attempt = 0
                                    _connectionState.value = RoomConnectionState.CONNECTED
                                    TwilightLogBuffer.info("ManagedWS", "Room '$roomId' requires visibility consent (${parsed.requirement.requiredPolicy})")
                                    scheduleLeaseRenewal(this, roomId, parsed.authExpiresAt, accessTokenProvider)
                                }
                                is ManagedRoomEvent.Error -> {
                                    TwilightLogBuffer.warn("ManagedWS", "Room '$roomId' error: ${parsed.code}")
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
                    TwilightLogBuffer.warn("ManagedWS", "Room '$roomId' connection dropped: ${e.message}", e)
                    if (!TransientTransportErrorClassifier.isTransient(e)) {
                        _events.tryEmit(ManagedRoomEventEnvelope(roomId, ManagedRoomEvent.Error(e.message ?: "ws_error")))
                    }
                } finally {
                    leaseJob?.cancel()
                    leaseJob = null
                    activeSession = null
                    directionLock.withLock { pendingHistoryDirections.clear() }
                }

                if (!isActive) break
                val waitMs = backoffMs(attempt++)
                TwilightLogBuffer.debug("ManagedWS", "Room '$roomId' reconnecting in ${waitMs}ms (attempt=$attempt)")
                _connectionState.value = RoomConnectionState.RECONNECTING
                if (delayOrWake(waitMs)) attempt = 0
            }
        }
    }

    suspend fun sendMessage(
        text: String,
        clientMessageId: String,
        replyToSeq: Long? = null,
        kind: String = "text",
        replyVersion: Int? = null,
        replyVersions: Map<Long, Int>? = null,
    ): Boolean {
        val session = activeSession ?: return false
        if (kind == "text" && !ChatRoomProtocol.isValidMessage(text)) return false
        val frame = ManagedSendFrame(
            requestId = ChatRoomProtocol.generateClientMessageId(),
            kind = kind,
            text = text,
            clientMessageId = clientMessageId,
            replyTo = replyToSeq,
            replyVersion = replyVersion,
            replyVersions = replyVersions?.takeIf { it.size > 1 },
        )
        return runCatching {
            session.send(Frame.Text(TwilightJson.encodeToString(ManagedSendFrame.serializer(), frame)))
            true
        }.getOrDefault(false)
    }

    suspend fun sendRevision(
        target: Long,
        action: String,
        operationId: String? = null,
        version: Int? = null,
        parts: List<String>? = null,
    ): String? {
        val session = activeSession ?: return null
        val reqId = ChatRoomProtocol.generateClientMessageId()
        val frame = ManagedRevisionFrame(
            requestId = reqId,
            target = target,
            action = action,
            operationId = operationId,
            version = version,
            parts = parts,
        )
        return runCatching {
            session.send(Frame.Text(TwilightJson.encodeToString(ManagedRevisionFrame.serializer(), frame)))
            reqId
        }.getOrNull()
    }

    suspend fun sendReaction(target: Long, emoji: String): String? {
        val session = activeSession ?: return null
        val reqId = ChatRoomProtocol.generateClientMessageId()
        val frame = ManagedReactionFrame(
            requestId = reqId,
            target = target,
            emoji = emoji,
        )
        return runCatching {
            session.send(Frame.Text(TwilightJson.encodeToString(ManagedReactionFrame.serializer(), frame)))
            reqId
        }.getOrNull()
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
        val reqId = ChatRoomProtocol.generateClientMessageId()
        directionLock.withLock { pendingHistoryDirections[reqId] = "before" }
        val frame = ManagedHistoryRequestFrame(
            requestId = reqId,
            beforeSeq = beforeSeq,
        )
        return runCatching {
            session.send(
                Frame.Text(TwilightJson.encodeToString(ManagedHistoryRequestFrame.serializer(), frame)),
            )
            true
        }.getOrElse {
            directionLock.withLock { pendingHistoryDirections.remove(reqId) }
            false
        }
    }

    suspend fun requestNewerHistory(
        afterSeq: Long,
        changesAfter: Long? = null,
        reactionsAfter: Long? = null,
    ): Boolean {
        val session = activeSession ?: return false
        val reqId = ChatRoomProtocol.generateClientMessageId()
        directionLock.withLock { pendingHistoryDirections[reqId] = "after" }
        val frame = ManagedHistoryRequestFrame(
            requestId = reqId,
            afterSeq = afterSeq,
            changesAfter = changesAfter,
            reactionsAfter = reactionsAfter,
        )
        return runCatching {
            session.send(
                Frame.Text(TwilightJson.encodeToString(ManagedHistoryRequestFrame.serializer(), frame)),
            )
            true
        }.getOrElse {
            directionLock.withLock { pendingHistoryDirections.remove(reqId) }
            false
        }
    }

    suspend fun requestCursorSync(
        changesAfter: Long? = null,
        reactionsAfter: Long? = null,
    ): Boolean {
        if (changesAfter == null && reactionsAfter == null) return false
        val session = activeSession ?: return false
        val reqId = ChatRoomProtocol.generateClientMessageId()
        directionLock.withLock { pendingHistoryDirections[reqId] = "sync" }
        val frame = ManagedHistoryRequestFrame(
            requestId = reqId,
            afterSeq = Long.MAX_VALUE / 2,
            changesAfter = changesAfter,
            reactionsAfter = reactionsAfter,
        )
        return runCatching {
            session.send(
                Frame.Text(TwilightJson.encodeToString(ManagedHistoryRequestFrame.serializer(), frame)),
            )
            true
        }.getOrElse {
            directionLock.withLock { pendingHistoryDirections.remove(reqId) }
            false
        }
    }

    suspend fun sendPushAttention(deviceKey: String, viewing: Boolean): Boolean {
        val session = activeSession ?: return false
        if (!PUSH_DEVICE_KEY_REGEX.matches(deviceKey)) return false
        val frame = PushAttentionFrame(
            requestId = ChatRoomProtocol.generateClientMessageId(),
            device = deviceKey,
            viewing = viewing,
        )
        return runCatching {
            session.send(Frame.Text(TwilightJson.encodeToString(PushAttentionFrame.serializer(), frame)))
            true
        }.getOrDefault(false)
    }

    fun disconnect() {
        val wasConnected = connectionJob != null || activeSession != null
        leaseJob?.cancel()
        leaseJob = null
        connectionJob?.cancel()
        connectionJob = null
        activeSession = null
        directionLock.withLock { pendingHistoryDirections.clear() }
        _connectionState.value = RoomConnectionState.DISCONNECTED
        if (wasConnected) {
            TwilightLogBuffer.debug("ManagedWS", "Disconnected managed room WebSocket")
        }
    }

    private fun scheduleLeaseRenewal(
        session: DefaultClientWebSocketSession,
        roomId: String,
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
                                afterSeq = null,
                            ),
                        ),
                    ),
                )
                TwilightLogBuffer.debug("ManagedWS", "Room '$roomId' lease renewed")
            } catch (e: Exception) {
                TwilightLogBuffer.warn("ManagedWS", "Room '$roomId' lease renewal failed: ${e.message}")
            }
        }
    }

    private fun backoffMs(attempt: Int): Long = min(15_000L, 1_000L shl min(attempt, 4))

    companion object {
        private val PUSH_DEVICE_KEY_REGEX = Regex("^[a-f0-9]{64}$")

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
                    val hasMembersSnapshot = obj.containsKey("members")
                    val hasHistoryPayload = obj.containsKey("messages") || obj.containsKey("more")
                    val members = if (hasMembersSnapshot) parseMembers(obj) else emptyList()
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
                        hasMembersSnapshot = hasMembersSnapshot,
                        hasHistoryPayload = hasHistoryPayload,
                        messages = messages,
                        hasMoreHistory = obj["more"]?.jsonPrimitive?.booleanOrNull == true,
                        latestSeq = obj["latestSeq"]?.jsonPrimitive?.longOrNull ?: 0L,
                        changes = parseMessageList(obj["changes"]),
                        changeCursor = obj["changeCursor"]?.jsonPrimitive?.longOrNull ?: 0L,
                        moreChanges = obj["moreChanges"]?.jsonPrimitive?.booleanOrNull == true,
                        reactionUpdates = ReactionProtocol.parseReactionUpdates(obj["reactionUpdates"]),
                        reactionCursor = obj["reactionCursor"]?.jsonPrimitive?.longOrNull ?: 0L,
                        moreReactions = obj["moreReactions"]?.jsonPrimitive?.booleanOrNull == true,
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
                "message:changed" -> {
                    val msgObj = obj["current"]?.let { runCatching { it.jsonObject }.getOrNull() }
                        ?: obj["message"]?.let { runCatching { it.jsonObject }.getOrNull() }
                        ?: return null
                    parseSingleMessage(msgObj)?.let { ManagedRoomEvent.MessageChanged(it) }
                }
                "revision" -> {
                    val current = obj["current"]?.let { runCatching { it.jsonObject }.getOrNull() }
                        ?.let { parseSingleMessage(it) }
                    val versions = obj["versions"]?.let { runCatching { it.jsonArray }.getOrNull() }?.mapNotNull { elem ->
                        runCatching { TwilightJson.decodeFromJsonElement<MessageVersionEntry>(elem) }.getOrNull()
                    }
                    ManagedRoomEvent.RevisionResult(
                        requestId = obj["requestId"]?.jsonPrimitive?.contentOrNull,
                        current = current,
                        changed = obj["changed"]?.jsonPrimitive?.booleanOrNull == true,
                        versions = versions,
                        code = obj["code"]?.jsonPrimitive?.contentOrNull,
                    )
                }
                "message:reaction" -> {
                    val target = obj["target"]?.jsonPrimitive?.longOrNull ?: return null
                    ManagedRoomEvent.ReactionUpdated(
                        target = target,
                        reactions = ReactionProtocol.parseReactionGroups(obj["reactions"]),
                        reactionCursor = obj["reactionCursor"]?.jsonPrimitive?.longOrNull ?: 0L,
                    )
                }
                "reaction" -> {
                    val reactions = if (obj.containsKey("reactions")) {
                        ReactionProtocol.parseReactionGroups(obj["reactions"])
                    } else {
                        null
                    }
                    ManagedRoomEvent.ReactionResult(
                        requestId = obj["requestId"]?.jsonPrimitive?.contentOrNull,
                        target = obj["target"]?.jsonPrimitive?.longOrNull,
                        emoji = obj["emoji"]?.jsonPrimitive?.contentOrNull,
                        active = obj["active"]?.jsonPrimitive?.booleanOrNull,
                        reactions = reactions,
                        reactionCursor = obj["reactionCursor"]?.jsonPrimitive?.longOrNull ?: 0L,
                        code = obj["code"]?.jsonPrimitive?.contentOrNull,
                    )
                }
                "history" -> {
                    ManagedRoomEvent.HistoryLoaded(
                        messages = parseMessages(obj),
                        hasMore = obj["more"]?.jsonPrimitive?.booleanOrNull == true,
                        requestId = obj["requestId"]?.jsonPrimitive?.contentOrNull,
                        changes = parseMessageList(obj["changes"]),
                        changeCursor = obj["changeCursor"]?.jsonPrimitive?.longOrNull ?: 0L,
                        moreChanges = obj["moreChanges"]?.jsonPrimitive?.booleanOrNull == true,
                        reactionUpdates = ReactionProtocol.parseReactionUpdates(obj["reactionUpdates"]),
                        reactionCursor = obj["reactionCursor"]?.jsonPrimitive?.longOrNull ?: 0L,
                        moreReactions = obj["moreReactions"]?.jsonPrimitive?.booleanOrNull == true,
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
                    val requestId = obj["requestId"]?.jsonPrimitive?.contentOrNull
                    ManagedRoomEvent.Error(code = code, requestId = requestId)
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

        private fun parseMessages(obj: JsonObject): List<ManagedRoomMessage> =
            parseMessageList(obj["messages"])

        private fun parseMessageList(elem: kotlinx.serialization.json.JsonElement?): List<ManagedRoomMessage> {
            val arr = elem?.let { runCatching { it.jsonArray }.getOrNull() } ?: return emptyList()
            return arr.mapNotNull { item ->
                runCatching { item.jsonObject }.getOrNull()?.let { parseSingleMessage(it) }
            }
        }

        private fun parseSingleMessage(obj: JsonObject): ManagedRoomMessage? {
            val recalled = obj["recalled"]?.jsonPrimitive?.booleanOrNull == true
            val text = obj["text"]?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
                ?: if (recalled) "" else return null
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
            val normalizedText = if (!recalled && kind == "sticker" && '/' in text) {
                "[${text.replace('/', '_')}]"
            } else {
                text
            }
            val replyVersions = (obj["replyVersions"] as? JsonObject)?.let { mapObj ->
                buildMap {
                    for ((k, v) in mapObj) {
                        val id = k.toLongOrNull() ?: continue
                        val ver = v.jsonPrimitive.intOrNull ?: continue
                        put(id, ver)
                    }
                }
            }.orEmpty()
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
                version = obj["version"]?.jsonPrimitive?.intOrNull ?: 0,
                editedAt = obj["editedAt"]?.jsonPrimitive?.longOrNull,
                recalled = recalled,
                replyVersion = obj["replyVersion"]?.jsonPrimitive?.intOrNull,
                replyVersions = replyVersions,
                reactions = if (recalled) emptyList() else ReactionProtocol.parseReactionGroups(obj["reactions"]),
            )
        }
    }
}
