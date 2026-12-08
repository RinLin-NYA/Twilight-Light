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

import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.protocol.nako.NakoPersona
import moe.asahinahotaru.twilight.light.protocol.nako.NakoProtocol
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel

enum class MessageIdentityBadge {
    NONE,
    AI,
    ROLEPLAY,
}

data class ResolvedMessageIdentity(
    val displayAuthor: String,
    val displayAvatarUrl: String?,
    val displayContent: String,
    val badge: MessageIdentityBadge = MessageIdentityBadge.NONE,
    val forwardedBy: String? = null,
    val aiPersona: NakoPersona? = null,
)

/**
 * Decodes forwarded AI (`[Nako]...`) and roleplay (`[角色:Name]...`) public room messages
 * into display identity metadata while preserving real-sender attribution.
 */
object MessageIdentityResolver {
    fun resolve(
        message: CachedMessageModel,
        server: ServerProfile,
    ): ResolvedMessageIdentity {
        if (message.channelKind == AccountCacheRepository.CHANNEL_ROOM) {
            // AI prefixes take precedence over roleplay prefixes
            val aiDecoded = NakoProtocol.decodeForwardedMessage(message.content)
            if (aiDecoded != null) {
                return ResolvedMessageIdentity(
                    displayAuthor = aiDecoded.persona.displayName,
                    displayAvatarUrl = null,
                    displayContent = aiDecoded.body,
                    badge = MessageIdentityBadge.AI,
                    forwardedBy = message.senderName.ifBlank { null },
                    aiPersona = aiDecoded.persona,
                )
            }

            val rpDecoded = RoleplayProtocol.decode(message.channelId, message.content)
            if (rpDecoded != null) {
                return ResolvedMessageIdentity(
                    displayAuthor = rpDecoded.roleName,
                    displayAvatarUrl = RoleplayProtocol.defaultAvatarUrl(server, rpDecoded.roleName),
                    displayContent = rpDecoded.body,
                    badge = MessageIdentityBadge.ROLEPLAY,
                    forwardedBy = message.senderName.ifBlank { null },
                )
            }
        }

        return ResolvedMessageIdentity(
            displayAuthor = message.senderName,
            displayAvatarUrl = message.senderAvatarUrl,
            displayContent = message.content,
            badge = MessageIdentityBadge.NONE,
            forwardedBy = null,
        )
    }
}
