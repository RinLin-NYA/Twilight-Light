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

data class ReadingAnchorModel(
    val channelKind: String,
    val channelId: String,
    val anchorMessageId: String,
    val anchorCreatedAtMs: Long,
    val updatedAtMs: Long,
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
        val db = databaseManager.openAccountDatabase(slotId)
        val queries = db.accountCacheQueries
        val existing = queries.selectMessageById(message.messageId).executeAsOneOrNull()
        if (existing != null &&
            existing.channel_kind == message.channelKind &&
            existing.channel_id == message.channelId &&
            existing.client_message_id == message.clientMessageId &&
            existing.sender_id == message.senderId &&
            existing.sender_name == message.senderName &&
            existing.sender_avatar_url == message.senderAvatarUrl &&
            existing.content == message.content &&
            existing.created_at_ms == message.createdAtMs &&
            existing.delivery_state == message.deliveryState.name
        ) {
            return
        }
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

    /**
     * Atomically upserts a batch of messages in a single SQLite transaction,
     * skipping identical rows so repeated syncs never cause duplicate writes or disk churn.
     */
    fun upsertMessages(slotId: AccountSlotId, messages: List<CachedMessageModel>) {
        if (messages.isEmpty()) return
        val db = databaseManager.openAccountDatabase(slotId)
        val queries = db.accountCacheQueries
        db.transaction {
            for (message in messages) {
                val existing = queries.selectMessageById(message.messageId).executeAsOneOrNull()
                if (existing != null &&
                    existing.channel_kind == message.channelKind &&
                    existing.channel_id == message.channelId &&
                    existing.client_message_id == message.clientMessageId &&
                    existing.sender_id == message.senderId &&
                    existing.sender_name == message.senderName &&
                    existing.sender_avatar_url == message.senderAvatarUrl &&
                    existing.content == message.content &&
                    existing.created_at_ms == message.createdAtMs &&
                    existing.delivery_state == message.deliveryState.name
                ) {
                    continue
                }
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
        }
    }

    /**
     * Removes any persisted PENDING/FAILED rows in [channelKind]/[channelId] that match the
     * newly confirmed [confirmedMessages] (by `clientMessageId` or, when unavailable, by
     * matching content + sender within 5 minutes). Returns the deleted pending message IDs.
     */
    fun reconcilePendingMessages(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        confirmedMessages: List<CachedMessageModel>,
    ): Set<String> {
        if (confirmedMessages.isEmpty()) return emptySet()
        val db = databaseManager.openAccountDatabase(slotId)
        val queries = db.accountCacheQueries
        val pendingRows = queries.selectPendingMessagesByChannel(channelKind, channelId).executeAsList()
        if (pendingRows.isEmpty()) return emptySet()

        val deletedIds = linkedSetOf<String>()
        val remainingConfirmed = confirmedMessages.toMutableList()
        db.transaction {
            for (pending in pendingRows) {
                val matchIdx = remainingConfirmed.indexOfFirst { conf ->
                    val clientMatch = !pending.client_message_id.isNullOrBlank() &&
                        pending.client_message_id == conf.clientMessageId
                    val contentMatch = pending.content == conf.content &&
                        (
                            (!pending.sender_id.isNullOrBlank() && pending.sender_id == conf.senderId) ||
                                pending.sender_name == conf.senderName
                            ) &&
                        kotlin.math.abs(pending.created_at_ms - conf.createdAtMs) <= 5L * 60L * 1000L
                    clientMatch || contentMatch
                }
                if (matchIdx >= 0) {
                    queries.deleteMessageById(pending.message_id)
                    deletedIds += pending.message_id
                    remainingConfirmed.removeAt(matchIdx)
                }
            }
        }
        return deletedIds
    }

    fun deleteMessage(slotId: AccountSlotId, messageId: String) {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.deleteMessageById(messageId)
    }

    fun clearChannelMessages(slotId: AccountSlotId, channelKind: String, channelId: String) {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.deleteMessagesByChannel(channelKind, channelId)
        queries.deleteReadingAnchor(channelKind, channelId)
    }

    fun countAllMessages(slotId: AccountSlotId): Long {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        return queries.countAllMessages().executeAsOne()
    }

    fun clearAllMessages(slotId: AccountSlotId) {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.deleteAllMessages()
        queries.deleteAllReadingAnchors()
    }

    fun getAllMessagesByChannelAsc(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
    ): List<CachedMessageModel> {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        return queries.selectAllMessagesByChannelAsc(channelKind, channelId)
            .executeAsList()
            .map { it.toCachedMessageModel() }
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
            .map { it.toCachedMessageModel() }
    }

    /**
     * Returns cached messages strictly older than [beforeTimestampMs], ordered oldest first.
     */
    fun getMessagesBefore(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        beforeTimestampMs: Long,
        limit: Long = 100L,
    ): List<CachedMessageModel> {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        return queries.selectMessagesBefore(channelKind, channelId, beforeTimestampMs, limit)
            .executeAsList()
            .asReversed()
            .map { it.toCachedMessageModel() }
    }

    fun hasMessagesBefore(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        beforeTimestampMs: Long,
    ): Boolean {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        return queries.countMessagesBefore(channelKind, channelId, beforeTimestampMs).executeAsOne() > 0L
    }

    fun getLatestSentTimestamp(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
    ): Long? {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        return queries.selectLatestSentTimestamp(channelKind, channelId).executeAsOneOrNull()?.latest_ts
    }

    private fun moe.asahinahotaru.twilight.light.storage.account.Cached_message.toCachedMessageModel(): CachedMessageModel =
        CachedMessageModel(
            messageId = message_id,
            channelKind = channel_kind,
            channelId = channel_id,
            clientMessageId = client_message_id,
            senderId = sender_id,
            senderName = sender_name,
            senderAvatarUrl = sender_avatar_url,
            content = content,
            createdAtMs = created_at_ms,
            deliveryState = runCatching { DeliveryState.valueOf(delivery_state) }
                .getOrDefault(DeliveryState.SENT),
        )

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

    fun getReadingAnchor(slotId: AccountSlotId, channelKind: String, channelId: String): ReadingAnchorModel? =
        runCatching {
            databaseManager.openAccountDatabase(slotId)
                .accountCacheQueries
                .selectReadingAnchor(channelKind, channelId)
                .executeAsOneOrNull()
                ?.let { row ->
                    ReadingAnchorModel(
                        channelKind = row.channel_kind,
                        channelId = row.channel_id,
                        anchorMessageId = row.anchor_message_id,
                        anchorCreatedAtMs = row.anchor_created_at_ms,
                        updatedAtMs = row.updated_at_ms,
                    )
                }
        }.getOrNull()

    fun saveReadingAnchor(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        anchorMessageId: String,
        anchorCreatedAtMs: Long,
        nowMs: Long,
    ) {
        try {
            databaseManager.openAccountDatabase(slotId)
                .accountCacheQueries
                .upsertReadingAnchor(
                    channel_kind = channelKind,
                    channel_id = channelId,
                    anchor_message_id = anchorMessageId,
                    anchor_created_at_ms = anchorCreatedAtMs,
                    updated_at_ms = nowMs,
                )
        } catch (_: Exception) {
            // Best-effort reading anchor persistence
        }
    }

    fun clearReadingAnchor(slotId: AccountSlotId, channelKind: String, channelId: String) {
        try {
            databaseManager.openAccountDatabase(slotId)
                .accountCacheQueries
                .deleteReadingAnchor(channelKind, channelId)
        } catch (_: Exception) {
            // Best-effort reading anchor cleanup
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
        fun extractManagedSeq(roomId: String, messageId: String): Long? =
            messageId.removePrefix("managed_${roomId}_").takeIf { it != messageId }?.toLongOrNull()
        fun extractDmSeq(conversationId: String, messageId: String): Long? =
            messageId.removePrefix("dm_${conversationId}_").takeIf { it != messageId }?.toLongOrNull()
        fun nakoMessageId(personaId: String, timestamp: Long, suffix: String): String =
            "nako_${personaId}_${timestamp}_$suffix"
        fun pendingMessageId(clientMessageId: String): String = "pending_$clientMessageId"
    }
}
