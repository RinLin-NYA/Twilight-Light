/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.domain.sync

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomServerEvent
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.dm.DmConversation
import moe.asahinahotaru.twilight.light.protocol.dm.DmMessage
import moe.asahinahotaru.twilight.light.protocol.dm.DmMessagesResponse
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedAuthFrame
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomEvent
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomMessage
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSocketClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryCatchUpTest {

    @Test
    fun publicRoomMultiPageAfterCatchUpAndTruncatedHandling() = runTest {
        val coordinator = HistorySyncCoordinator(publicThrottleMs = 120L)
        val roomId = "general"
        coordinator.resetPublicRoom(roomId, initialCursor = 1_000L)

        // Simulate 250 missed messages across 3 pages (100 + 100 + 50), with page 1 marked truncated = true
        val pagesByAfter = mapOf(
            1_000L to ChatRoomServerEvent.HistoryPage(
                requestId = null,
                initial = true,
                direction = "after",
                messages = (1..100).map { i -> samplePublicMsg(2_000L + i) },
                hasMore = true,
                oldestTimestamp = 2_001L,
                latestTimestamp = 2_250L,
                truncated = true,
            ),
            2_100L to ChatRoomServerEvent.HistoryPage(
                requestId = "req_2",
                initial = false,
                direction = "after",
                messages = (101..200).map { i -> samplePublicMsg(2_000L + i) },
                hasMore = true,
                oldestTimestamp = 2_001L,
                latestTimestamp = 2_250L,
                truncated = false,
            ),
            2_200L to ChatRoomServerEvent.HistoryPage(
                requestId = "req_3",
                initial = false,
                direction = "after",
                messages = (201..250).map { i -> samplePublicMsg(2_000L + i) },
                hasMore = false,
                oldestTimestamp = 2_001L,
                latestTimestamp = 2_250L,
                truncated = false,
            ),
        )

        val requestedAfterCursors = mutableListOf<Long>()
        val collectedTimestamps = mutableListOf<Long>()

        fun deliverPage(page: ChatRoomServerEvent.HistoryPage) {
            collectedTimestamps += page.messages.map { it.timestamp }
            coordinator.onPublicHistoryPage(
                scope = this,
                roomId = roomId,
                event = page,
                requestNextAfter = { nextAfter ->
                    requestedAfterCursors += nextAfter
                    pagesByAfter[nextAfter]?.let { deliverPage(it) }
                    "req_$nextAfter"
                },
            )
        }

        // Initial page arrives with truncated = true; must continue forward (after) and NEVER jump backwards
        val firstOutcome = coordinator.onPublicHistoryPage(
            scope = this,
            roomId = roomId,
            event = pagesByAfter.getValue(1_000L),
            requestNextAfter = { nextAfter ->
                requestedAfterCursors += nextAfter
                pagesByAfter[nextAfter]?.let { deliverPage(it) }
                "req_$nextAfter"
            },
        )
        collectedTimestamps += pagesByAfter.getValue(1_000L).messages.map { it.timestamp }

        assertTrue(firstOutcome.continuingForward)
        assertTrue(firstOutcome.truncated)
        assertEquals(2_100L, firstOutcome.nextCursor)

        advanceUntilIdle()

        assertEquals(listOf(2_100L, 2_200L), requestedAfterCursors)
        assertEquals(250, collectedTimestamps.size)
        assertEquals(2_001L, collectedTimestamps.first())
        assertEquals(2_250L, collectedTimestamps.last())
    }

    @Test
    fun publicRoomCatchUpStopsOnStagnantCursorAndSafetyCap() = runTest {
        val coordinator = HistorySyncCoordinator(publicThrottleMs = 10L)
        val roomId = "stagnant"
        coordinator.resetPublicRoom(roomId, initialCursor = 5_000L)

        // Server erroneously returns older/equal timestamps with hasMore = true -> must stop immediately
        val stagnantPage = ChatRoomServerEvent.HistoryPage(
            requestId = null,
            initial = true,
            direction = "after",
            messages = listOf(samplePublicMsg(5_000L)),
            hasMore = true,
            oldestTimestamp = 1_000L,
            latestTimestamp = 5_000L,
            truncated = false,
        )
        var nextRequested = false
        val outcome = coordinator.onPublicHistoryPage(
            scope = this,
            roomId = roomId,
            event = stagnantPage,
            requestNextAfter = {
                nextRequested = true
                "req"
            },
        )
        advanceUntilIdle()
        assertFalse(outcome.continuingForward)
        assertFalse(nextRequested)
    }

    @Test
    fun managedRoomMultiPageAfterSeqCatchUpExceeds100Messages() = runTest {
        val coordinator = HistorySyncCoordinator(managedThrottleMs = 120L)
        val roomId = "r_managed_1"
        coordinator.resetManagedRoom(roomId, initialAfterSeq = 10L)

        // 4 pages x 50 msgs = 200 messages (seq 11..210)
        val pagesByAfterSeq = mapOf(
            10L to ((11L..60L).map { sampleManagedMsg(it) } to true),
            60L to ((61L..110L).map { sampleManagedMsg(it) } to true),
            110L to ((111L..160L).map { sampleManagedMsg(it) } to true),
            160L to ((161L..210L).map { sampleManagedMsg(it) } to false),
        )

        val requestedCursors = mutableListOf<Long>()
        val collectedSeqs = mutableListOf<Long>()

        fun deliver(afterSeq: Long) {
            val (msgs, hasMore) = pagesByAfterSeq.getValue(afterSeq)
            collectedSeqs += msgs.map { it.seq }
            coordinator.onManagedRoomHistoryPage(
                scope = this,
                roomId = roomId,
                messages = msgs,
                hasMore = hasMore,
                isForwardSync = true,
                requestNextAfterSeq = { nextSeq ->
                    requestedCursors += nextSeq
                    deliver(nextSeq)
                    true
                },
            )
        }

        deliver(10L)
        advanceUntilIdle()

        assertEquals(listOf(60L, 110L, 160L), requestedCursors)
        assertEquals(200, collectedSeqs.size)
        assertEquals(11L, collectedSeqs.first())
        assertEquals(210L, collectedSeqs.last())
    }

    @Test
    fun managedAuthFrameAndHistoryRequestIdWireFormat() {
        val withAfter = TwilightJson.encodeToString(
            ManagedAuthFrame.serializer(),
            ManagedAuthFrame(requestId = "r1", accessToken = "tok", afterSeq = 42L),
        )
        assertTrue(withAfter.contains("\"afterSeq\":42"))

        val renewalWithoutAfter = TwilightJson.encodeToString(
            ManagedAuthFrame.serializer(),
            ManagedAuthFrame(requestId = "r2", accessToken = "tok", afterSeq = null),
        )
        assertFalse(renewalWithoutAfter.contains("afterSeq"))

        val parsed = ManagedRoomSocketClient.parseFrame(
            """{"type":"history","requestId":"req_abc","more":true,"messages":[{"seq":12,"senderId":"sekai:u1","text":"hi","timestamp":1000}]}""",
        )
        val loaded = assertIs<ManagedRoomEvent.HistoryLoaded>(parsed)
        assertEquals("req_abc", loaded.requestId)
        assertTrue(loaded.hasMore)
        assertEquals(1, loaded.messages.size)
        assertEquals(12L, loaded.messages.single().seq)
    }

    @Test
    fun dmMultiPageForwardCatchUpDeliversEveryPageWithoutSkipping() = runTest {
        val coordinator = HistorySyncCoordinator(dmThrottleMs = 100L)
        val convId = "dm_123"

        // 3 pages of 50 messages each (seq 21..170)
        val pages = mapOf<Long?, DmMessagesResponse>(
            20L to DmMessagesResponse(
                conversation = DmConversation(id = convId, lastSeq = 170L),
                messages = (21L..70L).map { sampleDmMsg(it) },
                more = true,
            ),
            70L to DmMessagesResponse(
                conversation = DmConversation(id = convId, lastSeq = 170L),
                messages = (71L..120L).map { sampleDmMsg(it) },
                more = true,
            ),
            120L to DmMessagesResponse(
                conversation = DmConversation(id = convId, lastSeq = 170L),
                messages = (121L..170L).map { sampleDmMsg(it) },
                more = false,
            ),
        )

        val fetchedCursors = mutableListOf<Long?>()
        val deliveredSeqs = mutableListOf<Long>()
        var completedHighestSeq = -1L

        coordinator.syncDmForward(
            scope = this,
            conversationId = convId,
            initialAfterSeq = 20L,
            fetchPage = { after ->
                fetchedCursors += after
                pages.getValue(after)
            },
            onPageLoaded = { resp, isForward ->
                assertTrue(isForward)
                deliveredSeqs += resp.messages.map { it.seq }
            },
            onCompleted = { highest ->
                completedHighestSeq = highest
            },
        )

        advanceUntilIdle()

        assertEquals(listOf<Long?>(20L, 70L, 120L), fetchedCursors)
        assertEquals((21L..170L).toList(), deliveredSeqs)
        assertEquals(170L, completedHighestSeq)
    }

    private fun samplePublicMsg(ts: Long) = ChatRoomServerEvent.MessageReceived(
        senderName = "Kanade",
        message = "Msg @$ts",
        timestamp = ts,
        user = ChatUserProfile(id = "sekai:kanade", displayName = "Kanade", authenticated = true),
    )

    private fun sampleManagedMsg(seq: Long) = ManagedRoomMessage(
        seq = seq,
        senderId = "sekai:kanade",
        senderName = "Kanade",
        text = "Managed #$seq",
        timestamp = 1_700_000_000_000L + seq * 1000L,
    )

    private fun sampleDmMsg(seq: Long) = DmMessage(
        seq = seq,
        senderId = "sekai:kanade",
        text = "DM #$seq",
        timestamp = 1_700_000_000_000L + seq * 1000L,
    )
}
