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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.model.AccountType
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.protocol.alerts.RoomInputKind
import moe.asahinahotaru.twilight.light.protocol.alerts.RoomLinkParser
import moe.asahinahotaru.twilight.light.protocol.rooms.ServerConnectivityResult
import moe.asahinahotaru.twilight.light.protocol.rooms.VisibilityConsentRequirement
import moe.asahinahotaru.twilight.light.storage.repository.AccountSlotRecord
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.account_guest_edit_nick
import twilight_light.shared.generated.resources.account_switcher_subtitle
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_confirm
import twilight_light.shared.generated.resources.action_save
import twilight_light.shared.generated.resources.auth_account_switcher_title
import twilight_light.shared.generated.resources.auth_requires_sekai_pass
import twilight_light.shared.generated.resources.auth_sekai_pass_badge
import twilight_light.shared.generated.resources.auth_sign_in_sekai_pass
import twilight_light.shared.generated.resources.auth_sign_out
import twilight_light.shared.generated.resources.auth_signing_in
import twilight_light.shared.generated.resources.managed_create_room
import twilight_light.shared.generated.resources.managed_room_desc_label
import twilight_light.shared.generated.resources.managed_room_invite_join_button
import twilight_light.shared.generated.resources.managed_room_invite_join_hint
import twilight_light.shared.generated.resources.managed_room_invite_preview
import twilight_light.shared.generated.resources.managed_room_name_label
import twilight_light.shared.generated.resources.managed_visibility_desc
import twilight_light.shared.generated.resources.managed_visibility_title
import twilight_light.shared.generated.resources.room_create_private_action
import twilight_light.shared.generated.resources.room_create_private_desc
import twilight_light.shared.generated.resources.room_create_subtitle
import twilight_light.shared.generated.resources.room_dialog_title
import twilight_light.shared.generated.resources.room_id_label
import twilight_light.shared.generated.resources.room_id_or_url_hint
import twilight_light.shared.generated.resources.room_join_subtitle
import twilight_light.shared.generated.resources.room_join_tab_invite
import twilight_light.shared.generated.resources.room_join_tab_public
import twilight_light.shared.generated.resources.room_mode_invite_desc
import twilight_light.shared.generated.resources.room_mode_invite_title
import twilight_light.shared.generated.resources.room_mode_link_desc
import twilight_light.shared.generated.resources.room_mode_link_title
import twilight_light.shared.generated.resources.room_mode_listed_desc
import twilight_light.shared.generated.resources.room_mode_listed_title
import twilight_light.shared.generated.resources.room_mode_section
import twilight_light.shared.generated.resources.room_visibility_hidden_desc
import twilight_light.shared.generated.resources.room_visibility_offline_desc
import twilight_light.shared.generated.resources.room_visibility_online_desc
import twilight_light.shared.generated.resources.room_visibility_section
import twilight_light.shared.generated.resources.server_add_subtitle
import twilight_light.shared.generated.resources.server_advanced_toggle
import twilight_light.shared.generated.resources.server_auth_issuer_label
import twilight_light.shared.generated.resources.server_chat_url_label
import twilight_light.shared.generated.resources.server_delete
import twilight_light.shared.generated.resources.server_delete_confirm
import twilight_light.shared.generated.resources.server_dialog_title
import twilight_light.shared.generated.resources.server_edit_subtitle
import twilight_light.shared.generated.resources.server_edit_title
import twilight_light.shared.generated.resources.server_media_url_label
import twilight_light.shared.generated.resources.server_nako_url_label
import twilight_light.shared.generated.resources.server_name_label
import twilight_light.shared.generated.resources.server_oauth_client_id_label
import twilight_light.shared.generated.resources.server_official_readonly_hint
import twilight_light.shared.generated.resources.server_origin_label
import twilight_light.shared.generated.resources.server_sticker_url_label
import twilight_light.shared.generated.resources.server_storage_url_label
import twilight_light.shared.generated.resources.server_test_connection
import twilight_light.shared.generated.resources.server_test_failed
import twilight_light.shared.generated.resources.server_test_ok
import twilight_light.shared.generated.resources.server_testing_connection
import twilight_light.shared.generated.resources.settings_guest_nickname
import twilight_light.shared.generated.resources.status_guest_mode
import twilight_light.shared.generated.resources.visibility_consent_subtitle
import twilight_light.shared.generated.resources.visibility_hidden
import twilight_light.shared.generated.resources.visibility_offline
import twilight_light.shared.generated.resources.visibility_online

/**
 * Unified modal for adding or editing a Nightcord server instance (with collapsible advanced endpoints
 * and live connectivity testing).
 */
