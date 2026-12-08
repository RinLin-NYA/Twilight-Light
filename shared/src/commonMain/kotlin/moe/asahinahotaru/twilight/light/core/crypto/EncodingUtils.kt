/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.crypto

/**
 * RFC 4648 Base64 and RFC 3986 percent-encoding helpers for SEKAI v2 tokens and URLs.
 */
object EncodingUtils {
    private val BASE64_DECODE = IntArray(256) { -1 }.apply {
        for (c in 'A'..'Z') this[c.code] = c - 'A'
        for (c in 'a'..'z') this[c.code] = c - 'a' + 26
        for (c in '0'..'9') this[c.code] = c - '0' + 52
        this['+'.code] = 62
        this['/'.code] = 63
        this['-'.code] = 62
        this['_'.code] = 63
    }

    private val HEX_CHARS = "0123456789ABCDEF".toCharArray()

    fun decodeBase64ToString(encoded: String): String? {
        val bytes = decodeBase64(encoded) ?: return null
        return bytes.decodeToString()
    }

    fun decodeBase64(encoded: String): ByteArray? {
        val clean = buildString(encoded.length) {
            for (ch in encoded) {
                if (!ch.isWhitespace()) append(ch)
            }
        }
        if (clean.isEmpty()) return ByteArray(0)
        val out = ByteArray((clean.length * 3) / 4 + 2)
        var outIdx = 0
        var buffer = 0
        var bits = 0

        for (ch in clean) {
            if (ch == '=') break
            val code = ch.code
            if (code >= 256) return null
            val v = BASE64_DECODE[code]
            if (v < 0) return null
            buffer = (buffer shl 6) or v
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out[outIdx++] = ((buffer ushr bits) and 0xff).toByte()
            }
        }
        return out.copyOf(outIdx)
    }

    fun percentDecode(input: String): String {
        if ('%' !in input && '+' !in input) return input
        val out = ByteArray(input.length * 3)
        var outIdx = 0
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch == '+' -> {
                    out[outIdx++] = ' '.code.toByte()
                    i++
                }
                ch == '%' && i + 2 < input.length -> {
                    val hi = hexVal(input[i + 1])
                    val lo = hexVal(input[i + 2])
                    if (hi >= 0 && lo >= 0) {
                        out[outIdx++] = ((hi shl 4) or lo).toByte()
                        i += 3
                    } else {
                        out[outIdx++] = '%'.code.toByte()
                        i++
                    }
                }
                else -> {
                    val utf8 = ch.toString().encodeToByteArray()
                    utf8.copyInto(out, outIdx)
                    outIdx += utf8.size
                    i++
                }
            }
        }
        return out.copyOf(outIdx).decodeToString()
    }

    fun urlEncodePathSegment(segment: String): String {
        val bytes = segment.encodeToByteArray()
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val unsigned = b.toInt() and 0xff
            val ch = unsigned.toChar()
            val safe = (ch in 'A'..'Z') || (ch in 'a'..'z') || (ch in '0'..'9') ||
                ch == '-' || ch == '_' || ch == '.' || ch == '~'
            if (safe) {
                sb.append(ch)
            } else {
                sb.append('%')
                sb.append(HEX_CHARS[unsigned ushr 4])
                sb.append(HEX_CHARS[unsigned and 0x0f])
            }
        }
        return sb.toString()
    }

    private fun hexVal(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }
}
