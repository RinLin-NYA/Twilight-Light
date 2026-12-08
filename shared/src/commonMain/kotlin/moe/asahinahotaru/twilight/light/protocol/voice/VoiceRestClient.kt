/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.voice

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.network.TwilightJson

/**
 * Clean-room REST client for Nightcord VoiceRoom endpoints (`/api/room/{room}/voice/<action>`).
 */
class VoiceRestClient {
    private fun baseUrl(server: ServerProfile, roomId: String): String =
        "${server.chatBaseUrl.trimEnd('/')}/api/room/${roomId.encodeURLPathPart()}/voice"

    suspend fun fetchConfig(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
    ): VoiceRoomConfig {
        val response = httpClient.get("${baseUrl(server, roomId)}/config") {
            header(HttpHeaders.Origin, server.origin)
        }
        if (!response.status.isSuccess()) {
            return VoiceRoomConfig(enabled = false)
        }
        val obj = runCatching { TwilightJson.parseToJsonElement(response.bodyAsText()).jsonObject }.getOrNull()
            ?: return VoiceRoomConfig(enabled = false)
        return VoiceProtocol.parseConfig(obj)
    }

    suspend fun join(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
        ticket: String,
        clientId: String,
        joinRequestId: String,
    ): VoiceJoinResponse {
        val payload = buildJsonObject {
            put("ticket", ticket)
            put("clientId", clientId)
            put("joinRequestId", joinRequestId)
        }
        val obj = postAction(httpClient, server, roomId, "join", capabilityToken, payload)
        return parseMembershipState(obj)
    }

    suspend fun heartbeat(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
    ): VoiceJoinResponse {
        val obj = postAction(httpClient, server, roomId, "heartbeat", capabilityToken, buildJsonObject {})
        return parseMembershipState(obj)
    }

    suspend fun renew(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
        ticket: String,
    ): VoiceJoinResponse {
        val payload = buildJsonObject {
            put("ticket", ticket)
        }
        val obj = postAction(httpClient, server, roomId, "renew", capabilityToken, payload)
        return parseMembershipState(obj)
    }

    suspend fun leave(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
    ) {
        postAction(httpClient, server, roomId, "leave", capabilityToken, buildJsonObject {})
    }

    suspend fun fetchIce(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
    ): VoiceIceConfig {
        val obj = postAction(httpClient, server, roomId, "ice", capabilityToken, buildJsonObject {})
        val servers = VoiceProtocol.parseIceServers(obj["iceServers"])
        if (servers.isEmpty()) throw VoiceApiException("voice_unavailable", 503)
        return VoiceIceConfig(
            iceServers = servers,
            iceExpiresAt = obj["iceExpiresAt"]?.jsonPrimitive?.longOrNull ?: 0L,
        )
    }

    suspend fun startPublisher(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
        offer: VoiceSessionDescription,
        mid: String,
        mutationId: String,
    ): VoicePublishStartResponse {
        val payload = buildJsonObject {
            put("mutationId", mutationId)
            put("mid", mid)
            put(
                "sessionDescription",
                buildJsonObject {
                    put("type", offer.type)
                    put("sdp", offer.sdp)
                },
            )
        }
        val obj = postAction(httpClient, server, roomId, "publisher/start", capabilityToken, payload)
        val answer = VoiceProtocol.parseSessionDescription(obj["sessionDescription"])
            ?: throw VoiceApiException("upstream_unavailable", 502)
        return VoicePublishStartResponse(
            iceServers = VoiceProtocol.parseIceServers(obj["iceServers"]),
            iceExpiresAt = obj["iceExpiresAt"]?.jsonPrimitive?.longOrNull ?: 0L,
            operationId = obj["operationId"]?.jsonPrimitive?.contentOrNull ?: mutationId,
            generation = obj["generation"]?.jsonPrimitive?.intOrNull ?: 1,
            sessionDescription = answer,
            tracks = VoiceProtocol.parseTracks(obj["tracks"]),
        )
    }

    suspend fun readyPublisher(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
        operationId: String,
        generation: Int,
        mutationId: String,
    ): VoiceReadyResponse {
        val payload = buildJsonObject {
            put("operationId", operationId)
            put("generation", generation)
            put("mutationId", mutationId)
        }
        val obj = postAction(httpClient, server, roomId, "publisher/ready", capabilityToken, payload)
        return VoiceReadyResponse(
            ready = obj["ready"]?.jsonPrimitive?.booleanOrNull == true,
            snapshot = runCatching { obj["snapshot"]?.jsonObject }.getOrNull()?.let(VoiceProtocol::parsePresenceSnapshot),
        )
    }

