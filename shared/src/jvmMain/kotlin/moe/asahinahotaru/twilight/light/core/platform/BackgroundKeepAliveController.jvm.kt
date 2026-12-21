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

private object JvmBackgroundKeepAliveController : BackgroundKeepAliveController {
    override val isSupported: Boolean = false

    override fun syncKeepAlive(
        enabled: Boolean,
        connectedRoomCount: Int,
        isSignedInOrConnected: Boolean,
    ) = Unit

    override fun openBatteryOptimizationSettings() = Unit
}

actual fun createBackgroundKeepAliveController(): BackgroundKeepAliveController = JvmBackgroundKeepAliveController
