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
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
