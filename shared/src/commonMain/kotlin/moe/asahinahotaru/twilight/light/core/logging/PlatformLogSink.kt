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

/**
 * Platform-specific persistent rotating log file sink and console mirror.
 */
interface PlatformLogSink {
    fun writeBatch(lines: List<String>)
    fun logToPlatformConsole(entry: ClientLogEntry, formattedLine: String)
    fun readPersistedLogs(): String
    fun clearPersistedLogs()
    fun logDirectoryPath(): String? = null
}

expect fun createPlatformLogSink(): PlatformLogSink
