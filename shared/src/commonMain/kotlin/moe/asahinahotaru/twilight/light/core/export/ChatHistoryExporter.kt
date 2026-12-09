/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.export

import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import kotlin.time.Instant

enum class ExportFormat(val extension: String, val mimeType: String) {
    MARKDOWN("md", "text/markdown"),
    JSON("json", "application/json"),
}

@Serializable
private data class ExportedMessageItem(
    val messageId: String,
    val senderId: String? = null,
    val senderName: String,
    val createdAtMs: Long,
    val content: String,
)

@Serializable
private data class ExportedChannelDocument(
    val serverName: String,
    val channelTitle: String,
    val exportedAtMs: Long,
    val messageCount: Int,
    val messages: List<ExportedMessageItem>,
)

object ChatHistoryExporter {
    fun buildSuggestedFileName(channelTitle: String, format: ExportFormat): String {
        val safe = channelTitle
            .trim()
            .replace(Regex("""[^\w\u4e00-\u9fff\-]+"""), "_")
            .trim('_')
            .ifBlank { "channel" }
            .take(40)
        return "twilight_${safe}_history.${format.extension}"
    }

    fun export(
        format: ExportFormat,
        serverName: String,
        channelTitle: String,
        messages: List<CachedMessageModel>,
        exportedAtMs: Long,
    ): String = when (format) {
        ExportFormat.MARKDOWN -> exportMarkdown(serverName, channelTitle, messages, exportedAtMs)
        ExportFormat.JSON -> exportJson(serverName, channelTitle, messages, exportedAtMs)
    }

    fun exportMarkdown(
        serverName: String,
        channelTitle: String,
        messages: List<CachedMessageModel>,
        exportedAtMs: Long,
    ): String = buildString {
        appendLine("# $channelTitle")
        appendLine()
        appendLine("- Server: $serverName")
        appendLine("- Exported: ${formatIsoTimestamp(exportedAtMs)}")
        appendLine("- Messages: ${messages.size}")
        appendLine()
        appendLine("---")
        appendLine()
        for (msg in messages) {
            appendLine("### ${msg.senderName} · ${formatIsoTimestamp(msg.createdAtMs)}")
            appendLine()
            appendLine(msg.content)
            appendLine()
        }
    }

    fun exportJson(
        serverName: String,
        channelTitle: String,
        messages: List<CachedMessageModel>,
        exportedAtMs: Long,
    ): String {
        val doc = ExportedChannelDocument(
            serverName = serverName,
            channelTitle = channelTitle,
            exportedAtMs = exportedAtMs,
            messageCount = messages.size,
            messages = messages.map { msg ->
                ExportedMessageItem(
                    messageId = msg.messageId,
                    senderId = msg.senderId,
                    senderName = msg.senderName,
                    createdAtMs = msg.createdAtMs,
                    content = msg.content,
                )
            },
        )
        return TwilightJson.encodeToString(ExportedChannelDocument.serializer(), doc)
    }

    private fun formatIsoTimestamp(epochMs: Long): String {
        val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
        val y = dt.year.toString().padStart(4, '0')
        val m = dt.month.number.toString().padStart(2, '0')
        val d = dt.day.toString().padStart(2, '0')
        val hh = dt.hour.toString().padStart(2, '0')
        val mm = dt.minute.toString().padStart(2, '0')
        val ss = dt.second.toString().padStart(2, '0')
        return "$y-$m-$d $hh:$mm:$ss"
    }
}
