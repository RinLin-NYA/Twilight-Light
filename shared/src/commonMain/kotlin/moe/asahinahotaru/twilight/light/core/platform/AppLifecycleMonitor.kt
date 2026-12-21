/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.platform

import kotlinx.coroutines.flow.StateFlow

/**
 * Tracks whether the application is currently in the foreground and actively visible to the user.
 */
interface AppLifecycleMonitor {
    val isForeground: StateFlow<Boolean>
}

expect fun createAppLifecycleMonitor(): AppLifecycleMonitor
