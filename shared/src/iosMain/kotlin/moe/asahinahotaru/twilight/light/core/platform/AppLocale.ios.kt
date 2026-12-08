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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import platform.Foundation.NSUserDefaults

@Composable
actual fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val defaults = NSUserDefaults.standardUserDefaults
    when (language) {
        AppLanguage.SYSTEM -> defaults.removeObjectForKey("AppleLanguages")
        AppLanguage.ENGLISH -> defaults.setObject(listOf("en"), forKey = "AppleLanguages")
        AppLanguage.ZH_CN -> defaults.setObject(listOf("zh-Hans-CN"), forKey = "AppleLanguages")
    }
    key(language) {
        content()
    }
}
