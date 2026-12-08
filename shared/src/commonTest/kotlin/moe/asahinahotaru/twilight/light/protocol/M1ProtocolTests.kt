/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import moe.asahinahotaru.twilight.light.auth.guest.GUEST_COOKIE_NAME
import moe.asahinahotaru.twilight.light.auth.guest.GuestAuthService
import moe.asahinahotaru.twilight.light.auth.storage.SecureSecretStore
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.core.network.HttpClientFactory
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.core.platform.PlatformKind
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomServerEvent
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomPresenceState
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomsClient
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerCatalogClient
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private class InMemorySecretStore : SecureSecretStore {
    private val map = mutableMapOf<String, String>()
    override suspend fun get(key: String): String? = map[key]
    override suspend fun put(key: String, value: String) {
        map[key] = value
    }

    override suspend fun remove(key: String) {
        map.remove(key)
    }
}

class M1ProtocolTests {

    @Test
    fun parsesChatRoomServerFrames() {
        val msg = ChatRoomProtocol.parseServerFrame(
            """{"name":"Mafuyu","message":"Hello","timestamp":1719849600123,"user":{"id":"guest:1","displayName":"Mafuyu","authenticated":false,"isMobile":true}}""",
        )
        val received = assertIs<ChatRoomServerEvent.MessageReceived>(msg)
        assertEquals("Mafuyu", received.senderName)
        assertEquals("Hello", received.message)
        assertEquals(1719849600123L, received.timestamp)
        assertTrue(received.user.isMobile)

        val members = ChatRoomProtocol.parseServerFrame(
            """{"type":"room:members","users":[{"id":"guest:1","displayName":"Mafuyu","online":true}]}""",
        )
        val snapshot = assertIs<ChatRoomServerEvent.MembersSnapshot>(members)
        assertEquals(1, snapshot.users.size)

        val ready = ChatRoomProtocol.parseServerFrame(
            """{"ready":true,"user":{"id":"guest:1","displayName":"Mafuyu"},"authExpiresAt":0,"guestExpiresAt":99999}""",
        )
        assertIs<ChatRoomServerEvent.Ready>(ready)

        val err = ChatRoomProtocol.parseServerFrame(
            """{"error":"Too fast","code":"rate_limited","retryAfter":5}""",
        )
        val serverErr = assertIs<ChatRoomServerEvent.ServerError>(err)
        assertEquals("rate_limited", serverErr.code)
        assertEquals(5, serverErr.retryAfterSeconds)
    }

    @Test
    fun validatesUtf16MessageLimitsAndClientIds() {
        assertTrue(ChatRoomProtocol.isValidMessage("a".repeat(256)))
        assertFalse(ChatRoomProtocol.isValidMessage("a".repeat(257)))
        assertFalse(ChatRoomProtocol.isValidMessage("   "))

        val id = ChatRoomProtocol.generateClientMessageId(1700000000000L)
        assertTrue(ChatRoomProtocol.isValidClientMessageId(id))

        val nickRegex = Regex("^Twilight#[A-Z0-9]{6}$")
        val nick1 = ChatRoomProtocol.generateDefaultGuestNickname(Random(1))
        val nick2 = ChatRoomProtocol.generateDefaultGuestNickname(Random(2))
        assertTrue(nickRegex.matches(nick1), "Expected Twilight#ABCDEF format, got $nick1")
        assertTrue(nickRegex.matches(nick2), "Expected Twilight#ABCDEF format, got $nick2")
        assertTrue(nick1 != nick2)
    }

