/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.emoji

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.crypto.EncodingUtils
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import kotlin.concurrent.Volatile

data class EmojiEntry(
    val shortcode: String,
    val category: String,
    val url: String,
    val unicode: String? = null,
)

class EmojiCatalogIndex(
    val baseUrl: String,
    val entries: List<EmojiEntry>,
) {
    private val byLowerShortcode: Map<String, EmojiEntry> = buildMap(entries.size) {
        for (item in this@EmojiCatalogIndex.entries) {
            val key = item.shortcode.lowercase()
            if (!containsKey(key)) put(key, item)
        }
    }

    private val byCategoryMap: Map<String, List<EmojiEntry>> = entries.groupBy { it.category }

    val categories: List<String> = byCategoryMap.keys.sortedWith(
        compareBy<String> { CATEGORY_ORDER.indexOf(it).let { idx -> if (idx < 0) 999 else idx } }
            .thenBy { it },
    )

    fun resolve(shortcode: String): EmojiEntry? = byLowerShortcode[shortcode.lowercase()]

    fun entriesInCategory(category: String): List<EmojiEntry> = byCategoryMap[category].orEmpty()

    fun search(query: String, limit: Int = 24): List<EmojiEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return entries.take(limit)
        val exact = mutableListOf<EmojiEntry>()
        val prefix = mutableListOf<EmojiEntry>()
        val contains = mutableListOf<EmojiEntry>()
        for (entry in entries) {
            val code = entry.shortcode.lowercase()
            when {
                code == q -> exact.add(entry)
                code.startsWith(q) -> prefix.add(entry)
                code.contains(q) || entry.category.lowercase().contains(q) -> contains.add(entry)
            }
            if (exact.size + prefix.size >= limit * 2) break
        }
        return (exact + prefix + contains).take(limit)
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://emojis.nightcord.de5.net"

        private val CATEGORY_ORDER = listOf(
            "bilibili",
            "lark",
            "rednote",
            "tieba",
            "smileys_&_emotion",
            "people_&_body",
            "animals_&_nature",
            "food_&_drink",
            "activities",
            "travel_&_places",
            "objects",
            "symbols",
            "flags",
        )

        fun buildUrl(baseUrl: String, category: String, shortcode: String): String {
            val cleanBase = baseUrl.trimEnd('/')
            return "$cleanBase/${EncodingUtils.urlEncodePathSegment(category)}/${EncodingUtils.urlEncodePathSegment(shortcode)}.png"
        }

        fun categoryDisplayLabel(category: String): String = when (category) {
            "bilibili" -> "Bilibili"
            "lark" -> "Lark"
            "rednote" -> "RedNote"
            "tieba" -> "Tieba"
            "smileys_&_emotion" -> "Smileys"
            "people_&_body" -> "People"
            "animals_&_nature" -> "Nature"
            "food_&_drink" -> "Food"
            "activities" -> "Activities"
            "travel_&_places" -> "Travel"
            "objects" -> "Objects"
            "symbols" -> "Symbols"
            "flags" -> "Flags"
            else -> category.replace('_', ' ')
        }

        fun stickerCategoryLabel(code: String): String = when (code.lowercase()) {
            "ick" -> "星乃一歌"
            "saki" -> "天马咲希"
            "hnm" -> "望月穗波"
            "shh" -> "日野森志步"
            "mnr" -> "花里实乃理"
            "hrk" -> "桐谷遥"
            "airi" -> "桃井爱莉"
            "szk" -> "日野森雫"
            "khn" -> "小豆泽心羽"
            "an" -> "白石杏"
            "akt" -> "东云彰人"
            "ty" -> "青柳冬弥"
            "tks" -> "天马司"
            "emu" -> "凤笑梦"
            "nene" -> "草薙宁宁"
            "rui" -> "神代类"
            "knd" -> "宵崎奏"
            "mfy" -> "朝比奈真冬"
            "ena" -> "东云绘名"
            "mzk" -> "晓山瑞希"
            "miku" -> "初音未来"
            "rin" -> "镜音铃"
            "len" -> "镜音连"
            "luka" -> "巡音流歌"
            "meiko" -> "MEIKO"
            "kaito" -> "KAITO"
            "text" -> "文字"
            else -> code
        }

        val STICKER_CATEGORY_ORDER = listOf(
            "knd", "mfy", "ena", "mzk",
            "miku", "rin", "len", "luka", "meiko", "kaito",
            "ick", "saki", "hnm", "shh",
            "mnr", "hrk", "airi", "szk",
            "khn", "an", "akt", "ty",
            "tks", "emu", "nene", "rui",
            "text",
        )

        /** Compact clean-room fallback catalog of common standard CLDR shortcodes. */
        val FALLBACK: EmojiCatalogIndex by lazy {
            val seed = listOf(
                Triple("grinning_face", "smileys_&_emotion", "😀"),
                Triple("face_with_tears_of_joy", "smileys_&_emotion", "😂"),
                Triple("smiling_face_with_heart-eyes", "smileys_&_emotion", "😍"),
                Triple("smiling_face_with_hearts", "smileys_&_emotion", "🥰"),
                Triple("thinking_face", "smileys_&_emotion", "🤔"),
                Triple("loudly_crying_face", "smileys_&_emotion", "😭"),
                Triple("pleading_face", "smileys_&_emotion", "🥺"),
                Triple("smiling_face_with_sunglasses", "smileys_&_emotion", "😎"),
                Triple("sparkles", "activities", "✨"),
                Triple("party_popper", "activities", "🎉"),
                Triple("fire", "travel_&_places", "🔥"),
                Triple("red_heart", "smileys_&_emotion", "❤️"),
                Triple("purple_heart", "smileys_&_emotion", "💜"),
                Triple("thumbs_up", "people_&_body", "👍"),
                Triple("clapping_hands", "people_&_body", "👏"),
                Triple("folded_hands", "people_&_body", "🙏"),
                Triple("musical_note", "objects", "🎵"),
                Triple("headphone", "objects", "🎧"),
                Triple("star", "travel_&_places", "⭐"),
                Triple("check_mark_button", "symbols", "✅"),
            )
            EmojiCatalogIndex(
                baseUrl = DEFAULT_BASE_URL,
                entries = seed.map { (code, cat, uni) ->
                    EmojiEntry(
                        shortcode = code,
                        category = cat,
                        url = buildUrl(DEFAULT_BASE_URL, cat, code),
                        unicode = uni,
                    )
                },
            )
        }
    }
}

