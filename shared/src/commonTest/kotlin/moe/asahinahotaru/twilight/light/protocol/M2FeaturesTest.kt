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
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthBrowserResult
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthException
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthPlatformLauncher
import moe.asahinahotaru.twilight.light.auth.oauth.SekaiPassOAuthService
import moe.asahinahotaru.twilight.light.auth.storage.SecureSecretStore
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.core.crypto.EncodingUtils
import moe.asahinahotaru.twilight.light.core.network.HttpClientFactory
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.core.platform.PlatformKind
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomServerEvent
import moe.asahinahotaru.twilight.light.protocol.dm.SocialAndDmClient
import moe.asahinahotaru.twilight.light.protocol.dm.UserInboxEvent
import moe.asahinahotaru.twilight.light.protocol.dm.UserInboxSocketClient
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomEvent
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSocketClient
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomsClient
import moe.asahinahotaru.twilight.light.protocol.storage.StorageV2Client
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiMessageParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private class FakeOAuthSecretStore : SecureSecretStore {
    private val map = mutableMapOf<String, String>()
    override suspend fun get(key: String): String? = map[key]
    override suspend fun put(key: String, value: String) {
        map[key] = value
    }

    override suspend fun remove(key: String) {
        map.remove(key)
    }
}

class M2FeaturesTest {

    @Test
    fun officialServerBindsProvidedOAuthClientId() {
        assertEquals("app_LEwuTy3zbopjB7usmd6fQCT0", OfficialServerPresets.NIGHTCORD.oauthClientId)
        assertEquals("https://id.nightcord.de5.net", OfficialServerPresets.NIGHTCORD.authIssuer)
    }

