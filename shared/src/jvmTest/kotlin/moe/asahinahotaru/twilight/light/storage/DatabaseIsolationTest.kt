/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.storage

import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageReactionGroup
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageReactionUser
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.storage.repository.AppMetaRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.ChannelSyncCursorModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.storage.repository.DesktopWindowBounds
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DatabaseIsolationTest {

    @Test
    fun perServerPerAccountSqliteFilesStayStrictlyIsolated() {
        val tempDir = Files.createTempDirectory("twilight-light-db-test").toFile()
        val manager = DatabaseManager(JvmDatabaseDriverFactory(tempDir))
        try {
            val meta = manager.metaDatabase.appMetaQueries
            val official = OfficialServerPresets.NIGHTCORD
            meta.upsertServer(
                id = official.id,
                name = official.name,
                chat_base_url = official.chatBaseUrl,
                origin = official.origin,
                auth_issuer = official.authIssuer,
                oauth_client_id = official.oauthClientId,
                storage_base_url = official.storageBaseUrl,
                media_base_url = official.mediaBaseUrl,
                nako_base_url = official.nakoBaseUrl,
                sticker_base_url = official.stickerBaseUrl,
                is_official = 1L,
                sort_order = 0L,
                created_at_ms = 1000L,
            )
            assertEquals(1, meta.selectAllServers().executeAsList().size)

            val slotA = AccountSlotId.sekaiPass(official.id, "user-a")
            val slotB = AccountSlotId.sekaiPass(official.id, "user-b")
            val slotOtherServer = AccountSlotId.sekaiPass("self-host-1", "user-a")

            val dbA = manager.openAccountDatabase(slotA)
            dbA.accountCacheQueries.upsertMessage(
                message_id = "msg-1",
                channel_kind = "DM",
                channel_id = "dm-1",
                client_message_id = "cid-1",
                sender_id = "sekai:user-a",
                sender_name = "Kanade",
                sender_avatar_url = null,
                content = "Private DM for user A",
                attachments_json = null,
                created_at_ms = 2000L,
                delivery_state = "SENT",
                raw_json = null,
                version = 0L,
                edited_at_ms = null,
                recalled = 0L,
                unverified = 0L,
                meta_json = null,
                reactions_json = null,
            )

            val dbB = manager.openAccountDatabase(slotB)
            assertTrue(
                dbB.accountCacheQueries.selectMessagesByChannel("DM", "dm-1", 50L).executeAsList().isEmpty(),
                "Account B must never see Account A's DM messages",
            )

            val dbOther = manager.openAccountDatabase(slotOtherServer)
            assertTrue(
                dbOther.accountCacheQueries.selectMessagesByChannel("DM", "dm-1", 50L).executeAsList().isEmpty(),
                "Same subject on another server must use a separate DB file",
            )

            // Re-open Account A and confirm persistence survived hot switching.
            val dbAReopened = manager.openAccountDatabase(slotA)
            val messagesA = dbAReopened.accountCacheQueries.selectMessagesByChannel("DM", "dm-1", 50L).executeAsList()
            assertEquals(1, messagesA.size)
            assertEquals("Private DM for user A", messagesA.single().content)

            val accountsDir = tempDir.resolve("accounts")
            assertTrue(accountsDir.resolve(slotA.dbFileName).exists())
            assertTrue(accountsDir.resolve(slotB.dbFileName).exists())
            assertTrue(accountsDir.resolve(slotOtherServer.dbFileName).exists())
        } finally {
            manager.closeAll()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun m3SettingsRoleplayAndNakoAiPersistenceRemainIsolated() {
        val tempDir = Files.createTempDirectory("twilight-light-m3-db-test").toFile()
        val manager = DatabaseManager(JvmDatabaseDriverFactory(tempDir))
        try {
            val metaRepo = AppMetaRepository(manager)
            val cacheRepo = AccountCacheRepository(manager)

            // Global settings: language, UI scale override, window bounds
            assertEquals(AppLanguage.SYSTEM, metaRepo.getAppLanguage())
            metaRepo.setAppLanguage(AppLanguage.ZH_CN)
            assertEquals(AppLanguage.ZH_CN, metaRepo.getAppLanguage())

            assertNull(metaRepo.getUiScaleOverride())
            metaRepo.setUiScaleOverride(1.5f)
            assertEquals(1.5f, metaRepo.getUiScaleOverride())
            metaRepo.setUiScaleOverride(null)
            assertNull(metaRepo.getUiScaleOverride())

            val bounds = DesktopWindowBounds(widthDp = 1366, heightDp = 820, xDp = 120, yDp = 64, maximized = true)
            metaRepo.setDesktopWindowBounds(bounds)
            assertEquals(bounds, metaRepo.getDesktopWindowBounds())

            // Per-account isolated Roleplay roles & Nako AI history
            val slotA = AccountSlotId.sekaiPass(OfficialServerPresets.OFFICIAL_ID, "alice")
            val slotB = AccountSlotId.sekaiPass(OfficialServerPresets.OFFICIAL_ID, "bob")

            cacheRepo.saveRoleplayCustomRoles(slotA, listOf("宵崎奏", "朝比奈真冬"), 1000L)
            cacheRepo.saveRoleplayActiveRole(slotA, "宵崎奏", 1000L)
            assertEquals(listOf("宵崎奏", "朝比奈真冬"), cacheRepo.getRoleplayCustomRoles(slotA))
            assertEquals(
                "宵崎奏",
                cacheRepo.getRoleplayActiveRole(slotA, RoleplayProtocol.DEFAULT_ROLES + listOf("宵崎奏", "朝比奈真冬")),
            )
            assertTrue(cacheRepo.getRoleplayCustomRoles(slotB).isEmpty())
            assertNull(cacheRepo.getRoleplayActiveRole(slotB, RoleplayProtocol.DEFAULT_ROLES))

            cacheRepo.saveNakoClearTimestamp(slotA, "room:nightcord-main", 5000L)
            assertEquals(5000L, cacheRepo.getNakoClearTimestamp(slotA, "room:nightcord-main"))
            assertEquals(0L, cacheRepo.getNakoClearTimestamp(slotB, "room:nightcord-main"))

            cacheRepo.upsertMessage(
                slotA,
                CachedMessageModel(
                    messageId = AccountCacheRepository.nakoMessageId("nako", 1000L, "u"),
                    channelKind = AccountCacheRepository.CHANNEL_NAKO_AI,
                    channelId = "nako",
                    clientMessageId = null,
                    senderId = "sekai:alice",
                    senderName = "Alice",
                    senderAvatarUrl = null,
                    content = "你好 Nako",
                    createdAtMs = 1000L,
                ),
            )
            assertEquals(1, cacheRepo.getRecentMessages(slotA, AccountCacheRepository.CHANNEL_NAKO_AI, "nako").size)
            assertTrue(cacheRepo.getRecentMessages(slotB, AccountCacheRepository.CHANNEL_NAKO_AI, "nako").isEmpty())

            cacheRepo.clearChannelMessages(slotA, AccountCacheRepository.CHANNEL_NAKO_AI, "nako")
            assertTrue(cacheRepo.getRecentMessages(slotA, AccountCacheRepository.CHANNEL_NAKO_AI, "nako").isEmpty())
        } finally {
            manager.closeAll()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun cachePaginationDeduplicationAndPendingReconciliation() {
        val tempDir = Files.createTempDirectory("twilight-light-cache-paging-test").toFile()
        val manager = DatabaseManager(JvmDatabaseDriverFactory(tempDir))
        try {
            val cacheRepo = AccountCacheRepository(manager)
            val slot = AccountSlotId.sekaiPass(OfficialServerPresets.OFFICIAL_ID, "kanade")
            val roomId = "nightcord-default"

            // 1. Batch-insert 230 messages, then re-insert overlapping 100 messages -> count must stay 230
            val batch = (1..230).map { idx ->
                val ts = 1_700_000_000_000L + idx * 1000L
                CachedMessageModel(
                    messageId = AccountCacheRepository.roomMessageId(roomId, ts),
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    clientMessageId = null,
                    senderId = "sekai:kanade",
                    senderName = "Kanade",
                    senderAvatarUrl = null,
                    content = "Message #$idx",
                    createdAtMs = ts,
                    deliveryState = DeliveryState.SENT,
                )
            }
            cacheRepo.upsertMessages(slot, batch)
            assertEquals(230L, cacheRepo.countAllMessages(slot))

            cacheRepo.upsertMessages(slot, batch.takeLast(100))
            assertEquals(230L, cacheRepo.countAllMessages(slot))

            // 2. Latest SENT timestamp ignores newer PENDING rows
            val pendingRoomId = AccountCacheRepository.pendingMessageId("cid_room_1")
            cacheRepo.upsertMessage(
                slot,
                CachedMessageModel(
                    messageId = pendingRoomId,
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    clientMessageId = "cid_room_1",
                    senderId = "sekai:kanade",
                    senderName = "Kanade",
                    senderAvatarUrl = null,
                    content = "Optimistic message",
                    createdAtMs = 1_700_000_250_000L,
                    deliveryState = DeliveryState.PENDING,
                ),
            )
            assertEquals(1_700_000_230_000L, cacheRepo.getLatestSentTimestamp(slot, AccountCacheRepository.CHANNEL_ROOM, roomId))

            // 3. Reconciling confirmed server message deletes the PENDING row from SQLite (zero duplicates)
            val confirmedRoomMsg = CachedMessageModel(
                messageId = AccountCacheRepository.roomMessageId(roomId, 1_700_000_251_000L),
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = roomId,
                clientMessageId = null,
                senderId = "sekai:kanade",
                senderName = "Kanade",
                senderAvatarUrl = null,
                content = "Optimistic message",
                createdAtMs = 1_700_000_251_000L,
                deliveryState = DeliveryState.SENT,
            )
            val removedRoomPending = cacheRepo.reconcilePendingMessages(
                slot,
                AccountCacheRepository.CHANNEL_ROOM,
                roomId,
                listOf(confirmedRoomMsg),
            )
            assertEquals(setOf(pendingRoomId), removedRoomPending)
            cacheRepo.upsertMessage(slot, confirmedRoomMsg)
            assertEquals(231L, cacheRepo.countAllMessages(slot))

            // 4. Local-first pagination walks through all 231 messages in 100 + 100 + 31 pages
            val page1 = cacheRepo.getRecentMessages(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, limit = 100L)
            assertEquals(100, page1.size)
            assertTrue(cacheRepo.hasMessagesBefore(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, page1.first().createdAtMs))

            val page2 = cacheRepo.getMessagesBefore(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, page1.first().createdAtMs, limit = 100L)
            assertEquals(100, page2.size)
            assertTrue(cacheRepo.hasMessagesBefore(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, page2.first().createdAtMs))

            val page3 = cacheRepo.getMessagesBefore(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, page2.first().createdAtMs, limit = 100L)
            assertEquals(31, page3.size)
            assertFalse(cacheRepo.hasMessagesBefore(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, page3.first().createdAtMs))

            // 5. DM clientMessageId pending reconciliation & seq extraction
            val convId = "dm_conv_1"
            val pendingDmId = AccountCacheRepository.pendingMessageId("cid_dm_42")
            cacheRepo.upsertMessage(
                slot,
                CachedMessageModel(
                    messageId = pendingDmId,
                    channelKind = AccountCacheRepository.CHANNEL_DM,
                    channelId = convId,
                    clientMessageId = "cid_dm_42",
                    senderId = "sekai:kanade",
                    senderName = "Kanade",
                    senderAvatarUrl = null,
                    content = "Hello DM",
                    createdAtMs = 1_700_000_300_000L,
                    deliveryState = DeliveryState.PENDING,
                ),
            )
            val confirmedDm = CachedMessageModel(
                messageId = AccountCacheRepository.dmMessageId(convId, 42L),
                channelKind = AccountCacheRepository.CHANNEL_DM,
                channelId = convId,
                clientMessageId = "cid_dm_42",
                senderId = "sekai:kanade",
                senderName = "Kanade",
                senderAvatarUrl = null,
                content = "Hello DM",
                createdAtMs = 1_700_000_301_000L,
                deliveryState = DeliveryState.SENT,
            )
            val removedDmPending = cacheRepo.reconcilePendingMessages(
                slot,
                AccountCacheRepository.CHANNEL_DM,
                convId,
                listOf(confirmedDm),
            )
            assertEquals(setOf(pendingDmId), removedDmPending)

            // 6. Persistent reading anchor & full chronological export query
            cacheRepo.saveReadingAnchor(
                slotId = slot,
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = roomId,
                anchorMessageId = page2.last().messageId,
                anchorCreatedAtMs = page2.last().createdAtMs,
                nowMs = 1_700_000_500_000L,
            )
            val savedAnchor = cacheRepo.getReadingAnchor(slot, AccountCacheRepository.CHANNEL_ROOM, roomId)
            assertEquals(page2.last().messageId, savedAnchor?.anchorMessageId)
            assertEquals(231, cacheRepo.getAllMessagesByChannelAsc(slot, AccountCacheRepository.CHANNEL_ROOM, roomId).size)
            cacheRepo.clearReadingAnchor(slot, AccountCacheRepository.CHANNEL_ROOM, roomId)
            assertEquals(null, cacheRepo.getReadingAnchor(slot, AccountCacheRepository.CHANNEL_ROOM, roomId))
            cacheRepo.upsertMessages(slot, listOf(confirmedDm))

            val dmRows = cacheRepo.getRecentMessages(slot, AccountCacheRepository.CHANNEL_DM, convId)
            assertEquals(1, dmRows.size)
            assertEquals(42L, AccountCacheRepository.extractDmSeq(convId, dmRows.single().messageId))
            assertEquals(17L, AccountCacheRepository.extractManagedSeq("r_abc", AccountCacheRepository.managedMessageId("r_abc", 17L)))
        } finally {
            manager.closeAll()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun v3RevisionsReactionsCursorsAndUnreadInsertionSafety() {
        val tempDir = Files.createTempDirectory("twilight-light-v3-db-test").toFile()
        val manager = DatabaseManager(JvmDatabaseDriverFactory(tempDir))
        try {
            val cacheRepo = AccountCacheRepository(manager)
            val slot = AccountSlotId.sekaiPass(OfficialServerPresets.OFFICIAL_ID, "mafuyu")
            val roomId = "nightcord-v3"
            val msgId = AccountCacheRepository.roomMessageId(roomId, 1_700_000_001_000L)

            // Initial insert counts as newlyInsertedIds
            val original = CachedMessageModel(
                messageId = msgId,
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = roomId,
                clientMessageId = null,
                senderId = "sekai:mafuyu",
                senderName = "Mafuyu",
                senderAvatarUrl = null,
                content = "Original text",
                createdAtMs = 1_700_000_001_000L,
                version = 0,
                replyVersion = 0,
            )
            val firstRes = cacheRepo.reconcileAndUpsertMessagesWithResult(
                slot, AccountCacheRepository.CHANNEL_ROOM, roomId, listOf(original),
            )
            assertEquals(setOf(msgId), firstRes.newlyInsertedIds)

            // Edit on existing message does NOT count as newlyInsertedIds
            val edited = original.copy(
                content = "Edited text",
                version = 1,
                editedAtMs = 1_700_000_010_000L,
                reactions = listOf(
                    MessageReactionGroup("heart", 1, listOf(MessageReactionUser("sekai:ena", "Ena"))),
                ),
            )
            val editRes = cacheRepo.reconcileAndUpsertMessagesWithResult(
                slot, AccountCacheRepository.CHANNEL_ROOM, roomId, listOf(edited),
            )
            assertTrue(editRes.newlyInsertedIds.isEmpty())
            val afterEdit = cacheRepo.getMessageById(slot, msgId)!!
            assertEquals("Edited text", afterEdit.content)
            assertEquals(1, afterEdit.version)
            assertEquals(1, afterEdit.reactions.size)

            // Stale v0 copy MUST NOT overwrite v1 edit
            val staleRes = cacheRepo.reconcileAndUpsertMessagesWithResult(
                slot, AccountCacheRepository.CHANNEL_ROOM, roomId, listOf(original),
            )
            assertTrue(staleRes.newlyInsertedIds.isEmpty())
            val afterStale = cacheRepo.getMessageById(slot, msgId)!!
            assertEquals("Edited text", afterStale.content)
            assertEquals(1, afterStale.version)
            assertEquals(1, afterStale.reactions.size)

            // Recall clears content and reactions irreversibly
            val recalled = edited.copy(content = "", version = 2, recalled = true)
            cacheRepo.applyMessageRevisions(slot, listOf(recalled))
            val afterRecall = cacheRepo.getMessageById(slot, msgId)!!
            assertTrue(afterRecall.recalled)
            assertEquals("", afterRecall.content)
            assertTrue(afterRecall.reactions.isEmpty())

            // Even higher version edit cannot undo recall
            cacheRepo.upsertMessage(slot, edited.copy(version = 5))
            assertTrue(cacheRepo.getMessageById(slot, msgId)!!.recalled)

            // Channel sync cursor persistence
            val cursor = ChannelSyncCursorModel(
                channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                channelId = "r_sync",
                changeCursor = 12L,
                reactionCursor = 34L,
                changeFloorTs = 1_700_000_000_000L,
                verifiedAtMs = 1_700_000_050_000L,
            )
            cacheRepo.saveChannelSyncCursor(slot, cursor)
            assertEquals(cursor, cacheRepo.getChannelSyncCursor(slot, AccountCacheRepository.CHANNEL_MANAGED_ROOM, "r_sync"))
        } finally {
            manager.closeAll()
            tempDir.deleteRecursively()
        }
    }
}
