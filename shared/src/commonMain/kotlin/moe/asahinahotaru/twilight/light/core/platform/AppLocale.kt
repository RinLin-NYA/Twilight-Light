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
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage

/**
 * Applies the selected [AppLanguage] to Compose Multiplatform resources at runtime.
 */
@Composable
expect fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable () -> Unit,
)
