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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DatabaseConcurrencyTest {

    @Test
    fun concurrentWritesAndRapidRoomSwitchingProduceZeroSqliteExceptions() = runBlocking {
        val tempDir = Files.createTempDirectory("twilight-db-concurrency-test").toFile()
        val manager = DatabaseManager(JvmDatabaseDriverFactory(tempDir))
        val repo = AccountCacheRepository(manager)
        val slot = AccountSlotId.sekaiPass(OfficialServerPresets.OFFICIAL_ID, "stress-user")
        val rooms = listOf("room-1", "room-2", "room-3", "room-4")

        try {
            // 1. Stress test: 8 concurrent writers + 8 concurrent rapid room switchers/readers
            val writerJobs = (0 until 8).map { worker ->
                async(Dispatchers.Default) {
                    val roomId = rooms[worker % rooms.size]
                    for (batchIdx in 0 until 15) {
                        val baseTs = 1_700_000_000_000L + worker * 10_000L + batchIdx * 100L
                        val clientId = "cid_${worker}_$batchIdx"
                        val pending = CachedMessageModel(
                            messageId = AccountCacheRepository.pendingMessageId(clientId),
                            channelKind = AccountCacheRepository.CHANNEL_ROOM,
                            channelId = roomId,
                            clientMessageId = clientId,
                            senderId = "sekai:stress-user",
                            senderName = "StressUser",
                            senderAvatarUrl = null,
                            content = "Worker $worker batch $batchIdx",
                            createdAtMs = baseTs,
                            deliveryState = DeliveryState.PENDING,
                        )
                        repo.upsertMessageAsync(slot, pending)

                        val confirmed = (0 until 4).map { offset ->
                            val ts = baseTs + offset + 1L
                            CachedMessageModel(
                                messageId = AccountCacheRepository.roomMessageId(roomId, ts),
                                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                                channelId = roomId,
                                clientMessageId = if (offset == 0) clientId else null,
                                senderId = "sekai:stress-user",
                                senderName = "StressUser",
                                senderAvatarUrl = null,
                                content = if (offset == 0) pending.content else "Msg $worker-$batchIdx-$offset",
                                createdAtMs = ts,
                                deliveryState = DeliveryState.SENT,
                            )
                        }
                        val reconciled = repo.reconcileAndUpsertMessagesAsync(
                            slotId = slot,
                            channelKind = AccountCacheRepository.CHANNEL_ROOM,
                            channelId = roomId,
                            confirmedMessages = confirmed,
                        )
                        assertTrue(pending.messageId in reconciled, "Pending row must be reconciled atomically")
                    }
                }
            }

            val readerSwitchJobs = (0 until 8).map { reader ->
                async(Dispatchers.IO) {
                    for (step in 0 until 40) {
                        val roomId = rooms[(reader + step) % rooms.size]
                        repo.saveDraftAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, "draft-$reader-$step", 1_700_000_000_000L + step)
                        val recent = repo.getRecentMessagesAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, limit = 50L)
                        recent.firstOrNull()?.let { oldest ->
                            repo.hasMessagesBeforeAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, oldest.createdAtMs)
                            repo.getMessagesBeforeAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, oldest.createdAtMs, limit = 25L)
                        }
                        repo.getDraftAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId)
                        repo.saveReadingAnchorAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, "anchor-$step", 1_700_000_000_000L + step, 1_700_000_000_000L + step)
                        repo.getReadingAnchorAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId)
                    }
                }
            }

            (writerJobs + readerSwitchJobs).awaitAll()

            // 8 workers * 15 batches * 4 confirmed messages = 480 confirmed messages, 0 lingering pending rows
            val totalCount = repo.countAllMessagesAsync(slot)
            assertEquals(480L, totalCount, "All 480 confirmed messages must persist with zero pending leaks")
            for (roomId in rooms) {
                val roomMsgs = repo.getAllMessagesByChannelAscAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId)
                assertEquals(120, roomMsgs.size, "Each of 4 rooms should have 120 confirmed messages")
                assertTrue(roomMsgs.all { it.deliveryState == DeliveryState.SENT })
            }
        } finally {
            manager.closeAll()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun rapidAccountDatabaseOpenCloseSwitchingIsThreadSafe() = runBlocking {
        val tempDir = Files.createTempDirectory("twilight-db-slot-switch-test").toFile()
        val manager = DatabaseManager(JvmDatabaseDriverFactory(tempDir))
        val repo = AccountCacheRepository(manager)
        val slotA = AccountSlotId.sekaiPass(OfficialServerPresets.OFFICIAL_ID, "alice")
        val slotB = AccountSlotId.sekaiPass(OfficialServerPresets.OFFICIAL_ID, "bob")

        try {
            val jobs = (0 until 6).map { idx ->
                async(Dispatchers.Default) {
                    val slot = if (idx % 2 == 0) slotA else slotB
                    for (i in 0 until 20) {
                        val ts = 1_700_100_000_000L + idx * 100L + i
                        repo.upsertMessageAsync(
                            slot,
                            CachedMessageModel(
                                messageId = "room_general_${idx}_$i",
                                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                                channelId = "general",
                                clientMessageId = null,
                                senderId = slot.accountKey,
                                senderName = "User$idx",
                                senderAvatarUrl = null,
                                content = "Hello $idx-$i",
                                createdAtMs = ts,
                            ),
                        )
                        repo.getRecentMessagesAsync(slot, AccountCacheRepository.CHANNEL_ROOM, "general")
                    }
                }
            }
            jobs.awaitAll()

            assertEquals(60L, repo.countAllMessagesAsync(slotA))
            assertEquals(60L, repo.countAllMessagesAsync(slotB))
        } finally {
            manager.closeAll()
            tempDir.deleteRecursively()
        }
    }
}
