/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.storage

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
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
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import kotlin.math.min
import kotlin.math.roundToLong

@Serializable
data class UploadedAsset(
    val uuid: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val kind: String,
    val width: Int? = null,
    val height: Int? = null,
) {
    fun toSekaiToken(): String {
        val safeName = EncodingUtils.urlEncodePathSegment(name)
        return if (kind == "image") {
            val desc = buildList {
                add("name=$safeName")
                if (width != null && width > 0) add("w=$width")
                if (height != null && height > 0) add("h=$height")
            }.joinToString(";")
            "<\$SEKAI:Image:$desc:$uuid>"
        } else {
            val sizeKb = ((sizeBytes.toDouble() / 1024.0) * 10.0).roundToLong() / 10.0
            val safeMime = EncodingUtils.urlEncodePathSegment(mimeType)
            "<\$SEKAI:Files:name=$safeName;type=$safeMime;size=$sizeKb:$uuid>"
        }
    }
}

@Serializable
private data class UploadInitRequest(
    val name: String,
    val type: String,
    val size: Long,
    val kind: String,
    val w: Int? = null,
    val h: Int? = null,
)

@Serializable
private data class UploadTargetSpec(
    val method: String = "POST",
    val url: String = "",
    val fields: Map<String, String> = emptyMap(),
)

@Serializable
private data class DirectInitResponse(
    @SerialName("complete_token") val completeToken: String = "",
    val upload: UploadTargetSpec = UploadTargetSpec(),
)

@Serializable
private data class CompleteTokenRequest(
    val token: String,
)

@Serializable
private data class MultipartInitResponse(
    @SerialName("multipart_token") val multipartToken: String = "",
    @SerialName("part_size") val partSize: Int = 0,
    @SerialName("part_count") val partCount: Int = 0,
)

@Serializable
private data class MultipartSignPartsRequest(
    val token: String,
    @SerialName("part_numbers") val partNumbers: List<Int>,
)

@Serializable
private data class SignedPart(
    @SerialName("part_number") val partNumber: Int,
    val method: String = "PUT",
    val url: String,
)

@Serializable
private data class SignedPartsResponse(
    val parts: List<SignedPart> = emptyList(),
)

@Serializable
private data class CompletedPart(
    @SerialName("part_number") val partNumber: Int,
    val etag: String,
)

@Serializable
private data class MultipartCompleteRequest(
    val token: String,
    val parts: List<CompletedPart>,
)

@Serializable
private data class UploadCompleteResponse(
    val uuid: String? = null,
    val key: String? = null,
    val w: Int? = null,
    val h: Int? = null,
)

class StorageUploadException(override val message: String) : Exception(message)

/**
 * Nightcord Storage v2 upload client supporting direct upload (/v2/upload/init -> POST -> /complete)
 * and multipart uploads (/v2/upload/multipart/...) for large files.
 */
class StorageV2Client {

    suspend fun upload(
        server: ServerProfile,
        httpClient: HttpClient,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        accessToken: String? = null,
        onProgress: (Float) -> Unit = {},
    ): UploadedAsset {
        val baseUrl = (server.storageBaseUrl ?: DEFAULT_STORAGE_BASE).trimEnd('/')
        val cleanMime = mimeType.ifBlank { "application/octet-stream" }
        val kind = if (cleanMime.startsWith("image/", ignoreCase = true)) "image" else "file"

        TwilightLogBuffer.info("Storage", "Uploading '$fileName' (${bytes.size} bytes, mime=$cleanMime, kind=$kind)")
        if (bytes.size.toLong() > DIRECT_UPLOAD_LIMIT_BYTES) {
            if (accessToken.isNullOrBlank()) {
                TwilightLogBuffer.warn("Storage", "Rejected large multipart upload '$fileName': sign-in required")
                throw StorageUploadException("Large multipart uploads require signing in with SEKAI Pass")
            }
            return uploadMultipart(baseUrl, httpClient, fileName, cleanMime, kind, bytes, accessToken, onProgress)
        }
        return uploadDirect(baseUrl, httpClient, fileName, cleanMime, kind, bytes, accessToken, onProgress)
    }

