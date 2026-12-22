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

import kotlinx.serialization.Serializable
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageReactionGroup
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageRevisionPolicy
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleValidationResult
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.storage.DatabaseManager
import kotlin.time.Clock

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

data class ChannelSyncCursorModel(
    val channelKind: String,
    val channelId: String,
    val changeCursor: Long = 0L,
    val reactionCursor: Long = 0L,
    val changeFloorTs: Long = 0L,
    val verifiedAtMs: Long = 0L,
)

@Serializable
internal data class CachedMessageMeta(
    val replyVersion: Int? = null,
    val replyVersions: Map<Long, Int> = emptyMap(),
    val questionId: Long? = null,
    val questionAt: Long? = null,
    val forwardedAs: String? = null,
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
    val version: Int = 0,
    val editedAtMs: Long? = null,
    val recalled: Boolean = false,
    val unverified: Boolean = false,
    val replyVersion: Int? = null,
    val replyVersions: Map<Long, Int> = emptyMap(),
    val questionId: Long? = null,
    val questionAt: Long? = null,
    val forwardedAs: String? = null,
    val reactions: List<MessageReactionGroup> = emptyList(),
)

data class ReconcileUpsertResult(
    val reconciledPendingIds: Set<String> = emptySet(),
    val newlyInsertedIds: Set<String> = emptySet(),
)

/**
 * Per-(serverId, accountKey) isolated repository backed by SQLDelight AccountDatabase.
 * All operations are serialized through [DatabaseManager] to prevent SQLite write-lock races,
 * and `suspend` `*Async` methods dispatch off the main thread onto the serialized DB dispatcher.
 */
