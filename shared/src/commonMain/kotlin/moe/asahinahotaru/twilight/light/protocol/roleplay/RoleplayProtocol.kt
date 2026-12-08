/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.roleplay

import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.protocol.nako.NakoPersona

sealed interface RoleValidationResult {
    data class Valid(val name: String) : RoleValidationResult
    data class Invalid(val message: String) : RoleValidationResult
}

data class DecodedRoleplayMessage(
    val roleName: String,
    val body: String,
)

sealed interface RoleplayCommand {
    data class Select(val roleName: String) : RoleplayCommand
    data object Clear : RoleplayCommand
}

/**
 * Clean-room implementation of Nightcord's `nightcord-roleplay` ("语C") wire protocol.
 *
 * Messages sent under a role are encoded as `[角色:Name]Body` exclusively inside the
 * `nightcord-roleplay` public room and rendered with real-sender attribution.
 */
object RoleplayProtocol {
    const val ROLEPLAY_ROOM_ID = "nightcord-roleplay"
    const val MAX_CUSTOM_ROLES = 16
    const val MAX_ROLE_NAME_LENGTH = 16

    val DEFAULT_ROLES: List<String> = listOf("K", "雪", "えななん", "Amia")

    private val DEFAULT_AVATAR_PATHS: Map<String, String> = mapOf(
        "K" to "/icons/roleplay/k.png",
        "雪" to "/icons/roleplay/yuki.png",
        "えななん" to "/icons/roleplay/enanan.png",
        "Amia" to "/icons/roleplay/amia.png",
    )

    private val WIRE_REGEX = Regex("""^\[角色:([^\[\]\r\n]+)\]([\s\S]+)$""")
    private val ROLE_COMMAND_REGEX = Regex("""^/role(?:\s+([\s\S]*))?$""", RegexOption.IGNORE_CASE)

    fun isRoleplayRoom(roomId: String?): Boolean = roomId == ROLEPLAY_ROOM_ID

    fun normalizeLegacyRoleName(raw: String): String = when (raw) {
        "Yuki" -> "雪"
        "Enanan" -> "えななん"
        else -> raw
    }

    fun isDefaultRole(name: String): Boolean = name in DEFAULT_ROLES

    fun defaultAvatarUrl(server: ServerProfile, roleName: String): String? {
        val normalized = normalizeLegacyRoleName(roleName)
        val path = DEFAULT_AVATAR_PATHS[normalized] ?: return null
        val origin = server.origin.trimEnd('/')
        return if (origin.isNotEmpty()) "$origin$path" else null
    }

    fun validateRoleName(
        rawValue: String,
        existingRoles: Collection<String> = emptyList(),
    ): RoleValidationResult {
        val name = rawValue.trim()
        if (name.isEmpty()) {
            return RoleValidationResult.Invalid("Role name cannot be empty.")
        }
        if (countCodePoints(name) > MAX_ROLE_NAME_LENGTH) {
            return RoleValidationResult.Invalid("Role name cannot exceed $MAX_ROLE_NAME_LENGTH characters.")
        }
        if (name.any { it == '[' || it == ']' || it.code < 0x20 || it.code == 0x7F }) {
            return RoleValidationResult.Invalid("Role name cannot contain brackets or control characters.")
        }
        val lower = name.lowercase()
        if (lower == "系统" || NakoPersona.allDisplayNames.any { it.lowercase() == lower }) {
            return RoleValidationResult.Invalid("That name is reserved for system or AI personas.")
        }
        if (existingRoles.any { it.lowercase() == lower }) {
            return RoleValidationResult.Invalid("A role with that name already exists.")
        }
        return RoleValidationResult.Valid(name)
    }

    fun prefixFor(roomId: String?, activeRole: String?): String {
        if (!isRoleplayRoom(roomId) || activeRole.isNullOrBlank()) return ""
        return "[角色:$activeRole]"
    }

    fun encode(roomId: String?, activeRole: String?, message: String): String {
        val prefix = prefixFor(roomId, activeRole)
        return if (prefix.isEmpty()) message else "$prefix$message"
    }

    fun decode(roomId: String?, rawMessage: String): DecodedRoleplayMessage? {
        if (!isRoleplayRoom(roomId)) return null
        val match = WIRE_REGEX.matchEntire(rawMessage) ?: return null
        val rawRole = match.groupValues[1]
        val body = match.groupValues[2]
        val checked = validateRoleName(rawRole, existingRoles = emptyList())
        if (checked !is RoleValidationResult.Valid || checked.name != rawRole) return null
        return DecodedRoleplayMessage(roleName = checked.name, body = body)
    }

    /**
     * Parses local `/role` convenience commands in the composer:
     * - `/role`, `/role off`, `/role clear`, `/role self` -> [RoleplayCommand.Clear]
     * - `/role <name>` -> [RoleplayCommand.Select]
     */
    fun parseRoleCommand(input: String): RoleplayCommand? {
        val trimmed = input.trim()
        val match = ROLE_COMMAND_REGEX.matchEntire(trimmed) ?: return null
        val arg = match.groupValues.getOrElse(1) { "" }.trim()
        if (arg.isEmpty() || arg.equals("off", true) || arg.equals("clear", true) ||
            arg.equals("self", true) || arg == "本人"
        ) {
            return RoleplayCommand.Clear
        }
        return RoleplayCommand.Select(arg)
    }

    private fun countCodePoints(text: String): Int {
        var count = 0
        var i = 0
        while (i < text.length) {
            if (text[i].isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) {
                i += 2
            } else {
                i += 1
            }
            count += 1
        }
        return count
    }
}
