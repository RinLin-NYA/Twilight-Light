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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SekaiComposerRepairTest {

    @Test
    fun repairsFullWidthSingleColonEmbedUrlAndMultilineClosers() {
        // Full-width IME punctuation & separators
        assertEquals(
            "<\$SEKAI:Format:color=ff5500;spoiler=true:secret>",
            SekaiComposerRepair.repairSekaiV2("＜＄SEKAI：Format：color＝ff5500；spoiler＝true：secret＞"),
        )

        // Single-colon shorthand for known types
        assertEquals(
            "<\$SEKAI:Reply::1700000000000>",
            SekaiComposerRepair.repairSekaiV2("<\$SEKAI:Reply:1700000000000>"),
        )
        assertEquals(
            "<\$SEKAI:Stamp::stamp0001>",
            SekaiComposerRepair.repairSekaiV2("<\$SEKAI:Stamp:stamp0001>"),
        )

        // Missing empty description colon before URL in Embed
        assertEquals(
            "<\$SEKAI:Embed::https://example.com/page>",
            SekaiComposerRepair.repairSekaiV2("<\$SEKAI:Embed:https://example.com/page>"),
        )

        // Multi-line closing tag typos normalized to <&SEKAI>
        val multilineInput = "<\$SEKAI:Code:lang=kt>\nval x = 1\n</SEKAI>"
        assertEquals(
            "<\$SEKAI:Code:lang=kt>\nval x = 1\n<&SEKAI>",
            SekaiComposerRepair.repairSekaiV2(multilineInput),
        )
    }

    @Test
    fun protectsFencedAndInlineCodeSpansFromRepair() {
        val raw = "Example `<\$SEKAI:Reply:123>` and:\n```\n＜＄SEKAI：Embed：https://example.com＞\n```"
        assertEquals(raw, SekaiComposerRepair.repairSekaiV2(raw))
    }

    @Test
    fun stripsEmptyBracketsAndDetectsSpoilerIssues() {
        assertEquals("hello world", SekaiComposerRepair.stripEmptyBrackets("hello [] world"))
        assertEquals("code `[]` stays", SekaiComposerRepair.stripEmptyBrackets("code `[]` stays"))

        assertNull(SekaiComposerRepair.unclosedSpoiler("||valid spoiler|| and `||`"))
        assertEquals(SpoilerIssue.UNCLOSED, SekaiComposerRepair.unclosedSpoiler("oops ||unclosed"))
        assertEquals(SpoilerIssue.MULTILINE, SekaiComposerRepair.unclosedSpoiler("||line1\nline2||"))

        val prepared = SekaiComposerRepair.prepareForSend("  []  ")
        assertTrue(prepared.emptyAfterCleanup)

        val stampPrepared = SekaiComposerRepair.prepareForSend("[stamp_0806] hi")
        assertEquals("[stamp:0806] hi", stampPrepared.text)
    }
}
