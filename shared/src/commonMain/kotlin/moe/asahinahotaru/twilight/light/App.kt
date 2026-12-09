/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.di.initTwilightKoin
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.ui.baseplate.TwilightMainScreen
import org.koin.mp.KoinPlatformTools

@Composable
@Preview
fun App(
    isDragOverFiles: Boolean = false,
    topWindowBar: (@Composable () -> Unit)? = null,
) {
    initTwilightKoin()
    val koin = remember { KoinPlatformTools.defaultContext().get() }
    val store = remember(koin) { koin.get<TwilightAppStore>() }
    val platformInfo = remember(koin) { koin.get<PlatformInfo>() }

    TwilightMainScreen(
        store = store,
        platformInfo = platformInfo,
        isDragOverFiles = isDragOverFiles,
        topWindowBar = topWindowBar,
    )
}
