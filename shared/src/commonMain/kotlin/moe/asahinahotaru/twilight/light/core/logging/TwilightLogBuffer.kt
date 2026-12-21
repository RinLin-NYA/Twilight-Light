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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.time.Instant

enum class LogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR,
    FATAL,
}

data class ClientLogEntry(
    val timestampMs: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val throwable: String? = null,
    val context: String? = null,
)

typealias TwilightLogger = TwilightLogBuffer

/**
 * Redacted, leveled runtime logger with an in-memory ring buffer (2,000 entries) and an
 * asynchronous non-blocking channel draining to a rotating platform log sink (2 MB x 5).
 */
object TwilightLogBuffer {
    const val MAX_ENTRIES = 2000
    private const val CHANNEL_CAPACITY = 1024
    private const val FLUSH_INTERVAL_MS = 1_500L
    private const val FLUSH_BATCH_LIMIT = 64

    private val PROXY_CRED_REGEX = Regex(
        pattern = """(?i)\b(https?|socks5?)://([^:@\s/]+):([^@\s/]+)@""",
    )

    private val QUERY_SECRET_REGEX = Regex(
        pattern = """(?i)([?&](?:code|token|access_token|refresh_token|id_token|secret|client_secret)=)[^&\s"'<>]+""",
    )

    private val REDACT_REGEX = Regex(
        pattern = """(?i)(bearer\s+[a-z0-9._\-+/=]+|__Host-nightcord_guest=[^\s;,}"']+|(?:proxy-authorization|authorization)["'=:\s]+(?:(?:bearer|basic)\s+)?[^\s,;}"']+|(?:access_token|refresh_token|id_token|code_verifier|token|set-cookie|cookie|secret|password)["'=:\s]+[^\s,;}"']+)""",
    )

    private val _entries = MutableStateFlow<List<ClientLogEntry>>(emptyList())
    val entries: StateFlow<List<ClientLogEntry>> = _entries.asStateFlow()

    private val _debugEnabled = MutableStateFlow(false)
    val debugEnabled: StateFlow<Boolean> = _debugEnabled.asStateFlow()

    val isDebugEnabled: Boolean
        get() = _debugEnabled.value

    @Volatile
    private var sink: PlatformLogSink = createPlatformLogSink()

    private val writeChannel = Channel<ClientLogEntry>(
        capacity = CHANNEL_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val writerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        writerScope.launch {
            val batch = mutableListOf<String>()
            while (isActive) {
                val first = writeChannel.receiveCatching().getOrNull() ?: break
                var urgent = first.level == LogLevel.ERROR || first.level == LogLevel.FATAL
                batch += formatEntry(first)

                // Opportunistically drain already-queued entries up to FLUSH_BATCH_LIMIT
                while (batch.size < FLUSH_BATCH_LIMIT) {
                    val next = writeChannel.tryReceive().getOrNull() ?: break
                    if (next.level == LogLevel.ERROR || next.level == LogLevel.FATAL) urgent = true
                    batch += formatEntry(next)
                }

                if (!urgent && batch.size < FLUSH_BATCH_LIMIT) {
                    delay(FLUSH_INTERVAL_MS)
                    while (batch.size < FLUSH_BATCH_LIMIT) {
                        val next = writeChannel.tryReceive().getOrNull() ?: break
                        batch += formatEntry(next)
                    }
                }

                if (batch.isNotEmpty()) {
                    val snapshot = batch.toList()
                    batch.clear()
                    sink.writeBatch(snapshot)
                }
            }
        }
    }

    fun setDebugEnabled(enabled: Boolean) {
        _debugEnabled.value = enabled
    }

    fun debug(tag: String, message: String, throwable: Throwable? = null, context: String? = null) {
        if (!isDebugEnabled) return
        append(LogLevel.DEBUG, tag, message, throwable = throwable, context = context)
    }

    fun info(tag: String, message: String, throwable: Throwable? = null, context: String? = null) =
        append(LogLevel.INFO, tag, message, throwable = throwable, context = context)

    fun warn(tag: String, message: String, throwable: Throwable? = null, context: String? = null) =
        append(LogLevel.WARN, tag, message, throwable = throwable, context = context)