object EmojiCatalogRegistry {
    @Volatile
    var current: EmojiCatalogIndex = EmojiCatalogIndex.FALLBACK
}

/**
 * Clean-room runtime loader for Nightcord's publicly served emoji-data.js manifest.
 */
class EmojiCatalogClient {

    suspend fun fetchCatalog(server: ServerProfile, httpClient: HttpClient): EmojiCatalogIndex {
        val candidates = buildList {
            add("${server.origin.trimEnd('/')}/emoji-data.js")
            if (!server.origin.contains("nightcord.de5.net", ignoreCase = true)) {
                add("https://nightcord.de5.net/emoji-data.js")
            }
        }
        for (url in candidates) {
            val parsed = runCatching {
                val resp = httpClient.get(url)
                if (!resp.status.isSuccess()) return@runCatching null
                parseEmojiDataJs(resp.bodyAsText())
            }.getOrNull()
            if (parsed != null && parsed.entries.isNotEmpty()) {
                EmojiCatalogRegistry.current = parsed
                return parsed
            }
        }
        return EmojiCatalogRegistry.current
    }

    companion object {
        private val BASE_URL_REGEX = Regex("""baseUrl\s*:\s*["'](https?://[^"']+)["']""")

        /**
         * Extracts the JSON `categories` object and optional `baseUrl` from Nightcord's static
         * `emoji-data.js` asset without executing JavaScript.
         */
        fun parseEmojiDataJs(rawJs: String): EmojiCatalogIndex? {
            val baseUrl = BASE_URL_REGEX.find(rawJs)?.groupValues?.getOrNull(1)
                ?: EmojiCatalogIndex.DEFAULT_BASE_URL
            val markerIdx = rawJs.indexOf("categories")
            if (markerIdx < 0) return null
            val braceStart = rawJs.indexOf('{', markerIdx)
            if (braceStart < 0) return null

            var depth = 0
            var inString = false
            var escape = false
            var braceEnd = -1
            for (i in braceStart until rawJs.length) {
                val ch = rawJs[i]
                if (inString) {
                    if (escape) {
                        escape = false
                    } else if (ch == '\\') {
                        escape = true
                    } else if (ch == '"') {
                        inString = false
                    }
                } else {
                    when (ch) {
                        '"' -> inString = true
                        '{' -> depth++
                        '}' -> {
                            depth--
                            if (depth == 0) {
                                braceEnd = i
                                break
                            }
                        }
                    }
                }
            }
            if (braceEnd <= braceStart) return null
            val jsonObj = runCatching {
                TwilightJson.parseToJsonElement(rawJs.substring(braceStart, braceEnd + 1)) as? JsonObject
            }.getOrNull() ?: return null

            val entries = mutableListOf<EmojiEntry>()
            for ((category, elem) in jsonObj) {
                val arr = elem as? JsonArray ?: continue
                for (item in arr) {
                    val code = item.jsonPrimitive.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
                    entries.add(
                        EmojiEntry(
                            shortcode = code,
                            category = category,
                            url = EmojiCatalogIndex.buildUrl(baseUrl, category, code),
                        ),
                    )
                }
            }
            if (entries.isEmpty()) return null
            return EmojiCatalogIndex(baseUrl = baseUrl, entries = entries)
        }
    }
}