    suspend fun updatePublisherState(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
        operationId: String,
        generation: Int,
        sequence: Int,
        microphone: Boolean,
        mutationId: String,
    ): VoicePublisherStateResponse {
        val payload = buildJsonObject {
            put("operationId", operationId)
            put("generation", generation)
            put("sequence", sequence)
            put("microphone", microphone)
            put("mutationId", mutationId)
        }
        val obj = postAction(httpClient, server, roomId, "publisher/state", capabilityToken, payload)
        return VoicePublisherStateResponse(
            microphone = obj["microphone"]?.jsonPrimitive?.booleanOrNull != false,
            sequence = obj["sequence"]?.jsonPrimitive?.intOrNull ?: sequence,
            snapshot = runCatching { obj["snapshot"]?.jsonObject }.getOrNull()?.let(VoiceProtocol::parsePresenceSnapshot),
        )
    }

    suspend fun stopPublisher(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
        operationId: String,
        mutationId: String,
    ) {
        val payload = buildJsonObject {
            put("operationId", operationId)
            put("mutationId", mutationId)
        }
        postAction(httpClient, server, roomId, "publisher/stop", capabilityToken, payload)
    }

    suspend fun updateSubscriptions(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
        memberIds: List<String>,
        mutationId: String,
    ): VoiceSubscriptionsResponse {
        val payload = buildJsonObject {
            put("mutationId", mutationId)
            put(
                "memberIds",
                buildJsonArray {
                    for (id in memberIds) add(JsonPrimitive(id))
                },
            )
        }
        val obj = postAction(httpClient, server, roomId, "subscriptions", capabilityToken, payload)
        if (obj["empty"]?.jsonPrimitive?.booleanOrNull == true) {
            return VoiceSubscriptionsResponse(empty = true)
        }
        val offer = VoiceProtocol.parseSessionDescription(obj["sessionDescription"])
            ?: throw VoiceApiException("upstream_unavailable", 502)
        return VoiceSubscriptionsResponse(
            empty = false,
            iceServers = VoiceProtocol.parseIceServers(obj["iceServers"]),
            iceExpiresAt = obj["iceExpiresAt"]?.jsonPrimitive?.longOrNull ?: 0L,
            operationId = obj["operationId"]?.jsonPrimitive?.contentOrNull ?: mutationId,
            generation = obj["generation"]?.jsonPrimitive?.intOrNull ?: 1,
            sessionDescription = offer,
            tracks = VoiceProtocol.parseTracks(obj["tracks"]),
        )
    }

    suspend fun renegotiate(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        capabilityToken: String,
        operationId: String,
        generation: Int,
        answer: VoiceSessionDescription,
        mutationId: String,
    ): VoiceReadyResponse {
        val payload = buildJsonObject {
            put("operationId", operationId)
            put("generation", generation)
            put("mutationId", mutationId)
            put(
                "sessionDescription",
                buildJsonObject {
                    put("type", answer.type)
                    put("sdp", answer.sdp)
                },
            )
        }
        val obj = postAction(httpClient, server, roomId, "renegotiate", capabilityToken, payload)
        return VoiceReadyResponse(
            ready = obj["ready"]?.jsonPrimitive?.booleanOrNull == true,
            snapshot = runCatching { obj["snapshot"]?.jsonObject }.getOrNull()?.let(VoiceProtocol::parsePresenceSnapshot),
        )
    }

    private suspend fun postAction(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        action: String,
        capabilityToken: String,
        body: JsonObject,
    ): JsonObject {
        val response = httpClient.post("${baseUrl(server, roomId)}/$action") {
            header(HttpHeaders.Origin, server.origin)
            header(HttpHeaders.Authorization, "Bearer $capabilityToken")
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        val raw = response.bodyAsText()
        val parsed = runCatching { TwilightJson.parseToJsonElement(raw).jsonObject }.getOrNull()
        if (!response.status.isSuccess()) {
            val code = parsed?.get("code")?.jsonPrimitive?.contentOrNull ?: "voice_unavailable"
            throw VoiceApiException(code = code, httpStatus = response.status.value)
        }
        return parsed ?: throw VoiceApiException("voice_unavailable", response.status.value)
    }

    private fun parseMembershipState(obj: JsonObject): VoiceJoinResponse {
        val memberId = obj["memberId"]?.jsonPrimitive?.contentOrNull
            ?: throw VoiceApiException("voice_unavailable", 503)
        return VoiceJoinResponse(
            memberId = memberId,
            authUntil = obj["authUntil"]?.jsonPrimitive?.longOrNull ?: 0L,
            expiresAt = obj["expiresAt"]?.jsonPrimitive?.longOrNull ?: 0L,
            heartbeatEveryMs = obj["heartbeatEveryMs"]?.jsonPrimitive?.longOrNull ?: 20_000L,
            usage = VoiceProtocol.parseUsageInfo(obj["usage"]),
            snapshot = VoiceProtocol.parsePresenceSnapshot(runCatching { obj["snapshot"]?.jsonObject }.getOrNull()),
        )
    }
}
