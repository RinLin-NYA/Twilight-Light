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

import moe.asahinahotaru.twilight.light.storage.JvmDatabaseDriverFactory
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

/**
 * Rolling file log sink for Desktop JVM writing to `<desktopDataDir>/logs/twilight.log`
 * with 2 MB x 5 file rotation (`twilight.log`, `twilight.log.1`..`twilight.log.4`).
 */
class JvmRollingFileLogSink(
    private val logDir: File = File(JvmDatabaseDriverFactory.defaultDesktopDataDir(), "logs"),
    private val maxFileBytes: Long = DEFAULT_MAX_FILE_BYTES,
    private val maxFiles: Int = DEFAULT_MAX_FILES,
) : PlatformLogSink {

    private val lock = Any()

    override fun writeBatch(lines: List<String>) {
        if (lines.isEmpty()) return
        synchronized(lock) {
            try {
                if (!logDir.exists()) logDir.mkdirs()
                val activeFile = File(logDir, LOG_FILE_NAME)
                val payload = buildString {
                    for (line in lines) {
                        append(line)
                        append('\n')
                    }
                }
                val payloadBytes = payload.toByteArray(StandardCharsets.UTF_8)
                if (activeFile.exists() && activeFile.length() + payloadBytes.size > maxFileBytes) {
                    rotateLocked(activeFile)
                }
                FileOutputStream(activeFile, true).use { fos ->
                    OutputStreamWriter(fos, StandardCharsets.UTF_8).use { writer ->
                        writer.write(payload)
                        writer.flush()
                    }
                }
            } catch (_: Throwable) {
                // Best-effort log persistence must never crash the caller
            }
        }
    }

    override fun logToPlatformConsole(entry: ClientLogEntry, formattedLine: String) {
        if (entry.level == LogLevel.ERROR || entry.level == LogLevel.FATAL) {
            System.err.println(formattedLine)
        }
    }

    override fun readPersistedLogs(): String = synchronized(lock) {
        try {
            if (!logDir.exists()) return ""
            val orderedFiles = buildList {
                for (i in (maxFiles - 1) downTo 1) {
                    val rotated = File(logDir, "$LOG_FILE_NAME.$i")
                    if (rotated.isFile) add(rotated)
                }
                val active = File(logDir, LOG_FILE_NAME)
                if (active.isFile) add(active)
            }
            if (orderedFiles.isEmpty()) return ""
            buildString {
                for ((idx, file) in orderedFiles.withIndex()) {
                    if (idx > 0 && isNotEmpty() && last() != '\n') append('\n')
                    append(file.readText(StandardCharsets.UTF_8))
                }
            }.trimEnd('\n')
        } catch (_: Throwable) {
            ""
        }
    }

    override fun clearPersistedLogs() {
        synchronized(lock) {
            try {
                File(logDir, LOG_FILE_NAME).delete()
                for (i in 1 until maxFiles) {
                    File(logDir, "$LOG_FILE_NAME.$i").delete()
                }
            } catch (_: Throwable) {
                // Best-effort cleanup
            }
        }
    }

    override fun logDirectoryPath(): String = logDir.absolutePath

    private fun rotateLocked(activeFile: File) {
        val oldest = File(logDir, "$LOG_FILE_NAME.${maxFiles - 1}")
        if (oldest.exists()) oldest.delete()
        for (i in (maxFiles - 2) downTo 1) {
            val src = File(logDir, "$LOG_FILE_NAME.$i")
            val dst = File(logDir, "$LOG_FILE_NAME.${i + 1}")
            if (src.exists()) {
                if (dst.exists()) dst.delete()
                src.renameTo(dst)
            }
        }
        val firstRotated = File(logDir, "$LOG_FILE_NAME.1")
        if (firstRotated.exists()) firstRotated.delete()
        if (activeFile.exists()) {
            activeFile.renameTo(firstRotated)
        }
    }

    companion object {
        const val LOG_FILE_NAME = "twilight.log"
        const val DEFAULT_MAX_FILE_BYTES = 2L * 1024L * 1024L
        const val DEFAULT_MAX_FILES = 5
    }
}

actual fun createPlatformLogSink(): PlatformLogSink = JvmRollingFileLogSink()
