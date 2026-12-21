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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Updated by `desktopApp/main.kt` on window focus changes and tray hide/show transitions.
 */
object DesktopLifecycleBridge {
    private val _isForeground = MutableStateFlow(true)
    val isForeground: StateFlow<Boolean> = _isForeground.asStateFlow()

    fun setForeground(foreground: Boolean) {
        _isForeground.value = foreground
    }
}

private object JvmAppLifecycleMonitor : AppLifecycleMonitor {
    override val isForeground: StateFlow<Boolean> = DesktopLifecycleBridge.isForeground
}

actual fun createAppLifecycleMonitor(): AppLifecycleMonitor = JvmAppLifecycleMonitor
