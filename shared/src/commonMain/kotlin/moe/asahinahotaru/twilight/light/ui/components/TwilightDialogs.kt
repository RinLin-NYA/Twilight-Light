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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.model.AccountType
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.protocol.rooms.VisibilityConsentRequirement
import moe.asahinahotaru.twilight.light.storage.repository.AccountSlotRecord
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_confirm
import twilight_light.shared.generated.resources.auth_account_switcher_title
import twilight_light.shared.generated.resources.auth_sekai_pass_badge
import twilight_light.shared.generated.resources.auth_sign_in_sekai_pass
import twilight_light.shared.generated.resources.auth_sign_out
import twilight_light.shared.generated.resources.auth_signing_in
import twilight_light.shared.generated.resources.language_english
import twilight_light.shared.generated.resources.language_system
import twilight_light.shared.generated.resources.language_zh_cn
import twilight_light.shared.generated.resources.managed_create_room
import twilight_light.shared.generated.resources.managed_room_desc_label
import twilight_light.shared.generated.resources.managed_room_name_label
import twilight_light.shared.generated.resources.managed_visibility_desc
import twilight_light.shared.generated.resources.managed_visibility_title
import twilight_light.shared.generated.resources.nav_settings
import twilight_light.shared.generated.resources.room_create_private_action
import twilight_light.shared.generated.resources.room_dialog_title
import twilight_light.shared.generated.resources.room_id_label
import twilight_light.shared.generated.resources.server_auth_issuer_label
import twilight_light.shared.generated.resources.server_chat_url_label
import twilight_light.shared.generated.resources.server_delete
import twilight_light.shared.generated.resources.server_dialog_title
import twilight_light.shared.generated.resources.server_media_url_label
import twilight_light.shared.generated.resources.server_name_label
import twilight_light.shared.generated.resources.server_oauth_client_id_label
import twilight_light.shared.generated.resources.server_origin_label
import twilight_light.shared.generated.resources.server_sticker_url_label
import twilight_light.shared.generated.resources.settings_db_isolation
import twilight_light.shared.generated.resources.settings_guest_nickname
import twilight_light.shared.generated.resources.settings_guest_nickname_hint
import twilight_light.shared.generated.resources.settings_language_section
import twilight_light.shared.generated.resources.settings_oauth_section
import twilight_light.shared.generated.resources.settings_platform_info
import twilight_light.shared.generated.resources.settings_save_apply
import twilight_light.shared.generated.resources.settings_save_oauth
import twilight_light.shared.generated.resources.settings_server_info
import twilight_light.shared.generated.resources.settings_ui_scale_section
import twilight_light.shared.generated.resources.status_guest_mode
import twilight_light.shared.generated.resources.theme_discord_dark
import twilight_light.shared.generated.resources.theme_light
import twilight_light.shared.generated.resources.theme_monet_dynamic
import twilight_light.shared.generated.resources.theme_section_title
import twilight_light.shared.generated.resources.theme_twilight_dark
import twilight_light.shared.generated.resources.ui_scale_auto
import twilight_light.shared.generated.resources.visibility_hidden
import twilight_light.shared.generated.resources.visibility_offline
import twilight_light.shared.generated.resources.visibility_online

