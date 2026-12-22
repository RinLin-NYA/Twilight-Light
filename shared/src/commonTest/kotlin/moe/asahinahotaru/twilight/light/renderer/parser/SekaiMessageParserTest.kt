/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.renderer.parser

import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertClassifier
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SekaiMessageParserTest {

    @Test
    fun parsesFormatBase64SpoilerAndColor() {
        val raw = "<\$SEKAI:Format:color=ff5500;spoiler=true;preserve=true;enc=base64:SGVsbG8gV29ybGQ=>"
        val parsed = SekaiMessageParser.parse(raw)
        assertEquals(1, parsed.segments.size)
        val formatted = assertIs<MessageSegment.FormattedText>(parsed.segments.single())
        assertEquals("Hello World", formatted.text)
        assertEquals("ff5500", formatted.colorHex)
        assertTrue(formatted.spoiler)
        assertTrue(formatted.preserveColor)
    }

    @Test
    fun parsesSingleStandaloneStampAndInlineStamp() {
        val standalone = SekaiMessageParser.parse("  <\$SEKAI:Stamp::kanade_sleep>  ")
        assertTrue(standalone.isSingleStandaloneStamp)
        val stamp = assertIs<MessageSegment.Stamp>(standalone.segments.single())
        assertEquals("kanade_sleep", stamp.code)
        assertTrue(stamp.standalone)

        val inline = SekaiMessageParser.parse("Good night [kanade_sleep]!")
        assertEquals(3, inline.segments.size)
        val inlineStamp = assertIs<MessageSegment.Stamp>(inline.segments[1])
        assertEquals("kanade_sleep", inlineStamp.code)
        assertEquals(false, inlineStamp.standalone)

        val shortPunctuation = SekaiMessageParser.parse("[ena_什么？！]")
        assertTrue(shortPunctuation.isSingleStandaloneStamp)
        val punctStamp = assertIs<MessageSegment.Stamp>(shortPunctuation.segments.single())
        assertEquals("ena_什么？！", punctStamp.code)

        val plainBracket = SekaiMessageParser.parse("[not a sticker]")
        assertIs<MessageSegment.PlainText>(plainBracket.segments.single())
    }

    @Test
    fun parsesMultiLineCodeBlockAndPercentDecodedFile() {
        val raw = """
            <${'$'}SEKAI:Code:lang=kotlin;name=hello%20world.kt;lines=1-2>
            fun main() {
                println("SEKAI")
            }
            <&SEKAI>
            <${'$'}SEKAI:Files:name=report%3Bfinal%3Dv2.pdf;type=application/pdf;size=1024:abcd-uuid>
        """.trimIndent()

        val parsed = SekaiMessageParser.parse(raw)
        val code = parsed.segments.filterIsInstance<MessageSegment.CodeBlock>().single()
        assertEquals("kotlin", code.language)
        assertEquals("hello world.kt", code.fileName)
        assertEquals("1-2", code.highlightLines)
        assertTrue(code.code.contains("println(\"SEKAI\")"))

        val file = parsed.segments.filterIsInstance<MessageSegment.FileItem>().single()
        assertEquals("report;final=v2.pdf", file.name)
        assertEquals("application/pdf", file.mimeType)
        assertEquals("abcd-uuid", file.uuid)
    }

    @Test
    fun parsesReplyMentionEmbedImageAndMarkdownCoexistence() {
        val raw = "<\$SEKAI:Reply::1719849600000> **Hello** <\$SEKAI:Mention:type=ai;display=Nako:Nako> " +
            "[docs](https://docs.nightcord.de5.net) `code` " +
            "<\$SEKAI:Image:w=1920;h=1080;spoiler=true:img-uuid-1>"
        val parsed = SekaiMessageParser.parse(raw)

        val reply = parsed.segments.filterIsInstance<MessageSegment.ReplyRef>().single()
        assertEquals(1719849600000L, reply.timestampMs)

        val bold = parsed.segments.filterIsInstance<MessageSegment.Bold>().single()
        assertEquals("Hello", bold.text)

        val mention = parsed.segments.filterIsInstance<MessageSegment.Mention>().single()
        assertEquals("ai", mention.mentionType)
        assertEquals("Nako", mention.display)

        val link = parsed.segments.filterIsInstance<MessageSegment.Link>().single()
        assertEquals("docs", link.label)
        assertEquals("https://docs.nightcord.de5.net", link.url)

        val inlineCode = parsed.segments.filterIsInstance<MessageSegment.InlineCode>().single()
        assertEquals("code", inlineCode.code)

        val image = parsed.segments.filterIsInstance<MessageSegment.ImageItem>().single()
        assertEquals("img-uuid-1", image.uuid)
        assertEquals(1920, image.width)
        assertTrue(image.spoiler)
    }

    @Test
    fun handlesUnknownVendorExtensionGracefully() {
        val raw = "<\$SEKAI:X-Dice:faces=20:d20>"
        val parsed = SekaiMessageParser.parse(raw)
        val unknown = assertIs<MessageSegment.UnknownToken>(parsed.segments.single())
        assertEquals("X-Dice", unknown.type)
    }

    @Test
    fun resolvesResourceUrlsFromServerProfile() {
        val server = OfficialServerPresets.NIGHTCORD
        assertEquals(
            "https://r2.nightcord.de5.net/images/abc-123",
            SekaiResourceResolver.resolveImageUrl(server, "abc-123"),
        )
        assertEquals(
            "https://sticker.nightcord.de5.net/stickers/kanade/hello.png",
            SekaiResourceResolver.resolveStampUrl(server, "kanade_hello", custom = false),
        )
        assertEquals(
            "https://sticker.nightcord.de5.net/stickers/stamp0042.png",
            SekaiResourceResolver.resolveStampUrl(server, "stamp_0042", custom = false),
        )
        assertEquals(
            "https://r2.nightcord.de5.net/stickers/custom-uuid",
            SekaiResourceResolver.resolveStampUrl(server, "custom-uuid", custom = true),
        )
    }

    @Test
    fun protectsInlineCodeFromFormattingAndSpoilerMarkers() {
        val raw = "Use `**not bold**` and `||not spoiler||` then **real bold**"
        val parsed = SekaiMessageParser.parse(raw)
        val codes = parsed.segments.filterIsInstance<MessageSegment.InlineCode>()
        assertEquals(listOf("**not bold**", "||not spoiler||"), codes.map { it.code })
        val bolds = parsed.segments.filterIsInstance<MessageSegment.Bold>()
        assertEquals(listOf("real bold"), bolds.map { it.text })
        assertTrue(parsed.segments.filterIsInstance<MessageSegment.FormattedText>().none { it.spoiler })
    }

    @Test
    fun parsesNestedFormattingInsideSpoilersAndKeepsUrlsPlainText() {
        val raw = "||**bold** *italic* `code` [knd_hi] https://example.com||"
        val parsed = SekaiMessageParser.parse(raw)
        val spoiler = assertIs<MessageSegment.FormattedText>(parsed.segments.single())
        assertTrue(spoiler.spoiler)
        assertTrue(spoiler.children.any { it is MessageSegment.Bold && it.text == "bold" })
        assertTrue(spoiler.children.any { it is MessageSegment.Italic && it.text == "italic" })
        assertTrue(spoiler.children.any { it is MessageSegment.InlineCode && it.code == "code" })
        assertTrue(spoiler.children.any { it is MessageSegment.Stamp && it.code == "knd_hi" })
        // URLs inside spoilers stay plain text, never clickable Links
        assertTrue(spoiler.children.none { it is MessageSegment.Link })
        assertTrue(spoiler.children.filterIsInstance<MessageSegment.PlainText>().any { "https://example.com" in it.text })
    }

    @Test
    fun marksMultiLineStickerOnlyMessagesAsUniformStandaloneStamps() {
        val raw = "[knd_hi]\n[mfy_ok]\n  [ena_wow]"
        val parsed = SekaiMessageParser.parse(raw)
        assertTrue(parsed.isStandaloneStampsOnly)
        assertFalse(parsed.isSingleStandaloneStamp)
        assertEquals(3, parsed.segments.size)
        assertTrue(parsed.segments.all { it is MessageSegment.Stamp && it.standalone })
    }

    @Test
    fun masksInlineAndStructuredBase64SpoilersInDerivedPreviews() {
        val base64Secret = "SGVsbG8gV29ybGQ=" // "Hello World"
        val raw = "Before ||secret inline|| and <\$SEKAI:Format:spoiler=true;enc=base64:$base64Secret> and `||code||`"
        val masked = SekaiMessageParser.maskSpoilers(raw)
        assertFalse("secret inline" in masked)
        assertFalse("Hello World" in masked)
        assertFalse(base64Secret in masked)
        assertTrue("`||code||`" in masked)

        val preview = MessageAlertClassifier.plainPreview(raw)
        assertFalse("secret inline" in preview)
        assertFalse("Hello World" in preview)
        assertTrue("[Spoiler]" in preview)

        val revealedPreview = MessageAlertClassifier.plainPreview(raw, maskSpoilers = false)
        assertTrue("secret inline" in revealedPreview)
        assertTrue("Hello World" in revealedPreview)
        assertFalse("||" in revealedPreview.replace("`||code||`", ""))
    }

    @Test
    fun resolvesNightcordOriginalImageWithDownloadQueryAndPreviewWithWidth() {
        val bare = "https://r2.nightcord.de5.net/images/11111111-2222-3333-4444-555555555555"
        val preview = "https://r2.nightcord.de5.net/images/11111111-2222-3333-4444-555555555555?preview=1&w=960"
        assertEquals("$bare?download=1", SekaiResourceResolver.resolveOriginalImageUrl(bare))
        assertEquals("$bare?download=1", SekaiResourceResolver.resolveOriginalImageUrl(preview))
        assertEquals("$bare?preview=1&w=1600", SekaiResourceResolver.resolvePreviewImageUrl(bare, 1600))

        val external = "https://example.com/photo.png"
        assertEquals(external, SekaiResourceResolver.resolveOriginalImageUrl(external))
        assertEquals(external, SekaiResourceResolver.resolvePreviewImageUrl(external, 1600))
    }

    @Test
    fun managedRoomRenewalReadyWithoutMembersMarksNoMembersSnapshot() {
        val renewalJson = """
            {
              "type": "ready",
              "room": {"id": "r_test123", "name": "Test"},
              "role": "member",
              "user": {"id": "sekai:u1", "displayName": "Alice", "authenticated": true},
              "visibility": "online",
              "authExpiresAt": 9999999999,
              "online": ["sekai:u1"],
              "latestSeq": 42
            }
        """.trimIndent()
        val event = moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSocketClient.parseFrame(renewalJson)
        val ready = assertIs<moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomEvent.Ready>(event)
        assertFalse(ready.hasMembersSnapshot)
        assertFalse(ready.hasHistoryPayload)
        assertEquals(setOf("sekai:u1"), ready.onlineIds)
    }
}
