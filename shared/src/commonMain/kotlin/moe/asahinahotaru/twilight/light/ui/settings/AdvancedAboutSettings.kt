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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.core.logging.LogLevel
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.components.TwilightModalDialog
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightButtonDefaults
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.about_license_summary
import twilight_light.shared.generated.resources.about_section_title
import twilight_light.shared.generated.resources.about_spec_attribution
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.logs_clear
import twilight_light.shared.generated.resources.logs_copy_all
import twilight_light.shared.generated.resources.logs_dialog_title
import twilight_light.shared.generated.resources.logs_empty
import twilight_light.shared.generated.resources.logs_filter_all
import twilight_light.shared.generated.resources.settings_advanced_reset_section
import twilight_light.shared.generated.resources.settings_desktop_custom_titlebar
import twilight_light.shared.generated.resources.settings_desktop_custom_titlebar_desc
import twilight_light.shared.generated.resources.settings_desktop_minimize_tray
import twilight_light.shared.generated.resources.settings_desktop_minimize_tray_desc
import twilight_light.shared.generated.resources.settings_desktop_window_section
import twilight_light.shared.generated.resources.settings_dev_mode
import twilight_light.shared.generated.resources.settings_dev_mode_desc
import twilight_light.shared.generated.resources.settings_dev_section
import twilight_light.shared.generated.resources.settings_reset_confirm_action
import twilight_light.shared.generated.resources.settings_reset_confirm_body
import twilight_light.shared.generated.resources.settings_reset_confirm_title
import twilight_light.shared.generated.resources.settings_reset_defaults
import twilight_light.shared.generated.resources.settings_reset_defaults_desc
import twilight_light.shared.generated.resources.settings_runtime_logs
import twilight_light.shared.generated.resources.settings_runtime_logs_desc

/**
 * Advanced settings: Desktop window chrome, developer diagnostics, runtime logs, and preference reset.
 */
@Composable
internal fun AdvancedSettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val logs by TwilightLogBuffer.entries.collectAsState()
    var showResetConfirm by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }

    // 1. Desktop Window Behavior (shown only on desktop JVM)
    if (!platformInfo.isMobile) {
        ExpressiveSettingsGroup(title = stringResource(Res.string.settings_desktop_window_section)) {
            ExpressiveSwitchItem(
                title = stringResource(Res.string.settings_desktop_custom_titlebar),
                description = stringResource(Res.string.settings_desktop_custom_titlebar_desc),
                checked = state.desktopCustomTitleBar,
                onCheckedChange = store::setDesktopCustomTitleBar,
                position = ExpressivePosition.TOP,
            )
            ExpressiveSwitchItem(
                title = stringResource(Res.string.settings_desktop_minimize_tray),
                description = stringResource(Res.string.settings_desktop_minimize_tray_desc),
                checked = state.desktopMinimizeToTray,
                onCheckedChange = store::setDesktopMinimizeToTray,
                position = ExpressivePosition.BOTTOM,
            )
        }
    }

    // 2. Developer & Diagnostics
    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_dev_section)) {
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_dev_mode),
            description = stringResource(Res.string.settings_dev_mode_desc),
            checked = state.developerMode,
            onCheckedChange = store::setDeveloperMode,
            position = ExpressivePosition.TOP,
        )
        ExpressiveActionRow(
            title = stringResource(Res.string.settings_runtime_logs),
            description = stringResource(Res.string.settings_runtime_logs_desc),
            icon = TwilightIcons.Terminal,
            trailingText = logs.size.toString(),
            position = ExpressivePosition.BOTTOM,
            onClick = { showLogsDialog = true },
        )
    }

    // 3. Maintenance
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

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            icon = {
                Icon(
                    imageVector = TwilightIcons.Refresh,
                    contentDescription = null,
                    tint = colorScheme.error,
                )
            },
            title = {
                Text(stringResource(Res.string.settings_reset_confirm_title))
            },
            text = {
                Text(stringResource(Res.string.settings_reset_confirm_body))
            },
            confirmButton = {
                Button(
                    onClick = {
                        store.resetDefaultPreferences()
                        showResetConfirm = false
                    },
                    shape = CircleShape,
                    colors = TwilightButtonDefaults.destructiveColors(),
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.settings_reset_confirm_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetConfirm = false },
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )
    }

    if (showLogsDialog) {
        var levelFilter by remember { mutableStateOf<LogLevel?>(null) }
        var copied by remember { mutableStateOf(false) }
        val filtered = remember(logs, levelFilter) {
            logs.filter { levelFilter == null || it.level == levelFilter }.asReversed()
        }
        val filterOptions = listOf(
            null to stringResource(Res.string.logs_filter_all),
            LogLevel.WARN to "WARN",
            LogLevel.ERROR to "ERROR",
        )
        TwilightModalDialog(
            title = stringResource(Res.string.logs_dialog_title),
            headerIcon = TwilightIcons.Terminal,
            maxWidth = 640.dp,
            maxBodyHeight = 460.dp,
            onDismiss = { showLogsDialog = false },
            footer = {
                TextButton(
                    onClick = { TwilightLogBuffer.clear() },
                    colors = TwilightButtonDefaults.destructiveTextColors(),
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.logs_clear))
                }
                Spacer(modifier = Modifier.weight(1f))
                FilledTonalButton(
                    onClick = {
                        copyTextToPlatformClipboard(TwilightLogBuffer.exportAsText(levelFilter))
                        copied = true
                    },
                    shape = CircleShape,
                    modifier = Modifier.handCursor(),
                ) {
                    if (copied) {
                        Icon(
                            imageVector = TwilightIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(stringResource(Res.string.logs_copy_all))
                }
                Button(
                    onClick = { showLogsDialog = false },
                    shape = CircleShape,
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.action_close))
                }
            },
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                filterOptions.forEachIndexed { index, (level, label) ->
                    SegmentedButton(
                        selected = levelFilter == level,
                        onClick = { levelFilter = level },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = filterOptions.size),
                        modifier = Modifier.handCursor(),
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                Text(
                    text = stringResource(Res.string.logs_empty),
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (entry in filtered.take(120)) {
                        val badgeColor = when (entry.level) {
                            LogLevel.INFO -> colorScheme.primary
                            LogLevel.WARN -> extended.idle
                            LogLevel.ERROR -> colorScheme.error
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = entry.level.name,
                                        color = badgeColor,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "[${entry.tag}]",
                                        color = colorScheme.onSurfaceVariant,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                                Text(
                                    text = entry.message,
                                    color = colorScheme.onSurface,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dedicated About page with app identity, platform info, and clean-room open-source notices.
 */
@Composable
internal fun AboutSettingsContent(
    platformInfo: PlatformInfo,
) {
    val colorScheme = MaterialTheme.colorScheme
    ExpressiveSettingsGroup(title = stringResource(Res.string.about_section_title)) {
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            Text(
                text = "Twilight Light · ${platformInfo.displayName}",
                color = colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(Res.string.about_license_summary),
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
            Text(
                text = stringResource(Res.string.about_spec_attribution),
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
