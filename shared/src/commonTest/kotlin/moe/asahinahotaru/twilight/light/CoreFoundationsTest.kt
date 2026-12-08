/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.crypto.Sha256
import moe.asahinahotaru.twilight.light.core.network.HttpClientFactory
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.core.platform.PlatformKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class CoreFoundationsTest {

    @Test
    fun sha256MatchesFipsVectors() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Sha256.hex(""),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Sha256.hex("abc"),
        )
    }

    @Test
    fun accountSlotIdsIsolateAcrossServersAndAccounts() {
        val officialGuest = AccountSlotId.guest("official-nightcord")
        val selfHostGuest = AccountSlotId.guest("selfhost-1")
        val officialUserA = AccountSlotId.sekaiPass("official-nightcord", "sub-a")
        val officialUserB = AccountSlotId.sekaiPass("official-nightcord", "sub-b")
        val selfHostUserA = AccountSlotId.sekaiPass("selfhost-1", "sub-a")

        val dbNames = setOf(
            officialGuest.dbFileName,
            selfHostGuest.dbFileName,
            officialUserA.dbFileName,
            officialUserB.dbFileName,
            selfHostUserA.dbFileName,
        )
        assertEquals(5, dbNames.size)
        assertNotEquals(officialUserA.secretNamespace, selfHostUserA.secretNamespace)
        assertEquals(officialUserA.dbFileName, AccountSlotId.sekaiPass("official-nightcord", "sub-a").dbFileName)
    }

    @Test
    fun serverProfileComputesWebSocketBaseUrl() {
        assertEquals("wss://chat.nightcord.de5.net", OfficialServerPresets.NIGHTCORD.wsBaseUrl)
        val local = ServerProfile(
            id = "local",
            name = "Local",
            chatBaseUrl = "http://127.0.0.1:8787/",
            origin = "http://127.0.0.1:8000",
        )
        assertEquals("ws://127.0.0.1:8787", local.wsBaseUrl)
    }

    @Test
    fun httpClientFactoryInjectsPluggableOriginAndUserAgent() = runTest {
        var capturedOrigin: String? = null
        var capturedUserAgent: String? = null

        val mockEngine = MockEngine { request ->
            capturedOrigin = request.headers[HttpHeaders.Origin]
            capturedUserAgent = request.headers[HttpHeaders.UserAgent]
            respond(
                content = """{"ok":true}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }

        val customServer = ServerProfile(
            id = "custom",
            name = "Custom",
            chatBaseUrl = "https://chat.example.org",
            origin = "https://app.example.org",
        )
        val platform = PlatformInfo(
            kind = PlatformKind.ANDROID,
            displayName = "Android Test",
            isMobile = true,
            userAgent = "TwilightLight/1.0 (Android Test)",
        )

        val client = HttpClientFactory.create(customServer, platform, mockEngine)
        client.get("https://chat.example.org/api/health")
        client.close()

        assertEquals("https://app.example.org", capturedOrigin)
        assertEquals("TwilightLight/1.0 (Android Test)", capturedUserAgent)
    }
}
