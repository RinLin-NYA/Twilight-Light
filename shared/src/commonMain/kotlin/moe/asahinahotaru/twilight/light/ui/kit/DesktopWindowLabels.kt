/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_back
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_forward
import twilight_light.shared.generated.resources.window_maximize
import twilight_light.shared.generated.resources.window_minimize
import twilight_light.shared.generated.resources.window_restore

@Immutable
data class DesktopWindowLabels(
    val back: String,
    val forward: String,
    val minimize: String,
    val maximize: String,
    val restore: String,
    val close: String,
)

@Composable
fun rememberDesktopWindowLabels(): DesktopWindowLabels = DesktopWindowLabels(
    back = stringResource(Res.string.action_back),
    forward = stringResource(Res.string.action_forward),
    minimize = stringResource(Res.string.window_minimize),
    maximize = stringResource(Res.string.window_maximize),
    restore = stringResource(Res.string.window_restore),
    close = stringResource(Res.string.action_close),
)
