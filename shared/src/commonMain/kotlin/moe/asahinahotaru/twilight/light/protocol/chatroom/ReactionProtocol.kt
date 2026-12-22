/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.chatroom

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogIndex

@Serializable
data class MessageReactionUser(
    val id: String,
    val name: String,
)

@Serializable
data class MessageReactionGroup(
    val emoji: String,
    val count: Int,
    val users: List<MessageReactionUser> = emptyList(),
)

@Serializable
data class ReactionUpdateItem(
    val target: Long,
    val reactions: List<MessageReactionGroup> = emptyList(),
)

data class OptimisticReactionResult(
    val reactions: List<MessageReactionGroup>,
    val added: Boolean,
)

/**
 * Pure protocol helpers and optimistic toggle logic for Nightcord's single-per-user
 * emoji reactions across Public Rooms and Managed Rooms.
 */
object ReactionProtocol {
    const val MAX_REACTION_EMOJIS = 20

    val DEFAULT_FREQUENT_EMOJIS: List<String> = listOf(
        "japanese_congratulations_button",
        "distorted_face",
        "+1",
        "heart",
        "joy",
        "tada",
        "sob",
        "sparkles",
        "fire",
        "clap",
        "eyes",
        "folded_hands",
        "thinking",
        "open_mouth",
        "100",
    )

    val FALLBACK_FREQUENT_ALIASES: List<String> = listOf(
        "congratulations",
        "thumbs_up",
        "red_heart",
        "face_with_tears_of_joy",
        "party_popper",
        "loudly_crying_face",
        "sparkles",
        "fire",
        "clapping_hands",
        "folded_hands",
        "thinking_face",
        "grinning_face",
        "star",
        "check_mark_button",
    )

    fun currentReactionOf(
        reactions: List<MessageReactionGroup>,
        userId: String?,
    ): String? {
        if (userId.isNullOrBlank()) return null
        return reactions.firstOrNull { group ->
            group.users.any { it.id == userId }
        }?.emoji
    }

    /**
     * Computes the optimistic reaction list when [selfId] taps [emoji]:
     * - If [selfId] already reacted with [emoji], removes their reaction.
     * - If [selfId] reacted with a different emoji, moves their reaction to [emoji] (single-per-user).
     * - Preserves first-appearance group ordering and prunes zero-count groups.
     */
    fun buildOptimisticToggle(
        previous: List<MessageReactionGroup>,
        emoji: String,
        selfId: String,
        selfName: String,
    ): OptimisticReactionResult {
        val me = MessageReactionUser(id = selfId, name = selfName.ifBlank { selfId })
        var hadSame = false
        val cleaned = mutableListOf<MessageReactionGroup>()
        for (group in previous) {
            val hadMe = group.users.any { it.id == selfId }
            if (hadMe) {
                if (group.emoji.equals(emoji, ignoreCase = true)) {
                    hadSame = true
                }
                val remainingUsers = group.users.filterNot { it.id == selfId }
                val nextCount = if (group.users.isNotEmpty()) remainingUsers.size else (group.count - 1).coerceAtLeast(0)
                if (nextCount > 0) {
                    cleaned += group.copy(count = nextCount, users = remainingUsers)
                }
            } else if (group.count > 0) {
                cleaned += group
            }
        }
        if (!hadSame) {
            val existingIdx = cleaned.indexOfFirst { it.emoji.equals(emoji, ignoreCase = true) }
            if (existingIdx >= 0) {
                val target = cleaned[existingIdx]
                val nextUsers = target.users + me
                cleaned[existingIdx] = target.copy(
                    count = maxOf(target.count + 1, nextUsers.size),
                    users = nextUsers,
                )
            } else {
                cleaned += MessageReactionGroup(emoji = emoji, count = 1, users = listOf(me))
            }
        }
        return OptimisticReactionResult(reactions = cleaned, added = !hadSame)
    }

    fun frequentShortcodes(
        recent: List<String>,
        catalog: EmojiCatalogIndex,
        limit: Int = 18,
    ): List<String> {
        val seen = linkedSetOf<String>()
        val out = mutableListOf<String>()
        val candidates = recent + DEFAULT_FREQUENT_EMOJIS + FALLBACK_FREQUENT_ALIASES
        for (code in candidates) {
            if (out.size >= limit) break
            val entry = catalog.resolve(code)
            if (entry != null) {
                if (seen.add(entry.shortcode)) out += entry.shortcode
            }
        }
        if (out.isEmpty()) {
            for (entry in catalog.entries.take(limit)) {
                if (seen.add(entry.shortcode)) out += entry.shortcode
            }
        }
        return out
    }

    fun parseReactionGroups(element: JsonElement?): List<MessageReactionGroup> {
        val arr = element as? JsonArray ?: return emptyList()
        val result = mutableListOf<MessageReactionGroup>()
        for (item in arr) {
            val obj = runCatching { item.jsonObject }.getOrNull() ?: continue
            val emoji = obj["emoji"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
            val users = obj["users"]?.let { uElem ->
                runCatching { uElem.jsonArray }.getOrNull()?.mapNotNull { u ->
                    val uObj = runCatching { u.jsonObject }.getOrNull() ?: return@mapNotNull null
                    val id = uObj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val name = uObj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    MessageReactionUser(id = id, name = name)
                }
            }.orEmpty()
            val count = obj["count"]?.jsonPrimitive?.intOrNull ?: users.size
            if (count > 0) {
                result += MessageReactionGroup(emoji = emoji, count = count, users = users)
            }
        }
        return result
    }

    fun parseReactionsSnapshot(element: JsonElement?): Map<Long, List<MessageReactionGroup>> {
        val obj = element as? JsonObject ?: return emptyMap()
        val out = linkedMapOf<Long, List<MessageReactionGroup>>()
        for ((key, value) in obj) {
            val target = key.toLongOrNull() ?: continue
            val groups = parseReactionGroups(value)
            if (groups.isNotEmpty()) {
                out[target] = groups
            }
        }
        return out
    }

    fun parseReactionUpdates(element: JsonElement?): List<ReactionUpdateItem> {
        val arr = element as? JsonArray ?: return emptyList()
        val out = mutableListOf<ReactionUpdateItem>()
        for (item in arr) {
            val obj = runCatching { item.jsonObject }.getOrNull() ?: continue
            val target = obj["target"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: continue
            val groups = parseReactionGroups(obj["reactions"])
            out += ReactionUpdateItem(target = target, reactions = groups)
        }
        return out
    }

    fun friendlyErrorMessage(code: String?): String = when (code) {
        "login_required" -> "Please sign in with SEKAI Pass to react."
        "auth_required" -> "Session is refreshing; please try again shortly."
        "invalid_emoji" -> "This emoji is not supported for reactions."
        "reaction_limit" -> "Maximum reaction types reached on this message."
        "message_recalled" -> "Cannot react to a recalled message."
        "history_unavailable" -> "Original message is no longer available."
        "room_archived" -> "This room is archived."
        "rooms_read_only" -> "This room is read-only."
        "room_capacity" -> "Room storage capacity is full."
        "rate_limited" -> "Too many reactions — please wait a moment."
        else -> code ?: "Reaction failed."
    }
}
