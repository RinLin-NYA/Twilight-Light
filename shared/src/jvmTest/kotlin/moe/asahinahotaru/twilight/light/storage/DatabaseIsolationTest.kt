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
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.storage.repository.AppMetaRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.DesktopWindowBounds
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
