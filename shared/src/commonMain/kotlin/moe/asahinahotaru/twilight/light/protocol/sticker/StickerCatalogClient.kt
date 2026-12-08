/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.sticker

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.crypto.EncodingUtils

data class StickerEntry(
    val category: String,
    val label: String,
    val pinyin: String,
    val code: String,
    val imageUrl: String,
) {
    val searchKey: String = (label + pinyin + category).lowercase()
}

/**
 * Loads Nightcord sticker autocomplete catalog from {stickerBaseUrl}/autocomplete.json.
 */
class StickerCatalogClient {
    suspend fun fetchCatalog(
        serverProfile: ServerProfile,
        httpClient: HttpClient,
    ): List<StickerEntry> {
        val base = (serverProfile.stickerBaseUrl ?: DEFAULT_STICKER_BASE).trimEnd('/')
        val candidates = buildList {
            add("$base/autocomplete.json")
            if (serverProfile.isOfficial) {
                add(OFFICIAL_GATEWAY_FALLBACK)
            }
        }

        for (url in candidates) {
            val response = runCatching { httpClient.get(url) }.getOrNull() ?: continue
            if (!response.status.isSuccess()) continue
            val raw = runCatching {
                response.body<Map<String, Map<String, String>>>()
            }.getOrNull() ?: continue

            val stickerDir = "$base/stickers"
            val entries = mutableListOf<StickerEntry>()
            for ((category, items) in raw) {
                for ((label, pinyin) in items) {
                    entries.add(
                        StickerEntry(
                            category = category,
                            label = label,
                            pinyin = pinyin,
                            code = "${category}_$label",
                            imageUrl = "$stickerDir/${EncodingUtils.urlEncodePathSegment(category)}/${EncodingUtils.urlEncodePathSegment(label)}.png",
                        ),
                    )
                }
            }
            if (entries.isNotEmpty()) return entries
        }
        return emptyList()
    }

    companion object {
        private const val DEFAULT_STICKER_BASE = "https://sticker.nightcord.de5.net"
        private const val OFFICIAL_GATEWAY_FALLBACK =
            "https://api.nightcord.de5.net/sekai/stickers/autocomplete.json"
    }
}
