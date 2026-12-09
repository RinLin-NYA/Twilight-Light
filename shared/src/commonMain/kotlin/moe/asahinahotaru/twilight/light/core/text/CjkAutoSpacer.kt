/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.text

/**
 * Clean-room CJK/Latin spacing formatter that inserts a single space between CJK ideographs
 * and adjacent ASCII letters/digits while preserving SEKAI v2 tags, URLs, and code spans.
 */
object CjkAutoSpacer {
    private val PROTECTED_TOKEN_REGEX = Regex(
        pattern = """(```[\s\S]*?```|`[^`\n]+`|<\${'$'}SEKAI:[^>]+>|https?://\S+)""",
    )

    fun format(input: String): String {
        if (input.length < 2) return input
        val result = StringBuilder(input.length + 8)
        var cursor = 0
        for (match in PROTECTED_TOKEN_REGEX.findAll(input)) {
            if (match.range.first > cursor) {
                appendSpacedPlainText(result, input.substring(cursor, match.range.first))
            }
            result.append(match.value)
            cursor = match.range.last + 1
        }
        if (cursor < input.length) {
            appendSpacedPlainText(result, input.substring(cursor))
        }
        return result.toString()
    }

    private fun appendSpacedPlainText(out: StringBuilder, text: String) {
        for (i in text.indices) {
            val ch = text[i]
            if (i > 0) {
                val prev = text[i - 1]
                if ((isCjk(prev) && isLatinOrDigit(ch)) || (isLatinOrDigit(prev) && isCjk(ch))) {
                    out.append(' ')
                }
            }
            out.append(ch)
        }
    }

    private fun isCjk(c: Char): Boolean {
        val code = c.code
        return code in 0x4E00..0x9FFF ||
            code in 0x3400..0x4DBF ||
            code in 0x3040..0x30FF ||
            code in 0xAC00..0xD7AF
    }

    private fun isLatinOrDigit(c: Char): Boolean =
        c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9'
}
