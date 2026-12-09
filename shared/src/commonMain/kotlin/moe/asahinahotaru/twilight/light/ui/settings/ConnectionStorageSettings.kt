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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.server_menu_add
import twilight_light.shared.generated.resources.server_menu_edit
import twilight_light.shared.generated.resources.settings_cache_limit_title
import twilight_light.shared.generated.resources.settings_cache_limit_unlimited
import twilight_light.shared.generated.resources.settings_server_active_badge
import twilight_light.shared.generated.resources.settings_server_switch
import twilight_light.shared.generated.resources.settings_servers_section
import twilight_light.shared.generated.resources.storage_cached_messages_label
import twilight_light.shared.generated.resources.storage_clear_all_cache
import twilight_light.shared.generated.resources.storage_clear_channel_cache
import twilight_light.shared.generated.resources.storage_clear_image_cache
import twilight_light.shared.generated.resources.storage_db_file_label
import twilight_light.shared.generated.resources.storage_local_cache_section

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConnectionStorageSettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current
    val platformContext = LocalPlatformContext.current
    var imageCacheCleared by remember { mutableStateOf(false) }

    LaunchedEffect(state.activeSlot) {
        store.refreshStorageStats()
    }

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
                                color = if (isActive) colors.onSelected else colors.textPrimary,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isActive) {
                                Text(
                                    text = stringResource(Res.string.settings_server_active_badge),
                                    color = colors.onPrimaryContainer,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.primaryContainer)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = server.chatBaseUrl,
                            color = if (isActive) colors.onSelected.copy(alpha = 0.78f) else colors.textMuted,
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
                        ) {
                            Text(stringResource(Res.string.settings_server_switch))
                        }
                    }
                    TextButton(onClick = { store.openEditServerDialog(server) }) {
                        Text(stringResource(Res.string.server_menu_edit))
                    }
                }
            }
        }
        ExpressiveActionRow(
            title = stringResource(Res.string.server_menu_add),
            icon = TwilightIcons.Add,
            position = expressivePositionFor(state.servers.size, totalServerRows),
            onClick = store::openAddServerDialog,
        )
    }

    // 2. Local SQLite Cache & Retention Policy
    ExpressiveSettingsGroup(title = stringResource(Res.string.storage_local_cache_section)) {
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.storage_db_file_label),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = state.activeSlot.dbFileName,
                    color = colors.textPrimary,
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
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = state.cachedMessageCount.toString(),
                    color = colors.accent,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Text(
                text = stringResource(Res.string.settings_cache_limit_title),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            ExpressivePillWrapGroup(
                options = listOf(
                    500 to "500",
                    1000 to "1000",
                    2000 to "2000",
                    5000 to "5000",
                    0 to stringResource(Res.string.settings_cache_limit_unlimited),
                ),
                selected = state.channelCacheLimit,
                onSelect = store::setChannelCacheLimit,
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = store::clearCurrentChannelCache,
                    shape = CircleShape,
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
                ) {
                    Text(
                        text = if (imageCacheCleared) {
                            "${stringResource(Res.string.storage_clear_image_cache)} ✓"
                        } else {
                            stringResource(Res.string.storage_clear_image_cache)
                        },
                    )
                }
                OutlinedButton(
                    onClick = store::clearAllLocalCache,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                    shape = CircleShape,
                ) {
                    Text(stringResource(Res.string.storage_clear_all_cache))
                }
            }
        }
    }
}
