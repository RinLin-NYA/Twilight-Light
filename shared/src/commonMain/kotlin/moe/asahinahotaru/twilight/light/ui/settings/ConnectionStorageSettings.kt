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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import moe.asahinahotaru.twilight.light.core.export.ExportFormat
import moe.asahinahotaru.twilight.light.core.network.NetworkProxyConfig
import moe.asahinahotaru.twilight.light.core.network.NetworkProxyType
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightButtonDefaults
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.server_menu_add
import twilight_light.shared.generated.resources.server_menu_edit
import twilight_light.shared.generated.resources.settings_cache_limit_title
import twilight_light.shared.generated.resources.settings_cache_limit_unlimited
import twilight_light.shared.generated.resources.settings_export_desc
import twilight_light.shared.generated.resources.settings_export_json
import twilight_light.shared.generated.resources.settings_export_markdown
import twilight_light.shared.generated.resources.settings_export_section
import twilight_light.shared.generated.resources.settings_proxy_apply_reconnect
import twilight_light.shared.generated.resources.settings_proxy_enable
import twilight_light.shared.generated.resources.settings_proxy_enable_desc
import twilight_light.shared.generated.resources.settings_proxy_host
import twilight_light.shared.generated.resources.settings_proxy_port
import twilight_light.shared.generated.resources.settings_proxy_section
import twilight_light.shared.generated.resources.settings_proxy_type
import twilight_light.shared.generated.resources.settings_server_active_badge
import twilight_light.shared.generated.resources.settings_server_switch
import twilight_light.shared.generated.resources.settings_servers_section
import twilight_light.shared.generated.resources.storage_cached_messages_label
import twilight_light.shared.generated.resources.storage_clear_all_cache
import twilight_light.shared.generated.resources.storage_clear_channel_cache
import twilight_light.shared.generated.resources.storage_clear_image_cache
import twilight_light.shared.generated.resources.storage_db_file_label
import twilight_light.shared.generated.resources.storage_local_cache_section

/**
 * Network & Connection settings: Server instance management and custom HTTP/SOCKS5 proxy.
 */
@Composable
internal fun NetworkConnectionSettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colorScheme = MaterialTheme.colorScheme

    // 1. Unified Server Instances Manager
    val totalServerRows = state.servers.size + 1
    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_servers_section)) {
        state.servers.forEachIndexed { idx, server ->
            val isActive = server.id == state.activeServer.id
            ExpressiveSettingsItem(
                position = expressivePositionFor(idx, totalServerRows),
                selected = isActive,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = server.name,
                                color = if (isActive) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (isActive) {
                                TwilightStatusBadge(
                                    text = stringResource(Res.string.settings_server_active_badge),
                                    containerColor = colorScheme.primaryContainer,
                                    contentColor = colorScheme.onPrimaryContainer,
                                    shape = CircleShape,
                                )
                            }
                        }
                        Text(
                            text = server.chatBaseUrl,
                            color = if (isActive) {
                                colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                            } else {
                                colorScheme.onSurfaceVariant
                            },
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!isActive) {
                        FilledTonalButton(
                            onClick = { store.selectServer(server.id) },
                            shape = CircleShape,
                            modifier = Modifier.handCursor(),
                        ) {
                            Text(stringResource(Res.string.settings_server_switch))
                        }
                    }
                    TextButton(
                        onClick = { store.openEditServerDialog(server) },
                        modifier = Modifier.handCursor(),
                    ) {
                        Text(stringResource(Res.string.server_menu_edit))
                    }
                }
            }
        }
        ExpressiveActionRow(
            title = stringResource(Res.string.server_menu_add),
            position = expressivePositionFor(state.servers.size, totalServerRows),
            onClick = store::openAddServerDialog,
        )
    }

    // 2. Network Proxy (HTTP / SOCKS5)
    var proxyEnabled by remember(state.networkProxyConfig) { mutableStateOf(state.networkProxyConfig.enabled) }
    var proxyType by remember(state.networkProxyConfig) { mutableStateOf(state.networkProxyConfig.type) }
    var proxyHost by remember(state.networkProxyConfig) { mutableStateOf(state.networkProxyConfig.host) }
    var proxyPort by remember(state.networkProxyConfig) { mutableStateOf(state.networkProxyConfig.port.toString()) }
    val parsedPort = proxyPort.trim().toIntOrNull()
    val candidateProxy = NetworkProxyConfig(
        enabled = proxyEnabled,
        type = proxyType,
        host = proxyHost.trim(),
        port = parsedPort ?: 7890,
    )
    val canApplyProxy = !proxyEnabled || (proxyHost.trim().isNotEmpty() && parsedPort != null && parsedPort in 1..65535)

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_proxy_section)) {
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_proxy_enable),
            description = stringResource(Res.string.settings_proxy_enable_desc),
            checked = proxyEnabled,
            onCheckedChange = { enabled ->
                proxyEnabled = enabled
                if (!enabled && state.networkProxyConfig.enabled) {
                    store.saveNetworkProxyConfig(candidateProxy.copy(enabled = false), reconnectNow = true)
                }
            },
            position = if (proxyEnabled) ExpressivePosition.TOP else ExpressivePosition.SINGLE,
        )
        if (proxyEnabled) {
            ExpressiveDropdownItem(
                title = stringResource(Res.string.settings_proxy_type),
                options = listOf(
                    NetworkProxyType.HTTP to "HTTP",
                    NetworkProxyType.SOCKS5 to "SOCKS5",
                ),
                selected = proxyType,
                onSelect = { proxyType = it },
                position = ExpressivePosition.MIDDLE,
            )
            ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = proxyHost,
                        onValueChange = { proxyHost = it },
                        label = { Text(stringResource(Res.string.settings_proxy_host)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = proxyPort,
                        onValueChange = { input -> proxyPort = input.filter { it.isDigit() }.take(5) },
                        label = { Text(stringResource(Res.string.settings_proxy_port)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.width(104.dp),
                    )
                }
                Button(
                    enabled = canApplyProxy,
                    onClick = { store.saveNetworkProxyConfig(candidateProxy, reconnectNow = true) },
                    shape = CircleShape,
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.settings_proxy_apply_reconnect))
                }
            }
        }
    }
}

