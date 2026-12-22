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

import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MessageRevisionPolicyTest {

    @Test
    fun layoutExtractsPrefixImmutableLocksAndEditableParts() {
        val text = "[角色:宵崎奏]<\$SEKAI:Reply::1700000001> Hello [knd_hi] world <\$SEKAI:Image:name=pic.png:uuid-1>"
        val layout = MessageRevisionPolicy.layout(text)
        assertEquals("[角色:宵崎奏]", layout.prefix)
        assertFalse(layout.isAi)
        assertEquals(3, layout.locks.size)
        assertEquals("reply", layout.locks[0].type)
        assertEquals("1700000001", layout.locks[0].id)
        assertEquals("sticker", layout.locks[1].type)
        assertEquals("image", layout.locks[2].type)
        assertEquals("pic.png", layout.locks[2].name)
        assertEquals(4, layout.parts.size)
        assertEquals("", layout.parts[0])
        assertEquals(" Hello ", layout.parts[1])
        assertEquals(" world ", layout.parts[2])
        assertEquals("", layout.parts[3])
    }

    @Test
    fun validateEditEnforcesLocksLengthMentionsClearAndAi() {
        val original = "<\$SEKAI:Reply::100> Hi @Alice!"
        val layout = MessageRevisionPolicy.layout(original)
        assertEquals(2, layout.parts.size)

        // Valid edit keeping existing mention
        val ok = MessageRevisionPolicy.validateEdit(original, listOf("", " Hello @Alice!"))
        val valid = assertIs<EditValidationResult.Valid>(ok)
        assertEquals("<\$SEKAI:Reply::100> Hello @Alice!", valid.text)

        // Adding new @mention is blocked
        val newMention = MessageRevisionPolicy.validateEdit(original, listOf("", " Hello @Alice and @Bob"))
        assertEquals(EditValidationResult.Invalid("new_mention"), newMention)

        // Empty message blocked
        val empty = MessageRevisionPolicy.validateEdit(original, listOf("", "   "))
        assertEquals(EditValidationResult.Invalid("empty_message"), empty)

        // Over 256 UTF-16 code units blocked
        val tooLong = MessageRevisionPolicy.validateEdit(original, listOf("", "a".repeat(260)))
        assertEquals(EditValidationResult.Invalid("message_too_long"), tooLong)

        // Injecting locked token in editable part is rejected
        val injectedLock = MessageRevisionPolicy.validateEdit(original, listOf("", " hi [knd_hi]"))
        assertEquals(EditValidationResult.Invalid("invalid_parts"), injectedLock)

        // Converting message into /clear is rejected
        val clearCmd = MessageRevisionPolicy.validateEdit("hello", listOf("/clear"))
        assertEquals(EditValidationResult.Invalid("invalid_parts"), clearCmd)

        // AI message is not editable
        val aiEdit = MessageRevisionPolicy.validateEdit("@Nako tell me a joke", listOf("hello"))
        assertEquals(EditValidationResult.Invalid("not_editable"), aiEdit)

        // Plain DM allows @mentions and /clear
        val dmOk = MessageRevisionPolicy.validateEdit("hello", listOf("hi @Bob /clear"), plain = true)
        assertIs<EditValidationResult.Valid>(dmOk)
    }

    @Test
    fun timeWindowEditLimitAndRecallPermissions() {
        val baseTime = 1_700_000_000_000L
        val msg = CachedMessageModel(
            messageId = "room_test_$baseTime",
            channelKind = "ROOM",
            channelId = "test",
            clientMessageId = null,
            senderId = "sekai:u1",
            senderName = "Kanade",
            senderAvatarUrl = null,
            content = "Hello world",
            createdAtMs = baseTime,
            deliveryState = DeliveryState.SENT,
            version = 0,
        )

        assertTrue(MessageRevisionPolicy.canEdit(msg, "sekai:u1", baseTime + 60_000L))
        assertFalse(MessageRevisionPolicy.canEdit(msg, "sekai:u2", baseTime + 60_000L))
        assertFalse(MessageRevisionPolicy.canEdit(msg, "sekai:u1", baseTime + MessageRevisionPolicy.EDIT_MS))
        assertFalse(MessageRevisionPolicy.canEdit(msg.copy(version = MessageRevisionPolicy.EDIT_LIMIT), "sekai:u1", baseTime + 1000L))
        assertFalse(MessageRevisionPolicy.canEdit(msg.copy(questionId = baseTime), "sekai:u1", baseTime + 1000L))

        assertTrue(MessageRevisionPolicy.canRecall(msg, "sekai:u1", baseTime + 4 * 60_000L))
        assertFalse(MessageRevisionPolicy.canRecall(msg, "sekai:u1", baseTime + MessageRevisionPolicy.RECALL_MS))
        // AI question/answer pair recall uses questionAt
        val aiAnswer = msg.copy(content = "[Nako] Hi!", questionId = baseTime - 4 * 60_000L, questionAt = baseTime - 4 * 60_000L)
        assertTrue(MessageRevisionPolicy.canRecall(aiAnswer, "sekai:u1", baseTime + 30_000L))
        assertFalse(MessageRevisionPolicy.canRecall(aiAnswer, "sekai:u1", baseTime + 90_000L))
    }

    @Test
    fun monotonicIsNewerProtectsRecalledAndUnverified() {
        val base = CachedMessageModel(
            messageId = "m1",
            channelKind = "ROOM",
            channelId = "r",
            clientMessageId = null,
            senderId = "sekai:u1",
            senderName = "Kanade",
            senderAvatarUrl = null,
            content = "v0",
            createdAtMs = 1000L,
            version = 0,
        )
        val v1 = base.copy(content = "v1", version = 1)
        val v2 = base.copy(content = "v2", version = 2)
        val recalled = base.copy(content = "", version = 3, recalled = true)
        val unverified = base.copy(unverified = true)

        assertTrue(MessageRevisionPolicy.isNewer(null, base))
        assertTrue(MessageRevisionPolicy.isNewer(base, v1))
        assertFalse(MessageRevisionPolicy.isNewer(v2, v1))
        assertTrue(MessageRevisionPolicy.isNewer(v2, recalled))
        assertFalse(MessageRevisionPolicy.isNewer(recalled, v2.copy(version = 99)))
        assertTrue(MessageRevisionPolicy.isNewer(v1, unverified))
        assertFalse(MessageRevisionPolicy.isNewer(unverified, v2))
        assertTrue(MessageRevisionPolicy.isNewer(unverified, recalled))
    }

    @Test
    fun parsesPublicRevisionEventsAndRoomChanges() {
        val changesRaw = """
            {"type":"room:changes","verifiedAt":1700001000000,"oldest":1700000000000,"floor":1699999000000,
             "changes":[{"timestamp":1700000005000,"message":"edited text","name":"Kanade","version":2,"editedAt":1700000500000}]}
        """.trimIndent()
        val changesEvt = assertIs<ChatRoomServerEvent.RoomChanges>(ChatRoomProtocol.parseServerFrame(changesRaw))
        assertEquals(1699999000000L, changesEvt.floor)
        assertEquals(1, changesEvt.changes.size)
        assertEquals(2, changesEvt.changes.first().version)
        assertEquals("edited text", changesEvt.changes.first().message)

        val errRaw = """{"type":"room:revision","requestId":"req_123","code":"version_conflict","error":"Version conflict"}"""
        val errEvt = assertIs<ChatRoomServerEvent.RevisionResult>(ChatRoomProtocol.parseServerFrame(errRaw))
        assertEquals("req_123", errEvt.requestId)
        assertEquals("version_conflict", errEvt.code)
    }
}
