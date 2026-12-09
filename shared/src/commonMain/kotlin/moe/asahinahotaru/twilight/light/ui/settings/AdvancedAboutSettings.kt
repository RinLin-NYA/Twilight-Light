/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.components.TwilightModalDialog
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.about_license_summary
import twilight_light.shared.generated.resources.about_section_title
import twilight_light.shared.generated.resources.about_spec_attribution
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.settings_advanced_reset_section
import twilight_light.shared.generated.resources.settings_reset_confirm_action
import twilight_light.shared.generated.resources.settings_reset_confirm_body
import twilight_light.shared.generated.resources.settings_reset_confirm_title
import twilight_light.shared.generated.resources.settings_reset_defaults
import twilight_light.shared.generated.resources.settings_reset_defaults_desc

@Composable
internal fun AdvancedAboutSettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
) {
    val colors = LocalTwilightColors.current
    var showResetConfirm by remember { mutableStateOf(false) }

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_advanced_reset_section)) {
        ExpressiveActionRow(
            title = stringResource(Res.string.settings_reset_defaults),
            description = stringResource(Res.string.settings_reset_defaults_desc),
            icon = TwilightIcons.Refresh,
            destructive = true,
            position = ExpressivePosition.SINGLE,
            onClick = { showResetConfirm = true },
        )
    }

    ExpressiveSettingsGroup(title = stringResource(Res.string.about_section_title)) {
        ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
            Text(
                text = "Twilight Light · ${platformInfo.displayName}",
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(Res.string.about_license_summary),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = stringResource(Res.string.about_spec_attribution),
                color = colors.textMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    if (showResetConfirm) {
        TwilightModalDialog(
            title = stringResource(Res.string.settings_reset_confirm_title),
            headerIcon = TwilightIcons.Refresh,
            onDismiss = { showResetConfirm = false },
            footer = {
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(Res.string.action_cancel))
                }
                Button(
                    onClick = {
                        store.resetDefaultPreferences()
                        showResetConfirm = false
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                ) {
                    Text(stringResource(Res.string.settings_reset_confirm_action))
                }
            },
        ) {
            Text(
                text = stringResource(Res.string.settings_reset_confirm_body),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
