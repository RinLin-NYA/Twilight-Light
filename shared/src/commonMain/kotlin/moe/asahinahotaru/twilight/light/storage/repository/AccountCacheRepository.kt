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
    val lastActivityAtMs: Long = 0L,
    val unreadCount: Int = 0,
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
            visibility_policy = null,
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

    companion object {
        const val CHANNEL_ROOM = "ROOM"

        fun roomMessageId(roomId: String, timestamp: Long): String = "room_${roomId}_$timestamp"
        fun pendingMessageId(clientMessageId: String): String = "pending_$clientMessageId"
    }
}
