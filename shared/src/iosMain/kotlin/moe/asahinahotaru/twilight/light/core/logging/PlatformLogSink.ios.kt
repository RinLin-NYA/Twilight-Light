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

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSLog
import platform.Foundation.NSNumber
import platform.Foundation.NSRecursiveLock
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.closeFile
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.fileHandleForWritingAtPath
import platform.Foundation.seekToEndOfFile
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeData
import platform.Foundation.writeToFile

/**
 * Rolling file log sink for iOS writing to `NSCachesDirectory/logs/twilight.log`
 * with 2 MB x 5 file rotation and `NSLog` mirroring.
 */
@OptIn(ExperimentalForeignApi::class)
class IosRollingFileLogSink(
    private val maxFileBytes: Long = DEFAULT_MAX_FILE_BYTES,
    private val maxFiles: Int = DEFAULT_MAX_FILES,
) : PlatformLogSink {

    private val lock = NSRecursiveLock()

    private fun resolveLogDir(): String? {
        val dirs = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true)
        val base = dirs.firstOrNull() as? String ?: return null
        return "${base.trimEnd('/')}/logs"
    }

    override fun writeBatch(lines: List<String>) {
        if (lines.isEmpty()) return
        val logDir = resolveLogDir() ?: return
        lock.lock()
        try {
            val fm = NSFileManager.defaultManager
            if (!fm.fileExistsAtPath(logDir)) {
                fm.createDirectoryAtPath(
                    path = logDir,
                    withIntermediateDirectories = true,
                    attributes = null,
                    error = null,
                )
            }
            val activePath = "$logDir/$LOG_FILE_NAME"
            val payload = buildString {
                for (line in lines) {
                    append(line)
                    append('\n')
                }
            }
            val data = NSString.create(string = payload).dataUsingEncoding(NSUTF8StringEncoding) ?: return
            val existingSize = fileSize(fm, activePath)
            if (existingSize > 0L && existingSize + data.length.toLong() > maxFileBytes) {
                rotateLocked(fm, logDir, activePath)
            }
            if (!fm.fileExistsAtPath(activePath)) {
                @Suppress("CAST_NEVER_SUCCEEDS")
                (payload as NSString).writeToFile(
                    path = activePath,
                    atomically = true,
                    encoding = NSUTF8StringEncoding,
                    error = null,
                )
            } else {
                val handle = NSFileHandle.fileHandleForWritingAtPath(activePath) ?: return
                try {
                    handle.seekToEndOfFile()
                    handle.writeData(data)
                } finally {
                    handle.closeFile()
                }
            }
        } catch (_: Throwable) {
            // Best-effort log persistence
        } finally {
            lock.unlock()
        }
    }

    override fun logToPlatformConsole(entry: ClientLogEntry, formattedLine: String) {
        NSLog("%@", formattedLine)
    }

    override fun readPersistedLogs(): String {
        val logDir = resolveLogDir() ?: return ""
        lock.lock()
        try {
            val fm = NSFileManager.defaultManager
            val paths = buildList {
                for (i in (maxFiles - 1) downTo 1) {
                    val p = "$logDir/$LOG_FILE_NAME.$i"
                    if (fm.fileExistsAtPath(p)) add(p)
                }
                val active = "$logDir/$LOG_FILE_NAME"
                if (fm.fileExistsAtPath(active)) add(active)
            }
            if (paths.isEmpty()) return ""
            return buildString {
                for ((idx, path) in paths.withIndex()) {
                    val text = NSString.stringWithContentsOfFile(
                        path = path,
                        encoding = NSUTF8StringEncoding,
                        error = null,
                    ) ?: continue
                    if (idx > 0 && isNotEmpty() && last() != '\n') append('\n')
                    append(text)
                }
            }.trimEnd('\n')
        } catch (_: Throwable) {
            return ""
        } finally {
            lock.unlock()
        }
    }

    override fun clearPersistedLogs() {
        val logDir = resolveLogDir() ?: return
        lock.lock()
        try {
            val fm = NSFileManager.defaultManager
            fm.removeItemAtPath("$logDir/$LOG_FILE_NAME", error = null)
            for (i in 1 until maxFiles) {
                fm.removeItemAtPath("$logDir/$LOG_FILE_NAME.$i", error = null)
            }
        } catch (_: Throwable) {
            // Best-effort cleanup
        } finally {
            lock.unlock()
        }
    }

    override fun logDirectoryPath(): String? = resolveLogDir()

    private fun fileSize(fm: NSFileManager, path: String): Long {
        if (!fm.fileExistsAtPath(path)) return 0L
        val attrs = fm.attributesOfItemAtPath(path, error = null) ?: return 0L
        return (attrs[NSFileSize] as? NSNumber)?.longLongValue ?: 0L
    }

    private fun rotateLocked(fm: NSFileManager, logDir: String, activePath: String) {
        val oldest = "$logDir/$LOG_FILE_NAME.${maxFiles - 1}"
        if (fm.fileExistsAtPath(oldest)) {
            fm.removeItemAtPath(oldest, error = null)
        }
        for (i in (maxFiles - 2) downTo 1) {
            val src = "$logDir/$LOG_FILE_NAME.$i"
            val dst = "$logDir/$LOG_FILE_NAME.${i + 1}"
            if (fm.fileExistsAtPath(src)) {
                if (fm.fileExistsAtPath(dst)) fm.removeItemAtPath(dst, error = null)
                fm.moveItemAtPath(src, toPath = dst, error = null)
            }
        }
        val firstRotated = "$logDir/$LOG_FILE_NAME.1"
        if (fm.fileExistsAtPath(firstRotated)) {
            fm.removeItemAtPath(firstRotated, error = null)
        }
        if (fm.fileExistsAtPath(activePath)) {
            fm.moveItemAtPath(activePath, toPath = firstRotated, error = null)
        }
    }

    companion object {
        const val LOG_FILE_NAME = "twilight.log"
        const val DEFAULT_MAX_FILE_BYTES = 2L * 1024L * 1024L
        const val DEFAULT_MAX_FILES = 5
    }
}

actual fun createPlatformLogSink(): PlatformLogSink = IosRollingFileLogSink()
