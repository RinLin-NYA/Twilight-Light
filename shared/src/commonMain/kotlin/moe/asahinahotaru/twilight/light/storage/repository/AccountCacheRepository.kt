/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.storage.repository

import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleValidationResult
import moe.asahinahotaru.twilight.light.storage.DatabaseManager

enum class DeliveryState {
    PENDING,
    SENT,
    FAILED,
}

data class CachedRoomModel(
    val roomId: String,
    val roomKind: String,
    val displayName: String,
    val description: String,
    val visibilityPolicy: String? = null,
    val lastActivityAtMs: Long = 0L,
    val unreadCount: Int = 0,
)

data class CachedDmConversationModel(
    val conversationId: String,
    val peerAccountId: String,
    val peerDisplayName: String,
    val peerAvatarUrl: String?,
    val state: String,
    val revision: Long,
    val lastMessagePreview: String?,
    val lastActivityAtMs: Long,
    val unreadCount: Int,
)

data class CachedMessageModel(
    val messageId: String,
    val channelKind: String,
    val channelId: String,
    val clientMessageId: String?,
    val senderId: String?,
    val senderName: String,
    val senderAvatarUrl: String?,
    val content: String,
    val createdAtMs: Long,
    val deliveryState: DeliveryState = DeliveryState.SENT,
)

/**
 * Per-(serverId, accountKey) isolated repository backed by SQLDelight AccountDatabase.
 */
