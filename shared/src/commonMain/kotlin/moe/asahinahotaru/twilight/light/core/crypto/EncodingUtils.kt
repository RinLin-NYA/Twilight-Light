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

    private val BASE64_URL_ENCODE =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_".toCharArray()

    private val HEX_CHARS = "0123456789ABCDEF".toCharArray()

    fun encodeBase64UrlNoPadding(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xff
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xff else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xff else 0
            val rem = bytes.size - i

            sb.append(BASE64_URL_ENCODE[b0 ushr 2])
            sb.append(BASE64_URL_ENCODE[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (rem > 1) {
                sb.append(BASE64_URL_ENCODE[((b1 and 0x0f) shl 2) or (b2 ushr 6)])
            }
            if (rem > 2) {
                sb.append(BASE64_URL_ENCODE[b2 and 0x3f])
            }
            i += 3
        }
        return sb.toString()
    }

    fun parseQueryParams(uri: String): Map<String, String> {
        val queryStart = uri.indexOf('?')
        if (queryStart < 0) return emptyMap()
        val fragmentStart = uri.indexOf('#', startIndex = queryStart + 1)
        val rawQuery = if (fragmentStart >= 0) {
            uri.substring(queryStart + 1, fragmentStart)
        } else {
            uri.substring(queryStart + 1)
        }
        if (rawQuery.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            if (eq < 0) {
                result[percentDecode(pair)] = ""
            } else {
                val key = percentDecode(pair.substring(0, eq))
                val value = percentDecode(pair.substring(eq + 1))
                result[key] = value
            }
        }
        return result
    }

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
