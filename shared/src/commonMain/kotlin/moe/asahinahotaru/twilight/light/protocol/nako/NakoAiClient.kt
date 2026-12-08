/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.nako

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import io.ktor.utils.io.readLine
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.network.TwilightJson

@Serializable
data class NakoHistoryItem(
    val userId: String,
    val message: String,
    val isBot: Boolean = false,
)

@Serializable
data class NakoChatRequest(
    val userId: String,
    val message: String,
    val history: List<NakoHistoryItem> = emptyList(),
    val stream: Boolean = true,
)

data class NakoUsage(
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0,
)

data class NakoSseDelta(
    val content: String = "",
    val reasoning: String = "",
    val isDone: Boolean = false,
)

data class NakoChatResult(
    val fullContent: String,
    val fullReasoning: String = "",
    val usage: NakoUsage? = null,
)

class NakoException(
    val code: String? = null,
    override val message: String,
) : Exception(message)

/**
 * Clean-room HTTP + OpenAI-style SSE streaming client for Nightcord's Nako AI service.
 */
class NakoAiClient {

    suspend fun streamChat(
        server: ServerProfile,
        httpClient: HttpClient,
        accessToken: String,
        persona: NakoPersona,
        userId: String,
        prompt: String,
        history: List<NakoHistoryItem> = emptyList(),
        stream: Boolean = true,
        onDelta: (contentDelta: String, reasoningDelta: String) -> Unit = { _, _ -> },
    ): NakoChatResult {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            throw NakoException(code = "INVALID_REQUEST", message = "Prompt cannot be empty")
        }
        val baseUrl = (server.nakoBaseUrl ?: DEFAULT_NAKO_BASE_URL).trimEnd('/')
        val url = "$baseUrl/api/chat?persona=${persona.id.encodeURLParameter()}"

        val sanitizedHistory = history
            .takeLast(MAX_HISTORY_ITEMS)
            .mapNotNull { item ->
                val text = item.message.trim().take(MAX_MESSAGE_CHARS)
                if (text.isEmpty()) null else item.copy(
                    userId = item.userId.trim().take(MAX_USER_ID_CHARS).ifEmpty { "User" },
                    message = text,
                )
            }

        val payload = TwilightJson.encodeToString(
            NakoChatRequest(
                userId = userId.trim().take(MAX_USER_ID_CHARS).ifEmpty { "User" },
                message = cleanPrompt.take(MAX_MESSAGE_CHARS),
                history = sanitizedHistory,
                stream = stream,
            ),
        )