@Composable
fun ServerProfileDialog(
    existingServer: ServerProfile?,
    testBusy: Boolean,
    testResult: ServerConnectivityResult?,
    onTestConnection: (String) -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        chatUrl: String,
        origin: String,
        authIssuer: String?,
        oauthClientId: String?,
        storageUrl: String?,
        mediaUrl: String?,
        stickerUrl: String?,
        nakoUrl: String?,
    ) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val isEdit = existingServer != null
    val isOfficial = existingServer?.isOfficial == true

    var name by remember(existingServer) { mutableStateOf(existingServer?.name.orEmpty()) }
    var chatUrl by remember(existingServer) { mutableStateOf(existingServer?.chatBaseUrl ?: "https://") }
    var origin by remember(existingServer) { mutableStateOf(existingServer?.origin.orEmpty()) }
    var authIssuer by remember(existingServer) {
        mutableStateOf(existingServer?.authIssuer ?: if (!isEdit) "https://id.nightcord.de5.net" else "")
    }
    var oauthClientId by remember(existingServer) { mutableStateOf(existingServer?.oauthClientId.orEmpty()) }
    var storageUrl by remember(existingServer) { mutableStateOf(existingServer?.storageBaseUrl.orEmpty()) }
    var mediaUrl by remember(existingServer) { mutableStateOf(existingServer?.mediaBaseUrl.orEmpty()) }
    var stickerUrl by remember(existingServer) { mutableStateOf(existingServer?.stickerBaseUrl.orEmpty()) }
    var nakoUrl by remember(existingServer) { mutableStateOf(existingServer?.nakoBaseUrl.orEmpty()) }
    var showAdvanced by remember(existingServer) { mutableStateOf(isOfficial) }
    var confirmDelete by remember(existingServer) { mutableStateOf(false) }

    val cleanChat = chatUrl.trim().trimEnd('/')
    val chatUrlValid = cleanChat.startsWith("http://") || cleanChat.startsWith("https://")
    val derivedWs = remember(cleanChat) {
        when {
            cleanChat.startsWith("https://") -> "wss://" + cleanChat.removePrefix("https://")
            cleanChat.startsWith("http://") -> "ws://" + cleanChat.removePrefix("http://")
            else -> ""
        }
    }

    TwilightModalDialog(
        title = stringResource(if (isEdit) Res.string.server_edit_title else Res.string.server_dialog_title),
        subtitle = stringResource(if (isEdit) Res.string.server_edit_subtitle else Res.string.server_add_subtitle),
        headerIcon = TwilightIcons.PublicGlobe,
        onDismiss = onDismiss,
        maxWidth = 540.dp,
        footer = {
            if (isEdit && !isOfficial && onDelete != null) {
                if (!confirmDelete) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(stringResource(Res.string.server_delete), color = colors.danger)
                    }
                } else {
                    Button(
                        onClick = { onDelete(existingServer.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                    ) {
                        Text(stringResource(Res.string.server_delete_confirm))
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_cancel))
            }
            Button(
                enabled = chatUrlValid,
                onClick = {
                    onSave(
                        existingServer?.id,
                        name,
                        chatUrl,
                        origin,
                        authIssuer.ifBlank { null },
                        oauthClientId.ifBlank { null },
                        storageUrl.ifBlank { null },
                        mediaUrl.ifBlank { null },
                        stickerUrl.ifBlank { null },
                        nakoUrl.ifBlank { null },
                    )
                },
            ) {
                Text(stringResource(if (isEdit) Res.string.action_save else Res.string.action_confirm))
            }
        },
    ) {
        if (isOfficial) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.accentMuted.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
            ) {
                Text(
                    text = stringResource(Res.string.server_official_readonly_hint),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                )
            }
        }

        // Core fields (2 items)
        OutlinedTextField(
            value = name,
            onValueChange = { if (!isOfficial) name = it },
            readOnly = isOfficial,
            label = { Text(stringResource(Res.string.server_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = chatUrl,
            onValueChange = { if (!isOfficial) chatUrl = it },
            readOnly = isOfficial,
            label = { Text(stringResource(Res.string.server_chat_url_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        // Derived WebSocket preview + Test Connection row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (derivedWs.isNotBlank()) {
                    Text(
                        text = derivedWs,
                        color = colors.textMuted,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (testResult != null) {
                    val resultText = if (testResult.reachable) {
                        stringResource(Res.string.server_test_ok, testResult.latencyMs.toInt(), testResult.officialRoomCount)
                    } else {
                        stringResource(Res.string.server_test_failed, testResult.errorMessage ?: "error")
                    }
                    Text(
                        text = resultText,
                        color = if (testResult.reachable) colors.online else colors.danger,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            OutlinedButton(
                enabled = chatUrlValid && !testBusy,
                onClick = { onTestConnection(cleanChat) },
            ) {
                Text(
                    stringResource(
                        if (testBusy) Res.string.server_testing_connection else Res.string.server_test_connection,
                    ),
                )
            }
        }

        // Collapsible Advanced Endpoints & OAuth
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .handCursor()
                .clickable { showAdvanced = !showAdvanced },
            shape = RoundedCornerShape(10.dp),
            color = colors.sidebarBg,
            border = BorderStroke(1.dp, colors.divider),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(Res.string.server_advanced_toggle),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = if (showAdvanced) TwilightIcons.ExpandMore else TwilightIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        AnimatedVisibility(visible = showAdvanced) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = origin,
                    onValueChange = { if (!isOfficial) origin = it },
                    readOnly = isOfficial,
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
                    value = storageUrl,
                    onValueChange = { storageUrl = it },
                    label = { Text(stringResource(Res.string.server_storage_url_label)) },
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
                OutlinedTextField(
                    value = stickerUrl,
                    onValueChange = { stickerUrl = it },
                    label = { Text(stringResource(Res.string.server_sticker_url_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nakoUrl,
                    onValueChange = { nakoUrl = it },
                    label = { Text(stringResource(Res.string.server_nako_url_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Unified 2-tab Join Room dialog:
 * - Tab 0: Join public/private room by ID or ?chat= URL, or create a random 64-hex private room.
 * - Tab 1: Preview and join a managed room via invite link or code.
 */
@Composable
fun JoinRoomDialog(
    initialTab: Int,
    state: TwilightUiState,
    store: TwilightAppStore,
    onDismiss: () -> Unit,
    onJoinPublicRoom: (String) -> Unit,
    onCreatePrivateRoom: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var roomInput by remember { mutableStateOf("") }
    var inviteInput by remember { mutableStateOf("") }

    // Smart auto-detection when pasting a Nightcord link into the opposite tab
    LaunchedEffect(roomInput) {
        if (selectedTab == 0 && RoomLinkParser.detectInputKind(roomInput) == RoomInputKind.MANAGED_INVITE) {
            inviteInput = roomInput.trim()
            roomInput = ""
            selectedTab = 1
        }
    }
    LaunchedEffect(inviteInput) {
        if (selectedTab == 1 && RoomLinkParser.detectInputKind(inviteInput) == RoomInputKind.PUBLIC_OR_PRIVATE_ROOM &&
            inviteInput.contains("://")
        ) {
            roomInput = inviteInput.trim()
            inviteInput = ""
            selectedTab = 0
        }
    }

    val parsedPublicRoomId = remember(roomInput) { RoomLinkParser.parsePublicRoomInput(roomInput) }

    TwilightModalDialog(
        title = stringResource(Res.string.room_dialog_title),
        subtitle = stringResource(Res.string.room_join_subtitle),
        headerIcon = TwilightIcons.Hash,
        onDismiss = onDismiss,
        maxWidth = 480.dp,
        footer = {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_cancel))
            }
            if (selectedTab == 0) {
                Button(
                    enabled = parsedPublicRoomId != null,
                    onClick = { parsedPublicRoomId?.let(onJoinPublicRoom) },
                ) {
                    Text(stringResource(Res.string.action_confirm))
                }
            } else {
                OutlinedButton(
                    enabled = state.isAuthenticated && inviteInput.isNotBlank() && !state.invitePreviewBusy,
                    onClick = { store.previewManagedRoomInvite(inviteInput) },
                ) {
                    Text(stringResource(Res.string.managed_room_invite_preview))
                }
                Button(
                    enabled = state.isAuthenticated && inviteInput.isNotBlank() && !state.invitePreviewBusy,
                    onClick = { store.acceptManagedRoomInvite(inviteInput) },
                ) {
                    Text(stringResource(Res.string.managed_room_invite_join_button))
                }
            }
        },
    ) {
        ModalTabBar(
            tabs = listOf(
                stringResource(Res.string.room_join_tab_public),
                stringResource(Res.string.room_join_tab_invite),
            ),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
        )

        if (selectedTab == 0) {
            OutlinedTextField(
                value = roomInput,
                onValueChange = { roomInput = it },
                label = { Text(stringResource(Res.string.room_id_label)) },
                placeholder = { Text(stringResource(Res.string.room_id_or_url_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (parsedPublicRoomId != null && parsedPublicRoomId != roomInput.trim()) {
                Text(
                    text = "# $parsedPublicRoomId",
                    color = colors.online,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            HorizontalDivider(color = colors.divider)

            // Prominent Random Private Room card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .handCursor()
                    .clickable(onClick = onCreatePrivateRoom),
                shape = RoundedCornerShape(12.dp),
                color = colors.sidebarBg,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.accentMuted),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = TwilightIcons.Lock,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(Res.string.room_create_private_action),
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(Res.string.room_create_private_desc),
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Icon(
                        imageVector = TwilightIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            if (!state.isAuthenticated) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.sidebarBg,
                    border = BorderStroke(1.dp, colors.divider),
                ) {
                    Text(
                        text = stringResource(Res.string.auth_requires_sekai_pass),
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
            OutlinedTextField(
                value = inviteInput,
                onValueChange = { inviteInput = it },
                placeholder = { Text(stringResource(Res.string.managed_room_invite_join_hint)) },
                enabled = state.isAuthenticated,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            state.invitePreviewError?.let { err ->
                Text(
                    text = err,
                    color = colors.danger,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            state.invitePreviewRoom?.let { preview ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.sidebarBg,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = preview.name,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (preview.description.isNotBlank()) {
                            Text(
                                text = preview.description,
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean-room Discord-style Managed Room creation dialog with descriptive single-choice cards.
 */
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
    val colors = LocalTwilightColors.current
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var roomMode by remember { mutableStateOf("listed") } // listed | link | invite
    var visibilityPolicy by remember { mutableStateOf("hidden") } // hidden | offline | online

    TwilightModalDialog(
        title = stringResource(Res.string.managed_create_room),
        subtitle = stringResource(Res.string.room_create_subtitle),
        headerIcon = TwilightIcons.Add,
        onDismiss = onDismiss,
        maxWidth = 540.dp,
        footer = {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_cancel))
            }
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val (disc, join) = when (roomMode) {
                        "listed" -> "listed" to "open"
                        "link" -> "unlisted" to "open"
                        else -> "unlisted" to "invite"
                    }
                    onCreate(name.trim(), description.trim(), disc, join, visibilityPolicy)
                },
            ) {
                Text(stringResource(Res.string.action_confirm))
            }
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 60) name = it },
            label = { Text(stringResource(Res.string.managed_room_name_label)) },
            supportingText = { Text("${name.length}/60", color = colors.textMuted) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= 280) description = it },
            label = { Text(stringResource(Res.string.managed_room_desc_label)) },
            supportingText = { Text("${description.length}/280", color = colors.textMuted) },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(Res.string.room_mode_section),
            color = colors.textSecondary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
        ModalOptionCard(
            title = stringResource(Res.string.room_mode_listed_title),
            description = stringResource(Res.string.room_mode_listed_desc),
            leadingIcon = TwilightIcons.PublicGlobe,
            selected = roomMode == "listed",
            onClick = { roomMode = "listed" },
        )
        ModalOptionCard(
            title = stringResource(Res.string.room_mode_link_title),
            description = stringResource(Res.string.room_mode_link_desc),
            leadingIcon = TwilightIcons.Hash,
            selected = roomMode == "link",
            onClick = { roomMode = "link" },
        )
        ModalOptionCard(
            title = stringResource(Res.string.room_mode_invite_title),
            description = stringResource(Res.string.room_mode_invite_desc),
            leadingIcon = TwilightIcons.Lock,
            selected = roomMode == "invite",
            onClick = { roomMode = "invite" },
        )

        Text(
            text = stringResource(Res.string.room_visibility_section),
            color = colors.textSecondary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
        ModalOptionCard(
            title = stringResource(Res.string.visibility_hidden),
            description = stringResource(Res.string.room_visibility_hidden_desc),
            selected = visibilityPolicy == "hidden",
            onClick = { visibilityPolicy = "hidden" },
        )
        ModalOptionCard(
            title = stringResource(Res.string.visibility_offline),
            description = stringResource(Res.string.room_visibility_offline_desc),
            selected = visibilityPolicy == "offline",
            onClick = { visibilityPolicy = "offline" },
        )
        ModalOptionCard(
            title = stringResource(Res.string.visibility_online),
            description = stringResource(Res.string.room_visibility_online_desc),
            selected = visibilityPolicy == "online",
            onClick = { visibilityPolicy = "online" },
        )
    }
}

/**
 * Unified Account Switcher dialog with inline guest nickname editing.
 */
@Composable
fun AccountSwitcherDialog(
    serverName: String,
    activeSlot: AccountSlotId,
    accounts: List<AccountSlotRecord>,
    guestNickname: String,
    authBusy: Boolean,
    onSwitchAccount: (AccountSlotId) -> Unit,
    onSaveGuestNickname: (String) -> Unit,
    onSignInSekaiPass: () -> Unit,
    onSignOutAccount: (AccountSlotId) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    var editingGuestNick by remember { mutableStateOf(false) }
    var nickDraft by remember(guestNickname) { mutableStateOf(guestNickname) }

    TwilightModalDialog(
        title = stringResource(Res.string.auth_account_switcher_title, serverName),
        subtitle = stringResource(Res.string.account_switcher_subtitle, serverName),
        headerIcon = TwilightIcons.SwapHoriz,
        onDismiss = onDismiss,
        maxWidth = 460.dp,
        footer = {
            Button(
                onClick = onSignInSekaiPass,
                enabled = !authBusy,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    if (authBusy) {
                        stringResource(Res.string.auth_signing_in)
                    } else {
                        stringResource(Res.string.auth_sign_in_sekai_pass)
                    },
                )
            }
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_close))
            }
        },
    ) {
        for (account in accounts) {
            val isActive = account.slotId == activeSlot
            val isGuest = account.accountType == AccountType.GUEST
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isActive) colors.selectedBg else colors.sidebarBg,
                border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) colors.accent else colors.divider),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .handCursor()
                            .clickable { onSwitchAccount(account.slotId) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        UserAvatar(
                            displayName = account.displayName,
                            avatarUrl = account.avatarUrl,
                            size = 36.dp,
                            containerColor = if (isActive) colors.accent else colors.elevatedBg,
                            contentColor = if (isActive) colors.onAccent else colors.textPrimary,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = account.displayName,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isGuest) {
                                    stringResource(Res.string.status_guest_mode)
                                } else {
                                    stringResource(Res.string.auth_sekai_pass_badge)
                                },
                                color = if (isGuest) colors.textMuted else colors.accent,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                        if (isGuest) {
                            TextButton(onClick = { editingGuestNick = !editingGuestNick }) {
                                Text(
                                    text = stringResource(Res.string.account_guest_edit_nick),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        } else {
                            TextButton(onClick = { onSignOutAccount(account.slotId) }) {
                                Text(
                                    text = stringResource(Res.string.auth_sign_out),
                                    color = colors.danger,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }

                    if (isGuest) {
                        AnimatedVisibility(visible = editingGuestNick) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = nickDraft,
                                    onValueChange = { if (it.length <= 32) nickDraft = it },
                                    label = { Text(stringResource(Res.string.settings_guest_nickname)) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    enabled = nickDraft.trim().isNotEmpty(),
                                    onClick = {
                                        onSaveGuestNickname(nickDraft)
                                        editingGuestNick = false
                                    },
                                ) {
                                    Text(stringResource(Res.string.action_save))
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
 * Managed Room visibility consent dialog using descriptive option cards.
 */
@Composable
fun VisibilityConsentDialog(
    requirement: VisibilityConsentRequirement,
    onConfirmVisibility: (String) -> Unit,
    onLeaveRoom: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    var selected by remember(requirement) {
        mutableStateOf(requirement.allowedChoices.firstOrNull() ?: "online")
    }

    TwilightModalDialog(
        title = stringResource(Res.string.managed_visibility_title),
        subtitle = stringResource(Res.string.visibility_consent_subtitle),
        headerIcon = TwilightIcons.People,
        onDismiss = {},
        dismissOnBackPress = false,
        dismissOnClickOutside = false,
        maxWidth = 460.dp,
        footer = {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onLeaveRoom) {
                Text(stringResource(Res.string.action_cancel))
            }
            Button(onClick = { onConfirmVisibility(selected) }) {
                Text(stringResource(Res.string.action_confirm))
            }
        },
    ) {
        Text(
            text = stringResource(Res.string.managed_visibility_desc, requirement.requiredPolicy),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        for (choice in requirement.allowedChoices) {
            val (label, desc) = when (choice) {
                "online" -> stringResource(Res.string.visibility_online) to stringResource(Res.string.room_visibility_online_desc)
                "offline" -> stringResource(Res.string.visibility_offline) to stringResource(Res.string.room_visibility_offline_desc)
                else -> stringResource(Res.string.visibility_hidden) to stringResource(Res.string.room_visibility_hidden_desc)
            }
            ModalOptionCard(
                title = label,
                description = desc,
                selected = selected == choice,
                onClick = { selected = choice },
            )
        }
    }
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