@Composable
fun AddServerDialog(
    onDismiss: () -> Unit,
    onAdd: (
        name: String,
        chatUrl: String,
        origin: String,
        authIssuer: String?,
        oauthClientId: String?,
        stickerUrl: String?,
        mediaUrl: String?,
    ) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var chatUrl by remember { mutableStateOf("https://") }
    var origin by remember { mutableStateOf("") }
    var authIssuer by remember { mutableStateOf("https://id.nightcord.de5.net") }
    var oauthClientId by remember { mutableStateOf("") }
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
                    value = authIssuer,
                    onValueChange = { authIssuer = it },
                    label = { Text(stringResource(Res.string.server_auth_issuer_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = oauthClientId,
                    onValueChange = { oauthClientId = it },
                    label = { Text(stringResource(Res.string.server_oauth_client_id_label)) },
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
                        authIssuer.ifBlank { null },
                        oauthClientId.ifBlank { null },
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
    onCreatePrivateRoom: (() -> Unit)? = null,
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = roomId,
                    onValueChange = { roomId = it },
                    label = { Text(stringResource(Res.string.room_id_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (onCreatePrivateRoom != null) {
                    OutlinedButton(
                        onClick = onCreatePrivateRoom,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(Res.string.room_create_private_action))
                    }
                }
            }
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
fun CreateManagedRoomDialog(
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        description: String,
        discoverability: String,
        joinPolicy: String,
        visibilityPolicy: String,
    ) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var discoverability by remember { mutableStateOf("listed") }
    var joinPolicy by remember { mutableStateOf("open") }
    var visibilityPolicy by remember { mutableStateOf("hidden") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.managed_create_room)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text(stringResource(Res.string.managed_room_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 280) description = it },
                    label = { Text(stringResource(Res.string.managed_room_desc_label)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = discoverability == "listed",
                        onClick = {
                            discoverability = "listed"
                            joinPolicy = "open"
                        },
                        label = { Text("Listed") },
                    )
                    FilterChip(
                        selected = discoverability == "unlisted",
                        onClick = { discoverability = "unlisted" },
                        label = { Text("Unlisted") },
                    )
                    if (discoverability == "unlisted") {
                        FilterChip(
                            selected = joinPolicy == "invite",
                            onClick = { joinPolicy = if (joinPolicy == "invite") "open" else "invite" },
                            label = { Text("Invite Only") },
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = visibilityPolicy == "hidden",
                        onClick = { visibilityPolicy = "hidden" },
                        label = { Text(stringResource(Res.string.visibility_hidden)) },
                    )
                    FilterChip(
                        selected = visibilityPolicy == "offline",
                        onClick = { visibilityPolicy = "offline" },
                        label = { Text(stringResource(Res.string.visibility_offline)) },
                    )
                    FilterChip(
                        selected = visibilityPolicy == "online",
                        onClick = { visibilityPolicy = "online" },
                        label = { Text(stringResource(Res.string.visibility_online)) },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(name, description, discoverability, joinPolicy, visibilityPolicy)
                },
                enabled = name.trim().isNotEmpty(),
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
fun AccountSwitcherDialog(
    serverName: String,
    activeSlot: AccountSlotId,
    accounts: List<AccountSlotRecord>,
    authBusy: Boolean,
    onSwitchAccount: (AccountSlotId) -> Unit,
    onSignInSekaiPass: () -> Unit,
    onSignOutAccount: (AccountSlotId) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalTwilightColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.auth_account_switcher_title, serverName)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (account in accounts) {
                    val isActive = account.slotId == activeSlot
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isActive) colors.accentMuted else colors.sidebarBg)
                            .clickable { onSwitchAccount(account.slotId) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        UserAvatar(
                            displayName = account.displayName,
                            avatarUrl = account.avatarUrl,
                            size = 34.dp,
                            containerColor = if (isActive) colors.accent else colors.elevatedBg,
                            contentColor = if (isActive) colors.onAccent else colors.textPrimary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.displayName,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (account.accountType == AccountType.SEKAI_PASS) {
                                    "${stringResource(Res.string.auth_sekai_pass_badge)} · ${account.slotId.dbFileName}"
                                } else {
                                    "${stringResource(Res.string.status_guest_mode)} · ${account.slotId.dbFileName}"
                                },
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (account.accountType == AccountType.SEKAI_PASS) {
                            TextButton(onClick = { onSignOutAccount(account.slotId) }) {
                                Text(
                                    text = stringResource(Res.string.auth_sign_out),
                                    color = colors.danger,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.divider)

                Button(
                    onClick = onSignInSekaiPass,
                    enabled = !authBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (authBusy) {
                            stringResource(Res.string.auth_signing_in)
                        } else {
                            stringResource(Res.string.auth_sign_in_sekai_pass)
                        },
                    )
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
fun VisibilityConsentDialog(
    requirement: VisibilityConsentRequirement,
    onConfirmVisibility: (String) -> Unit,
    onLeaveRoom: () -> Unit,
) {
    var selected by remember(requirement) {
        mutableStateOf(requirement.allowedChoices.firstOrNull() ?: "online")
    }

    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(Res.string.managed_visibility_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(Res.string.managed_visibility_desc, requirement.requiredPolicy),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (choice in requirement.allowedChoices) {
                        val label = when (choice) {
                            "online" -> stringResource(Res.string.visibility_online)
                            "offline" -> stringResource(Res.string.visibility_offline)
                            else -> stringResource(Res.string.visibility_hidden)
                        }
                        FilterChip(
                            selected = selected == choice,
                            onClick = { selected = choice },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmVisibility(selected) }) {
                Text(stringResource(Res.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onLeaveRoom) {
                Text(stringResource(Res.string.action_cancel))
            }
        },
    )
}

@Composable
fun FullscreenImagePreviewDialog(
    imageUrl: String,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    var scale by remember(imageUrl) { mutableStateOf(1f) }
    var rotation by remember(imageUrl) { mutableStateOf(0f) }
    var offset by remember(imageUrl) { mutableStateOf(Offset.Zero) }
    val viewerUrl = remember(imageUrl) {
        if ("/images/" in imageUrl && "?" !in imageUrl) "$imageUrl?preview=1&w=1600" else imageUrl
    }
    val downloadUrl = remember(imageUrl) {
        if ("/images/" in imageUrl && "?" !in imageUrl) "$imageUrl?download=1" else imageUrl
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.90f))
                .pointerInput(imageUrl) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Scroll) {
                                val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                if (dy != 0f) {
                                    scale = (scale * if (dy < 0f) 1.15f else 0.87f).coerceIn(0.5f, 5f)
                                }
                            }
                        }
                    }
                }
                .pointerInput(imageUrl) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.5f, 5f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                }
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = viewerUrl,
                contentDescription = imageUrl,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationZ = rotation
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { scale = (scale / 1.25f).coerceIn(0.5f, 5f) }) {
                    Text("−", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "${(scale * 100).toInt()}%",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                )
                TextButton(onClick = { scale = (scale * 1.25f).coerceIn(0.5f, 5f) }) {
                    Text("+", color = Color.White, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { rotation = (rotation + 90f) % 360f }) {
                    Text("↻", color = Color.White, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = {
                        scale = 1f
                        rotation = 0f
                        offset = Offset.Zero
                    },
                ) {
                    Text("1:1", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(
                    onClick = {
                        try {
                            uriHandler.openUri(downloadUrl)
                        } catch (_: Exception) {
                            // Ignore unhandled URI errors
                        }
                    },
                ) {
                    Text("↓", color = Color.White, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.action_close), color = Color.White)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    activeServer: ServerProfile,
    activeSlot: AccountSlotId,
    platformInfo: PlatformInfo,
    currentNickname: String,
    activeTheme: ThemePreset,
    activeLanguage: AppLanguage,
    uiScaleOverride: Float?,
    onSelectTheme: (ThemePreset) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectUiScale: (Float?) -> Unit,
    onSaveNickname: (String) -> Unit,
    onSaveServerOAuth: (serverId: String, authIssuer: String?, oauthClientId: String?) -> Unit,
    onDeleteServer: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    var nickname by remember(currentNickname) { mutableStateOf(currentNickname) }
    var authIssuer by remember(activeServer) { mutableStateOf(activeServer.authIssuer.orEmpty()) }
    var oauthClientId by remember(activeServer) { mutableStateOf(activeServer.oauthClientId.orEmpty()) }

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
                    text = stringResource(Res.string.settings_oauth_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                )
                OutlinedTextField(
                    value = authIssuer,
                    onValueChange = { authIssuer = it },
                    label = { Text(stringResource(Res.string.server_auth_issuer_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = oauthClientId,
                    onValueChange = { oauthClientId = it },
                    label = { Text(stringResource(Res.string.server_oauth_client_id_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        onSaveServerOAuth(
                            activeServer.id,
                            authIssuer.ifBlank { null },
                            oauthClientId.ifBlank { null },
                        )
                    },
                    enabled = authIssuer.trim() != activeServer.authIssuer.orEmpty() ||
                        oauthClientId.trim() != activeServer.oauthClientId.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(Res.string.settings_save_oauth))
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
                        selected = activeTheme == ThemePreset.ASH,
                        onClick = { onSelectTheme(ThemePreset.ASH) },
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

                Text(
                    text = stringResource(Res.string.settings_language_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = activeLanguage == AppLanguage.SYSTEM,
                        onClick = { onSelectLanguage(AppLanguage.SYSTEM) },
                        label = { Text(stringResource(Res.string.language_system)) },
                    )
                    FilterChip(
                        selected = activeLanguage == AppLanguage.ENGLISH,
                        onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                        label = { Text(stringResource(Res.string.language_english)) },
                    )
                    FilterChip(
                        selected = activeLanguage == AppLanguage.ZH_CN,
                        onClick = { onSelectLanguage(AppLanguage.ZH_CN) },
                        label = { Text(stringResource(Res.string.language_zh_cn)) },
                    )
                }

                HorizontalDivider(color = colors.divider)

                Text(
                    text = stringResource(Res.string.settings_ui_scale_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = uiScaleOverride == null,
                        onClick = { onSelectUiScale(null) },
                        label = { Text(stringResource(Res.string.ui_scale_auto)) },
                    )
                    listOf(1.0f to "1.0x", 1.25f to "1.25x", 1.5f to "1.5x", 1.75f to "1.75x", 2.0f to "2.0x")
                        .forEach { (factor, label) ->
                            FilterChip(
                                selected = uiScaleOverride != null && kotlin.math.abs(uiScaleOverride - factor) < 0.02f,
                                onClick = { onSelectUiScale(factor) },
                                label = { Text(label) },
                            )
                        }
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
