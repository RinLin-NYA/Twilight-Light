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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageVersionEntry

@Serializable
data class SocialPerson(
    val profile: ChatUserProfile,
    val state: String = "none",
    val requestId: String? = null,
)

@Serializable
data class SocialPeopleResponse(
    val people: List<SocialPerson> = emptyList(),
    val next: String? = null,
    val more: Boolean = false,
)

@Serializable
data class RelationshipResponse(
    val state: String = "none",
    val requestId: String? = null,
)

@Serializable
private data class PublicProfileWrapper(
    val profile: ChatUserProfile? = null,
)

@Serializable
data class DmConversation(
    val id: String,
    val ownerId: String = "",
    val peer: ChatUserProfile = ChatUserProfile(),
    val version: Long = 0L,
    val state: String = "none",
    val initiator: String? = null,
    val refuseIncoming: Boolean = false,
    val lastSeq: Long = 0L,
    val incoming: Long = 0L,
    val updatedAt: Long = 0L,
    val lastSenderId: String? = null,
    val hidden: Boolean = false,
    val readSeq: Long = 0L,
    val readIncoming: Long = 0L,
    val unread: Int = 0,
)

@Serializable
data class DmConversationsResponse(
    val conversations: List<DmConversation> = emptyList(),
    val next: String? = null,
    val revision: Long = 0L,
)

@Serializable
data class DmConversationWrapper(
    val conversation: DmConversation,
    val revision: Long = 0L,
)

@Serializable
data class DmMessage(
    val seq: Long = 0L,
    val senderId: String = "",
    val kind: String = "text",
    val text: String = "",
    val replyTo: Long? = null,
    val clientMessageId: String? = null,
    val timestamp: Long = 0L,
    val version: Int = 0,
    val editedAt: Long? = null,
    val recalled: Boolean = false,
    val replyVersion: Int? = null,
) {
    val displayContent: String
        get() = when {
            recalled -> ""
            kind == "sticker" && '/' in text -> "[${text.replace('/', '_')}]"
            else -> text
        }
}

@Serializable
data class DmMessagesResponse(
    val conversation: DmConversation? = null,
    val messages: List<DmMessage> = emptyList(),
    val more: Boolean = false,
    val changes: List<DmMessage> = emptyList(),
    val changeCursor: Long = 0L,
    val moreChanges: Boolean = false,
)

@Serializable
data class DmSendResponse(
    val message: DmMessage? = null,
    val conversation: DmConversation? = null,
    val revision: Long = 0L,
)

@Serializable
data class DmRevisionResponse(
    val message: DmMessage? = null,
    val conversation: DmConversation? = null,
    val revision: Long = 0L,
    val versions: List<MessageVersionEntry>? = null,
)

@Serializable
private data class FriendActionBody(
    val peerId: String,
    val action: String,
    val requestId: String? = null,
)

@Serializable
private data class OpenDmBody(
    val peerId: String,
    val sourceType: String,
    val sourceRoom: String? = null,
)

@Serializable
private data class SendDmBody(
    val kind: String = "text",
    val text: String,
    val clientMessageId: String,
    val replyTo: Long? = null,
    val replyVersion: Int? = null,
)

@Serializable
private data class DmRevisionBody(
    val target: Long,
    val action: String,
    val operationId: String? = null,
    val version: Int? = null,
    val parts: List<String>? = null,
)

@Serializable
private data class MarkReadBody(val seq: Long)

@Serializable
private data class SetRefuseBody(val refuseIncoming: Boolean)

@Serializable
private data class SetHiddenBody(val hidden: Boolean)

class SocialDmApiException(
    val code: String,
    val statusCode: Int,
) : Exception("Social/DM API failed: $code ($statusCode)")

/**
 * REST client for Nightcord Friends (/api/social/...) and Direct Messages (/api/dm/...).
 */
class SocialAndDmClient {

    suspend fun fetchPublicProfile(
        server: ServerProfile,
        httpClient: HttpClient,
        accountId: String,
    ): ChatUserProfile? {
        val response = httpClient.get("${server.chatBaseUrl.trimEnd('/')}/api/social/profile") {
            parameter("id", accountId)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, text)
        return TwilightJson.decodeFromString(PublicProfileWrapper.serializer(), text).profile
    }

