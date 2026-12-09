/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.logging

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

enum class LogLevel {
    INFO,
    WARN,
    ERROR,
}

data class ClientLogEntry(
    val timestampMs: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
)

/**
 * In-memory ring buffer storing redacted client runtime logs for diagnostics in Settings.
 */
object TwilightLogBuffer {
    private const val MAX_ENTRIES = 500

    private val REDACT_REGEX = Regex(
        pattern = """(?i)(bearer\s+[a-z0-9._\-]+|(?:access_token|refresh_token|token|cookie|secret|authorization)["'=:\s]+[^\s,;}"']+)""",
    )

    private val _entries = MutableStateFlow<List<ClientLogEntry>>(emptyList())
    val entries: StateFlow<List<ClientLogEntry>> = _entries.asStateFlow()

    fun info(tag: String, message: String) = append(LogLevel.INFO, tag, message)

    fun warn(tag: String, message: String) = append(LogLevel.WARN, tag, message)

    fun error(tag: String, message: String) = append(LogLevel.ERROR, tag, message)

    fun append(level: LogLevel, tag: String, message: String, timestampMs: Long = Clock.System.now().toEpochMilliseconds()) {
        val redacted = redactSecrets(message)
        val entry = ClientLogEntry(
            timestampMs = timestampMs,
            level = level,
            tag = tag,
            message = redacted,
        )
        _entries.update { current ->
            val next = current + entry
            if (next.size > MAX_ENTRIES) next.takeLast(MAX_ENTRIES) else next
        }
    }

    fun clear() {
        _entries.value = emptyList()
    }

    fun redactSecrets(input: String): String =
        REDACT_REGEX.replace(input) { "[REDACTED]" }

    fun exportAsText(levelFilter: LogLevel? = null): String {
        val list = _entries.value.filter { levelFilter == null || it.level == levelFilter }
        return list.joinToString("\n") { entry ->
            val dt = Instant.fromEpochMilliseconds(entry.timestampMs).toLocalDateTime(TimeZone.currentSystemDefault())
            val ts = "${dt.year}-${dt.month.number.toString().padStart(2, '0')}-${dt.day.toString().padStart(2, '0')} " +
                "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}:${dt.second.toString().padStart(2, '0')}"
            "[$ts] [${entry.level.name}] [${entry.tag}] ${entry.message}"
        }
    }
}
