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
import java.util.Locale

private val initialSystemLocale: Locale = Locale.getDefault()

@Composable
actual fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val target = when (language) {
        AppLanguage.SYSTEM -> initialSystemLocale
        AppLanguage.ENGLISH -> Locale.ENGLISH
        AppLanguage.ZH_CN -> Locale.SIMPLIFIED_CHINESE
    }
    if (Locale.getDefault() != target) {
        Locale.setDefault(target)
    }
    key(language) {
        content()
    }
}
