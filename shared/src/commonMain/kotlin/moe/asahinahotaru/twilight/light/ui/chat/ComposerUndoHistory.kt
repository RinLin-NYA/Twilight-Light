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

import kotlin.time.Clock

enum class EditCoalesceKind {
    NONE,
    INSERT,
    DELETE_BACKWARD,
    DELETE_FORWARD,
}

data class ComposerSnapshot(
    val text: String,
    val selectionStart: Int = text.length,
    val selectionEnd: Int = selectionStart,
)

/**
 * Reliable Undo/Redo stack for rich chat composers whose text is mutated both by
 * interactive typing and programmatically (formatting toolbar, mentions, stickers,
 * upload placeholders). Mirrors Nightcord's `InputHistory` (max 100 entries, 800ms
 * word-boundary coalescing, and placeholder resolution across history entries).
 */
class ComposerUndoHistory(
    initialText: String = "",
    val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    val coalesceMs: Long = DEFAULT_COALESCE_MS,
) {
    private data class Entry(
        var text: String,
        var start: Int,
        var end: Int,
        var kind: EditCoalesceKind,
        var timeMs: Long,
    )

    private val stack = mutableListOf(
        Entry(
            text = initialText,
            start = initialText.length,
            end = initialText.length,
            kind = EditCoalesceKind.NONE,
            timeMs = 0L,
        ),
    )
    private var index: Int = 0

    val canUndo: Boolean get() = index > 0
    val canRedo: Boolean get() = index < stack.lastIndex
    val size: Int get() = stack.size

    val current: ComposerSnapshot
        get() = stack[index].toSnapshot()

    fun reset(
        text: String = "",
        selectionStart: Int = text.length,
        selectionEnd: Int = selectionStart,
    ) {
        val clampedStart = selectionStart.coerceIn(0, text.length)
        val clampedEnd = selectionEnd.coerceIn(0, text.length)
        stack.clear()
        stack += Entry(text, clampedStart, clampedEnd, EditCoalesceKind.NONE, 0L)
        index = 0
    }

    fun recordUserEdit(
        text: String,
        selectionStart: Int = text.length,
        selectionEnd: Int = selectionStart,
        nowMs: Long = Clock.System.now().toEpochMilliseconds(),
    ) {
        val start = selectionStart.coerceIn(0, text.length)
        val end = selectionEnd.coerceIn(0, text.length)
        val cur = stack[index]
        if (cur.text == text) {
            cur.start = start
            cur.end = end
            return
        }
        val kind = classifyDelta(cur, text, start, end)
        if (index == stack.lastIndex && canCoalesce(cur, kind, text, start, end, nowMs)) {
            cur.text = text
            cur.start = start
            cur.end = end
            cur.timeMs = nowMs
            return
        }
        pushEntry(Entry(text, start, end, kind, nowMs))
    }

    fun recordProgrammaticEdit(
        text: String,
        selectionStart: Int = text.length,
        selectionEnd: Int = selectionStart,
        nowMs: Long = Clock.System.now().toEpochMilliseconds(),
    ) {
        val start = selectionStart.coerceIn(0, text.length)
        val end = selectionEnd.coerceIn(0, text.length)
        val cur = stack[index]
        if (cur.text == text) {
            cur.start = start
            cur.end = end
            return
        }
        pushEntry(Entry(text, start, end, EditCoalesceKind.NONE, nowMs))
    }

    /**
     * Replaces an active upload [placeholder] across all history entries with [replacement]
     * (or empty string on failure), adjusting selection offsets and collapsing consecutive duplicates.
     */
    fun resolvePlaceholder(placeholder: String, replacement: String) {
        if (placeholder.isEmpty()) return
        val delta = replacement.length - placeholder.length
        for (entry in stack) {
            val idx = entry.text.indexOf(placeholder)
            if (idx < 0) continue
            val endOfPlaceholder = idx + placeholder.length
            entry.text = entry.text.substring(0, idx) + replacement + entry.text.substring(endOfPlaceholder)
            entry.start = adjustOffset(entry.start, idx, endOfPlaceholder, replacement.length, delta)
                .coerceIn(0, entry.text.length)
            entry.end = adjustOffset(entry.end, idx, endOfPlaceholder, replacement.length, delta)
                .coerceIn(0, entry.text.length)
        }
        var i = stack.lastIndex
        while (i > 0) {
            if (stack[i].text == stack[i - 1].text) {
                stack.removeAt(i)
                if (index >= i) index = (index - 1).coerceAtLeast(0)
            }
            i--
        }
    }

    fun undo(): ComposerSnapshot? {
        if (!canUndo) return null
        index -= 1
        return stack[index].toSnapshot()
    }

    fun redo(): ComposerSnapshot? {
        if (!canRedo) return null
        index += 1
        return stack[index].toSnapshot()
    }

    private fun pushEntry(entry: Entry) {
        while (stack.lastIndex > index) {
            stack.removeAt(stack.lastIndex)
        }
        stack += entry
        if (stack.size > maxEntries) {
            val overflow = stack.size - maxEntries
            repeat(overflow) { stack.removeAt(0) }
            index = (index - overflow).coerceAtLeast(0)
        } else {
            index = stack.lastIndex
        }
    }

    private fun classifyDelta(prev: Entry, nextText: String, nextStart: Int, nextEnd: Int): EditCoalesceKind {
        if (nextStart != nextEnd) return EditCoalesceKind.NONE
        val delta = nextText.length - prev.text.length
        return when {
            delta in 1..2 && nextStart == prev.end + delta &&
                nextText.startsWith(prev.text.substring(0, prev.end.coerceAtMost(prev.text.length))) -> {
                EditCoalesceKind.INSERT
            }
            delta in -2..-1 && nextStart == prev.start + delta -> EditCoalesceKind.DELETE_BACKWARD
            delta in -2..-1 && nextStart == prev.start -> EditCoalesceKind.DELETE_FORWARD
            else -> EditCoalesceKind.NONE
        }
    }

    private fun canCoalesce(
        prev: Entry,
        nextKind: EditCoalesceKind,
        nextText: String,
        nextStart: Int,
        nextEnd: Int,
        nowMs: Long,
    ): Boolean {
        if (nextKind == EditCoalesceKind.NONE || prev.kind != nextKind) return false
        if (nowMs - prev.timeMs > coalesceMs) return false
        if (nextStart != nextEnd) return false
        return when (nextKind) {
            EditCoalesceKind.INSERT -> {
                val added = nextText.length - prev.text.length
                if (added !in 1..2 || nextStart != prev.end + added) return false
                val inserted = nextText.substring(prev.end, nextStart)
                if (inserted.any { it == '\r' || it == '\n' }) return false
                val prevChar = if (prev.end > 0 && prev.end <= prev.text.length) prev.text[prev.end - 1] else null
                if (prevChar != null && prevChar.isWhitespace() && inserted.none { it.isWhitespace() }) {
                    return false
                }
                true
            }
            EditCoalesceKind.DELETE_BACKWARD -> {
                val removed = prev.text.length - nextText.length
                removed in 1..2 && nextStart == prev.start - removed
            }
            EditCoalesceKind.DELETE_FORWARD -> {
                val removed = prev.text.length - nextText.length
                removed in 1..2 && nextStart == prev.start
            }
            EditCoalesceKind.NONE -> false
        }
    }

    private fun adjustOffset(
        offset: Int,
        idx: Int,
        endOfPlaceholder: Int,
        replacementLen: Int,
        delta: Int,
    ): Int = when {
        offset >= endOfPlaceholder -> offset + delta
        offset > idx -> idx + replacementLen
        else -> offset
    }

    private fun Entry.toSnapshot() = ComposerSnapshot(text = text, selectionStart = start, selectionEnd = end)

    companion object {
        const val DEFAULT_MAX_ENTRIES = 100
        const val DEFAULT_COALESCE_MS = 800L
    }
}