    fun error(tag: String, message: String, throwable: Throwable? = null, context: String? = null) =
        append(LogLevel.ERROR, tag, message, throwable = throwable, context = context)

    fun fatal(tag: String, message: String, throwable: Throwable? = null, context: String? = null) =
        append(LogLevel.FATAL, tag, message, throwable = throwable, context = context)

    fun append(
        level: LogLevel,
        tag: String,
        message: String,
        timestampMs: Long = Clock.System.now().toEpochMilliseconds(),
        throwable: Throwable? = null,
        context: String? = null,
    ) {
        if (level == LogLevel.DEBUG && !isDebugEnabled) return
        val redactedMsg = redactSecrets(message)
        val redactedTrace = throwable?.stackTraceToString()?.let(::redactSecrets)
        val entry = ClientLogEntry(
            timestampMs = timestampMs,
            level = level,
            tag = tag,
            message = redactedMsg,
            throwable = redactedTrace,
            context = context,
        )
        _entries.update { current ->
            val next = current + entry
            if (next.size > MAX_ENTRIES) next.takeLast(MAX_ENTRIES) else next
        }
        sink.logToPlatformConsole(entry, formatEntry(entry))
        writeChannel.trySend(entry)
    }

    /**
     * Synchronously drains any queued entries to the underlying [PlatformLogSink].
     * Intended for uncaught crash handlers, explicit export, and tests.
     */
    fun flushSync() {
        val pending = mutableListOf<String>()
        while (true) {
            val next = writeChannel.tryReceive().getOrNull() ?: break
            pending += formatEntry(next)
        }
        if (pending.isNotEmpty()) {
            sink.writeBatch(pending)
        }
    }

    fun clear(clearPersisted: Boolean = true) {
        _entries.value = emptyList()
        while (writeChannel.tryReceive().isSuccess) {
            // Drain pending entries
        }
        if (clearPersisted) {
            sink.clearPersistedLogs()
        }
    }

    internal fun replaceSinkForTesting(customSink: PlatformLogSink): PlatformLogSink {
        flushSync()
        val previous = sink
        sink = customSink
        return previous
    }

    fun logDirectoryPath(): String? = sink.logDirectoryPath()

    fun redactSecrets(input: String): String {
        val noProxyCreds = PROXY_CRED_REGEX.replace(input) { m ->
            "${m.groupValues[1]}://[REDACTED]:[REDACTED]@"
        }
        val noQuerySecrets = QUERY_SECRET_REGEX.replace(noProxyCreds) { m ->
            "${m.groupValues[1]}[REDACTED]"
        }
        return REDACT_REGEX.replace(noQuerySecrets) { "[REDACTED]" }
    }

    fun formatEntry(entry: ClientLogEntry): String {
        val dt = Instant.fromEpochMilliseconds(entry.timestampMs).toLocalDateTime(TimeZone.currentSystemDefault())
        val ts = "${dt.year}-${dt.month.number.toString().padStart(2, '0')}-${dt.day.toString().padStart(2, '0')} " +
            "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}:${dt.second.toString().padStart(2, '0')}"
        val ctxSuffix = entry.context?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val head = "[$ts] [${entry.level.name}] [${entry.tag}]$ctxSuffix ${entry.message}"
        return if (entry.throwable.isNullOrBlank()) head else "$head\n${entry.throwable}"
    }

    fun exportAsText(
        levelFilter: LogLevel? = null,
        query: String = "",
        includePersisted: Boolean = false,
    ): String {
        if (includePersisted) {
            flushSync()
            val persisted = sink.readPersistedLogs()
            if (persisted.isNotBlank()) {
                return persisted
            }
        }
        val trimmedQuery = query.trim()
        val list = _entries.value.filter { entry ->
            val levelOk = levelFilter == null || entry.level == levelFilter
            val queryOk = trimmedQuery.isEmpty() ||
                entry.tag.contains(trimmedQuery, ignoreCase = true) ||
                entry.message.contains(trimmedQuery, ignoreCase = true) ||
                entry.throwable?.contains(trimmedQuery, ignoreCase = true) == true
            levelOk && queryOk
        }
        return list.joinToString("\n", transform = ::formatEntry)
    }
}
