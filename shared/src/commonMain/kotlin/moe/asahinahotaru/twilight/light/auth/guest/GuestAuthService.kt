/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.auth.guest

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.storage.SecureSecretStore
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import kotlin.time.Clock

const val GUEST_COOKIE_NAME = "__Host-nightcord_guest"
private const val GUEST_RENEW_WINDOW_MS = 30L * 24L * 60L * 60L * 1000L

@Serializable
data class GuestSessionResponse(
    val id: String,
    val expiresAt: Long,
)

@Serializable
data class GuestSession(
    val id: String,
    val cookieValue: String,
    val expiresAtMs: Long,
) {
    fun toCookieHeader(): String = "$GUEST_COOKIE_NAME=$cookieValue"
}

/**
 * Acquires, caches, and renews Nightcord guest session cookies per server profile.
 */
class GuestAuthService(
    private val secretStore: SecureSecretStore,
    private val nowProvider: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    suspend fun ensureGuestSession(
        serverProfile: ServerProfile,
        httpClient: HttpClient,
        forceRefresh: Boolean = false,
    ): GuestSession {
        val slotId = AccountSlotId.guest(serverProfile.id)
        val cookieKey = "${slotId.secretNamespace}.guest_cookie"
        val metaKey = "${slotId.secretNamespace}.guest_meta"

        val cachedCookie = safeRead(cookieKey)
        val cachedMeta = safeRead(metaKey)?.let { raw ->
            runCatching { TwilightJson.decodeFromString<GuestSessionResponse>(raw) }.getOrNull()
        }

        val now = nowProvider()
        if (!forceRefresh && cachedCookie != null && cachedMeta != null &&
            cachedMeta.expiresAt - now > GUEST_RENEW_WINDOW_MS
        ) {
            return GuestSession(
                id = cachedMeta.id,
                cookieValue = cachedCookie,
                expiresAtMs = cachedMeta.expiresAt,
            )
        }

        val url = "${serverProfile.chatBaseUrl.trimEnd('/')}/api/guest/session"
        TwilightLogBuffer.debug("GuestAuth", "Requesting guest session on '${serverProfile.name}' (force=$forceRefresh)")
        val response = httpClient.post(url) {
            if (cachedCookie != null) {
                header(HttpHeaders.Cookie, "$GUEST_COOKIE_NAME=$cachedCookie")
            }
        }
        if (!response.status.isSuccess()) {
            TwilightLogBuffer.error("GuestAuth", "Guest session request failed with HTTP ${response.status.value}")
            error("Guest session request failed with HTTP ${response.status.value}")
        }

        val body = response.body<GuestSessionResponse>()
        val setCookies = response.headers.getAll(HttpHeaders.SetCookie).orEmpty()
        val parsedCookie = extractGuestCookieValue(setCookies) ?: cachedCookie
            ?: run {
                TwilightLogBuffer.error("GuestAuth", "Server did not return $GUEST_COOKIE_NAME Set-Cookie header")
                error("Server did not return $GUEST_COOKIE_NAME Set-Cookie header")
            }

        safeWrite(cookieKey, parsedCookie)
        safeWrite(metaKey, TwilightJson.encodeToString(body))
        TwilightLogBuffer.info("GuestAuth", "Acquired guest session id=${body.id} on '${serverProfile.name}'")

        return GuestSession(
            id = body.id,
            cookieValue = parsedCookie,
            expiresAtMs = body.expiresAt,
        )
    }

    suspend fun clearGuestSession(serverId: String) {
        val slotId = AccountSlotId.guest(serverId)
        safeRemove("${slotId.secretNamespace}.guest_cookie")
        safeRemove("${slotId.secretNamespace}.guest_meta")
    }

    private suspend fun safeRead(key: String): String? =
        runCatching { secretStore.get(key) }.getOrNull()

    private suspend fun safeWrite(key: String, value: String) {
        try {
            secretStore.put(key, value)
        } catch (_: Throwable) {
            // Best-effort persistence when platform keyring is unavailable.
        }
    }

    private suspend fun safeRemove(key: String) {
        try {
            secretStore.remove(key)
        } catch (_: Throwable) {
            // Ignore cleanup failure when key is absent or keyring is unavailable.
        }
    }

    companion object {
        fun extractGuestCookieValue(setCookieHeaders: List<String>): String? {
            for (header in setCookieHeaders) {
                val firstPart = header.substringBefore(';').trim()
                val eqIdx = firstPart.indexOf('=')
                if (eqIdx <= 0) continue
                val name = firstPart.substring(0, eqIdx).trim()
                if (name == GUEST_COOKIE_NAME) {
                    val value = firstPart.substring(eqIdx + 1).trim()
                    if (value.isNotEmpty()) return value
                }
            }
            return null
        }
    }
}
