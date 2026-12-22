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

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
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
import moe.asahinahotaru.twilight.light.auth.guest.GuestSession
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.protocol.connection.PublicRoomConnectPacer
import moe.asahinahotaru.twilight.light.protocol.connection.TransientTransportErrorClassifier
import kotlin.math.min
import kotlin.time.Clock

enum class RoomConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR,
}

data class PublicRoomEventEnvelope(
    val roomId: String,
    val event: ChatRoomServerEvent,
)

/**
 * Manages a live Nightcord ChatRoom WebSocket connection with first-frame auth and backoff reconnect.
 */
class ChatRoomSocketClient(
    private val scope: CoroutineScope,
    private val platformInfo: PlatformInfo,
) {
    private val _connectionState = MutableStateFlow(RoomConnectionState.DISCONNECTED)
    val connectionState: StateFlow<RoomConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<PublicRoomEventEnvelope>(extraBufferCapacity = 128)
    val events: SharedFlow<PublicRoomEventEnvelope> = _events.asSharedFlow()

    private val wakeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var connectionJob: Job? = null
    private var leaseRenewalJob: Job? = null
    private var activeSession: DefaultClientWebSocketSession? = null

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

    fun connectGuest(
        httpClient: HttpClient,
        serverProfile: ServerProfile,
        roomId: String,
        nickname: String,
        guestSessionProvider: suspend (forceRefresh: Boolean) -> GuestSession,
        pacer: PublicRoomConnectPacer? = null,
        isHighPriorityProvider: () -> Boolean = { true },
    ) {
        disconnect()
        connectionJob = scope.launch {
            var attempt = 0
            var forceRefreshGuest = false
            while (isActive) {
                _connectionState.value = if (attempt == 0) {
                    RoomConnectionState.CONNECTING
                } else {
                    RoomConnectionState.RECONNECTING
                }

                pacer?.acquirePermit(
                    roomId = roomId,
                    highPriority = isHighPriorityProvider(),
                    isRenewal = false,
                )

                val guestSession = try {
                    guestSessionProvider(forceRefreshGuest).also { forceRefreshGuest = false }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val waitMs = backoffMs(attempt++)
                    TwilightLogBuffer.warn("PublicWS", "Room '$roomId' guest session failed: ${e.message}; retrying in ${waitMs}ms")
                    if (TransientTransportErrorClassifier.isTransient(e)) {
                        _connectionState.value = RoomConnectionState.RECONNECTING
                    } else {
                        _connectionState.value = RoomConnectionState.ERROR
                        _events.tryEmit(
                            PublicRoomEventEnvelope(
                                roomId = roomId,
                                event = ChatRoomServerEvent.ServerError(
                                    message = e.message ?: "Failed to obtain guest session",
                                    code = "guest_session_error",
                                ),
                            ),
                        )
                    }
                    if (delayOrWake(waitMs)) attempt = 0
                    continue
                }

                val wsUrl = "${serverProfile.wsBaseUrl}/api/room/$roomId/websocket"
                TwilightLogBuffer.info("PublicWS", "Connecting guest to room '$roomId' (attempt=$attempt)")
                try {
                    httpClient.webSocket(
                        urlString = wsUrl,
                        request = {
                            header(HttpHeaders.Cookie, guestSession.toCookieHeader())
                        },
                    ) {
                        activeSession = this
                        _events.emit(PublicRoomEventEnvelope(roomId, ChatRoomServerEvent.SessionReset))
                        val joinPayload = TwilightJson.encodeToString(
                            GuestJoinFrame(
                                name = nickname.trim().take(32).ifEmpty {
                                    ChatRoomProtocol.generateDefaultGuestNickname()
                                },
                                isMobile = platformInfo.isMobile,
                            ),
                        )
                        send(Frame.Text(joinPayload))

                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            val event = ChatRoomProtocol.parseServerFrame(frame.readText())
                            when (event) {
                                is ChatRoomServerEvent.Ready -> {
                                    attempt = 0
                                    _connectionState.value = RoomConnectionState.CONNECTED
                                    TwilightLogBuffer.info("PublicWS", "Room '$roomId' guest ready")
                                }
                                is ChatRoomServerEvent.ServerError -> {
                                    TwilightLogBuffer.warn("PublicWS", "Room '$roomId' server error: code=${event.code} msg=${event.message}")
                                    when (event.code) {
                                        "guest_required", "guest_session_required" -> forceRefreshGuest = true
                                        "rate_limited" -> pacer?.recordRateLimited(event.retryAfterSeconds)
                                    }
                                }
                                else -> Unit
                            }
                            _events.emit(PublicRoomEventEnvelope(roomId, event))
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    TwilightLogBuffer.warn("PublicWS", "Room '$roomId' guest connection dropped: ${e.message}", e)
                    if (!TransientTransportErrorClassifier.isTransient(e)) {
                        _events.tryEmit(
                            PublicRoomEventEnvelope(
                                roomId = roomId,
                                event = ChatRoomServerEvent.ServerError(
                                    message = e.message ?: "WebSocket connection interrupted",
                                    code = "ws_error",
                                ),
                            ),
                        )
                    }
                } finally {
                    activeSession = null
                }

                if (!isActive) break
                val waitMs = backoffMs(attempt++)
                TwilightLogBuffer.debug("PublicWS", "Room '$roomId' reconnecting in ${waitMs}ms (attempt=$attempt)")
                _connectionState.value = RoomConnectionState.RECONNECTING
                if (delayOrWake(waitMs)) attempt = 0
            }
        }
    }

    fun connectAuthenticated(
        httpClient: HttpClient,
        serverProfile: ServerProfile,
        roomId: String,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
        initialAfterProvider: suspend () -> Long? = { null },
        pacer: PublicRoomConnectPacer? = null,
        isHighPriorityProvider: () -> Boolean = { true },
    ) {
        disconnect()
        connectionJob = scope.launch {
            var attempt = 0
            var forceRefreshToken = false
            while (isActive) {
                _connectionState.value = if (attempt == 0) {
                    RoomConnectionState.CONNECTING
                } else {
                    RoomConnectionState.RECONNECTING
                }

                pacer?.acquirePermit(
                    roomId = roomId,
                    highPriority = isHighPriorityProvider(),
                    isRenewal = false,
                )

                val accessToken = try {
                    accessTokenProvider(forceRefreshToken).also { forceRefreshToken = false }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val waitMs = backoffMs(attempt++)
                    TwilightLogBuffer.warn("PublicWS", "Room '$roomId' access token error: ${e.message}; retrying in ${waitMs}ms")
                    if (TransientTransportErrorClassifier.isTransient(e)) {
                        _connectionState.value = RoomConnectionState.RECONNECTING
                    } else {
                        _connectionState.value = RoomConnectionState.ERROR
                        _events.tryEmit(
                            PublicRoomEventEnvelope(
                                roomId = roomId,
                                event = ChatRoomServerEvent.ServerError(
                                    message = e.message ?: "Failed to obtain SEKAI Pass access token",
                                    code = "auth_invalid",
                                ),
                            ),
                        )
                    }
                    if (delayOrWake(waitMs)) attempt = 0
                    continue
                }

                val wsUrl = "${serverProfile.wsBaseUrl}/api/room/$roomId/websocket"
                val afterCursor = runCatching { initialAfterProvider() }.getOrNull()
                TwilightLogBuffer.info("PublicWS", "Connecting authenticated to room '$roomId' (attempt=$attempt, after=$afterCursor)")
                try {
                    httpClient.webSocket(urlString = wsUrl) {
                        activeSession = this
                        _events.emit(PublicRoomEventEnvelope(roomId, ChatRoomServerEvent.SessionReset))
                        val joinPayload = TwilightJson.encodeToString(
                            AuthenticatedJoinFrame(
                                accessToken = accessToken,
                                isMobile = platformInfo.isMobile,
                                history = true,
                                after = afterCursor,
                            ),
                        )
                        send(Frame.Text(joinPayload))

                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            val event = ChatRoomProtocol.parseServerFrame(frame.readText())
                            when (event) {
                                is ChatRoomServerEvent.SessionEstablished -> {
                                    TwilightLogBuffer.debug("PublicWS", "Room '$roomId' session established (visibility=${event.visibility})")
                                    scheduleLeaseRenewal(this, roomId, event.authExpiresAt, accessTokenProvider, pacer)
                                }
                                is ChatRoomServerEvent.Ready -> {
                                    attempt = 0
                                    _connectionState.value = RoomConnectionState.CONNECTED
                                    TwilightLogBuffer.info("PublicWS", "Room '$roomId' authenticated ready")
                                    scheduleLeaseRenewal(this, roomId, event.authExpiresAt, accessTokenProvider, pacer)
                                }
                                is ChatRoomServerEvent.ServerError -> {
                                    TwilightLogBuffer.warn("PublicWS", "Room '$roomId' server error: code=${event.code} msg=${event.message}")
                                    when (event.code) {
                                        "auth_required" -> {
                                            launch {
                                                try {
                                                    pacer?.acquirePermit(roomId, highPriority = false, isRenewal = true)
                                                    val refreshed = accessTokenProvider(true)
                                                    send(
                                                        Frame.Text(
                                                            TwilightJson.encodeToString(
                                                                AuthRenewalFrame(accessToken = refreshed),
                                                            ),
                                                        ),
                                                    )
                                                    TwilightLogBuffer.debug("PublicWS", "Room '$roomId' sent forced auth renewal")
                                                } catch (re: Exception) {
                                                    TwilightLogBuffer.warn("PublicWS", "Room '$roomId' forced auth renewal failed: ${re.message}")
                                                }
                                            }
                                        }
                                        "auth_invalid" -> forceRefreshToken = true
                                        "rate_limited" -> pacer?.recordRateLimited(event.retryAfterSeconds)
                                    }
                                }
                                else -> Unit
                            }
                            _events.emit(PublicRoomEventEnvelope(roomId, event))
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    TwilightLogBuffer.warn("PublicWS", "Room '$roomId' connection dropped: ${e.message}", e)
                    if (!TransientTransportErrorClassifier.isTransient(e)) {
                        _events.tryEmit(
                            PublicRoomEventEnvelope(
                                roomId = roomId,
                                event = ChatRoomServerEvent.ServerError(
                                    message = e.message ?: "WebSocket connection interrupted",
                                    code = "ws_error",
                                ),
                            ),
                        )
                    }
                } finally {
                    leaseRenewalJob?.cancel()
                    leaseRenewalJob = null
                    activeSession = null
                }

                if (!isActive) break
                val waitMs = backoffMs(attempt++)
                TwilightLogBuffer.debug("PublicWS", "Room '$roomId' reconnecting in ${waitMs}ms (attempt=$attempt)")
                _connectionState.value = RoomConnectionState.RECONNECTING
                if (delayOrWake(waitMs)) attempt = 0
            }
        }
    }

    private fun scheduleLeaseRenewal(
        session: DefaultClientWebSocketSession,
        roomId: String,
        authExpiresAtMs: Long,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
        pacer: PublicRoomConnectPacer?,
    ) {
        if (authExpiresAtMs <= 0L) return
        leaseRenewalJob?.cancel()
        leaseRenewalJob = scope.launch {
            val now = Clock.System.now().toEpochMilliseconds()
            val staggerOffset = pacer?.renewalStaggerOffsetMs(roomId) ?: 0L
            val waitMs = (authExpiresAtMs - now - LEASE_RENEWAL_LEAD_MS - staggerOffset)
                .coerceAtLeast(MIN_LEASE_RENEWAL_WAIT_MS)
            delay(waitMs)
            if (activeSession !== session) return@launch
            pacer?.acquirePermit(roomId = roomId, highPriority = false, isRenewal = true)
            if (activeSession !== session) return@launch
            try {
                val freshToken = accessTokenProvider(false)
                session.send(
                    Frame.Text(
                        TwilightJson.encodeToString(AuthRenewalFrame(accessToken = freshToken)),
                    ),
                )
                TwilightLogBuffer.debug("PublicWS", "Room '$roomId' lease renewed")
            } catch (e: Exception) {
                TwilightLogBuffer.warn("PublicWS", "Room '$roomId' lease renewal failed: ${e.message}")
            }
        }
    }

    suspend fun requestHistory(before: Long? = null, after: Long? = null): String? {
        val session = activeSession ?: return null
        val requestId = ChatRoomProtocol.generateClientMessageId()
        val payload = TwilightJson.encodeToString(
            RoomHistoryRequestFrame(
                requestId = requestId,
                before = before,
                after = after,
            ),
        )
        return runCatching {
            session.send(Frame.Text(payload))
            requestId
        }.getOrNull()
    }

    suspend fun sendMessage(
        content: String,
        clientMessageId: String,
        replyVersion: Int? = null,
        replyVersions: Map<Long, Int>? = null,
        answerTo: Long? = null,
    ): Boolean {
        val session = activeSession ?: return false
        if (!ChatRoomProtocol.isValidMessage(content)) return false
        val payload = TwilightJson.encodeToString(
            SendChatMessageFrame(
                message = content,
                clientMessageId = clientMessageId,
                replyVersion = replyVersion,
                replyVersions = replyVersions?.takeIf { it.size > 1 },
                answerTo = answerTo,
            ),
        )
        return runCatching {
            session.send(Frame.Text(payload))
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
        val requestId = ChatRoomProtocol.generateClientMessageId()
        val payload = TwilightJson.encodeToString(
            RoomRevisionRequestFrame(
                requestId = requestId,
                target = target,
                action = action,
                operationId = operationId,
                version = version,
                parts = parts,
            ),
        )
        return runCatching {
            session.send(Frame.Text(payload))
            requestId
        }.getOrNull()
    }

    suspend fun sendReaction(target: Long, emoji: String): String? {
        val session = activeSession ?: return null
        val requestId = ChatRoomProtocol.generateClientMessageId()
        val payload = TwilightJson.encodeToString(
            RoomReactionRequestFrame(
                requestId = requestId,
                target = target,
                emoji = emoji,
            ),
        )
        return runCatching {
            session.send(Frame.Text(payload))
            requestId
        }.getOrNull()
    }

    suspend fun setVisibility(visibility: String): Boolean {
        val session = activeSession ?: return false
        val payload = TwilightJson.encodeToString(
            RoomVisibilityFrame(
                requestId = ChatRoomProtocol.generateClientMessageId(),
                visibility = visibility,
            ),
        )
        return runCatching {
            session.send(Frame.Text(payload))
            true
        }.getOrDefault(false)
    }

    suspend fun requestVoiceTicket(requestId: String): Boolean {
        val session = activeSession ?: return false
        val payload = TwilightJson.encodeToString(VoiceTicketRequestFrame(requestId = requestId))
        return runCatching {
            session.send(Frame.Text(payload))
            true
        }.getOrDefault(false)
    }

    suspend fun sendPushAttention(deviceKey: String, viewing: Boolean): Boolean {
        val session = activeSession ?: return false
        if (!PUSH_DEVICE_KEY_REGEX.matches(deviceKey)) return false
        val payload = TwilightJson.encodeToString(
            PushAttentionFrame(
                requestId = ChatRoomProtocol.generateClientMessageId(),
                device = deviceKey,
                viewing = viewing,
            ),
        )
        return runCatching {
            session.send(Frame.Text(payload))
            true
        }.getOrDefault(false)
    }

    fun disconnect() {
        val wasConnected = connectionJob != null || activeSession != null
        leaseRenewalJob?.cancel()
        leaseRenewalJob = null
        connectionJob?.cancel()
        connectionJob = null
        activeSession = null
        _connectionState.value = RoomConnectionState.DISCONNECTED
        if (wasConnected) {
            TwilightLogBuffer.debug("PublicWS", "Disconnected public room WebSocket")
        }
    }

    private fun backoffMs(attempt: Int): Long {
        val shift = min(attempt, 4)
        return min(15_000L, 1_000L shl shift)
    }

    companion object {
        private const val LEASE_RENEWAL_LEAD_MS = 30_000L
        private const val MIN_LEASE_RENEWAL_WAIT_MS = 10_000L
        private val PUSH_DEVICE_KEY_REGEX = Regex("^[a-f0-9]{64}$")
    }
}