class AccountCacheRepository(
    private val databaseManager: DatabaseManager,
) {
    private fun <T> lockedOp(opName: String, block: () -> T): T {
        val start = Clock.System.now().toEpochMilliseconds()
        return try {
            databaseManager.withDbLock(block).also {
                val elapsed = Clock.System.now().toEpochMilliseconds() - start
                if (elapsed >= SLOW_OP_WARN_MS) {
                    TwilightLogBuffer.warn("Database", "Slow DB op '$opName' took ${elapsed}ms")
                }
            }
        } catch (t: Throwable) {
            TwilightLogBuffer.error("Database", "DB op '$opName' failed: ${t.message}", t)
            throw t
        }
    }

    suspend fun <T> runDbOp(opName: String, block: () -> T): T =
        databaseManager.runDb { lockedOp(opName, block) }

    fun upsertRoom(slotId: AccountSlotId, room: CachedRoomModel) = lockedOp("upsertRoom") {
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

    suspend fun upsertRoomAsync(slotId: AccountSlotId, room: CachedRoomModel) =
        runDbOp("upsertRoomAsync") { upsertRoom(slotId, room) }

    fun upsertRoomPreservingUnread(slotId: AccountSlotId, room: CachedRoomModel) = lockedOp("upsertRoomPreservingUnread") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        val existing = queries.selectRoomById(room.roomId).executeAsOneOrNull()
        val preservedUnread = existing?.unread_count ?: room.unreadCount.toLong()
        val preservedActivity = maxOf(existing?.last_activity_at_ms ?: 0L, room.lastActivityAtMs)
        queries.upsertRoom(
            room_id = room.roomId,
            room_kind = room.roomKind,
            display_name = room.displayName,
            description = room.description,
            visibility_policy = room.visibilityPolicy ?: existing?.visibility_policy,
            last_message_id = existing?.last_message_id,
            last_activity_at_ms = preservedActivity,
            unread_count = preservedUnread,
        )
    }

    suspend fun upsertRoomPreservingUnreadAsync(slotId: AccountSlotId, room: CachedRoomModel) =
        runDbOp("upsertRoomPreservingUnreadAsync") { upsertRoomPreservingUnread(slotId, room) }

    fun updateRoomUnreadCount(slotId: AccountSlotId, roomId: String, unreadCount: Int) =
        lockedOp("updateRoomUnreadCount") {
            val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
            queries.updateRoomUnreadCount(unreadCount.coerceAtLeast(0).toLong(), roomId)
        }

    suspend fun updateRoomUnreadCountAsync(slotId: AccountSlotId, roomId: String, unreadCount: Int) =
        runDbOp("updateRoomUnreadCountAsync") { updateRoomUnreadCount(slotId, roomId, unreadCount) }

    fun getRooms(slotId: AccountSlotId): List<CachedRoomModel> = lockedOp("getRooms") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.selectAllRooms().executeAsList().map { row ->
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

    suspend fun getRoomsAsync(slotId: AccountSlotId): List<CachedRoomModel> =
        runDbOp("getRoomsAsync") { getRooms(slotId) }

    fun upsertMessage(slotId: AccountSlotId, message: CachedMessageModel) = lockedOp("upsertMessage") {
        val db = databaseManager.openAccountDatabase(slotId)
        val queries = db.accountCacheQueries
        upsertSingleMessageInTx(queries, message)
    }

    suspend fun upsertMessageAsync(slotId: AccountSlotId, message: CachedMessageModel) =
        runDbOp("upsertMessageAsync") { upsertMessage(slotId, message) }

    /**
     * Atomically upserts a batch of messages in a single SQLite transaction,
     * skipping identical rows so repeated syncs never cause duplicate writes or disk churn.
     */
    fun upsertMessages(slotId: AccountSlotId, messages: List<CachedMessageModel>) {
        if (messages.isEmpty()) return
        lockedOp("upsertMessages(${messages.size})") {
            val db = databaseManager.openAccountDatabase(slotId)
            val queries = db.accountCacheQueries
            db.transaction {
                upsertMessagesInTx(queries, messages)
            }
        }
    }

    suspend fun upsertMessagesAsync(slotId: AccountSlotId, messages: List<CachedMessageModel>) {
        if (messages.isEmpty()) return
        runDbOp("upsertMessagesAsync(${messages.size})") { upsertMessages(slotId, messages) }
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
        return lockedOp("reconcilePendingMessages") {
            val db = databaseManager.openAccountDatabase(slotId)
            val queries = db.accountCacheQueries
            db.transactionWithResult {
                reconcilePendingInTx(queries, channelKind, channelId, confirmedMessages)
            }
        }
    }

    /**
     * Combines pending-message reconciliation and confirmed-message upsert into a single
     * atomic SQLite transaction, eliminating multi-transaction write lock races.
     */
    fun reconcileAndUpsertMessagesWithResult(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        confirmedMessages: List<CachedMessageModel>,
    ): ReconcileUpsertResult {
        if (confirmedMessages.isEmpty()) return ReconcileUpsertResult()
        return lockedOp("reconcileAndUpsertMessages(${confirmedMessages.size})") {
            val db = databaseManager.openAccountDatabase(slotId)
            val queries = db.accountCacheQueries
            db.transactionWithResult {
                val deletedIds = reconcilePendingInTx(queries, channelKind, channelId, confirmedMessages)
                val insertedIds = upsertMessagesInTx(queries, confirmedMessages)
                ReconcileUpsertResult(
                    reconciledPendingIds = deletedIds,
                    newlyInsertedIds = insertedIds,
                )
            }
        }
    }

    suspend fun reconcileAndUpsertMessagesWithResultAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        confirmedMessages: List<CachedMessageModel>,
    ): ReconcileUpsertResult {
        if (confirmedMessages.isEmpty()) return ReconcileUpsertResult()
        return runDbOp("reconcileAndUpsertMessagesAsync(${confirmedMessages.size})") {
            reconcileAndUpsertMessagesWithResult(slotId, channelKind, channelId, confirmedMessages)
        }
    }

    fun reconcileAndUpsertMessages(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        confirmedMessages: List<CachedMessageModel>,
    ): Set<String> = reconcileAndUpsertMessagesWithResult(
        slotId = slotId,
        channelKind = channelKind,
        channelId = channelId,
        confirmedMessages = confirmedMessages,
    ).reconciledPendingIds

    suspend fun reconcileAndUpsertMessagesAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        confirmedMessages: List<CachedMessageModel>,
    ): Set<String> = reconcileAndUpsertMessagesWithResultAsync(
        slotId = slotId,
        channelKind = channelKind,
        channelId = channelId,
        confirmedMessages = confirmedMessages,
    ).reconciledPendingIds

    private fun reconcilePendingInTx(
        queries: moe.asahinahotaru.twilight.light.storage.account.AccountCacheQueries,
        channelKind: String,
        channelId: String,
        confirmedMessages: List<CachedMessageModel>,
    ): Set<String> {
        val pendingRows = queries.selectPendingMessagesByChannel(channelKind, channelId).executeAsList()
        if (pendingRows.isEmpty()) return emptySet()

        val deletedIds = linkedSetOf<String>()
        val remainingConfirmed = confirmedMessages.toMutableList()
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
        return deletedIds
    }

    private fun upsertMessagesInTx(
        queries: moe.asahinahotaru.twilight.light.storage.account.AccountCacheQueries,
        messages: List<CachedMessageModel>,
    ): Set<String> {
        val insertedIds = linkedSetOf<String>()
        for (message in messages) {
            if (upsertSingleMessageInTx(queries, message)) {
                insertedIds += message.messageId
            }
        }
        return insertedIds
    }

    /**
     * Upserts a single message row using [MessageRevisionPolicy.isNewer] reconciliation so stale
     * copies never overwrite newer edits or recalls, and reactions are preserved/merged cleanly.
     * Returns `true` ONLY when [message.messageId] did not previously exist in SQLite.
     */
    private fun upsertSingleMessageInTx(
        queries: moe.asahinahotaru.twilight.light.storage.account.AccountCacheQueries,
        message: CachedMessageModel,
    ): Boolean {
        val existingRow = queries.selectMessageById(message.messageId).executeAsOneOrNull()
        if (existingRow == null) {
            val cleanReactions = if (message.recalled || message.unverified) emptyList() else message.reactions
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
                version = message.version.toLong(),
                edited_at_ms = message.editedAtMs,
                recalled = if (message.recalled) 1L else 0L,
                unverified = if (message.unverified) 1L else 0L,
                meta_json = encodeMeta(message),
                reactions_json = encodeReactions(cleanReactions),
            )
            return true
        }

        val existing = existingRow.toCachedMessageModel()
        val useIncomingRevision = MessageRevisionPolicy.isNewer(existing, message)
        val merged = if (useIncomingRevision) {
            val nextRecalled = message.recalled
            val nextUnverified = message.unverified && !nextRecalled
            val nextReactions = when {
                nextRecalled || nextUnverified -> emptyList()
                message.reactions.isNotEmpty() -> message.reactions
                else -> existing.reactions
            }
            existing.copy(
                clientMessageId = message.clientMessageId ?: existing.clientMessageId,
                senderId = message.senderId ?: existing.senderId,
                senderName = message.senderName.ifBlank { existing.senderName },
                senderAvatarUrl = message.senderAvatarUrl ?: existing.senderAvatarUrl,
                content = if (nextRecalled) "" else message.content,
                deliveryState = message.deliveryState,
                version = maxOf(existing.version, message.version),
                editedAtMs = if (nextRecalled) null else (message.editedAtMs ?: existing.editedAtMs),
                recalled = nextRecalled,
                unverified = nextUnverified,
                replyVersion = message.replyVersion ?: existing.replyVersion,
                replyVersions = if (message.replyVersions.isNotEmpty()) message.replyVersions else existing.replyVersions,
                questionId = message.questionId ?: existing.questionId,
                questionAt = message.questionAt ?: existing.questionAt,
                forwardedAs = message.forwardedAs ?: existing.forwardedAs,
                reactions = nextReactions,
            )
        } else {
            val nextReactions = when {
                existing.recalled || existing.unverified -> emptyList()
                message.reactions.isNotEmpty() -> message.reactions
                else -> existing.reactions
            }
            existing.copy(
                clientMessageId = message.clientMessageId ?: existing.clientMessageId,
                senderAvatarUrl = message.senderAvatarUrl ?: existing.senderAvatarUrl,
                deliveryState = if (existing.deliveryState != DeliveryState.SENT) message.deliveryState else existing.deliveryState,
                replyVersion = existing.replyVersion ?: message.replyVersion,
                replyVersions = existing.replyVersions.ifEmpty { message.replyVersions },
                questionId = existing.questionId ?: message.questionId,
                questionAt = existing.questionAt ?: message.questionAt,
                forwardedAs = existing.forwardedAs ?: message.forwardedAs,
                reactions = nextReactions,
            )
        }

        if (merged == existing) return false

        queries.upsertMessage(
            message_id = merged.messageId,
            channel_kind = merged.channelKind,
            channel_id = merged.channelId,
            client_message_id = merged.clientMessageId,
            sender_id = merged.senderId,
            sender_name = merged.senderName,
            sender_avatar_url = merged.senderAvatarUrl,
            content = merged.content,
            attachments_json = null,
            created_at_ms = merged.createdAtMs,
            delivery_state = merged.deliveryState.name,
            raw_json = null,
            version = merged.version.toLong(),
            edited_at_ms = merged.editedAtMs,
            recalled = if (merged.recalled) 1L else 0L,
            unverified = if (merged.unverified) 1L else 0L,
            meta_json = encodeMeta(merged),
            reactions_json = encodeReactions(merged.reactions),
        )
        return false
    }

    /**
     * Applies revision changes (edit / recall / unverified) to existing cached messages without
     * inserting phantom messages or inflating unread counts. Returns the updated models.
     */
    fun applyMessageRevisions(
        slotId: AccountSlotId,
        revisions: List<CachedMessageModel>,
    ): List<CachedMessageModel> {
        if (revisions.isEmpty()) return emptyList()
        return lockedOp("applyMessageRevisions(${revisions.size})") {
            val db = databaseManager.openAccountDatabase(slotId)
            val queries = db.accountCacheQueries
            db.transactionWithResult {
                val updated = mutableListOf<CachedMessageModel>()
                for (incoming in revisions) {
                    val existingRow = queries.selectMessageById(incoming.messageId).executeAsOneOrNull() ?: continue
                    val existing = existingRow.toCachedMessageModel()
                    if (!MessageRevisionPolicy.isNewer(existing, incoming)) continue
                    val nextRecalled = incoming.recalled
                    val nextUnverified = incoming.unverified && !nextRecalled
                    val nextReactions = when {
                        nextRecalled || nextUnverified -> emptyList()
                        incoming.reactions.isNotEmpty() -> incoming.reactions
                        else -> existing.reactions
                    }
                    val merged = existing.copy(
                        content = if (nextRecalled) "" else incoming.content.ifEmpty { existing.content },
                        version = maxOf(existing.version, incoming.version),
                        editedAtMs = if (nextRecalled) null else (incoming.editedAtMs ?: existing.editedAtMs),
                        recalled = nextRecalled,
                        unverified = nextUnverified,
                        forwardedAs = incoming.forwardedAs ?: existing.forwardedAs,
                        reactions = nextReactions,
                    )
                    queries.updateMessageRevision(
                        content = merged.content,
                        version = merged.version.toLong(),
                        edited_at_ms = merged.editedAtMs,
                        recalled = if (merged.recalled) 1L else 0L,
                        unverified = if (merged.unverified) 1L else 0L,
                        meta_json = encodeMeta(merged),
                        reactions_json = encodeReactions(merged.reactions),
                        message_id = merged.messageId,
                    )
                    updated += merged
                }
                updated
            }
        }
    }

    suspend fun applyMessageRevisionsAsync(
        slotId: AccountSlotId,
        revisions: List<CachedMessageModel>,
    ): List<CachedMessageModel> = runDbOp("applyMessageRevisionsAsync(${revisions.size})") {
        applyMessageRevisions(slotId, revisions)
    }

    fun updateMessageReactions(
        slotId: AccountSlotId,
        messageId: String,
        reactions: List<MessageReactionGroup>,
    ) = lockedOp("updateMessageReactions") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.updateMessageReactions(
            reactions_json = encodeReactions(reactions),
            message_id = messageId,
        )
    }

    suspend fun updateMessageReactionsAsync(
        slotId: AccountSlotId,
        messageId: String,
        reactions: List<MessageReactionGroup>,
    ) = runDbOp("updateMessageReactionsAsync") {
        updateMessageReactions(slotId, messageId, reactions)
    }

    fun applyPublicReactionsSnapshot(
        slotId: AccountSlotId,
        roomId: String,
        oldestTs: Long,
        reactionsByTimestamp: Map<Long, List<MessageReactionGroup>>,
    ) = lockedOp("applyPublicReactionsSnapshot") {
        val db = databaseManager.openAccountDatabase(slotId)
        val queries = db.accountCacheQueries
        db.transaction {
            if (oldestTs > 0L) {
                queries.clearReactionsInChannelSince(CHANNEL_ROOM, roomId, oldestTs)
            }
            for ((ts, groups) in reactionsByTimestamp) {
                queries.updateMessageReactions(
                    reactions_json = encodeReactions(groups),
                    message_id = roomMessageId(roomId, ts),
                )
            }
        }
    }

    suspend fun applyPublicReactionsSnapshotAsync(
        slotId: AccountSlotId,
        roomId: String,
        oldestTs: Long,
        reactionsByTimestamp: Map<Long, List<MessageReactionGroup>>,
    ) = runDbOp("applyPublicReactionsSnapshotAsync") {
        applyPublicReactionsSnapshot(slotId, roomId, oldestTs, reactionsByTimestamp)
    }

    fun markMessagesUnverifiedAtOrBefore(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        floorTs: Long,
    ) = lockedOp("markMessagesUnverifiedAtOrBefore") {
        if (floorTs <= 0L) return@lockedOp
        databaseManager.openAccountDatabase(slotId)
            .accountCacheQueries
            .markMessagesUnverifiedAtOrBefore(channelKind, channelId, floorTs)
    }

    suspend fun markMessagesUnverifiedAtOrBeforeAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        floorTs: Long,
    ) = runDbOp("markMessagesUnverifiedAtOrBeforeAsync") {
        markMessagesUnverifiedAtOrBefore(slotId, channelKind, channelId, floorTs)
    }

    fun getChannelSyncCursor(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
    ): ChannelSyncCursorModel? = lockedOp("getChannelSyncCursor") {
        databaseManager.openAccountDatabase(slotId)
            .accountCacheQueries
            .selectChannelSyncCursor(channelKind, channelId)
            .executeAsOneOrNull()
            ?.let { row ->
                ChannelSyncCursorModel(
                    channelKind = row.channel_kind,
                    channelId = row.channel_id,
                    changeCursor = row.change_cursor,
                    reactionCursor = row.reaction_cursor,
                    changeFloorTs = row.change_floor_ts,
                    verifiedAtMs = row.verified_at_ms,
                )
            }
    }

    suspend fun getChannelSyncCursorAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
    ): ChannelSyncCursorModel? = runDbOp("getChannelSyncCursorAsync") {
        getChannelSyncCursor(slotId, channelKind, channelId)
    }

    fun saveChannelSyncCursor(
        slotId: AccountSlotId,
        cursor: ChannelSyncCursorModel,
    ) = lockedOp("saveChannelSyncCursor") {
        databaseManager.openAccountDatabase(slotId)
            .accountCacheQueries
            .upsertChannelSyncCursor(
                channel_kind = cursor.channelKind,
                channel_id = cursor.channelId,
                change_cursor = cursor.changeCursor,
                reaction_cursor = cursor.reactionCursor,
                change_floor_ts = cursor.changeFloorTs,
                verified_at_ms = cursor.verifiedAtMs,
            )
    }

    suspend fun saveChannelSyncCursorAsync(
        slotId: AccountSlotId,
        cursor: ChannelSyncCursorModel,
    ) = runDbOp("saveChannelSyncCursorAsync") {
        saveChannelSyncCursor(slotId, cursor)
    }

    fun getMessageById(slotId: AccountSlotId, messageId: String): CachedMessageModel? = lockedOp("getMessageById") {
        databaseManager.openAccountDatabase(slotId)
            .accountCacheQueries
            .selectMessageById(messageId)
            .executeAsOneOrNull()
            ?.toCachedMessageModel()
    }

    suspend fun getMessageByIdAsync(slotId: AccountSlotId, messageId: String): CachedMessageModel? =
        runDbOp("getMessageByIdAsync") { getMessageById(slotId, messageId) }

    fun deleteMessage(slotId: AccountSlotId, messageId: String) = lockedOp("deleteMessage") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.deleteMessageById(messageId)
    }

    fun clearChannelMessages(slotId: AccountSlotId, channelKind: String, channelId: String) =
        lockedOp("clearChannelMessages") {
            val db = databaseManager.openAccountDatabase(slotId)
            val queries = db.accountCacheQueries
            db.transaction {
                queries.deleteMessagesByChannel(channelKind, channelId)
                queries.deleteReadingAnchor(channelKind, channelId)
                queries.deleteChannelSyncCursor(channelKind, channelId)
            }
        }

    suspend fun clearChannelMessagesAsync(slotId: AccountSlotId, channelKind: String, channelId: String) =
        runDbOp("clearChannelMessagesAsync") { clearChannelMessages(slotId, channelKind, channelId) }

    fun countAllMessages(slotId: AccountSlotId): Long = lockedOp("countAllMessages") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.countAllMessages().executeAsOne()
    }

    suspend fun countAllMessagesAsync(slotId: AccountSlotId): Long =
        runDbOp("countAllMessagesAsync") { countAllMessages(slotId) }

    fun clearAllMessages(slotId: AccountSlotId) = lockedOp("clearAllMessages") {
        val db = databaseManager.openAccountDatabase(slotId)
        val queries = db.accountCacheQueries
        db.transaction {
            queries.deleteAllMessages()
            queries.deleteAllReadingAnchors()
            queries.deleteAllChannelSyncCursors()
        }
    }

    suspend fun clearAllMessagesAsync(slotId: AccountSlotId) =
        runDbOp("clearAllMessagesAsync") { clearAllMessages(slotId) }

    fun getAllMessagesByChannelAsc(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
    ): List<CachedMessageModel> = lockedOp("getAllMessagesByChannelAsc") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.selectAllMessagesByChannelAsc(channelKind, channelId)
            .executeAsList()
            .map { it.toCachedMessageModel() }
    }

    suspend fun getAllMessagesByChannelAscAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
    ): List<CachedMessageModel> = runDbOp("getAllMessagesByChannelAscAsync") {
        getAllMessagesByChannelAsc(slotId, channelKind, channelId)
    }

    /**
     * Returns messages ordered chronologically (oldest first) for chat timeline display.
     */
    fun getRecentMessages(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        limit: Long = 100L,
    ): List<CachedMessageModel> = lockedOp("getRecentMessages") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.selectMessagesByChannel(channelKind, channelId, limit)
            .executeAsList()
            .asReversed()
            .map { it.toCachedMessageModel() }
    }

    suspend fun getRecentMessagesAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        limit: Long = 100L,
    ): List<CachedMessageModel> = runDbOp("getRecentMessagesAsync") {
        getRecentMessages(slotId, channelKind, channelId, limit)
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
    ): List<CachedMessageModel> = lockedOp("getMessagesBefore") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.selectMessagesBefore(channelKind, channelId, beforeTimestampMs, limit)
            .executeAsList()
            .asReversed()
            .map { it.toCachedMessageModel() }
    }

    suspend fun getMessagesBeforeAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        beforeTimestampMs: Long,
        limit: Long = 100L,
    ): List<CachedMessageModel> = runDbOp("getMessagesBeforeAsync") {
        getMessagesBefore(slotId, channelKind, channelId, beforeTimestampMs, limit)
    }

    fun hasMessagesBefore(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        beforeTimestampMs: Long,
    ): Boolean = lockedOp("hasMessagesBefore") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.countMessagesBefore(channelKind, channelId, beforeTimestampMs).executeAsOne() > 0L
    }

    suspend fun hasMessagesBeforeAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        beforeTimestampMs: Long,
    ): Boolean = runDbOp("hasMessagesBeforeAsync") {
        hasMessagesBefore(slotId, channelKind, channelId, beforeTimestampMs)
    }

    fun getLatestSentTimestamp(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
    ): Long? = lockedOp("getLatestSentTimestamp") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.selectLatestSentTimestamp(channelKind, channelId).executeAsOneOrNull()?.latest_ts
    }

    suspend fun getLatestSentTimestampAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
    ): Long? = runDbOp("getLatestSentTimestampAsync") {
        getLatestSentTimestamp(slotId, channelKind, channelId)
    }

    fun getLatestManagedSeq(slotId: AccountSlotId, roomId: String): Long? = lockedOp("getLatestManagedSeq") {
        val recent = getRecentMessages(slotId, CHANNEL_MANAGED_ROOM, roomId, limit = 50L)
        recent.asSequence()
            .filter { it.deliveryState == DeliveryState.SENT }
            .mapNotNull { extractManagedSeq(roomId, it.messageId) }
            .maxOrNull()
    }

    suspend fun getLatestManagedSeqAsync(slotId: AccountSlotId, roomId: String): Long? =
        runDbOp("getLatestManagedSeqAsync") { getLatestManagedSeq(slotId, roomId) }

    fun getLatestDmSeq(slotId: AccountSlotId, conversationId: String): Long? = lockedOp("getLatestDmSeq") {
        val recent = getRecentMessages(slotId, CHANNEL_DM, conversationId, limit = 50L)
        recent.asSequence()
            .filter { it.deliveryState == DeliveryState.SENT }
            .mapNotNull { extractDmSeq(conversationId, it.messageId) }
            .maxOrNull()
    }

    suspend fun getLatestDmSeqAsync(slotId: AccountSlotId, conversationId: String): Long? =
        runDbOp("getLatestDmSeqAsync") { getLatestDmSeq(slotId, conversationId) }

    private fun encodeMeta(message: CachedMessageModel): String? {
        if (message.replyVersion == null &&
            message.replyVersions.isEmpty() &&
            message.questionId == null &&
            message.questionAt == null &&
            message.forwardedAs == null
        ) {
            return null
        }
        return TwilightJson.encodeToString(
            CachedMessageMeta.serializer(),
            CachedMessageMeta(
                replyVersion = message.replyVersion,
                replyVersions = message.replyVersions,
                questionId = message.questionId,
                questionAt = message.questionAt,
                forwardedAs = message.forwardedAs,
            ),
        )
    }

    private fun decodeMeta(raw: String?): CachedMessageMeta? {
        if (raw.isNullOrBlank()) return null
        return runCatching { TwilightJson.decodeFromString(CachedMessageMeta.serializer(), raw) }.getOrNull()
    }

    private fun encodeReactions(reactions: List<MessageReactionGroup>): String? {
        val nonEmpty = reactions.filter { it.count > 0 }
        if (nonEmpty.isEmpty()) return null
        return TwilightJson.encodeToString(nonEmpty)
    }

    private fun decodeReactions(raw: String?): List<MessageReactionGroup> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { TwilightJson.decodeFromString<List<MessageReactionGroup>>(raw) }
            .getOrDefault(emptyList())
            .filter { it.count > 0 }
    }

    private fun moe.asahinahotaru.twilight.light.storage.account.Cached_message.toCachedMessageModel(): CachedMessageModel {
        val meta = decodeMeta(meta_json)
        val isRecalled = recalled != 0L
        val isUnverified = unverified != 0L
        return CachedMessageModel(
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
            version = version.toInt(),
            editedAtMs = edited_at_ms,
            recalled = isRecalled,
            unverified = isUnverified,
            replyVersion = meta?.replyVersion,
            replyVersions = meta?.replyVersions.orEmpty(),
            questionId = meta?.questionId,
            questionAt = meta?.questionAt,
            forwardedAs = meta?.forwardedAs,
            reactions = if (isRecalled || isUnverified) emptyList() else decodeReactions(reactions_json),
        )
    }

    fun getDmConversations(slotId: AccountSlotId): List<CachedDmConversationModel> = lockedOp("getDmConversations") {
        val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
        queries.selectAllDmConversations().executeAsList().map { row ->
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

    suspend fun getDmConversationsAsync(slotId: AccountSlotId): List<CachedDmConversationModel> =
        runDbOp("getDmConversationsAsync") { getDmConversations(slotId) }

    fun upsertDmConversation(slotId: AccountSlotId, conversation: CachedDmConversationModel) =
        lockedOp("upsertDmConversation") {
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

    suspend fun upsertDmConversationAsync(slotId: AccountSlotId, conversation: CachedDmConversationModel) =
        runDbOp("upsertDmConversationAsync") { upsertDmConversation(slotId, conversation) }

    fun getDraft(slotId: AccountSlotId, channelKind: String, channelId: String): String = lockedOp("getDraft") {
        databaseManager.openAccountDatabase(slotId)
            .accountCacheQueries
            .selectDraft(channelKind, channelId)
            .executeAsOneOrNull()
            .orEmpty()
    }

    suspend fun getDraftAsync(slotId: AccountSlotId, channelKind: String, channelId: String): String =
        runDbOp("getDraftAsync") { getDraft(slotId, channelKind, channelId) }

    fun saveDraft(slotId: AccountSlotId, channelKind: String, channelId: String, content: String, nowMs: Long) =
        lockedOp("saveDraft") {
            val queries = databaseManager.openAccountDatabase(slotId).accountCacheQueries
            if (content.isBlank()) {
                queries.deleteDraft(channelKind, channelId)
            } else {
                queries.upsertDraft(channelKind, channelId, content, nowMs)
            }
        }

    suspend fun saveDraftAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        content: String,
        nowMs: Long,
    ) = runDbOp("saveDraftAsync") { saveDraft(slotId, channelKind, channelId, content, nowMs) }

    fun getReadingAnchor(slotId: AccountSlotId, channelKind: String, channelId: String): ReadingAnchorModel? =
        runCatching {
            lockedOp("getReadingAnchor") {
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
            }
        }.getOrNull()

    suspend fun getReadingAnchorAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
    ): ReadingAnchorModel? = runDbOp("getReadingAnchorAsync") { getReadingAnchor(slotId, channelKind, channelId) }

    fun saveReadingAnchor(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        anchorMessageId: String,
        anchorCreatedAtMs: Long,
        nowMs: Long,
    ) {
        try {
            lockedOp("saveReadingAnchor") {
                databaseManager.openAccountDatabase(slotId)
                    .accountCacheQueries
                    .upsertReadingAnchor(
                        channel_kind = channelKind,
                        channel_id = channelId,
                        anchor_message_id = anchorMessageId,
                        anchor_created_at_ms = anchorCreatedAtMs,
                        updated_at_ms = nowMs,
                    )
            }
        } catch (_: Exception) {
            // Best-effort reading anchor persistence
        }
    }

    suspend fun saveReadingAnchorAsync(
        slotId: AccountSlotId,
        channelKind: String,
        channelId: String,
        anchorMessageId: String,
        anchorCreatedAtMs: Long,
        nowMs: Long,
    ) = runDbOp("saveReadingAnchorAsync") {
        saveReadingAnchor(slotId, channelKind, channelId, anchorMessageId, anchorCreatedAtMs, nowMs)
    }

    fun clearReadingAnchor(slotId: AccountSlotId, channelKind: String, channelId: String) {
        try {
            lockedOp("clearReadingAnchor") {
                databaseManager.openAccountDatabase(slotId)
                    .accountCacheQueries
                    .deleteReadingAnchor(channelKind, channelId)
            }
        } catch (_: Exception) {
            // Best-effort reading anchor cleanup
        }
    }

    fun getRoleplayCustomRoles(slotId: AccountSlotId): List<String> = lockedOp("getRoleplayCustomRoles") {
        val raw = getDraft(slotId, CHANNEL_META, META_ROLEPLAY_ROLES)
        if (raw.isBlank()) return@lockedOp emptyList()
        val parsed = runCatching { TwilightJson.decodeFromString<List<String>>(raw) }.getOrNull().orEmpty()
        val sanitized = mutableListOf<String>()
        for (entry in parsed) {
            if (sanitized.size >= RoleplayProtocol.MAX_CUSTOM_ROLES) break
            val check = RoleplayProtocol.validateRoleName(entry, RoleplayProtocol.DEFAULT_ROLES + sanitized)
            if (check is RoleValidationResult.Valid) {
                sanitized += check.name
            }
        }
        sanitized
    }

    fun saveRoleplayCustomRoles(slotId: AccountSlotId, roles: List<String>, nowMs: Long = 0L) {
        val encoded = TwilightJson.encodeToString(roles.take(RoleplayProtocol.MAX_CUSTOM_ROLES))
        saveDraft(slotId, CHANNEL_META, META_ROLEPLAY_ROLES, encoded, nowMs)
    }

    fun getRoleplayActiveRole(slotId: AccountSlotId, availableRoles: List<String>): String? =
        lockedOp("getRoleplayActiveRole") {
            val raw = getDraft(slotId, CHANNEL_META, META_ROLEPLAY_ACTIVE).ifBlank { return@lockedOp null }
            if (raw in availableRoles) return@lockedOp raw
            val normalized = RoleplayProtocol.normalizeLegacyRoleName(raw)
            normalized.takeIf { it in availableRoles }
        }

    fun saveRoleplayActiveRole(slotId: AccountSlotId, activeRole: String?, nowMs: Long = 0L) {
        saveDraft(slotId, CHANNEL_META, META_ROLEPLAY_ACTIVE, activeRole.orEmpty(), nowMs)
    }

    fun getNakoClearTimestamp(slotId: AccountSlotId, scopeKey: String): Long =
        getDraft(slotId, CHANNEL_META, "$META_NAKO_CLEAR_PREFIX$scopeKey").toLongOrNull() ?: 0L

    fun saveNakoClearTimestamp(slotId: AccountSlotId, scopeKey: String, timestampMs: Long) {
        saveDraft(slotId, CHANNEL_META, "$META_NAKO_CLEAR_PREFIX$scopeKey", timestampMs.toString(), timestampMs)
    }

    fun getPinnedWatchChannels(slotId: AccountSlotId): Set<String> = lockedOp("getPinnedWatchChannels") {
        val raw = getDraft(slotId, CHANNEL_META, META_PINNED_WATCH_CHANNELS)
        if (raw.isBlank()) return@lockedOp emptySet()
        runCatching { TwilightJson.decodeFromString<List<String>>(raw) }
            .getOrNull()
            .orEmpty()
            .filter { it.startsWith("pub:") || it.startsWith("mgd:") }
            .toSet()
    }

    fun savePinnedWatchChannels(slotId: AccountSlotId, channels: Set<String>, nowMs: Long = 0L) {
        val encoded = TwilightJson.encodeToString(channels.sorted())
        saveDraft(slotId, CHANNEL_META, META_PINNED_WATCH_CHANNELS, encoded, nowMs)
    }

    suspend fun savePinnedWatchChannelsAsync(slotId: AccountSlotId, channels: Set<String>, nowMs: Long = 0L) =
        runDbOp("savePinnedWatchChannelsAsync") { savePinnedWatchChannels(slotId, channels, nowMs) }

    companion object {
        const val CHANNEL_ROOM = "ROOM"
        const val CHANNEL_MANAGED_ROOM = "MANAGED_ROOM"
        const val CHANNEL_DM = "DM"
        const val CHANNEL_NAKO_AI = "NAKO_AI"
        private const val CHANNEL_META = "META"
        private const val META_ROLEPLAY_ROLES = "roleplay_custom_roles"
        private const val META_ROLEPLAY_ACTIVE = "roleplay_active_role"
        private const val META_NAKO_CLEAR_PREFIX = "nako_clear:"
        private const val META_PINNED_WATCH_CHANNELS = "pinned_watch_channels"
        private const val SLOW_OP_WARN_MS = 150L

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
