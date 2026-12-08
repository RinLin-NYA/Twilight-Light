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

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import java.util.Locale

private val initialAndroidLocale: Locale = Locale.getDefault()

@Composable
actual fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val target = when (language) {
        AppLanguage.SYSTEM -> initialAndroidLocale
        AppLanguage.ENGLISH -> Locale.ENGLISH
        AppLanguage.ZH_CN -> Locale.SIMPLIFIED_CHINESE
    }
    if (Locale.getDefault() != target) {
        Locale.setDefault(target)
    }
    val baseConfig = LocalConfiguration.current
    val localizedConfig = remember(baseConfig, language) {
        Configuration(baseConfig).apply {
            setLocale(target)
        }
    }
    CompositionLocalProvider(LocalConfiguration provides localizedConfig) {
        key(language) {
            content()
        }
    }
}
