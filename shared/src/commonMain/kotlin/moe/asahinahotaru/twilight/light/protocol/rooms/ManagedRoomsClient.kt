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
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol

@Serializable
data class ManagedRoomSummary(
    val id: String,
    val name: String,
    val description: String = "",
    val kind: String = "community",
    val discoverability: String = "listed",
    val joinPolicy: String = "open",
    val visibilityPolicy: String = "hidden",
    val ownerId: String = "",
    val status: String = "active",
    val revision: Long = 0L,
    @SerialName("listed_at") val listedAt: Long = 0L,
)

@Serializable
data class ManagedRoomListing(
    val rooms: List<ManagedRoomSummary> = emptyList(),
    val cursor: String? = null,
)

@Serializable
private data class CreateManagedRoomBody(
    val requestId: String,
    val name: String,
    val description: String,
    val discoverability: String,
    val joinPolicy: String,
    val visibilityPolicy: String,
)

@Serializable
private data class ManagedRoomDetailWrapper(
    val room: ManagedRoomSummary? = null,
    val roomId: String? = null,
    val role: String? = null,
    val secret: String? = null,
    val code: String? = null,
)

@Serializable
private data class AcceptInviteBody(
    val secret: String,
)

class ManagedRoomApiException(
    val code: String,
    val statusCode: Int,
) : Exception("Managed room request failed: $code ($statusCode)")

/**
 * REST client for Nightcord Managed Rooms (/api/rooms, /api/me/rooms, join/leave/create/invites).
 */
class ManagedRoomsClient {

    suspend fun fetchPublicLobby(
        server: ServerProfile,
        httpClient: HttpClient,
        cursor: String? = null,
    ): ManagedRoomListing {
        val response = httpClient.get("${server.chatBaseUrl.trimEnd('/')}/api/rooms") {
            if (!cursor.isNullOrBlank()) parameter("cursor", cursor)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        return TwilightJson.decodeFromString(ManagedRoomListing.serializer(), text)
    }

    suspend fun fetchMyRooms(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        cursor: String? = null,
    ): ManagedRoomListing {
        val response = httpClient.get("${server.chatBaseUrl.trimEnd('/')}/api/me/rooms") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            if (!cursor.isNullOrBlank()) parameter("cursor", cursor)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        return TwilightJson.decodeFromString(ManagedRoomListing.serializer(), text)
    }

    suspend fun createRoom(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        name: String,
        description: String,
        discoverability: String = "listed",
        joinPolicy: String = "open",
        visibilityPolicy: String = "hidden",
    ): ManagedRoomSummary {
        val safeJoin = if (discoverability == "listed") "open" else joinPolicy
        val body = CreateManagedRoomBody(
            requestId = ChatRoomProtocol.generateClientMessageId(),
            name = name.trim().take(60),
            description = description.trim().take(280),
            discoverability = discoverability,
            joinPolicy = safeJoin,
            visibilityPolicy = visibilityPolicy,
        )
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/rooms") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(TwilightJson.encodeToString(CreateManagedRoomBody.serializer(), body))
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        val wrapper = TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text)
        return wrapper.room ?: ManagedRoomSummary(
            id = wrapper.roomId ?: throw ManagedRoomApiException("missing_room", response.status.value),
            name = body.name,
            description = body.description,
            discoverability = body.discoverability,
            joinPolicy = body.joinPolicy,
            visibilityPolicy = body.visibilityPolicy,
        )
    }

    suspend fun joinRoom(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
    ): ManagedRoomSummary? {
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/join") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody("{}")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        return runCatching {
            TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text).room
        }.getOrNull()
    }

    suspend fun leaveRoom(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
    ) {
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/leave") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody("{}")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
    }

    suspend fun createInvite(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
    ): String {
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/invites") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody("{}")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        val wrapper = TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text)
        return wrapper.secret ?: throw ManagedRoomApiException("missing_secret", response.status.value)
    }

    suspend fun acceptInvite(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
        secret: String,
    ): ManagedRoomSummary? {
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/invites/accept") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(TwilightJson.encodeToString(AcceptInviteBody.serializer(), AcceptInviteBody(secret.trim())))
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        return runCatching {
            TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text).room
        }.getOrNull()
    }

    private fun parseApiError(statusCode: Int, raw: String): ManagedRoomApiException {
        val code = runCatching {
            TwilightJson.parseToJsonElement(raw).jsonObject["code"]?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: "http_$statusCode"
        return ManagedRoomApiException(code, statusCode)
    }
}
