/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.renderer.ast

sealed interface MessageSegment {
    data class PlainText(val text: String) : MessageSegment
    data class Bold(val text: String) : MessageSegment
    data class Italic(val text: String) : MessageSegment
    data class Strikethrough(val text: String) : MessageSegment
    data class InlineCode(val code: String) : MessageSegment
    data class Link(val label: String, val url: String) : MessageSegment

    data class FormattedText(
        val text: String,
        val colorHex: String? = null,
        val spoiler: Boolean = false,
        val preserveColor: Boolean = false,
        val children: List<MessageSegment> = emptyList(),
    ) : MessageSegment

    data class Stamp(
        val code: String,
        val custom: Boolean = false,
        val standalone: Boolean = false,
    ) : MessageSegment

    data class Emoji(
        val shortcode: String,
        val url: String,
        val unicode: String? = null,
    ) : MessageSegment

    data class Mention(
        val mentionType: String,
        val payload: String,
        val display: String?,
    ) : MessageSegment

    data class ReplyRef(
        val timestampMs: Long,
        val isSeq: Boolean = false,
    ) : MessageSegment

    data class Blockquote(
        val text: String,
    ) : MessageSegment

    data class ImageItem(
        val uuid: String,
        val width: Int? = null,
        val height: Int? = null,
        val name: String = "image",
        val alt: String? = null,
        val spoiler: Boolean = false,
        val directUrl: String? = null,
    ) : MessageSegment

    data class FileItem(
        val uuid: String,
        val mimeType: String,
        val name: String,
        val sizeKb: Double? = null,
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val durationSec: Double? = null,
        val directUrl: String? = null,
    ) : MessageSegment

    data class EmbedCard(
        val url: String,
        val title: String? = null,
        val description: String? = null,
        val domain: String? = null,
        val thumb: String? = null,
        val colorHex: String? = null,
    ) : MessageSegment

    data class CodeBlock(
        val code: String,
        val language: String = "plain",
        val fileName: String? = null,
        val highlightLines: String? = null,
        val collapsed: Boolean = false,
    ) : MessageSegment

    data class UnknownToken(
        val type: String,
        val raw: String,
    ) : MessageSegment
}

data class ParsedMessage(
    val segments: List<MessageSegment>,
) {
    val isSingleStandaloneStamp: Boolean
        get() = segments.size == 1 && (segments.first() as? MessageSegment.Stamp)?.standalone == true

    val isStandaloneStampsOnly: Boolean
        get() = segments.isNotEmpty() && segments.all { (it as? MessageSegment.Stamp)?.standalone == true }
}
