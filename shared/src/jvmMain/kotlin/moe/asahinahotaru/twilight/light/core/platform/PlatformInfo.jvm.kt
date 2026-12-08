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

actual fun getPlatformInfo(): PlatformInfo {
    val osName = System.getProperty("os.name").orEmpty().ifBlank { "Desktop" }
    val osVersion = System.getProperty("os.version").orEmpty()
    val javaVersion = System.getProperty("java.version").orEmpty()
    return PlatformInfo(
        kind = PlatformKind.DESKTOP,
        displayName = "$osName $osVersion (Java $javaVersion)".trim(),
        isMobile = false,
        userAgent = "TwilightLight/1.0 (Desktop; $osName $osVersion)",
    )
}