    private suspend fun uploadDirect(
        baseUrl: String,
        httpClient: HttpClient,
        fileName: String,
        mimeType: String,
        kind: String,
        bytes: ByteArray,
        accessToken: String?,
        onProgress: (Float) -> Unit,
    ): UploadedAsset {
        onProgress(0.05f)
        val initBody = UploadInitRequest(
            name = fileName,
            type = mimeType,
            size = bytes.size.toLong(),
            kind = kind,
        )
        val initResp = postJson(
            httpClient = httpClient,
            url = "$baseUrl/v2/upload/init",
            json = TwilightJson.encodeToString(UploadInitRequest.serializer(), initBody),
            accessToken = accessToken,
        )
        val init = TwilightJson.decodeFromString(DirectInitResponse.serializer(), initResp)
        if (init.upload.url.isBlank() || init.completeToken.isBlank()) {
            throw StorageUploadException("Storage init response missing upload target")
        }

        onProgress(0.25f)
        val uploadResp = httpClient.post(init.upload.url) {
            setBody(
                MultiPartFormDataContent(
                    formData {
                        for ((k, v) in init.upload.fields) {
                            append(k, v)
                        }
                        append(
                            key = "file",
                            value = bytes,
                            headers = Headers.build {
                                append(HttpHeaders.ContentType, mimeType)
                                append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                            },
                        )
                    },
                ),
            )
        }
        if (!uploadResp.status.isSuccess()) {
            throw StorageUploadException("Direct storage upload failed (${uploadResp.status.value})")
        }

        onProgress(0.85f)
        val completeResp = postJson(
            httpClient = httpClient,
            url = "$baseUrl/v2/upload/complete",
            json = TwilightJson.encodeToString(
                CompleteTokenRequest.serializer(),
                CompleteTokenRequest(init.completeToken),
            ),
            accessToken = accessToken,
        )
        val completed = TwilightJson.decodeFromString(UploadCompleteResponse.serializer(), completeResp)
        val uuid = completed.uuid?.ifBlank { null } ?: completed.key?.ifBlank { null }
            ?: throw StorageUploadException("Storage complete response missing uuid")

        onProgress(1f)
        TwilightLogBuffer.info("Storage", "Direct upload complete for '$fileName' (uuid=$uuid)")
        return UploadedAsset(
            uuid = uuid,
            name = fileName,
            mimeType = mimeType,
            sizeBytes = bytes.size.toLong(),
            kind = kind,
            width = completed.w,
            height = completed.h,
        )
    }

