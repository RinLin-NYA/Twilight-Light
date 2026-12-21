/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.storage

/**
 * Reentrant cross-platform lock used to serialize SQLite connection lifecycle and transactions.
 */
interface PlatformDbLock {
    fun lock()
    fun unlock()
}

inline fun <T> PlatformDbLock.withLock(block: () -> T): T {
    lock()
    return try {
        block()
    } finally {
        unlock()
    }
}

expect fun createPlatformDbLock(): PlatformDbLock
