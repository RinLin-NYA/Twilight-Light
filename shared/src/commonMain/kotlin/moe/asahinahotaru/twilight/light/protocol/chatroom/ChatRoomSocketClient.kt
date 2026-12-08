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

enum class RoomConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR,
}

/**
 * Manages a live Nightcord ChatRoom WebSocket connection with first-frame auth and backoff reconnect.
 */
class ChatRoomSocketClient(
    private val scope: CoroutineScope,
    private val platformInfo: PlatformInfo,
) {
    private val _connectionState = MutableStateFlow(RoomConnectionState.DISCONNECTED)
    val connectionState: StateFlow<RoomConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<ChatRoomServerEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<ChatRoomServerEvent> = _events.asSharedFlow()

    private var connectionJob: Job? = null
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
                        ChatRoomServerEvent.ServerError(
                            message = e.message ?: "Failed to obtain guest session",
                            code = "guest_session_error",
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
                        _events.emit(ChatRoomServerEvent.SessionReset)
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
                                    if (event.code == "guest_required") {
                                        forceRefreshGuest = true
                                    }
                                }
                                else -> Unit
                            }
                            _events.emit(event)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _events.tryEmit(
                        ChatRoomServerEvent.ServerError(
                            message = e.message ?: "WebSocket connection interrupted",
                            code = "ws_error",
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
        val payload = TwilightJson.encodeToString(RoomVisibilityFrame(visibility = visibility))
        return runCatching {
            session.send(Frame.Text(payload))
            true
        }.getOrDefault(false)
    }

    fun disconnect() {
        connectionJob?.cancel()
        connectionJob = null
        activeSession = null
        _connectionState.value = RoomConnectionState.DISCONNECTED
    }

    private fun backoffMs(attempt: Int): Long {
        val shift = min(attempt, 4)
        return min(15_000L, 1_000L shl shift)
    }
}
