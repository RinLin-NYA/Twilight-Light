/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel as KtorLogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo

@Serializable
enum class NetworkProxyType {
    HTTP,
    SOCKS5,
}

@Serializable
data class NetworkProxyConfig(
    val enabled: Boolean = false,
    val type: NetworkProxyType = NetworkProxyType.HTTP,
    val host: String = "",
    val port: Int = 7890,
) {
    fun isValid(): Boolean = host.trim().isNotEmpty() && port in 1..65535
}

@OptIn(ExperimentalSerializationApi::class)
val TwilightJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = true
}

/**
 * Creates a platform-configured Ktor [HttpClient] wired with pluggable [ServerProfile.origin],
 * optional HTTP/SOCKS5 [NetworkProxyConfig], and consistent mobile/desktop User-Agent headers.
 */
expect fun createPlatformHttpEngine(
    proxyConfig: NetworkProxyConfig = NetworkProxyConfig(),
): HttpClientEngine

object HttpClientFactory {
    fun create(
        serverProfile: ServerProfile,
        platformInfo: PlatformInfo,
        engine: HttpClientEngine? = null,
        proxyConfig: NetworkProxyConfig = NetworkProxyConfig(),
    ): HttpClient = HttpClient(engine ?: createPlatformHttpEngine(proxyConfig)) {
        install(ContentNegotiation) {
            json(TwilightJson)
        }
        install(WebSockets) {
            pingIntervalMillis = 25_000L
        }
        install(Logging) {
            logger = object : Logger {
                override fun log(message: String) {
                    if (TwilightLogBuffer.isDebugEnabled) {
                        TwilightLogBuffer.debug("HTTP", message)
                    }
                }
            }
            level = KtorLogLevel.HEADERS
            filter { TwilightLogBuffer.isDebugEnabled }
            sanitizeHeader { header ->
                header.equals(HttpHeaders.Authorization, ignoreCase = true) ||
                    header.equals(HttpHeaders.Cookie, ignoreCase = true) ||
                    header.equals(HttpHeaders.SetCookie, ignoreCase = true) ||
                    header.equals(HttpHeaders.ProxyAuthorization, ignoreCase = true)
            }
        }
        defaultRequest {
            if (serverProfile.origin.isNotBlank()) {
                header(HttpHeaders.Origin, serverProfile.origin)
            }
            header(HttpHeaders.UserAgent, platformInfo.userAgent)
        }
    }
}