    private suspend fun uploadMultipart(
        baseUrl: String,
        httpClient: HttpClient,
        fileName: String,
        mimeType: String,
        kind: String,
        bytes: ByteArray,
        accessToken: String,
        onProgress: (Float) -> Unit,
    ): UploadedAsset {
        var multipartToken: String? = null
        try {
            val initBody = UploadInitRequest(
                name = fileName,
                type = mimeType,
                size = bytes.size.toLong(),
                kind = kind,
            )
            val initResp = postJson(
                httpClient = httpClient,
                url = "$baseUrl/v2/upload/multipart/init",
                json = TwilightJson.encodeToString(UploadInitRequest.serializer(), initBody),
                accessToken = accessToken,
            )
            val init = TwilightJson.decodeFromString(MultipartInitResponse.serializer(), initResp)
            if (init.multipartToken.isBlank() || init.partSize <= 0 || init.partCount <= 0) {
                throw StorageUploadException("Invalid multipart upload init response")
            }
            multipartToken = init.multipartToken

            val completedParts = mutableListOf<CompletedPart>()
            var uploadedBytes = 0L
            for (start in 1..init.partCount step SIGN_BATCH_SIZE) {
                val end = min(init.partCount, start + SIGN_BATCH_SIZE - 1)
                val numbers = (start..end).toList()
                val signResp = postJson(
                    httpClient = httpClient,
                    url = "$baseUrl/v2/upload/multipart/parts",
                    json = TwilightJson.encodeToString(
                        MultipartSignPartsRequest.serializer(),
                        MultipartSignPartsRequest(multipartToken, numbers),
                    ),
                    accessToken = accessToken,
                )
                val signed = TwilightJson.decodeFromString(SignedPartsResponse.serializer(), signResp)
                for (part in signed.parts) {
                    val beginIdx = (part.partNumber - 1) * init.partSize
                    val endIdx = min(bytes.size, beginIdx + init.partSize)
                    val slice = bytes.copyOfRange(beginIdx, endIdx)
                    val partResp = httpClient.put(part.url) {
                        setBody(slice)
                    }
                    if (!partResp.status.isSuccess()) {
                        throw StorageUploadException("Multipart part ${part.partNumber} failed (${partResp.status.value})")
                    }
                    val etag = partResp.headers[HttpHeaders.ETag]
                        ?.trim()
                        ?.removeSurrounding("\"")
                        ?: throw StorageUploadException("Missing ETag for part ${part.partNumber}")
                    completedParts.add(CompletedPart(part.partNumber, etag))
                    uploadedBytes += slice.size
                    onProgress((uploadedBytes.toFloat() / bytes.size.toFloat()).coerceIn(0f, 0.95f))
                }
            }

            val completeResp = postJson(
                httpClient = httpClient,
                url = "$baseUrl/v2/upload/multipart/complete",
                json = TwilightJson.encodeToString(
                    MultipartCompleteRequest.serializer(),
                    MultipartCompleteRequest(multipartToken, completedParts),
                ),
                accessToken = accessToken,
            )
            val completed = TwilightJson.decodeFromString(UploadCompleteResponse.serializer(), completeResp)
            val uuid = completed.uuid?.ifBlank { null } ?: completed.key?.ifBlank { null }
                ?: throw StorageUploadException("Multipart complete response missing uuid")
            onProgress(1f)
            TwilightLogBuffer.info("Storage", "Multipart upload complete for '$fileName' (uuid=$uuid, parts=${completedParts.size})")
            return UploadedAsset(
                uuid = uuid,
                name = fileName,
                mimeType = mimeType,
                sizeBytes = bytes.size.toLong(),
                kind = kind,
                width = completed.w,
                height = completed.h,
            )
        } catch (e: Exception) {
            TwilightLogBuffer.error("Storage", "Multipart upload failed for '$fileName': ${e.message}", e)
            multipartToken?.let { token ->
                try {
                    postJson(
                        httpClient = httpClient,
                        url = "$baseUrl/v2/upload/multipart/abort",
                        json = TwilightJson.encodeToString(
                            CompleteTokenRequest.serializer(),
                            CompleteTokenRequest(token),
                        ),
                        accessToken = accessToken,
                    )
                } catch (_: Exception) {
                    // Best-effort abort cleanup
                }
            }
            throw e
        }
    }

    private suspend fun postJson(
        httpClient: HttpClient,
        url: String,
        json: String,
        accessToken: String?,
    ): String {
        val response = httpClient.post(url) {
            contentType(ContentType.Application.Json)
            if (!accessToken.isNullOrBlank()) {
                header(HttpHeaders.Authorization, "Bearer $accessToken")
            }
            setBody(json)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val errMsg = runCatching {
                TwilightJson.parseToJsonElement(text).jsonObject["error"]?.jsonPrimitive?.contentOrNull
            }.getOrNull() ?: "Storage request failed (${response.status.value})"
            throw StorageUploadException(errMsg)
        }
        return text
    }

    companion object {
        private const val DEFAULT_STORAGE_BASE = "https://storage.nightcord.de5.net"
        private const val DIRECT_UPLOAD_LIMIT_BYTES = 50L * 1024L * 1024L
        private const val SIGN_BATCH_SIZE = 20
    }
}
