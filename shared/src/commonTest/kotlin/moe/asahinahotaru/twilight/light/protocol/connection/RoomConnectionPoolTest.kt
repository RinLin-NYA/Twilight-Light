/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.connection

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import moe.asahinahotaru.twilight.light.auth.guest.GuestSession
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.core.platform.PlatformKind
import moe.asahinahotaru.twilight.light.protocol.chatroom.PushAttentionFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoomConnectionPoolTest {

    private val testPlatform = PlatformInfo(
        kind = PlatformKind.DESKTOP,
        displayName = "Test Desktop",
        isMobile = false,
        userAgent = "TwilightLightTest/1.0",
    )

    @Test
    fun pacerSpacesBackgroundConnectsAndRenewalsWhileAllowingActiveHighPriority() = runTest {
        var virtualNow = 10_000L
        val recordedDelays = mutableListOf<Long>()
        val pacer = PublicRoomConnectPacer(
            minIntervalMs = 5_500L,
            renewalJitterMaxMs = 15_000L,
            clockMs = { virtualNow },
            delayFn = { ms ->
                recordedDelays += ms
                virtualNow += ms
            },
        )

        // Active room initial connect proceeds immediately
        pacer.acquirePermit(roomId = "general", highPriority = true, isRenewal = false)
        assertEquals(emptyList(), recordedDelays)
        assertEquals(10_000L, virtualNow)

        // Switching quickly to another active room also proceeds immediately when not rate-limited
        virtualNow += 200L
        pacer.acquirePermit(roomId = "music", highPriority = true, isRenewal = false)
        assertEquals(emptyList(), recordedDelays)

        // Background room connect must wait >= 5,500ms after the last connect
        pacer.acquirePermit(roomId = "offtopic", highPriority = false, isRenewal = false)
        assertEquals(listOf(5_500L), recordedDelays)

        // Lease renewal (even for active room) is strictly paced >= 5,500ms
        pacer.acquirePermit(roomId = "music", highPriority = true, isRenewal = true)
        assertEquals(listOf(5_500L, 5_500L), recordedDelays)
    }

    @Test
    fun pacerRespectsRateLimitedCooldownForAllPriorities() = runTest {
        var virtualNow = 50_000L
        val recordedDelays = mutableListOf<Long>()
        val pacer = PublicRoomConnectPacer(
            minIntervalMs = 5_500L,
            clockMs = { virtualNow },
            delayFn = { ms ->
                recordedDelays += ms
                virtualNow += ms
            },
        )

        pacer.recordRateLimited(retryAfterSeconds = 12)
        pacer.acquirePermit(roomId = "general", highPriority = true, isRenewal = false)
        assertEquals(listOf(12_000L), recordedDelays)
        assertEquals(62_000L, virtualNow)
    }

    @Test
    fun hybridLruEvictionPreservesActiveAndPinnedPublicRooms() = runTest {
        val poolScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val mockHttp = HttpClient(MockEngine { respondError(HttpStatusCode.ServiceUnavailable) })
        val evicted = mutableListOf<String>()
        val pacer = PublicRoomConnectPacer(minIntervalMs = 1L, delayFn = {})

        val pool = RoomConnectionPool(
            scope = poolScope,
            platformInfo = testPlatform,
            pacer = pacer,
            initialPolicy = PoolWatchPolicy(
                pinnedChannels = setOf(RoomConnectionPool.publicKey("room-b")),
                maxBackgroundPublicRooms = 2,
                autoWatchManagedRooms = true,
            ),
            onChannelEvicted = { evicted += it },
            managedStaggerDelayMs = 0L,
        )

        fun activate(roomId: String): Boolean = pool.activatePublicRoom(
            roomId = roomId,
            httpClient = mockHttp,
            serverProfile = OfficialServerPresets.NIGHTCORD,
            isAuthenticated = true,
            guestNickname = "",
            accessTokenProvider = { "token" },
            guestSessionProvider = { GuestSession(id = "guest-1", cookieValue = "c", expiresAtMs = 0L) },
            initialAfterProvider = { null },
        )

        try {
            // Visit room-a, room-b (pinned), room-c -> pool has {a, b, c} (active=c, bg=2: a, b)
            assertFalse(activate("room-a"))
            assertFalse(activate("room-b"))
            assertFalse(activate("room-c"))
            assertEquals(setOf("room-a", "room-b", "room-c"), pool.pooledPublicRoomIds())
            assertTrue(evicted.isEmpty())

            // Returning to room-a is an instant zero-handshake reuse!
            assertTrue(activate("room-a"))
            assertEquals(setOf("room-a", "room-b", "room-c"), pool.pooledPublicRoomIds())
            assertTrue(evicted.isEmpty())

            // Visiting room-d exceeds budget (bg=3: b(pinned), c, a). Oldest unpinned is room-c!
            assertFalse(activate("room-d"))
            assertEquals(setOf("room-b", "room-a", "room-d"), pool.pooledPublicRoomIds())
            assertEquals(listOf(RoomConnectionPool.publicKey("room-c")), evicted)

            // Visiting room-e exceeds budget (bg=3: b(pinned), a, d). Oldest unpinned is room-a (b is protected!).
            assertFalse(activate("room-e"))
            assertEquals(setOf("room-b", "room-d", "room-e"), pool.pooledPublicRoomIds())
            assertEquals(
                listOf(RoomConnectionPool.publicKey("room-c"), RoomConnectionPool.publicKey("room-a")),
                evicted,
            )

            // Shrinking cap to 1 evicts room-d while keeping pinned room-b and active room-e
            pool.updatePolicy(
                PoolWatchPolicy(
                    pinnedChannels = setOf(RoomConnectionPool.publicKey("room-b")),
                    maxBackgroundPublicRooms = 1,
                    autoWatchManagedRooms = true,
                ),
            )
            assertEquals(setOf("room-b", "room-e"), pool.pooledPublicRoomIds())
            assertTrue(RoomConnectionPool.publicKey("room-d") in evicted)
        } finally {
            pool.disconnectAll()
            mockHttp.close()
            poolScope.cancel()
        }
    }

    @Test
    fun transientTransportErrorsAreClassifiedQuietly() {
        assertTrue(TransientTransportErrorClassifier.isTransient(RuntimeException("Software caused connection closed")))
        assertTrue(TransientTransportErrorClassifier.isTransient(RuntimeException("Software caused connection abort")))
        assertTrue(TransientTransportErrorClassifier.isTransient(RuntimeException("Connection reset by peer")))
        assertTrue(TransientTransportErrorClassifier.isTransient(RuntimeException("Broken pipe")))
        assertTrue(
            TransientTransportErrorClassifier.isTransient(
                IllegalStateException("WS loop failed", RuntimeException("java.net.SocketException: Socket closed")),
            ),
        )

        assertFalse(TransientTransportErrorClassifier.isTransient(RuntimeException("Invalid OAuth token")))
        assertFalse(TransientTransportErrorClassifier.isTransient(RuntimeException("Room is archived")))
    }

    @Test
    fun pushAttentionFrameSerializesToNightcordWireFormat() {
        val deviceKey = "0123456789abcdef".repeat(4)
        val encoded = TwilightJson.encodeToString(
            PushAttentionFrame.serializer(),
            PushAttentionFrame(
                requestId = "req_1",
                device = deviceKey,
                viewing = true,
            ),
        )
        assertTrue(encoded.contains("\"type\":\"push:attention\""))
        assertTrue(encoded.contains("\"device\":\"$deviceKey\""))
        assertTrue(encoded.contains("\"viewing\":true"))
    }
}
