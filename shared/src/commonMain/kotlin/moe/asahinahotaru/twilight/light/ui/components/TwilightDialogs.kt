/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_confirm
import twilight_light.shared.generated.resources.nav_settings
import twilight_light.shared.generated.resources.room_dialog_title
import twilight_light.shared.generated.resources.room_id_label
import twilight_light.shared.generated.resources.server_chat_url_label
import twilight_light.shared.generated.resources.server_delete
import twilight_light.shared.generated.resources.server_dialog_title
import twilight_light.shared.generated.resources.server_media_url_label
import twilight_light.shared.generated.resources.server_name_label
import twilight_light.shared.generated.resources.server_origin_label
import twilight_light.shared.generated.resources.server_sticker_url_label
import twilight_light.shared.generated.resources.settings_db_isolation
import twilight_light.shared.generated.resources.settings_guest_nickname
import twilight_light.shared.generated.resources.settings_guest_nickname_hint
import twilight_light.shared.generated.resources.settings_platform_info
import twilight_light.shared.generated.resources.settings_save_apply
import twilight_light.shared.generated.resources.settings_server_info
import twilight_light.shared.generated.resources.theme_discord_dark
import twilight_light.shared.generated.resources.theme_light
import twilight_light.shared.generated.resources.theme_monet_dynamic
import twilight_light.shared.generated.resources.theme_section_title
import twilight_light.shared.generated.resources.theme_twilight_dark

@Composable
fun AddServerDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, chatUrl: String, origin: String, stickerUrl: String?, mediaUrl: String?) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var chatUrl by remember { mutableStateOf("https://") }
    var origin by remember { mutableStateOf("") }
    var stickerUrl by remember { mutableStateOf("") }
    var mediaUrl by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.server_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.server_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = chatUrl,
                    onValueChange = { chatUrl = it },
                    label = { Text(stringResource(Res.string.server_chat_url_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = origin,
                    onValueChange = { origin = it },
                    label = { Text(stringResource(Res.string.server_origin_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = stickerUrl,
                    onValueChange = { stickerUrl = it },
                    label = { Text(stringResource(Res.string.server_sticker_url_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = mediaUrl,
                    onValueChange = { mediaUrl = it },
                    label = { Text(stringResource(Res.string.server_media_url_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        name,
                        chatUrl,
                        origin,
                        stickerUrl.ifBlank { null },
                        mediaUrl.ifBlank { null },
                    )
                },
                enabled = chatUrl.startsWith("http://") || chatUrl.startsWith("https://"),
            ) {
                Text(stringResource(Res.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_cancel))
            }
        },
    )
}

@Composable
fun JoinRoomDialog(
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit,
) {
    var roomId by remember { mutableStateOf("") }
    val valid = remember(roomId) {
        val trimmed = roomId.trim()
        trimmed.matches(Regex("^[a-z0-9-]{1,32}$")) || trimmed.matches(Regex("^[a-f0-9]{64}$"))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.room_dialog_title)) },
        text = {
            OutlinedTextField(
                value = roomId,
                onValueChange = { roomId = it },
                label = { Text(stringResource(Res.string.room_id_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onJoin(roomId.trim()) },
                enabled = valid,
            ) {
                Text(stringResource(Res.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    activeServer: ServerProfile,
    activeSlot: AccountSlotId,
    platformInfo: PlatformInfo,
    currentNickname: String,
    activeTheme: ThemePreset,
    onSelectTheme: (ThemePreset) -> Unit,
    onSaveNickname: (String) -> Unit,
    onDeleteServer: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    var nickname by remember(currentNickname) { mutableStateOf(currentNickname) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.nav_settings)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { if (it.length <= 32) nickname = it },
                    label = { Text(stringResource(Res.string.settings_guest_nickname)) },
                    supportingText = { Text(stringResource(Res.string.settings_guest_nickname_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { onSaveNickname(nickname) },
                    enabled = nickname.trim().isNotEmpty() && nickname.trim() != currentNickname,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(Res.string.settings_save_apply))
                }

                HorizontalDivider(color = colors.divider)

                Text(
                    text = stringResource(Res.string.theme_section_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = activeTheme == ThemePreset.TWILIGHT_DARK,
                        onClick = { onSelectTheme(ThemePreset.TWILIGHT_DARK) },
                        label = { Text(stringResource(Res.string.theme_twilight_dark)) },
                    )
                    FilterChip(
                        selected = activeTheme == ThemePreset.DISCORD_DARK,
                        onClick = { onSelectTheme(ThemePreset.DISCORD_DARK) },
                        label = { Text(stringResource(Res.string.theme_discord_dark)) },
                    )
                    FilterChip(
                        selected = activeTheme == ThemePreset.LIGHT,
                        onClick = { onSelectTheme(ThemePreset.LIGHT) },
                        label = { Text(stringResource(Res.string.theme_light)) },
                    )
                    FilterChip(
                        selected = activeTheme == ThemePreset.MONET_DYNAMIC,
                        onClick = { onSelectTheme(ThemePreset.MONET_DYNAMIC) },
                        label = { Text(stringResource(Res.string.theme_monet_dynamic)) },
                    )
                }

                HorizontalDivider(color = colors.divider)

                SettingsMetaRow(
                    label = stringResource(Res.string.settings_server_info),
                    value = "${activeServer.name} (${activeServer.chatBaseUrl})",
                )
                SettingsMetaRow(
                    label = stringResource(Res.string.settings_platform_info),
                    value = platformInfo.displayName,
                )
                SettingsMetaRow(
                    label = stringResource(Res.string.settings_db_isolation),
                    value = activeSlot.dbFileName,
                )

                if (!activeServer.isOfficial) {
                    Button(
                        onClick = { onDeleteServer(activeServer.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(Res.string.server_delete))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_close))
            }
        },
    )
}

@Composable
private fun SettingsMetaRow(label: String, value: String) {
    val colors = LocalTwilightColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        Text(text = value, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
    }
}
