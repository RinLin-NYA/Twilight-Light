/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.config

import kotlinx.serialization.Serializable

/**
 * Configuration profile for a Nightcord server instance (official or self-hosted).
 */
@Serializable
data class ServerProfile(
    val id: String,
    val name: String,
    val chatBaseUrl: String,
    val origin: String,
    val authIssuer: String? = null,
    val oauthClientId: String? = null,
    val storageBaseUrl: String? = null,
    val mediaBaseUrl: String? = null,
    val nakoBaseUrl: String? = null,
    val stickerBaseUrl: String? = null,
    val isOfficial: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtMs: Long = 0L,
) {
    val wsBaseUrl: String
        get() = when {
            chatBaseUrl.startsWith("https://") -> "wss://" + chatBaseUrl.removePrefix("https://")
            chatBaseUrl.startsWith("http://") -> "ws://" + chatBaseUrl.removePrefix("http://")
            else -> chatBaseUrl
        }.trimEnd('/')
}

object OfficialServerPresets {
    const val OFFICIAL_ID = "official-nightcord"
    const val OFFICIAL_OAUTH_CLIENT_ID = "app_LEwuTy3zbopjB7usmd6fQCT0"
    const val MOBILE_REDIRECT_URI = "moe.asahinahotaru.twilight.light:/auth/callback"
    val DESKTOP_LOOPBACK_PORTS = listOf(42500, 42501, 42502)

    val NIGHTCORD = ServerProfile(
        id = OFFICIAL_ID,
        name = "Nightcord",
        chatBaseUrl = "https://chat.nightcord.de5.net",
        origin = "https://nightcord.de5.net",
        authIssuer = "https://id.nightcord.de5.net",
        oauthClientId = OFFICIAL_OAUTH_CLIENT_ID,
        storageBaseUrl = "https://storage.nightcord.de5.net",
        mediaBaseUrl = "https://r2.nightcord.de5.net",
        nakoBaseUrl = "https://nako.nightcord.de5.net",
        stickerBaseUrl = "https://sticker.nightcord.de5.net",
        isOfficial = true,
        sortOrder = 0,
        createdAtMs = 0L,
    )
}