    suspend fun fetchRelationship(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        accountId: String,
    ): RelationshipResponse {
        val response = httpClient.get("${server.chatBaseUrl.trimEnd('/')}/api/social/relationship") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            parameter("id", accountId)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, text)
        return TwilightJson.decodeFromString(RelationshipResponse.serializer(), text)
    }

    suspend fun registerSocialProfile(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
    ) {
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/social/me") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody("{}")
        }
        if (!response.status.isSuccess()) {
            throw parseError(response.status.value, response.bodyAsText())
        }
    }

    suspend fun searchPeople(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        query: String,
    ): List<SocialPerson> {
        val response = httpClient.get("${server.chatBaseUrl.trimEnd('/')}/api/social/search") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            parameter("q", query.trim())
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, text)
        return TwilightJson.decodeFromString(SocialPeopleResponse.serializer(), text).people
    }

    suspend fun fetchFriends(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        cursor: String? = null,
    ): SocialPeopleResponse {
        val response = httpClient.get("${server.chatBaseUrl.trimEnd('/')}/api/social/friends") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            if (!cursor.isNullOrBlank()) parameter("cursor", cursor)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, text)
        return TwilightJson.decodeFromString(SocialPeopleResponse.serializer(), text)
    }

    suspend fun friendAction(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        peerId: String,
        action: String,
        requestId: String? = null,
    ): RelationshipResponse {
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/social/friends") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(
                TwilightJson.encodeToString(
                    FriendActionBody.serializer(),
                    FriendActionBody(peerId = peerId, action = action, requestId = requestId),
                ),
            )
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, text)
        return TwilightJson.decodeFromString(RelationshipResponse.serializer(), text)
    }

    suspend fun fetchConversations(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        cursor: String? = null,
    ): DmConversationsResponse {
        val response = httpClient.get("${server.chatBaseUrl.trimEnd('/')}/api/dm/conversations") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            if (!cursor.isNullOrBlank()) parameter("cursor", cursor)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, text)
        return TwilightJson.decodeFromString(DmConversationsResponse.serializer(), text)
    }

    suspend fun openConversation(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        peerId: String,
        sourceType: String = "friend",
        sourceRoom: String? = null,
    ): DmConversation {
        val response = httpClient.post("${server.chatBaseUrl.trimEnd('/')}/api/dm/conversations") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(
                TwilightJson.encodeToString(
                    OpenDmBody.serializer(),
                    OpenDmBody(peerId = peerId, sourceType = sourceType, sourceRoom = sourceRoom),
                ),
            )
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, text)
        return TwilightJson.decodeFromString(DmConversationWrapper.serializer(), text).conversation
    }

    suspend fun fetchMessages(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        conversationId: String,
        beforeSeq: Long? = null,
        afterSeq: Long? = null,
        changesAfter: Long? = null,
    ): DmMessagesResponse {
        val response = httpClient.get(
            "${server.chatBaseUrl.trimEnd('/')}/api/dm/conversations/$conversationId/messages",
        ) {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            if (beforeSeq != null) parameter("before", beforeSeq)
            if (afterSeq != null) parameter("after", afterSeq)
            if (changesAfter != null) parameter("changesAfter", changesAfter)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, text)
        return TwilightJson.decodeFromString(DmMessagesResponse.serializer(), text)
    }

    suspend fun sendMessage(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        conversationId: String,
        text: String,
        clientMessageId: String,
        replyToSeq: Long? = null,
        kind: String = "text",
        replyVersion: Int? = null,
    ): DmSendResponse {
        val response = httpClient.post(
            "${server.chatBaseUrl.trimEnd('/')}/api/dm/conversations/$conversationId/messages",
        ) {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(
                TwilightJson.encodeToString(
                    SendDmBody.serializer(),
                    SendDmBody(
                        kind = kind,
                        text = text,
                        clientMessageId = clientMessageId,
                        replyTo = replyToSeq,
                        replyVersion = replyVersion,
                    ),
                ),
            )
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, body)
        return TwilightJson.decodeFromString(DmSendResponse.serializer(), body)
    }

    suspend fun reviseMessage(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        conversationId: String,
        targetSeq: Long,
        action: String,
        operationId: String? = null,
        version: Int? = null,
        parts: List<String>? = null,
    ): DmRevisionResponse {
        val response = httpClient.post(
            "${server.chatBaseUrl.trimEnd('/')}/api/dm/conversations/$conversationId/revision",
        ) {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(
                TwilightJson.encodeToString(
                    DmRevisionBody.serializer(),
                    DmRevisionBody(
                        target = targetSeq,
                        action = action,
                        operationId = operationId,
                        version = version,
                        parts = parts,
                    ),
                ),
            )
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, body)
        return TwilightJson.decodeFromString(DmRevisionResponse.serializer(), body)
    }

    suspend fun acceptRequest(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        conversationId: String,
    ): DmConversation = postConversationAction(server, httpClient, accessToken, conversationId, "accept", "{}")

    suspend fun rejectRequest(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        conversationId: String,
    ): DmConversation = postConversationAction(server, httpClient, accessToken, conversationId, "reject", "{}")

    suspend fun setRefuseIncoming(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        conversationId: String,
        refuse: Boolean,
    ): DmConversation = postConversationAction(
        server,
        httpClient,
        accessToken,
        conversationId,
        "refuse",
        TwilightJson.encodeToString(SetRefuseBody.serializer(), SetRefuseBody(refuse)),
    )

    suspend fun setHidden(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        conversationId: String,
        hidden: Boolean,
    ): DmConversation = postConversationAction(
        server,
        httpClient,
        accessToken,
        conversationId,
        "hide",
        TwilightJson.encodeToString(SetHiddenBody.serializer(), SetHiddenBody(hidden)),
    )

    suspend fun markRead(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        conversationId: String,
        seq: Long,
    ): DmConversation = postConversationAction(
        server,
        httpClient,
        accessToken,
        conversationId,
        "read",
        TwilightJson.encodeToString(MarkReadBody.serializer(), MarkReadBody(seq)),
    )

    private suspend fun postConversationAction(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        conversationId: String,
        action: String,
        jsonBody: String,
    ): DmConversation {
        val response = httpClient.post(
            "${server.chatBaseUrl.trimEnd('/')}/api/dm/conversations/$conversationId/$action",
        ) {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(jsonBody)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw parseError(response.status.value, text)
        return TwilightJson.decodeFromString(DmConversationWrapper.serializer(), text).conversation
    }

    private fun parseError(statusCode: Int, raw: String): SocialDmApiException {
        val code = runCatching {
            TwilightJson.parseToJsonElement(raw).jsonObject["code"]?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: "http_$statusCode"
        return SocialDmApiException(code, statusCode)
    }
}
