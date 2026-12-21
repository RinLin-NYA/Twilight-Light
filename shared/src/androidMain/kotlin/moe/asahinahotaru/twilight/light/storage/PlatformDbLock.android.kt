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

import java.util.concurrent.locks.ReentrantLock

private class AndroidReentrantDbLock : PlatformDbLock {
    private val delegate = ReentrantLock()
    override fun lock() = delegate.lock()
    override fun unlock() = delegate.unlock()
}

actual fun createPlatformDbLock(): PlatformDbLock = AndroidReentrantDbLock()
