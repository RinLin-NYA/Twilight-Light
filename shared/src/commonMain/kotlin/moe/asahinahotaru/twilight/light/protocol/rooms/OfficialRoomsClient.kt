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
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import moe.asahinahotaru.twilight.light.config.ServerProfile
import kotlin.time.Clock

data class ServerConnectivityResult(
    val reachable: Boolean,
    val latencyMs: Long,
    val officialRoomCount: Int = 0,
    val managedRoomsEnabled: Boolean = false,
    val errorMessage: String? = null,
)

@Serializable
data class OfficialRoomInfo(
    val id: String,
    val name: String,
    val description: String = "",
    val kind: String = "official",
)

@Serializable
data class RoomsConfigResponse(
    val mode: String = "off",
    val create: Boolean = false,
    val discovery: Boolean = false,
    val official: List<OfficialRoomInfo> = emptyList(),
)

/**
 * Fetches server room capabilities and official public room listings via GET /api/rooms/config.
 */
class OfficialRoomsClient {
    suspend fun fetchConfig(
        serverProfile: ServerProfile,
        httpClient: HttpClient,
    ): RoomsConfigResponse {
        val url = "${serverProfile.chatBaseUrl.trimEnd('/')}/api/rooms/config"
        val response = runCatching { httpClient.get(url) }.getOrNull()
        if (response != null && response.status.isSuccess()) {
            val parsed = runCatching { response.body<RoomsConfigResponse>() }.getOrNull()
            if (parsed != null && parsed.official.isNotEmpty()) {
                return parsed
            }
        }
        return RoomsConfigResponse(official = DEFAULT_OFFICIAL_ROOMS)
    }

    /**
     * Creates a new ephemeral 64-hex private public-room ID via POST /api/room.
     */
    suspend fun createPrivateRoom(
        serverProfile: ServerProfile,
        httpClient: HttpClient,
    ): String {
        val url = "${serverProfile.chatBaseUrl.trimEnd('/')}/api/room"
        val response = httpClient.post(url)
        val text = response.bodyAsText().trim()
        if (!response.status.isSuccess() || !PRIVATE_ROOM_HEX_REGEX.matches(text)) {
            throw IllegalStateException("Failed to create private room (HTTP ${response.status.value})")
        }
        return text
    }

    /**
     * Probes GET /api/rooms/config on a target chat backend URL to verify connectivity and latency.
     */
    suspend fun testConnectivity(
        chatBaseUrl: String,
        httpClient: HttpClient,
    ): ServerConnectivityResult {
        val normalized = chatBaseUrl.trim().trimEnd('/')
        if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) {
            return ServerConnectivityResult(
                reachable = false,
                latencyMs = 0L,
                errorMessage = "URL must start with http:// or https://",
            )
        }
        val started = Clock.System.now().toEpochMilliseconds()
        return try {
            val response = httpClient.get("$normalized/api/rooms/config")
            val elapsed = (Clock.System.now().toEpochMilliseconds() - started).coerceAtLeast(1L)
            if (!response.status.isSuccess()) {
                ServerConnectivityResult(
                    reachable = false,
                    latencyMs = elapsed,
                    errorMessage = "HTTP ${response.status.value}",
                )
            } else {
                val parsed = runCatching { response.body<RoomsConfigResponse>() }.getOrNull()
                ServerConnectivityResult(
                    reachable = true,
                    latencyMs = elapsed,
                    officialRoomCount = parsed?.official?.size ?: 0,
                    managedRoomsEnabled = parsed?.mode == "on",
                )
            }
        } catch (e: Exception) {
            val elapsed = (Clock.System.now().toEpochMilliseconds() - started).coerceAtLeast(1L)
            ServerConnectivityResult(
                reachable = false,
                latencyMs = elapsed,
                errorMessage = e.message ?: "Connection failed",
            )
        }
    }

    companion object {
        private val PRIVATE_ROOM_HEX_REGEX = Regex("^[0-9a-fA-F]{64}$")
        val DEFAULT_OFFICIAL_ROOMS = listOf(
            OfficialRoomInfo(
                id = "nightcord-default",
                name = "作业",
                description = "Nightcord 官方公共聊天室。",
                kind = "official",
            ),
        )
    }
}
