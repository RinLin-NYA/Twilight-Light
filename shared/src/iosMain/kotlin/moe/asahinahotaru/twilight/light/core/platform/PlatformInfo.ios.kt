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

import platform.UIKit.UIDevice

actual fun getPlatformInfo(): PlatformInfo {
    val device = UIDevice.currentDevice
    val systemName = device.systemName()
    val systemVersion = device.systemVersion()
    return PlatformInfo(
        kind = PlatformKind.IOS,
        displayName = "$systemName $systemVersion",
        isMobile = true,
        userAgent = "TwilightLight/1.0 (iPhone; $systemName $systemVersion)",
    )
}