    @Test
    fun sekaiPassOAuthSignInValidatesStateIssFormBodyAndSingleFlightRefresh() = runTest {
        var nowMs = 1_700_000_000_000L
        var refreshCalls = 0
        var lastAuthorizeUrl = ""

        val fakeLauncher = object : OAuthPlatformLauncher {
            override suspend fun authenticate(
                authorizeUrlBuilder: (redirectUri: String) -> String,
            ): OAuthBrowserResult {
                val redirect = "http://127.0.0.1:42500/callback"
                lastAuthorizeUrl = authorizeUrlBuilder(redirect)
                val query = EncodingUtils.parseQueryParams(lastAuthorizeUrl)
                val state = query["state"].orEmpty()
                return OAuthBrowserResult.CallbackUri(
                    "$redirect?code=auth-code-123&state=$state&iss=https%3A%2F%2Fid.nightcord.de5.net",
                )
            }
        }

        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/oauth/token") -> {
                    val contentType = request.body.contentType?.toString().orEmpty()
                    assertTrue(
                        contentType.startsWith(ContentType.Application.FormUrlEncoded.toString()),
                        "Token endpoint must use application/x-www-form-urlencoded, got: $contentType",
                    )
                    val rawBody = request.body.toByteArray().decodeToString()
                    assertFalse(rawBody.contains("client_secret"), "Public OAuth client must never send client_secret")

                    if (rawBody.contains("grant_type=authorization_code")) {
                        assertTrue(rawBody.contains("code_verifier="))
                        assertTrue(rawBody.contains("client_id=app_LEwuTy3zbopjB7usmd6fQCT0"))
                        val nonce = EncodingUtils.parseQueryParams(lastAuthorizeUrl)["nonce"].orEmpty()
                        val jwtPayload = EncodingUtils.encodeBase64UrlNoPadding(
                            """{"iss":"https://id.nightcord.de5.net","aud":"app_LEwuTy3zbopjB7usmd6fQCT0","nonce":"$nonce","exp":${nowMs / 1000 + 3600}}"""
                                .encodeToByteArray(),
                        )
                        val fakeIdToken = "eyJhbGciOiJFUzI1NiJ9.$jwtPayload.sig"
                        respond(
                            content = """{"access_token":"access-v1","token_type":"Bearer","expires_in":3600,"refresh_token":"refresh-v1","id_token":"$fakeIdToken"}""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    } else {
                        assertTrue(rawBody.contains("grant_type=refresh_token"))
                        assertTrue(rawBody.contains("refresh_token=refresh-v1"))
                        refreshCalls++
                        delay(30)
                        respond(
                            content = """{"access_token":"access-v2","token_type":"Bearer","expires_in":3600,"refresh_token":"refresh-v2"}""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                }
                path.endsWith("/oauth/userinfo") -> {
                    assertEquals("Bearer access-v1", request.headers[HttpHeaders.Authorization])
                    respond(
                        content = """{"sub":"user_42","display_name":"Mafuyu","username":"mafuyu","avatar_url":"https://r2.nightcord.de5.net/avatars/42.png"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val secretStore = FakeOAuthSecretStore()
        val oauth = SekaiPassOAuthService(secretStore, fakeLauncher, nowProvider = { nowMs })
        val platform = PlatformInfo(PlatformKind.DESKTOP, "Test", false, "TwilightLight/1.0")
        val client = HttpClientFactory.create(OfficialServerPresets.NIGHTCORD, platform, mockEngine)

        // Reject mismatched state and mismatched RFC 9207 issuer
        assertFailsWith<OAuthException> {
            oauth.validateCallbackUri("http://127.0.0.1:42500/callback?code=x&state=wrong", "expected", "https://id.nightcord.de5.net")
        }
        assertFailsWith<OAuthException> {
            oauth.validateCallbackUri(
                "http://127.0.0.1:42500/callback?code=x&state=ok&iss=https%3A%2F%2Fevil.example",
                "ok",
                "https://id.nightcord.de5.net",
            )
        }

        val signedIn = oauth.signIn(OfficialServerPresets.NIGHTCORD, client)
        assertEquals("sekai:user_42", signedIn.slotId.accountKey)
        assertEquals("Mafuyu", signedIn.userInfo.resolvedDisplayName)

        // Advance clock past refresh margin and issue 5 concurrent refreshes -> single-flight must call /oauth/token once
        nowMs += 3580_000L
        val tokens = (1..5).map {
            async { oauth.getValidAccessToken(OfficialServerPresets.NIGHTCORD, signedIn.slotId, client) }
        }.awaitAll()

        assertEquals(1, refreshCalls)
        assertTrue(tokens.all { it == "access-v2" })
        client.close()
    }

    @Test
    fun parsesAuthenticatedRoomHistoryManagedRoomsAndUserInboxFrames() = runTest {
        val historyEvent = ChatRoomProtocol.parseServerFrame(
            """{"type":"room:history","requestId":"req_1","initial":true,"direction":"latest","more":true,"oldestTimestamp":100,"latestTimestamp":200,"messages":[{"name":"Kanade","message":"Hi","timestamp":200,"user":{"id":"sekai:kanade","displayName":"Kanade","authenticated":true}}]}""",
        )
        val page = assertIs<ChatRoomServerEvent.HistoryPage>(historyEvent)
        assertTrue(page.initial)
        assertTrue(page.hasMore)
        assertEquals(1, page.messages.size)
        assertEquals("Kanade", page.messages.first().senderName)

        val consentEvent = ManagedRoomSocketClient.parseFrame(
            """{"type":"room:visibility-required","room":{"id":"r_0123456789abcdef0123456789abcdef","name":"25-ji","visibilityPolicy":"offline"},"visibility":"hidden","authExpiresAt":1700000240000}""",
        )
        val consent = assertIs<ManagedRoomEvent.VisibilityRequired>(consentEvent)
        assertEquals(listOf("online", "offline"), consent.requirement.allowedChoices)

        val inboxEvent = UserInboxSocketClient.parseFrame(
            """{"type":"dm:changed","id":"${"a".repeat(64)}","revision":7,"silent":false,"conversation":{"id":"${"a".repeat(64)}","peer":{"id":"sekai:ena","displayName":"Ena","authenticated":true},"state":"accepted","lastSeq":12,"unread":2,"updatedAt":1700000000000}}""",
        )
        val changed = assertIs<UserInboxEvent.ConversationChanged>(inboxEvent)
        assertEquals(7L, changed.revision)
        assertEquals(2, changed.conversation.unread)
        assertEquals("Ena", changed.conversation.peer.displayName)
    }

    @Test
    fun uploadsDirectStorageV2AssetAndRoundTripsSekaiToken() = runTest {
        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/v2/upload/init") -> respond(
                    content = """{"complete_token":"cmp_tok_1","upload":{"method":"POST","url":"https://oss.example/upload","fields":{"key":"k1"}}}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
                request.url.host == "oss.example" -> respond(
                    content = "",
                    status = HttpStatusCode.NoContent,
                )
                path.endsWith("/v2/upload/complete") -> respond(
                    content = """{"uuid":"123e4567-e89b-12d3-a456-426614174000","w":1280,"h":720}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
                path.endsWith("/api/rooms") -> respond(
                    content = """{"rooms":[{"id":"r_0123456789abcdef0123456789abcdef","name":"Lobby Room","description":"Welcome"}]}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
                path.endsWith("/api/social/friends") -> respond(
                    content = """{"people":[{"profile":{"id":"sekai:mzk","displayName":"Mizuki","authenticated":true},"state":"friends","requestId":"req-1"}]}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }
        val platform = PlatformInfo(PlatformKind.DESKTOP, "Test", false, "TwilightLight/1.0")
        val client = HttpClientFactory.create(OfficialServerPresets.NIGHTCORD, platform, mockEngine)

        val asset = StorageV2Client().upload(
            server = OfficialServerPresets.NIGHTCORD,
            httpClient = client,
            fileName = "nightcord preview.png",
            mimeType = "image/png",
            bytes = byteArrayOf(1, 2, 3, 4),
            accessToken = "bearer-tok",
        )
        assertEquals("123e4567-e89b-12d3-a456-426614174000", asset.uuid)
        val token = asset.toSekaiToken()
        val parsed = SekaiMessageParser.parse(token)
        val img = assertIs<MessageSegment.ImageItem>(parsed.segments.single())
        assertEquals("123e4567-e89b-12d3-a456-426614174000", img.uuid)
        assertEquals("nightcord preview.png", img.name)
        assertEquals(1280, img.width)
        assertEquals(720, img.height)

        val lobby = ManagedRoomsClient().fetchPublicLobby(OfficialServerPresets.NIGHTCORD, client)
        assertEquals(1, lobby.rooms.size)
        val friends = SocialAndDmClient().fetchFriends(OfficialServerPresets.NIGHTCORD, client, "bearer-tok")
        assertEquals("Mizuki", friends.people.single().profile.displayName)
        client.close()
    }
}
