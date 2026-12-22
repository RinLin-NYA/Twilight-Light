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

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.core.logging.ClientLogEntry
import moe.asahinahotaru.twilight.light.core.logging.LogLevel
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.components.TwilightAdaptiveModal
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightButtonDefaults
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.about_license_summary
import twilight_light.shared.generated.resources.about_section_title
import twilight_light.shared.generated.resources.about_spec_attribution
import twilight_light.shared.generated.resources.about_version_label
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.action_clear
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.logs_clear
import twilight_light.shared.generated.resources.logs_copy_all
import twilight_light.shared.generated.resources.logs_dialog_title
import twilight_light.shared.generated.resources.logs_empty
import twilight_light.shared.generated.resources.logs_export_file
import twilight_light.shared.generated.resources.logs_filter_all
import twilight_light.shared.generated.resources.logs_search_placeholder
import twilight_light.shared.generated.resources.logs_stacktrace_toggle
import twilight_light.shared.generated.resources.settings_advanced_reset_section
import twilight_light.shared.generated.resources.settings_debug_logging
import twilight_light.shared.generated.resources.settings_debug_logging_desc
import twilight_light.shared.generated.resources.settings_desktop_custom_titlebar
import twilight_light.shared.generated.resources.settings_desktop_custom_titlebar_desc
import twilight_light.shared.generated.resources.settings_desktop_minimize_tray
import twilight_light.shared.generated.resources.settings_desktop_minimize_tray_desc
import twilight_light.shared.generated.resources.settings_desktop_window_section
import twilight_light.shared.generated.resources.settings_dev_mode
import twilight_light.shared.generated.resources.settings_dev_mode_desc
import twilight_light.shared.generated.resources.settings_dev_section
import twilight_light.shared.generated.resources.settings_platform_info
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
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_debug_logging),
            description = stringResource(Res.string.settings_debug_logging_desc),
            checked = state.debugLoggingEnabled,
            onCheckedChange = store::setDebugLoggingEnabled,
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveActionRow(
            title = stringResource(Res.string.settings_runtime_logs),
            description = stringResource(Res.string.settings_runtime_logs_desc),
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
        RuntimeLogsDialog(
            logs = logs,
            exportBusy = state.logExportBusy,
            onExportFile = store::exportRuntimeLogs,
            onDismiss = { showLogsDialog = false },
        )
    }
}

@Composable
private fun RuntimeLogsDialog(
    logs: List<ClientLogEntry>,
    exportBusy: Boolean,
    onExportFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    var levelFilter by remember { mutableStateOf<LogLevel?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }
    var expandedKeys by remember { mutableStateOf(emptySet<String>()) }

    val filtered = remember(logs, levelFilter, searchQuery) {
        val q = searchQuery.trim()
        logs.filter { entry ->
            val levelOk = levelFilter == null || entry.level == levelFilter
            val queryOk = q.isEmpty() ||
                entry.tag.contains(q, ignoreCase = true) ||
                entry.message.contains(q, ignoreCase = true) ||
                entry.throwable?.contains(q, ignoreCase = true) == true
            levelOk && queryOk
        }.asReversed()
    }

    val filterOptions = listOf(
        null to stringResource(Res.string.logs_filter_all),
        LogLevel.DEBUG to "DEBUG",
        LogLevel.INFO to "INFO",
        LogLevel.WARN to "WARN",
        LogLevel.ERROR to "ERROR",
        LogLevel.FATAL to "FATAL",
    )

    TwilightAdaptiveModal(
        title = stringResource(Res.string.logs_dialog_title),
        headerIcon = TwilightIcons.Terminal,
        maxWidth = 560.dp,
        maxBodyHeight = 500.dp,
        onDismiss = onDismiss,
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
                onClick = onExportFile,
                enabled = !exportBusy,
                shape = CircleShape,
                modifier = Modifier.handCursor(),
            ) {
                Icon(
                    imageVector = TwilightIcons.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(Res.string.logs_export_file))
            }
            FilledTonalButton(
                onClick = {
                    copyTextToPlatformClipboard(TwilightLogBuffer.exportAsText(levelFilter, searchQuery))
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
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier.handCursor(),
            ) {
                Text(stringResource(Res.string.action_close))
            }
        },
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            placeholder = {
                Text(
                    text = stringResource(Res.string.logs_search_placeholder),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = TwilightIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    TwilightIconButton(
                        onClick = { searchQuery = "" },
                        icon = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_clear),
                        compact = true,
                        iconSize = 16.dp,
                    )
                }
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            filterOptions.forEach { (level, label) ->
                FilterChip(
                    selected = levelFilter == level,
                    onClick = { levelFilter = level },
                    shape = CircleShape,
                    modifier = Modifier.handCursor(),
                    label = {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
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
                for ((idx, entry) in filtered.take(150).withIndex()) {
                    val entryKey = "${entry.timestampMs}:${entry.tag}:$idx"
                    val hasStack = !entry.throwable.isNullOrBlank()
                    val isExpanded = entryKey in expandedKeys
                    val badgeColor = when (entry.level) {
                        LogLevel.DEBUG -> colorScheme.outline
                        LogLevel.INFO -> colorScheme.primary
                        LogLevel.WARN -> extended.idle
                        LogLevel.ERROR, LogLevel.FATAL -> colorScheme.error
                    }
                    val cardColor = if (entry.level == LogLevel.FATAL) {
                        colorScheme.errorContainer
                    } else {
                        colorScheme.surfaceContainer
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (hasStack) Modifier.handCursor() else Modifier),
                        shape = MaterialTheme.shapes.small,
                        color = cardColor,
                        onClick = {
                            if (hasStack) {
                                expandedKeys = if (isExpanded) expandedKeys - entryKey else expandedKeys + entryKey
                            }
                        },
                        enabled = hasStack,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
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
                                if (hasStack) {
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = stringResource(Res.string.logs_stacktrace_toggle),
                                        color = colorScheme.primary,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    Icon(
                                        imageVector = TwilightIcons.ExpandMore,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Text(
                                text = entry.message,
                                color = if (entry.level == LogLevel.FATAL) colorScheme.onErrorContainer else colorScheme.onSurface,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (hasStack && isExpanded) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = colorScheme.surfaceContainerHighest,
                                ) {
                                    Text(
                                        text = entry.throwable.orEmpty(),
                                        color = colorScheme.onSurfaceVariant,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(8.dp),
                                    )
                                }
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
    val versionLabel = "v${platformInfo.appVersion}"
    ExpressiveSettingsGroup(title = stringResource(Res.string.about_section_title)) {
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Twilight Light",
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                TwilightStatusBadge(
                    text = versionLabel,
                    containerColor = colorScheme.primaryContainer,
                    contentColor = colorScheme.onPrimaryContainer,
                    shape = CircleShape,
                )
            }
            Text(
                text = stringResource(Res.string.about_license_summary),
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.about_version_label),
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = versionLabel,
                    color = colorScheme.primary,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.settings_platform_info),
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = platformInfo.displayName,
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