/**
 * Storage & Data settings: Local SQLite cache inspection/cleanup, retention policy, and history export.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StorageSettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colorScheme = MaterialTheme.colorScheme
    val platformContext = LocalPlatformContext.current
    var imageCacheCleared by remember { mutableStateOf(false) }

    LaunchedEffect(state.activeSlot) {
        store.refreshStorageStats()
    }

    // 1. Local SQLite Cache & Retention Policy
    ExpressiveSettingsGroup(title = stringResource(Res.string.storage_local_cache_section)) {
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.storage_db_file_label),
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = state.activeSlot.dbFileName,
                    color = colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.storage_cached_messages_label),
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = state.cachedMessageCount.toString(),
                    color = colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        ExpressiveDropdownItem(
            title = stringResource(Res.string.settings_cache_limit_title),
            options = listOf(
                500 to "500",
                1000 to "1000",
                2000 to "2000",
                5000 to "5000",
                0 to stringResource(Res.string.settings_cache_limit_unlimited),
            ),
            selected = state.channelCacheLimit,
            onSelect = store::setChannelCacheLimit,
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = store::clearCurrentChannelCache,
                    shape = CircleShape,
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.storage_clear_channel_cache))
                }
                OutlinedButton(
                    onClick = {
                        val loader = SingletonImageLoader.get(platformContext)
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                        imageCacheCleared = true
                    },
                    shape = CircleShape,
                    modifier = Modifier.handCursor(),
                ) {
                    if (imageCacheCleared) {
                        Icon(
                            imageVector = TwilightIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(stringResource(Res.string.storage_clear_image_cache))
                }
                OutlinedButton(
                    onClick = store::clearAllLocalCache,
                    colors = TwilightButtonDefaults.destructiveOutlinedColors(),
                    border = TwilightButtonDefaults.destructiveBorder(),
                    shape = CircleShape,
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.storage_clear_all_cache))
                }
            }
        }
    }

    // 2. Current Channel Chat History Export (Markdown / JSON)
    ExpressiveSettingsGroup(
        title = stringResource(Res.string.settings_export_section),
        subtitle = stringResource(Res.string.settings_export_desc),
    ) {
        ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    enabled = !state.exportBusy,
                    onClick = { store.exportCurrentChannelHistory(ExportFormat.MARKDOWN) },
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .handCursor(),
                ) {
                    Text(
                        text = stringResource(Res.string.settings_export_markdown),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(
                    enabled = !state.exportBusy,
                    onClick = { store.exportCurrentChannelHistory(ExportFormat.JSON) },
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .handCursor(),
                ) {
                    Text(
                        text = stringResource(Res.string.settings_export_json),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
