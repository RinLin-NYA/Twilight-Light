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
import io.ktor.client.request.patch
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
import moe.asahinahotaru.twilight.light.core.crypto.EncodingUtils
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
data class ManagedRoomInvite(
    val id: String,
    @SerialName("expires_at") val expiresAt: Long = 0L,
    @SerialName("max_uses") val maxUses: Int = 1,
    val uses: Int = 0,
    @SerialName("target_id") val targetId: String? = null,
)

@Serializable
data class CreatedManagedInvite(
    val inviteId: String,
    val secret: String,
    val expiresAt: Long = 0L,
)

@Serializable
data class ManagedRoomMemberRecord(
    val id: String = "",
    val displayName: String = "",
    val username: String = "",
    val avatarUrl: String? = null,
    val authenticated: Boolean = true,
    val status: String = "active",
)

@Serializable
data class ManagedRoomMembersPage(
    val members: List<ManagedRoomMemberRecord> = emptyList(),
    val cursor: String? = null,
)

data class ManagedRoomDetailResult(
    val room: ManagedRoomSummary,
    val role: String?,
)

data class ParsedInviteLink(
    val roomId: String,
    val secret: String,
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
private data class UpdateManagedRoomBody(
    val name: String,
    val description: String,
    val discoverability: String,
    val joinPolicy: String,
    val visibilityPolicy: String,
)

@Serializable
private data class CreateInviteBody(
    val expiresIn: Long = 86400L,
    val maxUses: Int = 1,
    val targetAccountId: String? = null,
)

@Serializable
private data class ManagedRoomDetailWrapper(
    val room: ManagedRoomSummary? = null,
    val roomId: String? = null,
    val role: String? = null,
    val inviteId: String? = null,
    val secret: String? = null,
    val expiresAt: Long? = null,
    val invites: List<ManagedRoomInvite> = emptyList(),
    val code: String? = null,
)

@Serializable
private data class AcceptInviteBody(
    val secret: String,
)

@Serializable
private data class TransferOwnerBody(
    val accountId: String,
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

    suspend fun getRoom(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
    ): ManagedRoomDetailResult {
        val response = httpClient.get("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        val wrapper = TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text)
        val room = wrapper.room ?: throw ManagedRoomApiException("missing_room", response.status.value)
        return ManagedRoomDetailResult(room = room, role = wrapper.role)
    }

    suspend fun updateRoom(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
        name: String,
        description: String,
        discoverability: String,
        joinPolicy: String,
        visibilityPolicy: String,
    ): ManagedRoomDetailResult {
        val safeJoin = if (discoverability == "listed") "open" else joinPolicy
        val body = UpdateManagedRoomBody(
            name = name.trim().take(60),
            description = description.trim().take(280),
            discoverability = discoverability,
            joinPolicy = safeJoin,
            visibilityPolicy = visibilityPolicy,
        )
        val response = httpClient.patch("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(TwilightJson.encodeToString(UpdateManagedRoomBody.serializer(), body))
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        val wrapper = TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text)
        val room = wrapper.room ?: throw ManagedRoomApiException("missing_room", response.status.value)
        return ManagedRoomDetailResult(room = room, role = wrapper.role)
    }

    suspend fun listInvites(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
    ): List<ManagedRoomInvite> {
        val response = httpClient.get("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/invites") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        return TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text).invites
    }

    suspend fun createInvite(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
        expiresInSec: Long = 86400L,
        maxUses: Int = 1,
        targetAccountId: String? = null,
    ): CreatedManagedInvite {
        val body = CreateInviteBody(
            expiresIn = expiresInSec.coerceIn(60L, 604800L),
            maxUses = maxUses.coerceIn(1, 50),
            targetAccountId = targetAccountId?.trim()?.takeIf { it.isNotEmpty() },
        )
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/invites") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(TwilightJson.encodeToString(CreateInviteBody.serializer(), body))
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        val wrapper = TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text)
        return CreatedManagedInvite(
            inviteId = wrapper.inviteId.orEmpty(),
            secret = wrapper.secret ?: throw ManagedRoomApiException("missing_secret", response.status.value),
            expiresAt = wrapper.expiresAt ?: 0L,
        )
    }

    suspend fun revokeInvite(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
        inviteId: String,
    ) {
        val encodedInvite = EncodingUtils.urlEncodePathSegment(inviteId)
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/invites/$encodedInvite/revoke") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody("{}")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
    }

    suspend fun previewInvite(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
        secret: String,
    ): ManagedRoomDetailResult {
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/invites/preview") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(TwilightJson.encodeToString(AcceptInviteBody.serializer(), AcceptInviteBody(secret.trim())))
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        val wrapper = TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text)
        val room = wrapper.room ?: throw ManagedRoomApiException("missing_room", response.status.value)
        return ManagedRoomDetailResult(room = room, role = wrapper.role)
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

    suspend fun listMembers(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
        cursor: String? = null,
        viewRosterOnly: Boolean = false,
    ): ManagedRoomMembersPage {
        val response = httpClient.get("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/members") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            if (!cursor.isNullOrBlank()) parameter("cursor", cursor)
            if (viewRosterOnly) parameter("view", "roster")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        return TwilightJson.decodeFromString(ManagedRoomMembersPage.serializer(), text)
    }

    suspend fun moderateMember(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
        accountId: String,
        action: String,
    ): ManagedRoomDetailResult? {
        val encodedAccount = EncodingUtils.urlEncodePathSegment(accountId)
        val response = httpClient.post(
            "${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/members/$encodedAccount/$action",
        ) {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody("{}")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        return runCatching {
            val wrapper = TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text)
            wrapper.room?.let { ManagedRoomDetailResult(it, wrapper.role) }
        }.getOrNull()
    }

    suspend fun transferOwnership(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
        targetAccountId: String,
    ): ManagedRoomDetailResult {
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/transfer") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(TwilightJson.encodeToString(TransferOwnerBody.serializer(), TransferOwnerBody(targetAccountId)))
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        val wrapper = TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text)
        val room = wrapper.room ?: throw ManagedRoomApiException("missing_room", response.status.value)
        return ManagedRoomDetailResult(room = room, role = wrapper.role)
    }

    suspend fun archiveRoom(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        roomId: String,
    ): ManagedRoomDetailResult {
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/rooms/$roomId/archive") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody("{}")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseApiError(response.status.value, text)
        val wrapper = TwilightJson.decodeFromString(ManagedRoomDetailWrapper.serializer(), text)
        val room = wrapper.room ?: throw ManagedRoomApiException("missing_room", response.status.value)
        return ManagedRoomDetailResult(room = room, role = wrapper.role)
    }

    private fun parseApiError(statusCode: Int, raw: String): ManagedRoomApiException {
        val code = runCatching {
            TwilightJson.parseToJsonElement(raw).jsonObject["code"]?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: "http_$statusCode"
        return ManagedRoomApiException(code, statusCode)
    }

    companion object {
        private val URL_ROOM_REGEX = Regex("[?&]room=(r_[0-9a-fA-F]{8,64})")
        private val URL_INVITE_REGEX = Regex("#(?:.*&)?invite=([0-9a-fA-F]{16,128})")
        private val SHORTHAND_REGEX = Regex("^(r_[0-9a-fA-F]{8,64})[#:|\\s]+([0-9a-fA-F]{16,128})$")

        fun parseInviteInput(raw: String): ParsedInviteLink? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val urlRoom = URL_ROOM_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
            val urlSecret = URL_INVITE_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
            if (urlRoom != null && urlSecret != null) {
                return ParsedInviteLink(roomId = urlRoom, secret = urlSecret)
            }
            val shorthand = SHORTHAND_REGEX.matchEntire(trimmed)
            if (shorthand != null) {
                return ParsedInviteLink(
                    roomId = shorthand.groupValues[1],
                    secret = shorthand.groupValues[2],
                )
            }
            return null
        }

        fun buildInviteUrl(server: ServerProfile, roomId: String, secret: String): String =
            "${server.origin.trimEnd('/')}/?room=$roomId#invite=$secret"
    }
}
