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

/**
 * Controls platform-specific background connection keep-alive (Android foreground service).
 */
interface BackgroundKeepAliveController {
    val isSupported: Boolean
    fun syncKeepAlive(enabled: Boolean, connectedRoomCount: Int, isSignedInOrConnected: Boolean)
    fun openBatteryOptimizationSettings()
}

expect fun createBackgroundKeepAliveController(): BackgroundKeepAliveController
