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

import java.util.concurrent.atomic.AtomicBoolean

private val androidCrashHandlerInstalled = AtomicBoolean(false)

actual fun installPlatformCrashHandler() {
    if (!androidCrashHandlerInstalled.compareAndSet(false, true)) return
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        try {
            TwilightLogBuffer.fatal(
                tag = "Crash",
                message = "Uncaught exception on thread '${thread.name}': ${throwable.message ?: throwable::class.simpleName}",
                throwable = throwable,
            )
            TwilightLogBuffer.flushSync()
        } catch (_: Throwable) {
            // Never interfere with system crash handling
        } finally {
            previous?.uncaughtException(thread, throwable)
        }
    }
}
