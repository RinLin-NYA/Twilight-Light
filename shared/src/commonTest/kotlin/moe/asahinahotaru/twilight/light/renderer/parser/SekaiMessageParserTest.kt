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
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
