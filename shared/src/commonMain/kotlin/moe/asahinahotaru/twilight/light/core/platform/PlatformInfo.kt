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

enum class PlatformKind {
    ANDROID,
    DESKTOP,
    IOS,
}

data class PlatformInfo(
    val kind: PlatformKind,
    val displayName: String,
    val isMobile: Boolean,
    val userAgent: String,
    val appVersion: String = "1.0.0",
)

expect fun getPlatformInfo(): PlatformInfo
