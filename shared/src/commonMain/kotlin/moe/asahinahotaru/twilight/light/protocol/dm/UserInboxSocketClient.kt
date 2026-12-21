/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.dm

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
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.crypto.EncodingUtils
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.chatroom.AuthRenewalFrame
import kotlin.math.min
import kotlin.time.Clock

sealed interface UserInboxEvent {
    data class Ready(val revision: Long, val authExpiresAt: Long) : UserInboxEvent
    data class ConversationChanged(
        val id: String,
        val revision: Long,
        val silent: Boolean,
        val conversation: DmConversation,
    ) : UserInboxEvent
    data class Error(val code: String) : UserInboxEvent
}

/**
 * WebSocket client for Nightcord DM UserInbox (/api/dm/events?account=sekai:{sub}).
 */
class UserInboxSocketClient(
    private val scope: CoroutineScope,
) {
    private val _events = MutableSharedFlow<UserInboxEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<UserInboxEvent> = _events.asSharedFlow()

    private val wakeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var connectionJob: Job? = null
    private var leaseJob: Job? = null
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

    fun connect(
        httpClient: HttpClient,
        server: ServerProfile,
        accountKey: String,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
    ) {
        disconnect()
        if (!accountKey.startsWith("sekai:")) return
        connectionJob = scope.launch {
            var attempt = 0
            var forceRefresh = false
            while (isActive) {
                val token = try {
                    accessTokenProvider(forceRefresh).also { forceRefresh = false }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val waitMs = backoffMs(attempt++)
                    TwilightLogBuffer.warn("InboxWS", "Token error for '$accountKey': ${e.message}; retrying in ${waitMs}ms")
                    if (delayOrWake(waitMs)) attempt = 0
                    continue
                }

                val encodedAccount = EncodingUtils.urlEncodePathSegment(accountKey)
                val wsUrl = "${server.wsBaseUrl}/api/dm/events?account=$encodedAccount"
                TwilightLogBuffer.info("InboxWS", "Connecting DM inbox for '$accountKey' (attempt=$attempt)")
                try {
                    httpClient.webSocket(urlString = wsUrl) {
                        activeSession = this
                        send(
                            Frame.Text(
                                TwilightJson.encodeToString(
                                    AuthRenewalFrame.serializer(),
                                    AuthRenewalFrame(accessToken = token),
                                ),
                            ),
                        )

                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            val event = parseFrame(frame.readText()) ?: continue
                            when (event) {
                                is UserInboxEvent.Ready -> {
                                    attempt = 0
                                    TwilightLogBuffer.info("InboxWS", "DM inbox ready (rev=${event.revision})")
                                    scheduleLeaseRenewal(this, event.authExpiresAt, accessTokenProvider)
                                }
                                is UserInboxEvent.Error -> {
                                    TwilightLogBuffer.warn("InboxWS", "DM inbox error: ${event.code}")
                                    if (event.code == "login_required") forceRefresh = true
                                }
                                else -> Unit
                            }
                            _events.emit(event)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    TwilightLogBuffer.warn("InboxWS", "DM inbox connection dropped: ${e.message}", e)
                } finally {
                    leaseJob?.cancel()
                    leaseJob = null
                    activeSession = null
                }
                if (!isActive) break
                val waitMs = backoffMs(attempt++)
                TwilightLogBuffer.debug("InboxWS", "DM inbox reconnecting in ${waitMs}ms (attempt=$attempt)")
                if (delayOrWake(waitMs)) attempt = 0
            }
        }
    }

    fun disconnect() {
        val wasConnected = connectionJob != null || activeSession != null
        leaseJob?.cancel()
        leaseJob = null
        connectionJob?.cancel()
        connectionJob = null
        activeSession = null
        if (wasConnected) {
            TwilightLogBuffer.debug("InboxWS", "Disconnected DM inbox WebSocket")
        }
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
                            AuthRenewalFrame.serializer(),
                            AuthRenewalFrame(accessToken = fresh),
                        ),
                    ),
                )
                TwilightLogBuffer.debug("InboxWS", "DM inbox lease renewed")
            } catch (e: Exception) {
                TwilightLogBuffer.warn("InboxWS", "DM inbox lease renewal failed: ${e.message}")
            }
        }
    }

    private fun backoffMs(attempt: Int): Long = min(15_000L, 1_000L shl min(attempt, 4))

    companion object {
        fun parseFrame(rawJson: String): UserInboxEvent? {
            val obj = runCatching { TwilightJson.parseToJsonElement(rawJson).jsonObject }.getOrNull()
                ?: return null
            return when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                "dm:ready", "ready" -> UserInboxEvent.Ready(
                    revision = obj["revision"]?.jsonPrimitive?.longOrNull ?: 0L,
                    authExpiresAt = obj["expiresAt"]?.jsonPrimitive?.longOrNull
                        ?: obj["authExpiresAt"]?.jsonPrimitive?.longOrNull
                        ?: 0L,
                )
                "dm:changed" -> {
                    val convElem = obj["conversation"] ?: return null
                    val conv = runCatching {
                        TwilightJson.decodeFromJsonElement<DmConversation>(convElem)
                    }.getOrNull() ?: return null
                    UserInboxEvent.ConversationChanged(
                        id = obj["id"]?.jsonPrimitive?.contentOrNull ?: conv.id,
                        revision = obj["revision"]?.jsonPrimitive?.longOrNull ?: 0L,
                        silent = obj["silent"]?.jsonPrimitive?.booleanOrNull == true,
                        conversation = conv,
                    )
                }
                "dm:error", "error" -> UserInboxEvent.Error(
                    code = obj["code"]?.jsonPrimitive?.contentOrNull ?: "inbox_error",
                )
                else -> null
            }
        }
    }
}
