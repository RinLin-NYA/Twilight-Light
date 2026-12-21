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

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TwilightLoggerTest {

    @Test
    fun enhancedSecretRedactionCoversTokensCookiesQueryAndProxyCreds() {
        val raw = "GET https://auth.nightcord.de5.net/cb?code=authcode999&token=tok888 " +
            "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.payload.sig " +
            "Cookie: __Host-nightcord_guest=guestval42; access_token=acc777 refresh_token=ref666 " +
            "proxy=http://alice:superpass@127.0.0.1:7890"
        val redacted = TwilightLogBuffer.redactSecrets(raw)

        assertFalse(redacted.contains("authcode999"), "Query code must be redacted: $redacted")
        assertFalse(redacted.contains("tok888"), "Query token must be redacted: $redacted")
        assertFalse(redacted.contains("eyJhbGci"), "Bearer token must be redacted: $redacted")
        assertFalse(redacted.contains("guestval42"), "Guest cookie must be redacted: $redacted")
        assertFalse(redacted.contains("acc777"), "access_token must be redacted: $redacted")
        assertFalse(redacted.contains("ref666"), "refresh_token must be redacted: $redacted")
        assertFalse(redacted.contains("superpass"), "Proxy password must be redacted: $redacted")
        assertFalse(redacted.contains("alice:"), "Proxy username must be redacted: $redacted")
        assertTrue(redacted.contains("[REDACTED]"))
    }

    @Test
    fun debugLevelToggleAndThrowableStackTraceRecording() {
        val tempDir = Files.createTempDirectory("twilight-logger-levels-test").toFile()
        val testSink = JvmRollingFileLogSink(logDir = tempDir, maxFileBytes = 64 * 1024L, maxFiles = 5)
        val previousSink = TwilightLogBuffer.replaceSinkForTesting(testSink)
        try {
            TwilightLogBuffer.clear()
            TwilightLogBuffer.setDebugEnabled(false)

            TwilightLogBuffer.debug("HTTP", "Hidden debug line")
            TwilightLogBuffer.info("App", "Visible info line")
            TwilightLogBuffer.warn("WS", "Warn line")
            TwilightLogBuffer.error("DB", "Error line", IllegalStateException("Boom token=secret_in_trace"))
            TwilightLogBuffer.fatal("Crash", "Fatal crash", RuntimeException("Fatal root cause"))

            val entriesOff = TwilightLogBuffer.entries.value
            assertEquals(4, entriesOff.size)
            assertFalse(entriesOff.any { it.level == LogLevel.DEBUG })
            val errorEntry = entriesOff.first { it.level == LogLevel.ERROR }
            val stackTrace = errorEntry.throwable
            assertNotNull(stackTrace)
            assertTrue(stackTrace.contains("IllegalStateException"))
            assertFalse(stackTrace.contains("secret_in_trace"))

            TwilightLogBuffer.setDebugEnabled(true)
            TwilightLogBuffer.debug("HTTP", "Now visible debug line")
            assertEquals(5, TwilightLogBuffer.entries.value.size)
            assertTrue(TwilightLogBuffer.entries.value.any { it.level == LogLevel.DEBUG && it.message == "Now visible debug line" })

            val onlyFatal = TwilightLogBuffer.exportAsText(levelFilter = LogLevel.FATAL)
            assertTrue(onlyFatal.contains("[FATAL]"))
            assertTrue(onlyFatal.contains("Fatal root cause"))
            assertFalse(onlyFatal.contains("Visible info line"))

            val searchHit = TwilightLogBuffer.exportAsText(query = "Warn line")
            assertTrue(searchHit.contains("Warn line"))
            assertFalse(searchHit.contains("Visible info line"))
        } finally {
            TwilightLogBuffer.setDebugEnabled(false)
            TwilightLogBuffer.clear()
            TwilightLogBuffer.replaceSinkForTesting(previousSink)
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun rollingFileSinkRotatesFilesAndExportsMergedLogs() {
        val tempDir = Files.createTempDirectory("twilight-logger-rolling-test").toFile()
        val testSink = JvmRollingFileLogSink(logDir = tempDir, maxFileBytes = 400L, maxFiles = 5)
        val previousSink = TwilightLogBuffer.replaceSinkForTesting(testSink)
        try {
            TwilightLogBuffer.clear()
            for (i in 1..40) {
                TwilightLogBuffer.info("Rotate", "Log line #$i payload=${"x".repeat(48)}")
                TwilightLogBuffer.flushSync()
            }

            val logFiles = tempDir.listFiles()?.map(File::getName)?.toSet().orEmpty()
            assertTrue("twilight.log" in logFiles, "Active log file should exist: $logFiles")
            assertTrue("twilight.log.1" in logFiles, "Rotated .1 file should exist: $logFiles")
            assertTrue(logFiles.size <= 5, "Must keep at most 5 rotated files, found $logFiles")

            val exported = TwilightLogBuffer.exportAsText(includePersisted = true)
            assertTrue(exported.contains("Log line #40"), "Export must contain latest persisted entry")
            assertTrue(exported.lines().size >= 10, "Export should merge across rotated files")

            TwilightLogBuffer.clear(clearPersisted = true)
            assertTrue(TwilightLogBuffer.entries.value.isEmpty())
            assertEquals("", testSink.readPersistedLogs())
        } finally {
            TwilightLogBuffer.clear()
            TwilightLogBuffer.replaceSinkForTesting(previousSink)
            tempDir.deleteRecursively()
        }
    }
}
