/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ComposerUndoHistoryTest {

    @Test
    fun coalescesTypingWithinWindowAndBreaksOnWordBoundaryOrTimeout() {
        val history = ComposerUndoHistory("")
        var t = 1000L
        history.recordUserEdit("h", 1, 1, nowMs = t)
        t += 100L
        history.recordUserEdit("he", 2, 2, nowMs = t)
        t += 100L
        history.recordUserEdit("hey", 3, 3, nowMs = t)
        // Still coalesced into a single typing group after ""
        assertEquals(2, history.size)

        // Word boundary after space starts a new undo group
        t += 100L
        history.recordUserEdit("hey ", 4, 4, nowMs = t)
        t += 100L
        history.recordUserEdit("hey t", 5, 5, nowMs = t)
        t += 100L
        history.recordUserEdit("hey th", 6, 6, nowMs = t)
        assertEquals(3, history.size)

        // Undo steps word-by-word
        val u1 = history.undo()
        assertEquals("hey ", u1?.text)
        val u2 = history.undo()
        assertEquals("", u2?.text)
        assertFalse(history.canUndo)
        assertNull(history.undo())

        // Redo restores forward
        val r1 = history.redo()
        assertEquals("hey ", r1?.text)
        val r2 = history.redo()
        assertEquals("hey th", r2?.text)
        assertFalse(history.canRedo)
    }

    @Test
    fun programmaticEditsAndPlaceholderResolutionPreserveHistory() {
        val history = ComposerUndoHistory("hello")
        history.recordProgrammaticEdit("hello [Uploading photo.png...]", 30, 30, nowMs = 2000L)
        history.recordUserEdit("hello [Uploading photo.png...] !", 32, 32, nowMs = 3000L)

        // Upload finishes -> placeholder replaced across all stack frames
        history.resolvePlaceholder("[Uploading photo.png...]", "<\$SEKAI:Image::uuid-1>")
        assertEquals("hello <\$SEKAI:Image::uuid-1> !", history.current.text)
        val prev = history.undo()
        assertEquals("hello <\$SEKAI:Image::uuid-1>", prev?.text)
        val orig = history.undo()
        assertEquals("hello", orig?.text)

        // Failed upload strips placeholder and collapses duplicate frames
        val h2 = ComposerUndoHistory("draft")
        h2.recordProgrammaticEdit("draft [Uploading a.png...]", 26, 26, nowMs = 1000L)
        h2.resolvePlaceholder(" [Uploading a.png...]", "")
        assertEquals("draft", h2.current.text)
        assertFalse(h2.canUndo)
    }

    @Test
    fun respectsMaxEntriesCap() {
        val history = ComposerUndoHistory("", maxEntries = 5)
        for (i in 1..10) {
            history.recordProgrammaticEdit("step-$i", nowMs = i * 2000L)
        }
        assertEquals(5, history.size)
        assertTrue(history.canUndo)
        assertEquals("step-10", history.current.text)
    }
}
