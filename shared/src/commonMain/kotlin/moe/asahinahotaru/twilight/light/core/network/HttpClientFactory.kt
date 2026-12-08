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
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo

@OptIn(ExperimentalSerializationApi::class)
val TwilightJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = true
}

/**
 * Creates a platform-configured Ktor [HttpClient] wired with pluggable [ServerProfile.origin]
 * and consistent mobile/desktop User-Agent headers.
 */
expect fun createPlatformHttpEngine(): HttpClientEngine

object HttpClientFactory {
    fun create(
        serverProfile: ServerProfile,
        platformInfo: PlatformInfo,
        engine: HttpClientEngine = createPlatformHttpEngine(),
    ): HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(TwilightJson)
        }
        install(WebSockets)
        defaultRequest {
            if (serverProfile.origin.isNotBlank()) {
                header(HttpHeaders.Origin, serverProfile.origin)
            }
            header(HttpHeaders.UserAgent, platformInfo.userAgent)
        }
    }
}
