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

import android.content.Context
import android.os.Build

object AndroidPlatformContext {
    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun getContextOrNull(): Context? = appContext

    fun requireContext(): Context =
        checkNotNull(appContext) {
            "AndroidPlatformContext.init(context) must be called before accessing Android services."
        }
}

actual fun getPlatformInfo(): PlatformInfo = PlatformInfo(
    kind = PlatformKind.ANDROID,
    displayName = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    isMobile = true,
    userAgent = "TwilightLight/1.0 (Android ${Build.VERSION.RELEASE}; API ${Build.VERSION.SDK_INT})",
)
