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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.auth.guest.GuestSession
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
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

    private var connectionJob: Job? = null
    private var leaseRenewalJob: Job? = null
    private var activeSession: DefaultClientWebSocketSession? = null

    fun connectGuest(
        httpClient: HttpClient,
        serverProfile: ServerProfile,
        roomId: String,
        nickname: String,
        guestSessionProvider: suspend (forceRefresh: Boolean) -> GuestSession,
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

                val guestSession = try {
                    guestSessionProvider(forceRefreshGuest).also { forceRefreshGuest = false }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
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
                    delay(backoffMs(attempt++))
                    continue
                }

                val wsUrl = "${serverProfile.wsBaseUrl}/api/room/$roomId/websocket"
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
                                }
                                is ChatRoomServerEvent.ServerError -> {
                                    if (event.code == "guest_required" || event.code == "guest_session_required") {
                                        forceRefreshGuest = true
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
                    _events.tryEmit(
                        PublicRoomEventEnvelope(
                            roomId = roomId,
                            event = ChatRoomServerEvent.ServerError(
                                message = e.message ?: "WebSocket connection interrupted",
                                code = "ws_error",
                            ),
                        ),
                    )
                } finally {
                    activeSession = null
                }

                if (!isActive) break
                _connectionState.value = RoomConnectionState.RECONNECTING
                delay(backoffMs(attempt++))
            }
        }
    }

    fun connectAuthenticated(
        httpClient: HttpClient,
        serverProfile: ServerProfile,
        roomId: String,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
        initialAfterProvider: () -> Long? = { null },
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

                val accessToken = try {
                    accessTokenProvider(forceRefreshToken).also { forceRefreshToken = false }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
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
                    delay(backoffMs(attempt++))
                    continue
                }

                val wsUrl = "${serverProfile.wsBaseUrl}/api/room/$roomId/websocket"
                try {
                    httpClient.webSocket(urlString = wsUrl) {
                        activeSession = this
                        _events.emit(PublicRoomEventEnvelope(roomId, ChatRoomServerEvent.SessionReset))
                        val joinPayload = TwilightJson.encodeToString(
                            AuthenticatedJoinFrame(
                                accessToken = accessToken,
                                isMobile = platformInfo.isMobile,
                                history = true,
                                after = initialAfterProvider(),
                            ),
                        )
                        send(Frame.Text(joinPayload))

                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            val event = ChatRoomProtocol.parseServerFrame(frame.readText())
                            when (event) {
                                is ChatRoomServerEvent.SessionEstablished -> {
                                    scheduleLeaseRenewal(this, event.authExpiresAt, accessTokenProvider)
                                }
                                is ChatRoomServerEvent.Ready -> {
                                    attempt = 0
                                    _connectionState.value = RoomConnectionState.CONNECTED
                                    scheduleLeaseRenewal(this, event.authExpiresAt, accessTokenProvider)
                                }
                                is ChatRoomServerEvent.ServerError -> {
                                    when (event.code) {
                                        "auth_required" -> {
                                            launch {
                                                try {
                                                    val refreshed = accessTokenProvider(true)
                                                    send(
                                                        Frame.Text(
                                                            TwilightJson.encodeToString(
                                                                AuthRenewalFrame(accessToken = refreshed),
                                                            ),
                                                        ),
                                                    )
                                                } catch (_: Exception) {
                                                    // Reconnect loop handles expired token
                                                }
                                            }
                                        }
                                        "auth_invalid" -> forceRefreshToken = true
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
                    _events.tryEmit(
                        PublicRoomEventEnvelope(
                            roomId = roomId,
                            event = ChatRoomServerEvent.ServerError(
                                message = e.message ?: "WebSocket connection interrupted",
                                code = "ws_error",
                            ),
                        ),
                    )
                } finally {
                    leaseRenewalJob?.cancel()
                    leaseRenewalJob = null
                    activeSession = null
                }

                if (!isActive) break
                _connectionState.value = RoomConnectionState.RECONNECTING
                delay(backoffMs(attempt++))
            }
        }
    }

    private fun scheduleLeaseRenewal(
        session: DefaultClientWebSocketSession,
        authExpiresAtMs: Long,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
    ) {
        if (authExpiresAtMs <= 0L) return
        leaseRenewalJob?.cancel()
        leaseRenewalJob = scope.launch {
            val now = Clock.System.now().toEpochMilliseconds()
            val waitMs = (authExpiresAtMs - now - LEASE_RENEWAL_LEAD_MS).coerceAtLeast(MIN_LEASE_RENEWAL_WAIT_MS)
            delay(waitMs)
            if (activeSession !== session) return@launch
            try {
                val freshToken = accessTokenProvider(false)
                session.send(
                    Frame.Text(
                        TwilightJson.encodeToString(AuthRenewalFrame(accessToken = freshToken)),
                    ),
                )
            } catch (_: Exception) {
                // Reconnect loop handles lease renewal failure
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

    suspend fun sendMessage(content: String, clientMessageId: String): Boolean {
        val session = activeSession ?: return false
        if (!ChatRoomProtocol.isValidMessage(content)) return false
        val payload = TwilightJson.encodeToString(
            SendChatMessageFrame(message = content, clientMessageId = clientMessageId),
        )
        return runCatching {
            session.send(Frame.Text(payload))
            true
        }.getOrDefault(false)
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

    fun disconnect() {
        leaseRenewalJob?.cancel()
        leaseRenewalJob = null
        connectionJob?.cancel()
        connectionJob = null
        activeSession = null
        _connectionState.value = RoomConnectionState.DISCONNECTED
    }

    private fun backoffMs(attempt: Int): Long {
        val shift = min(attempt, 4)
        return min(15_000L, 1_000L shl shift)
    }

    companion object {
        private const val LEASE_RENEWAL_LEAD_MS = 30_000L
        private const val MIN_LEASE_RENEWAL_WAIT_MS = 10_000L
    }
}
