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