class AccountCacheRepository(
    private val databaseManager: DatabaseManager,
) {
    fun upsertRoom(slotId: AccountSlotId, room: CachedRoomModel) {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.upsertRoom(
            room_id = room.roomId,
            room_kind = room.roomKind,
            display_name = room.displayName,
            description = room.description,
            visibility_policy = room.visibilityPolicy,
            last_message_id = null,
            last_activity_at_ms = room.lastActivityAtMs,
            unread_count = room.unreadCount.toLong(),
        )
    }

    fun getRooms(slotId: AccountSlotId): List<CachedRoomModel> {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        return queries.selectAllRooms().executeAsList().map { row ->
            CachedRoomModel(
                roomId = row.room_id,
                roomKind = row.room_kind,
                displayName = row.display_name,
                description = row.description.orEmpty(),
                visibilityPolicy = row.visibility_policy,
                lastActivityAtMs = row.last_activity_at_ms,
                unreadCount = row.unread_count.toInt(),
            )
        }
    }

    fun upsertMessage(slotId: AccountSlotId, message: CachedMessageModel) {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.upsertMessage(
            message_id = message.messageId,
            channel_kind = message.channelKind,
            channel_id = message.channelId,
            client_message_id = message.clientMessageId,
            sender_id = message.senderId,
            sender_name = message.senderName,
            sender_avatar_url = message.senderAvatarUrl,
            content = message.content,
            attachments_json = null,
            created_at_ms = message.createdAtMs,
            delivery_state = message.deliveryState.name,
            raw_json = null,
        )
    }

    fun deleteMessage(slotId: AccountSlotId, messageId: String) {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.deleteMessageById(messageId)
    }

    fun clearChannelMessages(slotId: AccountSlotId, channelKind: String, channelId: String) {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.deleteMessagesByChannel(channelKind, channelId)
    }

    fun countAllMessages(slotId: AccountSlotId): Long {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        return queries.countAllMessages().executeAsOne()
    }

    fun clearAllMessages(slotId: AccountSlotId) {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.deleteAllMessages()
    }

    /**
     * Returns messages ordered chronologically (oldest first) for chat timeline display.
     */
    fun getRecentMessages(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        limit: Long = 100L,
    ): List<CachedMessageModel> {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        return queries.selectMessagesByChannel(channelKind, channelId, limit)
            .executeAsList()
            .asReversed()
            .map { row ->
                CachedMessageModel(
                    messageId = row.message_id,
                    channelKind = row.channel_kind,
                    channelId = row.channel_id,
                    clientMessageId = row.client_message_id,
                    senderId = row.sender_id,
                    senderName = row.sender_name,
                    senderAvatarUrl = row.sender_avatar_url,
                    content = row.content,
                    createdAtMs = row.created_at_ms,
                    deliveryState = runCatching { DeliveryState.valueOf(row.delivery_state) }
                        .getOrDefault(DeliveryState.SENT),
                )
            }
    }

    fun getDmConversations(slotId: AccountSlotId): List<CachedDmConversationModel> {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        return queries.selectAllDmConversations().executeAsList().map { row ->
            CachedDmConversationModel(
                conversationId = row.conversation_id,
                peerAccountId = row.peer_account_id,
                peerDisplayName = row.peer_display_name,
                peerAvatarUrl = row.peer_avatar_url,
                state = row.state,
                revision = row.revision,
                lastMessagePreview = row.last_message_preview,
                lastActivityAtMs = row.last_activity_at_ms,
                unreadCount = row.unread_count.toInt(),
            )
        }
    }

    fun upsertDmConversation(slotId: AccountSlotId, conversation: CachedDmConversationModel) {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.upsertDmConversation(
            conversation_id = conversation.conversationId,
            peer_account_id = conversation.peerAccountId,
            peer_display_name = conversation.peerDisplayName,
            peer_avatar_url = conversation.peerAvatarUrl,
            state = conversation.state,
            revision = conversation.revision,
            last_message_preview = conversation.lastMessagePreview,
            last_activity_at_ms = conversation.lastActivityAtMs,
            unread_count = conversation.unreadCount.toLong(),
        )
    }

    fun getDraft(slotId: AccountSlotId, channelKind: String, channelId: String): String =
        databaseManager.openAccountDatabase(slotId)
            .accountCacheQueries
            .selectDraft(channelKind, channelId)
            .executeAsOneOrNull()
            .orEmpty()

    fun saveDraft(slotId: AccountSlotId, channelKind: String, channelId: String, content: String, nowMs: Long) {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        if (content.isBlank()) {
            queries.deleteDraft(channelKind, channelId)
        } else {
            queries.upsertDraft(channelKind, channelId, content, nowMs)
        }
    }

    fun getRoleplayCustomRoles(slotId: AccountSlotId): List<String> {
        val raw = getDraft(slotId, CHANNEL_META, META_ROLEPLAY_ROLES)
        if (raw.isBlank()) return emptyList()
        val parsed = runCatching { TwilightJson.decodeFromString<List<String>>(raw) }.getOrNull().orEmpty()
        val sanitized = mutableListOf<String>()
        for (entry in parsed) {
            if (sanitized.size >= RoleplayProtocol.MAX_CUSTOM_ROLES) break
            val check = RoleplayProtocol.validateRoleName(entry, RoleplayProtocol.DEFAULT_ROLES + sanitized)
            if (check is RoleValidationResult.Valid) {
                sanitized += check.name
            }
        }
        return sanitized
    }

    fun saveRoleplayCustomRoles(slotId: AccountSlotId, roles: List<String>, nowMs: Long = 0L) {
        val encoded = TwilightJson.encodeToString(roles.take(RoleplayProtocol.MAX_CUSTOM_ROLES))
        saveDraft(slotId, CHANNEL_META, META_ROLEPLAY_ROLES, encoded, nowMs)
    }

    fun getRoleplayActiveRole(slotId: AccountSlotId, availableRoles: List<String>): String? {
        val raw = getDraft(slotId, CHANNEL_META, META_ROLEPLAY_ACTIVE).ifBlank { return null }
        if (raw in availableRoles) return raw
        val normalized = RoleplayProtocol.normalizeLegacyRoleName(raw)
        return normalized.takeIf { it in availableRoles }
    }

    fun saveRoleplayActiveRole(slotId: AccountSlotId, activeRole: String?, nowMs: Long = 0L) {
        saveDraft(slotId, CHANNEL_META, META_ROLEPLAY_ACTIVE, activeRole.orEmpty(), nowMs)
    }

    fun getNakoClearTimestamp(slotId: AccountSlotId, scopeKey: String): Long =
        getDraft(slotId, CHANNEL_META, "$META_NAKO_CLEAR_PREFIX$scopeKey").toLongOrNull() ?: 0L

    fun saveNakoClearTimestamp(slotId: AccountSlotId, scopeKey: String, timestampMs: Long) {
        saveDraft(slotId, CHANNEL_META, "$META_NAKO_CLEAR_PREFIX$scopeKey", timestampMs.toString(), timestampMs)
    }

    companion object {
        const val CHANNEL_ROOM = "ROOM"
        const val CHANNEL_MANAGED_ROOM = "MANAGED_ROOM"
        const val CHANNEL_DM = "DM"
        const val CHANNEL_NAKO_AI = "NAKO_AI"
        private const val CHANNEL_META = "META"
        private const val META_ROLEPLAY_ROLES = "roleplay_custom_roles"
        private const val META_ROLEPLAY_ACTIVE = "roleplay_active_role"
        private const val META_NAKO_CLEAR_PREFIX = "nako_clear:"

        fun roomMessageId(roomId: String, timestamp: Long): String = "room_${roomId}_$timestamp"
        fun managedMessageId(roomId: String, seq: Long): String = "managed_${roomId}_$seq"
        fun dmMessageId(conversationId: String, seq: Long): String = "dm_${conversationId}_$seq"
        fun nakoMessageId(personaId: String, timestamp: Long, suffix: String): String =
            "nako_${personaId}_${timestamp}_$suffix"
        fun pendingMessageId(clientMessageId: String): String = "pending_$clientMessageId"
    }
}
