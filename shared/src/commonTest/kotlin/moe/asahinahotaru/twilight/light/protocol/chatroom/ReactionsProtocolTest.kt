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

import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomEvent
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSocketClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReactionsProtocolTest {

    @Test
    fun optimisticToggleEnforcesSingleReactionPerUserAndFirstAppearanceOrder() {
        val initial = listOf(
            MessageReactionGroup("fire", 1, listOf(MessageReactionUser("sekai:bob", "Bob"))),
        )

        // Alice adds heart -> appended in first-appearance order
        val added = ReactionProtocol.buildOptimisticToggle(initial, "heart", "sekai:alice", "Alice")
        assertTrue(added.added)
        assertEquals(listOf("fire", "heart"), added.reactions.map { it.emoji })
        assertEquals("heart", ReactionProtocol.currentReactionOf(added.reactions, "sekai:alice"))

        // Alice switches to fire -> heart removed (count 0), fire incremented to 2
        val switched = ReactionProtocol.buildOptimisticToggle(added.reactions, "fire", "sekai:alice", "Alice")
        assertTrue(switched.added)
        assertEquals(1, switched.reactions.size)
        assertEquals("fire", switched.reactions.single().emoji)
        assertEquals(2, switched.reactions.single().count)

        // Alice taps fire again -> toggled off, Bob remains
        val removed = ReactionProtocol.buildOptimisticToggle(switched.reactions, "fire", "sekai:alice", "Alice")
        assertFalse(removed.added)
        assertEquals(1, removed.reactions.single().count)
        assertNull(ReactionProtocol.currentReactionOf(removed.reactions, "sekai:alice"))
    }

    @Test
    fun parsesPublicReactionBroadcastAckErrorAndSnapshot() {
        val broadcastRaw = """
            {"type":"room:reaction","target":1700000001000,
             "reactions":[{"emoji":"japanese_congratulations_button","count":2,
               "users":[{"id":"sekai:a","name":"Alice"},{"id":"sekai:b","name":"Bob"}]}]}
        """.trimIndent()
        val broadcast = assertIs<ChatRoomServerEvent.ReactionBroadcast>(ChatRoomProtocol.parseServerFrame(broadcastRaw))
        assertEquals(1700000001000L, broadcast.target)
        assertEquals("japanese_congratulations_button", broadcast.reactions.single().emoji)
        assertEquals(2, broadcast.reactions.single().count)

        val errRaw = """{"type":"room:reaction","requestId":"req_r1","code":"reaction_limit","error":"Limit"}"""
        val err = assertIs<ChatRoomServerEvent.ReactionResult>(ChatRoomProtocol.parseServerFrame(errRaw))
        assertEquals("req_r1", err.requestId)
        assertEquals("reaction_limit", err.code)

        val snapRaw = """
            {"type":"room:reactions","snapshot":true,"oldest":1700000000000,
             "reactions":{"1700000001000":[{"emoji":"distorted_face","count":1,"users":[{"id":"sekai:a","name":"Alice"}]}]}}
        """.trimIndent()
        val snap = assertIs<ChatRoomServerEvent.ReactionsSnapshot>(ChatRoomProtocol.parseServerFrame(snapRaw))
        assertEquals(1700000000000L, snap.oldest)
        assertEquals("distorted_face", snap.reactions[1700000001000L]?.single()?.emoji)
    }

    @Test
    fun parsesManagedRoomReactionAndRevisionFrames() {
        val reactBroadcast = """
            {"type":"message:reaction","target":42,"reactionCursor":7,
             "reactions":[{"emoji":"heart","count":1,"users":[{"id":"sekai:u1","name":"Mafuyu"}]}]}
        """.trimIndent()
        val evt = assertIs<ManagedRoomEvent.ReactionUpdated>(ManagedRoomSocketClient.parseFrame(reactBroadcast))
        assertEquals(42L, evt.target)
        assertEquals(7L, evt.reactionCursor)
        assertEquals("heart", evt.reactions.single().emoji)

        val historyWithUpdates = """
            {"type":"history","requestId":"r1","messages":[],"more":false,
             "changes":[{"seq":10,"senderId":"sekai:u1","text":"updated","timestamp":1000,"version":1,"editedAt":2000}],
             "changeCursor":5,"moreChanges":true,
             "reactionUpdates":[{"target":10,"reactions":[{"emoji":"sparkles","count":1,"users":[{"id":"sekai:u2","name":"Ena"}]}]}],
             "reactionCursor":9,"moreReactions":false}
        """.trimIndent()
        val hist = assertIs<ManagedRoomEvent.HistoryLoaded>(ManagedRoomSocketClient.parseFrame(historyWithUpdates))
        assertEquals(1, hist.changes.size)
        assertEquals(5L, hist.changeCursor)
        assertTrue(hist.moreChanges)
        assertEquals(1, hist.reactionUpdates.size)
        assertEquals(9L, hist.reactionCursor)
        assertFalse(hist.moreReactions)
    }
}