    @Test
    fun tracksOnlineAndOfflinePresenceAccurately() {
        val self = ChatUserProfile(id = "guest:self", displayName = "Twilight#AB12CD", authenticated = false)
        val alice = ChatUserProfile(id = "sekai:alice", displayName = "Alice", authenticated = true)
        val bob = ChatUserProfile(id = "guest:bob", displayName = "Bob", authenticated = false)
        val carol = ChatUserProfile(id = "sekai:carol", displayName = "Carol", authenticated = true)
        val dave = ChatUserProfile(id = "sekai:dave", displayName = "Dave", authenticated = true)

        var presence = RoomPresenceState()
            .onSessionEstablished(self, "online")
            .onMemberJoined("Alice", alice)
            .onMemberJoined("Bob", bob)
            .onMembersSnapshot(listOf(alice, carol, dave))

        assertEquals(listOf("sekai:alice", "guest:bob", "guest:self"), presence.onlineMembers.map { it.id })
        assertTrue(presence.onlineMembers.all { it.online })
        assertEquals(listOf("sekai:carol", "sekai:dave"), presence.offlineMembers.map { it.id })
        assertTrue(presence.offlineMembers.none { it.online })

        // Authenticated member disconnects -> moves from online to offline
        presence = presence.onMemberLeft("Alice", alice)
        assertEquals(listOf("guest:bob", "guest:self"), presence.onlineMembers.map { it.id })
        assertEquals(listOf("sekai:alice", "sekai:carol", "sekai:dave"), presence.offlineMembers.map { it.id })

        // Guest disconnects -> removed completely, never shown in offline list
        presence = presence.onMemberLeft("Bob", bob)
        assertEquals(listOf("guest:self"), presence.onlineMembers.map { it.id })
        assertEquals(listOf("sekai:alice", "sekai:carol", "sekai:dave"), presence.offlineMembers.map { it.id })
    }

    @Test
    fun acquiresAndCachesGuestCookieSession() = runTest {
        var requestCount = 0
        val now = 1_700_000_000_000L
        val futureExpires = now + 180L * 86_400_000L
        val mockEngine = MockEngine { request ->
            requestCount++
            assertEquals("https://nightcord.de5.net", request.headers[HttpHeaders.Origin])
            respond(
                content = """{"id":"guest:abc-123","expiresAt":$futureExpires}""",
                status = HttpStatusCode.OK,
                headers = headersOf(
                    HttpHeaders.ContentType to listOf("application/json"),
                    HttpHeaders.SetCookie to listOf(
                        "$GUEST_COOKIE_NAME=v1.k1.abc.1.2.sig; Path=/; HttpOnly; Secure; SameSite=Lax",
                    ),
                ),
            )
        }

        val store = InMemorySecretStore()
        val service = GuestAuthService(store, nowProvider = { now })
        val platform = PlatformInfo(PlatformKind.DESKTOP, "Test", false, "TwilightLight/1.0")
        val client = HttpClientFactory.create(OfficialServerPresets.NIGHTCORD, platform, mockEngine)

        val first = service.ensureGuestSession(OfficialServerPresets.NIGHTCORD, client)
        assertEquals("guest:abc-123", first.id)
        assertEquals("v1.k1.abc.1.2.sig", first.cookieValue)
        assertEquals(1, requestCount)

        // Second call within valid renewal window must reuse cached secret without hitting network.
        val second = service.ensureGuestSession(OfficialServerPresets.NIGHTCORD, client)
        assertEquals(first, second)
        assertEquals(1, requestCount)
        client.close()
    }

    @Test
    fun parsesOfficialRoomsAndStickerCatalog() = runTest {
        val mockEngine = MockEngine { request ->
            when {
                request.url.encodedPath.endsWith("/api/rooms/config") -> respond(
                    content = """{"mode":"on","create":true,"discovery":true,"official":[{"id":"nightcord-default","name":"作业","description":"Official"}]}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
                request.url.encodedPath.endsWith("/autocomplete.json") -> respond(
                    content = """{"kanade":{"困了":"kunle"}}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }
        val platform = PlatformInfo(PlatformKind.DESKTOP, "Test", false, "TwilightLight/1.0")
        val client = HttpClientFactory.create(OfficialServerPresets.NIGHTCORD, platform, mockEngine)

        val config = OfficialRoomsClient().fetchConfig(OfficialServerPresets.NIGHTCORD, client)
        assertEquals(1, config.official.size)
        assertEquals("nightcord-default", config.official.first().id)

        val stickers = StickerCatalogClient().fetchCatalog(OfficialServerPresets.NIGHTCORD, client)
        assertEquals(1, stickers.size)
        assertEquals("kanade_困了", stickers.first().code)
        assertTrue(stickers.first().searchKey.contains("kunle"))
        client.close()
    }
}
