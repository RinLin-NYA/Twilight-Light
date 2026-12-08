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

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.MAX_CHAT_MESSAGE_UTF16
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionKind
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageIdentityBadge
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageIdentityResolver
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiMessageParser
import moe.asahinahotaru.twilight.light.protocol.dm.DmConversation
import moe.asahinahotaru.twilight.light.protocol.dm.SocialPerson
import moe.asahinahotaru.twilight.light.protocol.nako.NakoAiClient
import moe.asahinahotaru.twilight.light.protocol.nako.NakoException
import moe.asahinahotaru.twilight.light.protocol.nako.NakoHistoryItem
import moe.asahinahotaru.twilight.light.protocol.nako.NakoPersona
import moe.asahinahotaru.twilight.light.protocol.nako.NakoProtocol
import moe.asahinahotaru.twilight.light.protocol.nako.NakoTriggerKind
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleValidationResult
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayCommand
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.storage.repository.DesktopWindowBounds
import moe.asahinahotaru.twilight.light.ui.chat.shouldGroupMessages
import moe.asahinahotaru.twilight.light.ui.components.QuickSwitcherEngine
import moe.asahinahotaru.twilight.light.ui.components.QuickSwitcherKind
import moe.asahinahotaru.twilight.light.ui.components.TimelineScrollAction
import moe.asahinahotaru.twilight.light.ui.components.TimelineScrollEngine
import moe.asahinahotaru.twilight.light.ui.components.TimelineScrollSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class M3FeaturesTest {

    @Test
    fun nakoTriggerDetectionHandlesCommandsMentionsAndTokens() {
        val cmd = NakoProtocol.detectTrigger("/nako 今天天气怎么样？")
        assertNotNull(cmd)
        assertEquals(NakoPersona.NAKO, cmd.persona)
        assertEquals("今天天气怎么样？", cmd.prompt)
        assertEquals(NakoTriggerKind.COMMAND, cmd.kind)

        val yuiCmd = NakoProtocol.detectTrigger("/YUI 讲个笑话")
        assertNotNull(yuiCmd)
        assertEquals(NakoPersona.YUI, yuiCmd.persona)
        assertEquals("讲个笑话", yuiCmd.prompt)

        val mention = NakoProtocol.detectTrigger("大家觉得 @Miku 这首歌好听吗")
        assertNotNull(mention)
        assertEquals(NakoPersona.MIKU, mention.persona)
        assertEquals(NakoTriggerKind.MENTION_TEXT, mention.kind)
        assertTrue(mention.prompt.contains("这首歌好听吗"))

        val token = NakoProtocol.detectTrigger("<\$SEKAI:Mention:ai:asagi> 帮我看看这段代码")
        assertNotNull(token)
        assertEquals(NakoPersona.ASAGI, token.persona)
        assertEquals("帮我看看这段代码", token.prompt)
        assertEquals(NakoTriggerKind.MENTION_TOKEN, token.kind)

        assertTrue(NakoProtocol.isClearCommand("/clear"))
        assertTrue(NakoProtocol.isClearCommand("  /CLEAR "))
        assertFalse(NakoProtocol.isClearCommand("/clear now"))
        assertNull(NakoProtocol.detectTrigger("普通聊天消息"))
    }

    @Test
    fun nakoForwardingChunksStayWithin256Utf16AndPreserveStickerTokens() {
        val longBody = "这是一段很长的 AI 回复内容，用来测试公共房间 256 UTF-16 字符上限的分片逻辑。".repeat(9) +
            " [miku_happy]"
        val chunks = NakoProtocol.encodeForwardedChunks(NakoPersona.NAKO, longBody)
        assertTrue(chunks.size >= 2)
        for (chunk in chunks) {
            assertTrue(chunk.startsWith("[Nako]"))
            assertTrue(chunk.length <= MAX_CHAT_MESSAGE_UTF16, "Chunk length ${chunk.length} exceeded limit")
        }
        assertTrue(chunks.last().contains("[miku_happy]"))

        val decoded = NakoProtocol.decodeForwardedMessage("[汤川唯]你好呀[stamp0004]")
        assertNotNull(decoded)
        assertEquals(NakoPersona.YUI, decoded.persona)
        assertEquals("你好呀[stamp0004]", decoded.body)
    }

    @Test
    fun nakoAiClientStreamsOpenAiSseAndHandlesJsonFallbackAndErrors() = runTest {
        val ssePayload = buildString {
            appendLine("""data: {"choices":[{"delta":{"reasoning_content":"思考一下"},"finish_reason":null}]}""")
            appendLine("""data: {"choices":[{"delta":{"content":"哼，"},"finish_reason":null}]}""")
            appendLine("""data: {"choices":[{"delta":{"content":"早上好[stamp0004]"},"finish_reason":"stop"}]}""")
            appendLine("data: [DONE]")
        }

        val sseClient = HttpClient(
            MockEngine { request ->
                assertEquals("Bearer test-token", request.headers[HttpHeaders.Authorization])
                assertTrue(request.url.toString().endsWith("/api/chat?persona=nako"))
                respond(
                    content = ssePayload,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "text/event-stream; charset=utf-8"),
                )
            },
        )
        val nakoClient = NakoAiClient()
        val streamedDeltas = mutableListOf<String>()
        val result = nakoClient.streamChat(
            server = OfficialServerPresets.NIGHTCORD,
            httpClient = sseClient,
            accessToken = "test-token",
            persona = NakoPersona.NAKO,
            userId = "K",
            prompt = "早上好",
            history = listOf(NakoHistoryItem("K", "hi", isBot = false)),
            stream = true,
            onDelta = { c, _ -> if (c.isNotEmpty()) streamedDeltas += c },
        )
        assertEquals("哼，早上好[stamp0004]", result.fullContent)
        assertEquals("思考一下", result.fullReasoning)
        assertEquals(listOf("哼，", "早上好[stamp0004]"), streamedDeltas)
        sseClient.close()

        // JSON fallback
        val jsonClient = HttpClient(
            MockEngine {
                respond(
                    content = """{"success":true,"response":"晚安！","reasoningContent":"brief","usage":{"promptTokens":10,"completionTokens":5,"totalTokens":15}}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            },
        )
        val jsonResult = nakoClient.streamChat(
            server = OfficialServerPresets.NIGHTCORD,
            httpClient = jsonClient,
            accessToken = "test-token",
            persona = NakoPersona.MIKU,
            userId = "K",
            prompt = "晚安",
            stream = false,
        )
        assertEquals("晚安！", jsonResult.fullContent)
        assertEquals(15, jsonResult.usage?.totalTokens)
        jsonClient.close()

        // Unauthorized error envelope
        val errClient = HttpClient(
            MockEngine {
                respond(
                    content = """{"success":false,"error":{"code":"UNAUTHORIZED","message":"Authentication required"}}""",
                    status = HttpStatusCode.Unauthorized,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            },
        )
        val ex = assertFailsWith<NakoException> {
            nakoClient.streamChat(
                server = OfficialServerPresets.NIGHTCORD,
                httpClient = errClient,
                accessToken = "bad-token",
                persona = NakoPersona.NAKO,
                userId = "K",
                prompt = "hello",
            )
        }
        assertEquals("UNAUTHORIZED", ex.code)
        assertEquals("Authentication required", ex.message)
        errClient.close()
    }

    @Test
    fun roleplayProtocolEncodesDecodesAndValidatesStrictlyInRoleplayRoom() {
        val rpRoom = RoleplayProtocol.ROLEPLAY_ROOM_ID
        assertEquals("[角色:K]晚上好", RoleplayProtocol.encode(rpRoom, "K", "晚上好"))
        assertEquals("晚上好", RoleplayProtocol.encode("nightcord-main", "K", "晚上好"))
        assertEquals("晚上好", RoleplayProtocol.encode(rpRoom, null, "晚上好"))

        val decoded = RoleplayProtocol.decode(rpRoom, "[角色:雪]要一起作曲吗")
        assertNotNull(decoded)
        assertEquals("雪", decoded.roleName)
        assertEquals("要一起作曲吗", decoded.body)

        // Never decode outside roleplay room or spoof AI/system names
        assertNull(RoleplayProtocol.decode("nightcord-main", "[角色:雪]要一起作曲吗"))
        assertNull(RoleplayProtocol.decode(rpRoom, "[角色:Nako]冒充AI"))
        assertNull(RoleplayProtocol.decode(rpRoom, "[角色:系统]冒充系统"))

        // Validation rules
        assertTrue(RoleplayProtocol.validateRoleName("  自定义角色  ") is RoleValidationResult.Valid)
        assertTrue(RoleplayProtocol.validateRoleName("a[b]") is RoleValidationResult.Invalid)
        assertTrue(RoleplayProtocol.validateRoleName("汤川唯") is RoleValidationResult.Invalid)
        assertTrue(RoleplayProtocol.validateRoleName("12345678901234567") is RoleValidationResult.Invalid)
        assertTrue(RoleplayProtocol.validateRoleName("k", existingRoles = listOf("K")) is RoleValidationResult.Invalid)

        // Default avatar URLs including legacy aliases
        assertEquals(
            "https://nightcord.de5.net/icons/roleplay/yuki.png",
            RoleplayProtocol.defaultAvatarUrl(OfficialServerPresets.NIGHTCORD, "Yuki"),
        )
        assertEquals(
            "https://nightcord.de5.net/icons/roleplay/enanan.png",
            RoleplayProtocol.defaultAvatarUrl(OfficialServerPresets.NIGHTCORD, "えななん"),
        )
        assertNull(RoleplayProtocol.defaultAvatarUrl(OfficialServerPresets.NIGHTCORD, "CustomOC"))

        // /role command parsing
        assertEquals(RoleplayCommand.Select("K"), RoleplayProtocol.parseRoleCommand("/role K"))
        assertEquals(RoleplayCommand.Clear, RoleplayProtocol.parseRoleCommand("/role off"))
        assertEquals(RoleplayCommand.Clear, RoleplayProtocol.parseRoleCommand("/role 本人"))
        assertNull(RoleplayProtocol.parseRoleCommand("hello"))
    }

    @Test
    fun messageIdentityResolverPrioritizesAiOverRoleplay() {
        val aiMsg = CachedMessageModel(
            messageId = "m1",
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = RoleplayProtocol.ROLEPLAY_ROOM_ID,
            clientMessageId = null,
            senderId = "sekai:u1",
            senderName = "RinLin",
            senderAvatarUrl = "https://example.com/u1.png",
            content = "[Nako]哼，别吵了",
            createdAtMs = 1000L,
        )
        val resolvedAi = MessageIdentityResolver.resolve(aiMsg, OfficialServerPresets.NIGHTCORD)
        assertEquals("Nako", resolvedAi.displayAuthor)
        assertEquals(MessageIdentityBadge.AI, resolvedAi.badge)
        assertEquals("RinLin", resolvedAi.forwardedBy)
        assertEquals("哼，别吵了", resolvedAi.displayContent)

        val rpMsg = aiMsg.copy(messageId = "m2", content = "[角色:Amia]大家都在吗？")
        val resolvedRp = MessageIdentityResolver.resolve(rpMsg, OfficialServerPresets.NIGHTCORD)
        assertEquals("Amia", resolvedRp.displayAuthor)
        assertEquals(MessageIdentityBadge.ROLEPLAY, resolvedRp.badge)
        assertEquals("RinLin", resolvedRp.forwardedBy)
        assertEquals("https://nightcord.de5.net/icons/roleplay/amia.png", resolvedRp.displayAvatarUrl)
        assertEquals("大家都在吗？", resolvedRp.displayContent)
    }

    @Test
    fun quickSwitcherIndexesAndRanksDestinations() {
        val state = TwilightUiState(
            activeSlot = AccountSlotId(OfficialServerPresets.OFFICIAL_ID, "sekai:u1"),
            dmConversations = listOf(
                DmConversation(
                    id = "dm_1",
                    peer = ChatUserProfile(id = "sekai:kanade", displayName = "Kanade", authenticated = true),
                ),
            ),
            friends = listOf(
                SocialPerson(
                    profile = ChatUserProfile(id = "sekai:mafuyu", displayName = "Mafuyu", authenticated = true),
                    state = "friend",
                ),
            ),
        )
        val items = QuickSwitcherEngine.buildItems(state)
        assertTrue(items.any { it.kind == QuickSwitcherKind.PUBLIC_ROOM })
        assertTrue(items.any { it.kind == QuickSwitcherKind.DIRECT_MESSAGE && it.title == "Kanade" })
        assertTrue(items.any { it.kind == QuickSwitcherKind.FRIEND && it.title == "Mafuyu" })

        val dmMatches = QuickSwitcherEngine.filter(items, "kan")
        assertEquals("dm_1", dmMatches.first().id)

        val friendMatches = QuickSwitcherEngine.filter(items, "maf")
        assertEquals("sekai:mafuyu", friendMatches.first().id)
    }

    @Test
    fun mentionProtocolFormatsParsesCompletesAndDetectsSelfMentions() {
        // Wire format parity with Nightcord
        assertEquals(
            "<\$SEKAI:Mention:type=all:>",
            MentionProtocol.formatToken(MentionKind.ALL, "", "everyone"),
        )
        val userToken = MentionProtocol.formatToken(MentionKind.USER, "sekai:u1", "K : Kanade")
        assertEquals("<\$SEKAI:Mention:type=user;display=K%20%3A%20Kanade:sekai:u1>", userToken)
        assertEquals("@Guest", MentionProtocol.formatToken(MentionKind.USER, "", "Guest"))

        // Round-trip through SekaiMessageParser
        val parsed = SekaiMessageParser.parse("Hello $userToken!")
        val mentionSeg = parsed.segments.filterIsInstance<MessageSegment.Mention>().single()
        assertEquals("user", mentionSeg.mentionType)
        assertEquals("sekai:u1", mentionSeg.payload)
        assertEquals("K : Kanade", mentionSeg.display)

        // Active @query detection
        val q1 = MentionProtocol.findActiveQuery("hi @kan", 7)
        assertNotNull(q1)
        assertEquals(3, q1.atIndex)
        assertEquals("kan", q1.query)

        // Reject email addresses and inside SEKAI tokens
        assertNull(MentionProtocol.findActiveQuery("mail@example.com", 10))
        assertNull(MentionProtocol.findActiveQuery("<\$SEKAI:Mention:type=user:@foo", 29))

        // Apply candidate at cursor
        val candidate = MentionCandidate(
            kind = MentionKind.USER,
            id = "sekai:kanade",
            displayName = "Kanade",
            isOnline = true,
            authenticated = true,
        )
        val (updated, nextCursor) = MentionProtocol.applyCandidate("hi @kan!", q1, candidate)
        assertEquals("hi <\$SEKAI:Mention:type=user;display=Kanade:sekai:kanade> !", updated)
        assertEquals(updated.length - 1, nextCursor)

        // Candidate ordering & deduplication
        val candidates = MentionProtocol.buildCandidates(
            onlineMembers = listOf(ChatUserProfile(id = "sekai:k", displayName = "Kanade", authenticated = true)),
            offlineMembers = listOf(
                ChatUserProfile(id = "sekai:k", displayName = "Kanade", authenticated = true),
                ChatUserProfile(id = "sekai:m", displayName = "Mafuyu", authenticated = true),
            ),
            allowEveryone = true,
            query = "",
        )
        assertEquals(3, candidates.size)
        assertEquals(MentionKind.ALL, candidates[0].kind)
        assertEquals("Kanade", candidates[1].displayName)
        assertTrue(candidates[1].isOnline)
        assertEquals("Mafuyu", candidates[2].displayName)
        assertFalse(candidates[2].isOnline)

        // Self-mention highlight detection (including code/URL exclusion)
        assertTrue(MentionProtocol.isMentioningMe("Hi $userToken", "sekai:u1", "Other"))
        assertTrue(MentionProtocol.isMentioningMe("<\$SEKAI:Mention:type=all:> ping", "sekai:other", "Other"))
        assertTrue(MentionProtocol.isMentioningMe("hello @RinLin!", "sekai:u2", "RinLin"))
        assertFalse(MentionProtocol.isMentioningMe("check `@RinLin` in code", "sekai:u2", "RinLin"))
        assertFalse(MentionProtocol.isMentioningMe("https://example.com/@RinLin", "sekai:u2", "RinLin"))
    }

    @Test
    fun appLanguageAndWindowBoundsModelsValidate() {
        assertEquals(null, AppLanguage.SYSTEM.tag)
        assertEquals("zh-CN", AppLanguage.ZH_CN.tag)
        val bounds = DesktopWindowBounds(widthDp = 1440, heightDp = 900, xDp = 100, yDp = 80, maximized = false)
        assertEquals(1440, bounds.widthDp)
        assertEquals(900, bounds.heightDp)
    }

    @Test
    fun timelineScrollEnginePreservesPositionAndTracksUnreadMessages() {
        fun msg(
            id: String,
            ts: Long,
            senderId: String = "sekai:other",
            senderName: String = "Alice",
            state: DeliveryState = DeliveryState.SENT,
        ) = CachedMessageModel(
            messageId = id,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = "general",
            clientMessageId = null,
            senderId = senderId,
            senderName = senderName,
            senderAvatarUrl = null,
            content = "msg-$id",
            createdAtMs = ts,
            deliveryState = state,
        )

        val initialBatch = listOf(msg("m1", 1000L), msg("m2", 2000L))

        // 1. Initial load lands directly at bottom with zero unread count
        val u1 = TimelineScrollEngine.onMessagesUpdated(
            previous = TimelineScrollSnapshot(),
            messages = initialBatch,
            totalListItems = 3,
            isUserScrolling = false,
            currentUserId = "sekai:me",
            currentDisplayName = "RinLin",
            hasActiveStreaming = false,
        )
        assertEquals(TimelineScrollAction.JUMP_TO_BOTTOM, u1.action)
        assertEquals(0, u1.snapshot.unreadNewCount)
        assertTrue(u1.snapshot.wasAtBottom)

        // 2. Window resize / layout switch with unchanged messages keeps exact position
        val u2 = TimelineScrollEngine.onMessagesUpdated(
            previous = u1.snapshot,
            messages = initialBatch,
            totalListItems = 3,
            isUserScrolling = false,
            currentUserId = "sekai:me",
            currentDisplayName = "RinLin",
            hasActiveStreaming = false,
        )
        assertEquals(TimelineScrollAction.KEEP_POSITION, u2.action)
        assertEquals(0, u2.snapshot.unreadNewCount)

        // 3. User scrolls up (or shrinks window height) -> wasAtBottom becomes false
        val scrolledUp = TimelineScrollEngine.onViewportPositionChanged(
            previous = u2.snapshot,
            isAtBottom = false,
            layoutItemCount = 3,
            isUserScrolling = false,
        )
        assertFalse(scrolledUp.wasAtBottom)

        // 4. Older history prepended at top -> keeps position and does NOT increment unread
        val withOlder = listOf(msg("m0", 500L)) + initialBatch
        val u3 = TimelineScrollEngine.onMessagesUpdated(
            previous = scrolledUp,
            messages = withOlder,
            totalListItems = 4,
            isUserScrolling = false,
            currentUserId = "sekai:me",
            currentDisplayName = "RinLin",
            hasActiveStreaming = false,
        )
        assertEquals(TimelineScrollAction.KEEP_POSITION, u3.action)
        assertEquals(0, u3.snapshot.unreadNewCount)
        assertFalse(u3.snapshot.wasAtBottom)

        // 5. New incoming messages arrive while scrolled up -> keep position & increment unread
        val withNew = withOlder + listOf(msg("m3", 3000L), msg("m4", 4000L))
        val u4 = TimelineScrollEngine.onMessagesUpdated(
            previous = u3.snapshot,
            messages = withNew,
            totalListItems = 6,
            isUserScrolling = false,
            currentUserId = "sekai:me",
            currentDisplayName = "RinLin",
            hasActiveStreaming = false,
        )
        assertEquals(TimelineScrollAction.KEEP_POSITION, u4.action)
        assertEquals(2, u4.snapshot.unreadNewCount)
        assertFalse(u4.snapshot.wasAtBottom)

        // 6. Manual click on Jump to Latest clears unread and marks bottom
        val jumped = TimelineScrollEngine.onManualJumpToLatest(u4.snapshot, totalListItems = 6)
        assertEquals(0, jumped.unreadNewCount)
        assertTrue(jumped.wasAtBottom)

        // 7. Transient layout change before onMessagesUpdated does not clobber wasAtBottom
        val transientCheck = TimelineScrollEngine.onViewportPositionChanged(
            previous = jumped,
            isAtBottom = false,
            layoutItemCount = 7, // new message laid out before effect ran
            isUserScrolling = false,
        )
        assertTrue(transientCheck.wasAtBottom)

        // 8. Incoming message while already at bottom snaps directly without scroll animation
        val withM5 = withNew + msg("m5", 5000L)
        val u5 = TimelineScrollEngine.onMessagesUpdated(
            previous = transientCheck,
            messages = withM5,
            totalListItems = 7,
            isUserScrolling = false,
            currentUserId = "sekai:me",
            currentDisplayName = "RinLin",
            hasActiveStreaming = false,
        )
        assertEquals(TimelineScrollAction.JUMP_TO_BOTTOM, u5.action)
        assertEquals(0, u5.snapshot.unreadNewCount)

        // 9. Own pending send jumps to bottom; server echo after user scrolled up doesn't add unread
        val withPending = withM5 + msg("pending:1", 6000L, senderId = "sekai:me", senderName = "RinLin", state = DeliveryState.PENDING)
        val u6 = TimelineScrollEngine.onMessagesUpdated(
            previous = u5.snapshot.copy(wasAtBottom = false),
            messages = withPending,
            totalListItems = 8,
            isUserScrolling = false,
            currentUserId = "sekai:me",
            currentDisplayName = "RinLin",
            hasActiveStreaming = false,
        )
        assertEquals(TimelineScrollAction.JUMP_TO_BOTTOM, u6.action)
        assertEquals(0, u6.snapshot.unreadNewCount)

        val userScrolledUpAfterSend = u6.snapshot.copy(wasAtBottom = false)
        val withConfirmed = withM5 + msg("m6", 6050L, senderId = "sekai:me", senderName = "RinLin", state = DeliveryState.SENT)
        val u7 = TimelineScrollEngine.onMessagesUpdated(
            previous = userScrolledUpAfterSend,
            messages = withConfirmed,
            totalListItems = 8,
            isUserScrolling = false,
            currentUserId = "sekai:me",
            currentDisplayName = "RinLin",
            hasActiveStreaming = false,
        )
        assertEquals(TimelineScrollAction.KEEP_POSITION, u7.action)
        assertEquals(0, u7.snapshot.unreadNewCount)
    }

    @Test
    fun discordMessageGroupingRespectsWindowRepliesAndRoleplayIdentity() {
        val server = OfficialServerPresets.NIGHTCORD
        fun rpMsg(id: String, ts: Long, senderId: String, content: String) = CachedMessageModel(
            messageId = id,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = "nightcord-roleplay",
            clientMessageId = null,
            senderId = senderId,
            senderName = "RinLin",
            senderAvatarUrl = null,
            content = content,
            createdAtMs = ts,
        )

        val m1 = rpMsg("1", 1_000L, "sekai:u1", "Hello")
        val m2 = rpMsg("2", 60_000L, "sekai:u1", "Second line")
        val m3Reply = rpMsg("3", 70_000L, "sekai:u1", "<\$SEKAI:Reply:1000:> Replying")
        val m4Late = rpMsg("4", 1_000L + 8 * 60_000L, "sekai:u1", "Later")
        val m5Other = rpMsg("5", 65_000L, "sekai:u2", "Other user")
        val m6RoleK = rpMsg("6", 100_000L, "sekai:u1", "[角色:K]第一句")
        val m7RoleK2 = rpMsg("7", 120_000L, "sekai:u1", "[角色:K]第二句")
        val m8RoleYuki = rpMsg("8", 130_000L, "sekai:u1", "[角色:雪]换角色了")

        assertTrue(shouldGroupMessages(m1, m2, server))
        assertFalse(shouldGroupMessages(m2, m3Reply, server))
        assertFalse(shouldGroupMessages(m1, m4Late, server))
        assertFalse(shouldGroupMessages(m1, m5Other, server))
        assertTrue(shouldGroupMessages(m6RoleK, m7RoleK2, server))
        assertFalse(shouldGroupMessages(m7RoleK2, m8RoleYuki, server))
    }
}
