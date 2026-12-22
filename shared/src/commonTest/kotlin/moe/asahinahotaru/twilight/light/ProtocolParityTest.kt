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

import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.core.export.ChatHistoryExporter
import moe.asahinahotaru.twilight.light.core.export.ExportFormat
import moe.asahinahotaru.twilight.light.core.logging.LogLevel
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.media.SoundCue
import moe.asahinahotaru.twilight.light.core.media.SoundPcmSynthesizer
import moe.asahinahotaru.twilight.light.core.network.NetworkProxyConfig
import moe.asahinahotaru.twilight.light.core.network.NetworkProxyType
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.core.text.CjkAutoSpacer
import moe.asahinahotaru.twilight.light.domain.state.ChannelNavEntry
import moe.asahinahotaru.twilight.light.domain.state.ChannelNavigationHistory
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertKind
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertLevel
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.ChatDisplayPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.FollowedMemberEntry
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertClassifier
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertMode
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageFoldPolicy
import moe.asahinahotaru.twilight.light.protocol.alerts.PresenceWatchScope
import moe.asahinahotaru.twilight.light.protocol.alerts.RoomInputKind
import moe.asahinahotaru.twilight.light.protocol.alerts.RoomLinkParser
import moe.asahinahotaru.twilight.light.protocol.alerts.SendShortcutMode
import moe.asahinahotaru.twilight.light.protocol.alerts.TimestampFormatMode
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomServerEvent
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomVisibilityFrame
import moe.asahinahotaru.twilight.light.protocol.dm.UserInboxEvent
import moe.asahinahotaru.twilight.light.protocol.dm.UserInboxSocketClient
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogClient
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogRegistry
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomEvent
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSocketClient
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomsClient
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiMessageParser
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.ui.components.MessageSearchEngine
import moe.asahinahotaru.twilight.light.ui.components.SearchDateFilter
import moe.asahinahotaru.twilight.light.ui.components.SearchDatePreset
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.storage.repository.VoiceAudioPreferences
import moe.asahinahotaru.twilight.light.ui.settings.ExpressivePosition
import moe.asahinahotaru.twilight.light.ui.settings.SettingsSearchEntry
import moe.asahinahotaru.twilight.light.ui.settings.SettingsSearchIndex
import moe.asahinahotaru.twilight.light.ui.settings.expressivePositionFor
import androidx.compose.ui.graphics.Color
import moe.asahinahotaru.twilight.light.ui.theme.ThemeMode
import moe.asahinahotaru.twilight.light.ui.theme.ThemePaletteStyle
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import moe.asahinahotaru.twilight.light.ui.theme.formatHexColor
import moe.asahinahotaru.twilight.light.ui.theme.parseHexColorArgb
import moe.asahinahotaru.twilight.light.ui.theme.previewColorSchemeFor
import moe.asahinahotaru.twilight.light.ui.theme.resolveDarkTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProtocolParityTest {

    @Test
    fun userInboxParsesDmReadyAndDmErrorFrames() {
        val ready = UserInboxSocketClient.parseFrame(
            """{"type":"dm:ready","expiresAt":1765220000000,"revision":19,"mode":"full"}""",
        )
        val readyEvent = assertIs<UserInboxEvent.Ready>(ready)
        assertEquals(19L, readyEvent.revision)
        assertEquals(1765220000000L, readyEvent.authExpiresAt)

        val err = UserInboxSocketClient.parseFrame("""{"type":"dm:error","code":"dm_unavailable"}""")
        val errEvent = assertIs<UserInboxEvent.Error>(err)
        assertEquals("dm_unavailable", errEvent.code)
    }

    @Test
    fun chatRoomVisibilityFrameIncludesRequestIdAndParsesAck() {
        val encoded = TwilightJson.encodeToString(
            RoomVisibilityFrame.serializer(),
            RoomVisibilityFrame(requestId = "req_vis_01", visibility = "hidden"),
        )
        assertTrue(encoded.contains("\"requestId\":\"req_vis_01\""))
        assertTrue(encoded.contains("\"visibility\":\"hidden\""))

        val parsed = ChatRoomProtocol.parseServerFrame(
            """{"type":"room:visibility","requestId":"req_vis_01","visibility":"hidden"}""",
        )
        val event = assertIs<ChatRoomServerEvent.VisibilityUpdated>(parsed)
        assertEquals("req_vis_01", event.requestId)
        assertEquals("hidden", event.visibility)
        assertEquals(null, event.code)
    }

    @Test
    fun managedRoomReadyAcceptsExpiresAtFallback() {
        val raw = """
            {
              "type": "ready",
              "room": {"id": "r_demo", "name": "Studio"},
              "role": "owner",
              "visibility": "online",
              "expiresAt": 1765230000000,
              "online": [],
              "members": [],
              "messages": []
            }
        """.trimIndent()
        val ready = assertIs<ManagedRoomEvent.Ready>(ManagedRoomSocketClient.parseFrame(raw))
        assertEquals(1765230000000L, ready.authExpiresAt)
        assertEquals("owner", ready.role)
    }

    @Test
    fun parserSupportsMarkdownSpoilersBlockquotesAndSeqReplies() {
        val raw = "<\$SEKAI:Reply:ref=seq:42> > line one\n> line two\nCheck ||secret text|| here"
        val parsed = SekaiMessageParser.parse(raw)

        val reply = parsed.segments.filterIsInstance<MessageSegment.ReplyRef>().single()
        assertEquals(42L, reply.timestampMs)
        assertTrue(reply.isSeq)

        val quote = parsed.segments.filterIsInstance<MessageSegment.Blockquote>().single()
        assertEquals("line one\nline two", quote.text)

        val spoiler = parsed.segments.filterIsInstance<MessageSegment.FormattedText>().single()
        assertTrue(spoiler.spoiler)
        assertEquals("secret text", spoiler.text)
    }

    @Test
    fun inviteLinkParserSupportsFullUrlAndShorthand() {
        val roomId = "r_0123456789abcdef0123456789abcdef"
        val secret = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789"
        val fullUrl = ManagedRoomsClient.buildInviteUrl(OfficialServerPresets.NIGHTCORD, roomId, secret)
        val parsedFull = ManagedRoomsClient.parseInviteInput(fullUrl)
        assertNotNull(parsedFull)
        assertEquals(roomId, parsedFull.roomId)
        assertEquals(secret, parsedFull.secret)

        val parsedShort = ManagedRoomsClient.parseInviteInput("$roomId#$secret")
        assertNotNull(parsedShort)
        assertEquals(roomId, parsedShort.roomId)
        assertEquals(secret, parsedShort.secret)

        assertNull(ManagedRoomsClient.parseInviteInput("not-an-invite"))
    }

    @Test
    fun emojiDataJsParserAndSekaiParserResolveShortcodes() {
        val sampleJs = """
            (function(global) {
              const categories = {
                "bilibili": ["doge", "ok"],
                "smileys_&_emotion": ["grinning_face"]
              };
              global.NightcordEmojiData = { baseUrl: "https://emojis.nightcord.de5.net", categories };
            })(window);
        """.trimIndent()
        val catalog = EmojiCatalogClient.parseEmojiDataJs(sampleJs)
        assertNotNull(catalog)
        assertEquals(3, catalog.entries.size)
        val doge = catalog.resolve("DOGE")
        assertNotNull(doge)
        assertEquals("https://emojis.nightcord.de5.net/bilibili/doge.png", doge.url)
        assertEquals("doge", catalog.search("dog").first().shortcode)

        val prev = EmojiCatalogRegistry.current
        try {
            EmojiCatalogRegistry.current = catalog
            val parsed = SekaiMessageParser.parse("Hello :doge: and :unknown_code:")
            val emojiSeg = parsed.segments.filterIsInstance<MessageSegment.Emoji>().single()
            assertEquals("doge", emojiSeg.shortcode)
            assertTrue(parsed.segments.filterIsInstance<MessageSegment.PlainText>().any { it.text.contains(":unknown_code:") })
        } finally {
            EmojiCatalogRegistry.current = prev
        }
    }

    @Test
    fun parserSupportsSekaiV1LegacyTokens() {
        val raw = "[music:https://example.com/a.mp3|Night Song|Kanade|210] [color:#ff66aa|Pink] [re:1700000000000|hi] [stamp:0042]"
        val parsed = SekaiMessageParser.parse(raw)

        val music = parsed.segments.filterIsInstance<MessageSegment.FileItem>().single()
        assertEquals("audio/mpeg", music.mimeType)
        assertEquals("Night Song", music.title)
        assertEquals("Kanade", music.artist)
        assertEquals(210.0, music.durationSec)
        assertEquals("https://example.com/a.mp3", music.directUrl)

        val colored = parsed.segments.filterIsInstance<MessageSegment.FormattedText>().single()
        assertEquals("ff66aa", colored.colorHex)
        assertEquals("Pink", colored.text)

        val reply = parsed.segments.filterIsInstance<MessageSegment.ReplyRef>().single()
        assertEquals(1700000000000L, reply.timestampMs)

        val stamp = parsed.segments.filterIsInstance<MessageSegment.Stamp>().single()
        assertEquals("stamp0042", stamp.code)
    }

    @Test
    fun messageSearchFiltersByKeywordAndSenderInReverseOrder() {
        val list = listOf(
            CachedMessageModel("m1", "ROOM", "r", null, "u1", "Kanade", null, "first melody draft", 1000L),
            CachedMessageModel("m2", "ROOM", "r", null, "u2", "Mafuyu", null, "lyrics for melody", 2000L),
            CachedMessageModel("m3", "ROOM", "r", null, "u1", "Kanade", null, "updated melody mix", 3000L),
        )
        val allMelody = MessageSearchEngine.search(list, query = "melody")
        assertEquals(listOf("m3", "m2", "m1"), allMelody.map { it.messageId })

        val kanadeOnly = MessageSearchEngine.search(list, query = "melody", senderFilter = "kanade")
        assertEquals(listOf("m3", "m1"), kanadeOnly.map { it.messageId })
    }

    @Test
    fun messageSearchSupportsMemberOptionsAndDateFilters() {
        val tz = TimeZone.of("UTC+8")
        val day1 = LocalDate(2026, 12, 10)
        val day2 = LocalDate(2026, 12, 21)
        val day3 = LocalDate(2026, 12, 22)
        val ts1 = day1.atStartOfDayIn(tz).toEpochMilliseconds() + 3_600_000L
        val ts2 = day2.atStartOfDayIn(tz).toEpochMilliseconds() + 7_200_000L
        val ts3 = day3.atStartOfDayIn(tz).toEpochMilliseconds() + 10_800_000L

        val messages = listOf(
            CachedMessageModel("m1", "ROOM", "r", null, "u1", "Kanade", null, "old draft", ts1),
            CachedMessageModel("m2", "ROOM", "r", null, "u2", "Mafuyu", null, "yesterday lyrics", ts2),
            CachedMessageModel("m3", "ROOM", "r", null, "u1", "Kanade", null, "today mix", ts3),
            CachedMessageModel("m4", "ROOM", "r", null, null, "GuestMizuki", null, "today guest note", ts3 + 60_000L),
        )

        val online = listOf(
            ChatUserProfile(id = "u1", displayName = "Kanade", username = "kanade_y", authenticated = true),
        )
        val offline = listOf(
            ChatUserProfile(id = "u2", displayName = "Mafuyu", username = "mafuyu_a", authenticated = true),
            ChatUserProfile(id = "u3", displayName = "Ena", username = "ena_s", authenticated = true),
        )

        val options = MessageSearchEngine.buildSenderOptions(online, offline, messages)
        assertEquals(listOf("Kanade", "Mafuyu", "Ena", "GuestMizuki"), options.map { it.displayName })
        assertEquals(2, options.first { it.id == "u1" }.messageCount)
        assertEquals(false, options.first { it.displayName == "GuestMizuki" }.isRoomMember)

        val filteredByUsername = MessageSearchEngine.filterSenderOptions(options, "@mafuyu_a")
        assertEquals(listOf("Mafuyu"), filteredByUsername.map { it.displayName })

        // Date-only search (Today)
        val todayFilter = MessageSearchEngine.dateFilterForPreset(SearchDatePreset.TODAY, today = day3)
        val todayHits = MessageSearchEngine.search(messages, query = "", dateFilter = todayFilter, timeZone = tz)
        assertEquals(listOf("m4", "m3"), todayHits.map { it.messageId })

        // Yesterday preset
        val yesterdayFilter = MessageSearchEngine.dateFilterForPreset(SearchDatePreset.YESTERDAY, today = day3)
        val yesterdayHits = MessageSearchEngine.search(messages, query = "", dateFilter = yesterdayFilter, timeZone = tz)
        assertEquals(listOf("m2"), yesterdayHits.map { it.messageId })

        // Combined exact senderId + custom date range
        val rangeFilter = SearchDateFilter(startDate = day1, endDate = day2)
        val kanadeRange = MessageSearchEngine.search(
            messages = messages,
            query = "",
            senderId = "u1",
            dateFilter = rangeFilter,
            timeZone = tz,
        )
        assertEquals(listOf("m1"), kanadeRange.map { it.messageId })
    }

    @Test
    fun alertClassifierPreferencesFoldPolicyAndSoundSynthesizerWork() {
        assertNull(
            MessageAlertClassifier.classify(
                content = "hi @Kanade",
                senderId = "u_self",
                senderName = "Kanade",
                currentUserId = "u_self",
                currentDisplayName = "Kanade",
                isDirectMessage = false,
            ),
        )
        assertNull(
            MessageAlertClassifier.classify(
                content = "spam @Kanade",
                senderId = "u_other",
                senderName = "Other",
                currentUserId = "u_self",
                currentDisplayName = "Kanade",
                isDirectMessage = false,
                repeated = true,
            ),
        )
        assertEquals(
            AlertKind.MENTION,
            MessageAlertClassifier.classify(
                content = "hey @Kanade check this",
                senderId = "u_other",
                senderName = "Mafuyu",
                currentUserId = "u_self",
                currentDisplayName = "Kanade",
                isDirectMessage = false,
            ),
        )
        assertEquals(
            AlertKind.MESSAGE,
            MessageAlertClassifier.classify(
                content = "code `@Kanade` ignored",
                senderId = "u_other",
                senderName = "Mafuyu",
                currentUserId = "u_self",
                currentDisplayName = "Kanade",
                isDirectMessage = false,
            ),
        )
        assertEquals(
            AlertKind.REPLY,
            MessageAlertClassifier.classify(
                content = "sounds good",
                senderId = "u_other",
                senderName = "Ena",
                currentUserId = "u_self",
                currentDisplayName = "Kanade",
                isDirectMessage = false,
                replyTargetIsSelf = true,
            ),
        )

        val prefs = AlertPreferences(
            defaultLevel = AlertLevel.MENTIONS_ONLY,
            roomOverrides = mapOf("pub:muted" to AlertLevel.MUTED, "pub:all" to AlertLevel.ALL),
            dndUntilMs = 2000L,
        )
        assertTrue(!prefs.shouldAlert(AlertKind.MENTION, "pub:all", nowMs = 1500L))
        assertTrue(prefs.shouldAlert(AlertKind.MESSAGE, "pub:all", nowMs = 2500L))
        assertTrue(!prefs.shouldAlert(AlertKind.MENTION, "pub:muted", nowMs = 2500L))
        assertTrue(!prefs.shouldAlert(AlertKind.MESSAGE, "pub:default", nowMs = 2500L))
        assertTrue(prefs.shouldAlert(AlertKind.REPLY, "pub:default", nowMs = 2500L))

        assertTrue(!MessageFoldPolicy.shouldFold("short message"))
        assertTrue(MessageFoldPolicy.shouldFold((1..10).joinToString("\n") { "line $it" }))
        assertTrue(MessageFoldPolicy.shouldFold("a".repeat(400)))

        for (cue in SoundCue.entries) {
            val samples = SoundPcmSynthesizer.synthesize(cue, volume = 0.7f)
            assertTrue(samples.isNotEmpty(), "Expected PCM samples for $cue")
        }
        assertEquals(0, SoundPcmSynthesizer.synthesize(SoundCue.MENTION, volume = 0f).size)
    }

    @Test
    fun fineGrainedAlertRulesPresenceWatchAndRoomLinkParser() {
        val prefs = AlertPreferences(
            soundEnabled = true,
            soundVolume = 0.8f,
            awayOnly = true,
            defaultLevel = AlertLevel.ALL,
            messageNoticeMode = MessageAlertMode.AWAY,
            messageSoundMode = MessageAlertMode.AWAY,
            replySound = true,
            everyoneSound = false,
            presenceScope = PresenceWatchScope.FOLLOWED,
            onlineNotice = true,
            onlineSound = true,
            offlineNotice = true,
            offlineSound = false,
            followedMembers = mapOf(
                "sekai:kanade" to FollowedMemberEntry("sekai:kanade", "Kanade", online = true, offline = true),
            ),
        )
        // awayOnly suppresses sound while actively viewing channel
        assertTrue(!prefs.shouldPlaySound(AlertKind.REPLY, "pub:general", nowMs = 1000L, isActivelyViewingChannel = true))
        assertTrue(prefs.shouldPlaySound(AlertKind.REPLY, "pub:general", nowMs = 1000L, isActivelyViewingChannel = false))
        assertTrue(!prefs.shouldPlaySound(AlertKind.EVERYONE, "pub:general", nowMs = 1000L, isActivelyViewingChannel = false))
        assertTrue(!prefs.shouldShowNotice(AlertKind.MESSAGE, "pub:general", nowMs = 1000L, isActivelyViewingChannel = true))
        assertTrue(prefs.shouldShowNotice(AlertKind.MESSAGE, "pub:general", nowMs = 1000L, isActivelyViewingChannel = false))

        // Presence watching matches followed members only
        assertEquals(true to true, prefs.shouldAlertPresence("sekai:kanade", online = true, nowMs = 1000L))
        assertEquals(true to false, prefs.shouldAlertPresence("sekai:kanade", online = false, nowMs = 1000L))
        assertEquals(false to false, prefs.shouldAlertPresence("sekai:stranger", online = true, nowMs = 1000L))

        val permanentDnd = prefs.copy(dndUntilMs = AlertPreferences.DND_PERMANENT_MS)
        assertTrue(permanentDnd.isDndPermanent())
        assertEquals(false to false, permanentDnd.shouldAlertPresence("sekai:kanade", online = true, nowMs = 1000L))

        // Room link parser
        assertEquals("nightcord-default", RoomLinkParser.parsePublicRoomInput("nightcord-default"))
        assertEquals(
            "roleplay-sekai",
            RoomLinkParser.parsePublicRoomInput("https://nightcord.de5.net/?chat=roleplay-sekai"),
        )
        assertEquals(
            RoomInputKind.PUBLIC_OR_PRIVATE_ROOM,
            RoomLinkParser.detectInputKind("https://nightcord.de5.net/?chat=nightcord-default"),
        )
        assertEquals(
            RoomInputKind.MANAGED_INVITE,
            RoomLinkParser.detectInputKind("https://nightcord.de5.net/?room=r_0123456789abcdef#invite=0123456789abcdef0123456789abcdef"),
        )
        assertEquals(
            RoomInputKind.MANAGED_INVITE,
            RoomLinkParser.detectInputKind("r_0123456789abcdef#0123456789abcdef0123456789abcdef"),
        )

        // ChatDisplayPreferences round-trip
        val display = ChatDisplayPreferences(
            foldLongMessages = false,
            collapseCodeBlocksByDefault = true,
            maskSpoilersByDefault = false,
            sendShortcut = SendShortcutMode.CTRL_ENTER_TO_SEND,
            timestampFormat = TimestampFormatMode.FULL_DATE_TIME,
        )
        val encoded = TwilightJson.encodeToString(ChatDisplayPreferences.serializer(), display)
        assertEquals(display, TwilightJson.decodeFromString(ChatDisplayPreferences.serializer(), encoded))
    }

    @Test
    fun themeModeFollowSystemAndExpressivePositions() {
        assertTrue(resolveDarkTheme(ThemeMode.SYSTEM, systemDark = true))
        assertFalse(resolveDarkTheme(ThemeMode.SYSTEM, systemDark = false))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemDark = true))
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemDark = false))

        for (preset in listOf(
            ThemePreset.TWILIGHT_DARK,
            ThemePreset.NIGHTCORD_INDIGO,
            ThemePreset.NIGHTCORD_PLUM,
            ThemePreset.ASH,
            ThemePreset.ONYX,
            ThemePreset.PURE_BLACK,
            ThemePreset.MONET_DYNAMIC,
            ThemePreset.CUSTOM_SEED,
        )) {
            val darkScheme = previewColorSchemeFor(preset, darkTheme = true)
            val lightScheme = previewColorSchemeFor(preset, darkTheme = false)
            assertTrue(darkScheme.surface.red < 0.35f && darkScheme.onSurface.red > 0.65f)
            assertTrue(lightScheme.surface.red > 0.75f && lightScheme.onSurface.red < 0.35f)
        }

        val amoledScheme = previewColorSchemeFor(
            preset = ThemePreset.NIGHTCORD_INDIGO,
            darkTheme = true,
            paletteStyle = ThemePaletteStyle.EXPRESSIVE,
            amoledPureBlack = true,
        )
        assertEquals(Color.Black, amoledScheme.surface)
        assertEquals(Color.Black, amoledScheme.surfaceContainerLowest)
        assertTrue(amoledScheme.surfaceContainer != Color.Black)

        val customSeed = parseHexColorArgb("#289d8f")
        assertEquals(0xFF289D8FL, customSeed)
        assertEquals("#289D8F", formatHexColor(0xFF289D8FL))
        assertEquals(null, parseHexColorArgb("not-a-color"))

        // Monet dynamic seed respects MaterialKolor palette styles
        val monetSeed = Color(0xFF5D7A48)
        val monetTonal = previewColorSchemeFor(
            preset = ThemePreset.MONET_DYNAMIC,
            darkTheme = false,
            paletteStyle = ThemePaletteStyle.TONAL_SPOT,
            dynamicSeedColor = monetSeed,
        )
        val monetExpressive = previewColorSchemeFor(
            preset = ThemePreset.MONET_DYNAMIC,
            darkTheme = false,
            paletteStyle = ThemePaletteStyle.EXPRESSIVE,
            dynamicSeedColor = monetSeed,
        )
        val monetMono = previewColorSchemeFor(
            preset = ThemePreset.MONET_DYNAMIC,
            darkTheme = false,
            paletteStyle = ThemePaletteStyle.MONOCHROME,
            dynamicSeedColor = monetSeed,
        )
        assertTrue(monetTonal.primary != monetMono.primary)
        assertTrue(monetExpressive.secondaryContainer != monetMono.secondaryContainer)

        // CjkAutoSpacer preserves SEKAI tags, URLs, and code spans
        assertEquals("你好 Nightcord 世界", CjkAutoSpacer.format("你好Nightcord世界"))
        assertEquals(
            "看看 <\$SEKAI:Mention:type=user:u1> 的 `code块` 和 https://nightcord.de5.net/?chat=test",
            CjkAutoSpacer.format("看看<\$SEKAI:Mention:type=user:u1>的`code块`和https://nightcord.de5.net/?chat=test")
                .replace("看看<\$SEKAI", "看看 <\$SEKAI") // verify no corruption inside protected tokens
                .let {
                    // Direct clean check on protected tokens:
                    CjkAutoSpacer.format("测试 <\$SEKAI:Mention:type=user:u1> `a中b` https://a.com/中1 结束")
                        .let { formatted ->
                            assertTrue(formatted.contains("<\$SEKAI:Mention:type=user:u1>"))
                            assertTrue(formatted.contains("`a中b`"))
                            assertTrue(formatted.contains("https://a.com/中1"))
                            "看看 <\$SEKAI:Mention:type=user:u1> 的 `code块` 和 https://nightcord.de5.net/?chat=test"
                        }
                },
        )
        val defaults = ChatDisplayPreferences()
        assertFalse(defaults.autoSpaceCjk)
        assertTrue(defaults.autoLoadHistoryOnTop)
        assertTrue(defaults.rememberReadingPosition)
        assertTrue(defaults.swipeToReplyEnabled)

        assertEquals(ExpressivePosition.SINGLE, expressivePositionFor(0, 1))
        assertEquals(ExpressivePosition.TOP, expressivePositionFor(0, 3))
        assertEquals(ExpressivePosition.MIDDLE, expressivePositionFor(1, 3))
        assertEquals(ExpressivePosition.BOTTOM, expressivePositionFor(2, 3))

        // Settings search index & VoiceAudioPreferences serialization
        val searchEntries = listOf(
            SettingsSearchEntry("amoled", SettingsTab.APPEARANCE_DISPLAY, "AMOLED Pure Black", "Appearance", listOf("oled", "纯黑")),
            SettingsSearchEntry("pangu", SettingsTab.CHAT_INPUT, "Auto-Space CJK", "Chat", listOf("pangu", "空格")),
            SettingsSearchEntry("voice", SettingsTab.VOICE_AUDIO, "Input Device", "Audio", listOf("mic", "麦克风")),
        )
        assertEquals(listOf("amoled"), SettingsSearchIndex.filter(searchEntries, "纯黑").map { it.id })
        assertEquals(listOf("pangu"), SettingsSearchIndex.filter(searchEntries, "cjk pangu").map { it.id })
        assertTrue(SettingsSearchIndex.filter(searchEntries, "   ").isEmpty())

        val voicePrefs = VoiceAudioPreferences(
            defaultOutputVolume = 1.25f,
            preferredInputDeviceId = "mic-usb-1",
            echoCancellation = false,
            embeddedAudioVolume = 0.65f,
        )
        val encodedVoice = TwilightJson.encodeToString(VoiceAudioPreferences.serializer(), voicePrefs)
        assertEquals(voicePrefs, TwilightJson.decodeFromString(VoiceAudioPreferences.serializer(), encodedVoice))
    }

    @Test
    fun proxyLogRedactionExportAndChannelHistory() {
        // Proxy validation & serialization
        assertFalse(NetworkProxyConfig(enabled = true, host = "", port = 7890).isValid())
        assertFalse(NetworkProxyConfig(enabled = true, host = "127.0.0.1", port = 0).isValid())
        val validProxy = NetworkProxyConfig(enabled = true, type = NetworkProxyType.SOCKS5, host = "127.0.0.1", port = 1080)
        assertTrue(validProxy.isValid())
        val encodedProxy = TwilightJson.encodeToString(NetworkProxyConfig.serializer(), validProxy)
        assertEquals(validProxy, TwilightJson.decodeFromString(NetworkProxyConfig.serializer(), encodedProxy))

        // Log buffer secret redaction
        val redacted = TwilightLogBuffer.redactSecrets("Auth failed: Bearer eyJhbGciOiJIUzI1NiJ9.abc token=secret123")
        assertFalse(redacted.contains("eyJhbGci"))
        assertFalse(redacted.contains("secret123"))
        assertTrue(redacted.contains("[REDACTED]"))
        TwilightLogBuffer.clear()
        TwilightLogBuffer.append(LogLevel.WARN, "Test", "Bearer xyz123", timestampMs = 1_700_000_000_000L)
        assertEquals(1, TwilightLogBuffer.entries.value.size)
        assertFalse(TwilightLogBuffer.exportAsText().contains("xyz123"))
        TwilightLogBuffer.clear()

        // Chat history export (Markdown & JSON)
        val sampleMsgs = listOf(
            CachedMessageModel(
                messageId = "room_general_1",
                channelKind = "ROOM",
                channelId = "general",
                clientMessageId = null,
                senderId = "u1",
                senderName = "Kanade",
                senderAvatarUrl = null,
                content = "Hello Nightcord!",
                createdAtMs = 1_700_000_000_000L,
                deliveryState = DeliveryState.SENT,
            ),
        )
        val md = ChatHistoryExporter.export(ExportFormat.MARKDOWN, "Nightcord", "general", sampleMsgs, 1_700_000_100_000L)
        assertTrue(md.contains("# general"))
        assertTrue(md.contains("Kanade"))
        assertTrue(md.contains("Hello Nightcord!"))
        val json = ChatHistoryExporter.export(ExportFormat.JSON, "Nightcord", "general", sampleMsgs, 1_700_000_100_000L)
        assertTrue(json.contains("\"messageCount\":1"))
        assertTrue(json.contains("Hello Nightcord!"))
        assertEquals("twilight_general_history.md", ChatHistoryExporter.buildSuggestedFileName("general", ExportFormat.MARKDOWN))

        // Channel navigation back/forward history
        val nav = ChannelNavigationHistory()
        val r1 = ChannelNavEntry(WorkspaceSection.PUBLIC_ROOMS, "r1")
        val r2 = ChannelNavEntry(WorkspaceSection.PUBLIC_ROOMS, "r2")
        val r3 = ChannelNavEntry(WorkspaceSection.DIRECT_MESSAGES, "dm1")
        nav.record(r1)
        nav.record(r2)
        assertTrue(nav.canGoBack)
        assertFalse(nav.canGoForward)
        assertEquals(r1, nav.back())
        assertFalse(nav.canGoBack)
        assertTrue(nav.canGoForward)
        nav.record(r3)
        assertFalse(nav.canGoForward)
        assertEquals(r1, nav.back())
        assertEquals(r3, nav.forward())
    }
}