        val statement = httpClient.preparePost(url) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            header(HttpHeaders.Accept, "text/event-stream, application/json")
            setBody(payload)
        }

        return statement.execute { response ->
            val contentTypeHeader = response.headers[HttpHeaders.ContentType].orEmpty().lowercase()
            if (!response.status.isSuccess()) {
                val rawErr = runCatching { response.bodyAsText() }.getOrNull().orEmpty()
                throw parseErrorEnvelope(rawErr, "Nako AI error (${response.status.value})")
            }

            if (contentTypeHeader.contains("text/event-stream")) {
                val contentBuilder = StringBuilder()
                val reasoningBuilder = StringBuilder()
                val channel = response.bodyAsChannel()
                while (!channel.isClosedForRead) {
                    val line = channel.readLine() ?: break
                    val delta = parseSseLine(line) ?: continue
                    if (delta.reasoning.isNotEmpty()) {
                        reasoningBuilder.append(delta.reasoning)
                    }
                    if (delta.content.isNotEmpty()) {
                        contentBuilder.append(delta.content)
                    }
                    if (delta.content.isNotEmpty() || delta.reasoning.isNotEmpty()) {
                        onDelta(delta.content, delta.reasoning)
                    }
                    if (delta.isDone) break
                }
                val finalText = contentBuilder.toString().trim()
                if (finalText.isEmpty()) {
                    throw NakoException(code = "EMPTY_RESPONSE", message = "Nako returned an empty response")
                }
                NakoChatResult(
                    fullContent = finalText,
                    fullReasoning = reasoningBuilder.toString().trim(),
                )
            } else {
                val rawBody = response.bodyAsText()
                val result = parseJsonChatResponse(rawBody)
                if (result.fullContent.isNotEmpty() || result.fullReasoning.isNotEmpty()) {
                    onDelta(result.fullContent, result.fullReasoning)
                }
                result
            }
        }
    }

    companion object {
        const val DEFAULT_NAKO_BASE_URL = "https://nako.nightcord.de5.net"
        private const val MAX_HISTORY_ITEMS = 50
        private const val MAX_MESSAGE_CHARS = 2000
        private const val MAX_USER_ID_CHARS = 128

        fun parseSseLine(rawLine: String): NakoSseDelta? {
            val line = rawLine.trimEnd('\r')
            if (!line.startsWith("data:")) return null
            val data = line.removePrefix("data:").trim()
            if (data.isEmpty()) return null
            if (data == "[DONE]") return NakoSseDelta(isDone = true)

            val obj = runCatching { TwilightJson.parseToJsonElement(data).jsonObject }.getOrNull()
                ?: return null

            val choices = obj["choices"]?.jsonArray
            if (choices != null && choices.isNotEmpty()) {
                val first = runCatching { choices[0].jsonObject }.getOrNull() ?: return null
                val deltaObj = runCatching { first["delta"]?.jsonObject }.getOrNull()
                val content = deltaObj?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
                val reasoning = deltaObj?.get("reasoning_content")?.jsonPrimitive?.contentOrNull.orEmpty()
                val finished = first["finish_reason"]?.jsonPrimitive?.contentOrNull == "stop"
                if (content.isEmpty() && reasoning.isEmpty() && !finished) return null
                return NakoSseDelta(content = content, reasoning = reasoning, isDone = finished)
            }

            // Fallback shape if an upstream proxy sends `{ response / content / text }`
            val fallbackText = obj["response"]?.jsonPrimitive?.contentOrNull
                ?: obj["content"]?.jsonPrimitive?.contentOrNull
                ?: obj["text"]?.jsonPrimitive?.contentOrNull
                ?: return null
            return NakoSseDelta(content = fallbackText)
        }

        fun parseJsonChatResponse(rawJson: String): NakoChatResult {
            val obj = runCatching { TwilightJson.parseToJsonElement(rawJson).jsonObject }.getOrNull()
                ?: throw NakoException(code = "INVALID_JSON", message = "Invalid JSON response from Nako")

            val success = obj["success"]?.jsonPrimitive?.booleanOrNull
            if (success == false) {
                throw parseErrorEnvelope(rawJson, "Nako request failed")
            }

            val text = obj["response"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (text.isEmpty()) {
                throw NakoException(code = "EMPTY_RESPONSE", message = "Nako returned an empty response")
            }
            val reasoning = obj["reasoningContent"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val usageObj = runCatching { obj["usage"]?.jsonObject }.getOrNull()
            val usage = usageObj?.let {
                NakoUsage(
                    promptTokens = it["promptTokens"]?.jsonPrimitive?.intOrNull ?: 0,
                    completionTokens = it["completionTokens"]?.jsonPrimitive?.intOrNull ?: 0,
                    totalTokens = it["totalTokens"]?.jsonPrimitive?.intOrNull ?: 0,
                )
            }
            return NakoChatResult(fullContent = text, fullReasoning = reasoning, usage = usage)
        }

        fun parseErrorEnvelope(rawBody: String, fallbackMessage: String): NakoException {
            val obj = runCatching { TwilightJson.parseToJsonElement(rawBody).jsonObject }.getOrNull()
                ?: return NakoException(message = fallbackMessage)
            val errObj = runCatching { obj["error"]?.jsonObject }.getOrNull()
            val code = errObj?.get("code")?.jsonPrimitive?.contentOrNull
            val message = errObj?.get("message")?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
                ?: obj["error"]?.jsonPrimitive?.contentOrNull
                ?: fallbackMessage
            return NakoException(code = code, message = message)
        }
    }
}
