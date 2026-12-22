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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.model.AccountType
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.protocol.alerts.RoomInputKind
import moe.asahinahotaru.twilight.light.protocol.alerts.RoomLinkParser
import moe.asahinahotaru.twilight.light.protocol.rooms.ServerConnectivityResult
import moe.asahinahotaru.twilight.light.protocol.rooms.VisibilityConsentRequirement
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiResourceResolver
import moe.asahinahotaru.twilight.light.storage.repository.AccountSlotRecord
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.LocalUiDensity
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightBannerTone
import moe.asahinahotaru.twilight.light.ui.kit.TwilightButtonDefaults
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightInlineBanner
import moe.asahinahotaru.twilight.light.ui.kit.TwilightLoadingIndicator
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListGroup
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSelectableSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightFloatAsState
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import moe.asahinahotaru.twilight.light.ui.theme.mediaViewerColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.account_guest_edit_nick
import twilight_light.shared.generated.resources.account_switcher_subtitle
import twilight_light.shared.generated.resources.action_back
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
import twilight_light.shared.generated.resources.image_download
import twilight_light.shared.generated.resources.image_preview_default_title
import twilight_light.shared.generated.resources.image_reset_view
import twilight_light.shared.generated.resources.image_rotate
import twilight_light.shared.generated.resources.image_save_original
import twilight_light.shared.generated.resources.image_view_original
import twilight_light.shared.generated.resources.image_viewing_original
import twilight_light.shared.generated.resources.image_zoom_in
import twilight_light.shared.generated.resources.image_zoom_out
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
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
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

    TwilightAdaptiveModal(
        title = stringResource(if (isEdit) Res.string.server_edit_title else Res.string.server_dialog_title),
        subtitle = stringResource(if (isEdit) Res.string.server_edit_subtitle else Res.string.server_add_subtitle),
        headerIcon = TwilightIcons.PublicGlobe,
        onDismiss = onDismiss,
        maxWidth = 540.dp,
        footer = {
            if (isEdit && !isOfficial && onDelete != null) {
                if (!confirmDelete) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = TwilightButtonDefaults.destructiveTextColors(),
                        modifier = Modifier.handCursor(),
                    ) {
                        Text(stringResource(Res.string.server_delete))
                    }
                } else {
                    Button(
                        onClick = { onDelete(existingServer.id) },
                        colors = TwilightButtonDefaults.destructiveColors(),
                        modifier = Modifier.handCursor(),
                    ) {
                        Text(stringResource(Res.string.server_delete_confirm))
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.handCursor(),
            ) {
                Text(stringResource(Res.string.action_cancel))
            }
            Button(
                enabled = chatUrlValid,
                modifier = Modifier.handCursor(),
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
            TwilightInlineBanner(
                message = stringResource(Res.string.server_official_readonly_hint),
                icon = TwilightIcons.Info,
                tone = TwilightBannerTone.INFO,
            )
        }

        OutlinedTextField(
            value = name,
            onValueChange = { if (!isOfficial) name = it },
            readOnly = isOfficial,
            label = { Text(stringResource(Res.string.server_name_label)) },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = chatUrl,
            onValueChange = { if (!isOfficial) chatUrl = it },
            readOnly = isOfficial,
            label = { Text(stringResource(Res.string.server_chat_url_label)) },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (derivedWs.isNotBlank()) {
                    Text(
                        text = derivedWs,
                        color = colorScheme.onSurfaceVariant,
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
                        color = if (testResult.reachable) extended.online else colorScheme.error,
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
                modifier = Modifier.handCursor(),
            ) {
                Text(
                    stringResource(
                        if (testBusy) Res.string.server_testing_connection else Res.string.server_test_connection,
                    ),
                )
            }
        }

        val advancedChevronRotation by animateTwilightFloatAsState(
            targetValue = if (showAdvanced) 90f else 0f,
            fast = true,
            label = "serverAdvancedChevron",
        )
        TwilightSegmentedListItem(
            index = 0,
            count = 1,
            onClick = { showAdvanced = !showAdvanced },
            containerColor = colorScheme.surfaceContainer,
            headlineContent = {
                Text(
                    text = stringResource(Res.string.server_advanced_toggle),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            trailingContent = {
                Icon(
                    imageVector = TwilightIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(advancedChevronRotation),
                )
            },
        )

        TwilightAnimatedVisibility(visible = showAdvanced, expandVertically = true) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = origin,
                    onValueChange = { if (!isOfficial) origin = it },
                    readOnly = isOfficial,
                    label = { Text(stringResource(Res.string.server_origin_label)) },
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = authIssuer,
                    onValueChange = { authIssuer = it },
                    label = { Text(stringResource(Res.string.server_auth_issuer_label)) },
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = oauthClientId,
                    onValueChange = { oauthClientId = it },
                    label = { Text(stringResource(Res.string.server_oauth_client_id_label)) },
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = storageUrl,
                    onValueChange = { storageUrl = it },
                    label = { Text(stringResource(Res.string.server_storage_url_label)) },
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = mediaUrl,
                    onValueChange = { mediaUrl = it },
                    label = { Text(stringResource(Res.string.server_media_url_label)) },
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = stickerUrl,
                    onValueChange = { stickerUrl = it },
                    label = { Text(stringResource(Res.string.server_sticker_url_label)) },
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nakoUrl,
                    onValueChange = { nakoUrl = it },
                    label = { Text(stringResource(Res.string.server_nako_url_label)) },
                    shape = MaterialTheme.shapes.small,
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
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var roomInput by remember { mutableStateOf("") }
    var inviteInput by remember { mutableStateOf("") }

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

    TwilightAdaptiveModal(
        title = stringResource(Res.string.room_dialog_title),
        subtitle = stringResource(Res.string.room_join_subtitle),
        headerIcon = TwilightIcons.Hash,
        onDismiss = onDismiss,
        maxWidth = 480.dp,
        footer = {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.handCursor(),
            ) {
                Text(stringResource(Res.string.action_cancel))
            }
            if (selectedTab == 0) {
                Button(
                    enabled = parsedPublicRoomId != null,
                    onClick = { parsedPublicRoomId?.let(onJoinPublicRoom) },
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.action_confirm))
                }
            } else {
                OutlinedButton(
                    enabled = state.isAuthenticated && inviteInput.isNotBlank() && !state.invitePreviewBusy,
                    onClick = { store.previewManagedRoomInvite(inviteInput) },
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.managed_room_invite_preview))
                }
                Button(
                    enabled = state.isAuthenticated && inviteInput.isNotBlank() && !state.invitePreviewBusy,
                    onClick = { store.acceptManagedRoomInvite(inviteInput) },
                    modifier = Modifier.handCursor(),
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
                shape = MaterialTheme.shapes.small,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (parsedPublicRoomId != null && parsedPublicRoomId != roomInput.trim()) {
                Text(
                    text = "# $parsedPublicRoomId",
                    color = extended.online,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            TwilightSegmentedListItem(
                index = 0,
                count = 1,
                onClick = onCreatePrivateRoom,
                containerColor = colorScheme.secondaryContainer,
                contentColor = colorScheme.onSecondaryContainer,
                leadingContent = {
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = MaterialTheme.shapes.small,
                        color = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = TwilightIcons.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                headlineContent = {
                    Text(
                        text = stringResource(Res.string.room_create_private_action),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                supportingContent = {
                    Text(
                        text = stringResource(Res.string.room_create_private_desc),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                trailingContent = {
                    Icon(
                        imageVector = TwilightIcons.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        } else {
            if (!state.isAuthenticated) {
                TwilightInlineBanner(
                    message = stringResource(Res.string.auth_requires_sekai_pass),
                    icon = TwilightIcons.Info,
                    tone = TwilightBannerTone.INFO,
                )
            }
            OutlinedTextField(
                value = inviteInput,
                onValueChange = { inviteInput = it },
                placeholder = { Text(stringResource(Res.string.managed_room_invite_join_hint)) },
                enabled = state.isAuthenticated,
                shape = MaterialTheme.shapes.small,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            state.invitePreviewError?.let { err ->
                Text(
                    text = err,
                    color = colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            state.invitePreviewRoom?.let { preview ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = colorScheme.primaryContainer.copy(alpha = 0.45f),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = preview.name,
                            color = colorScheme.onSurface,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (preview.description.isNotBlank()) {
                            Text(
                                text = preview.description,
                                color = colorScheme.onSurfaceVariant,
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
 * Managed Room creation dialog with segmented M3E single-choice option cards.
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
    val colorScheme = MaterialTheme.colorScheme
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var roomMode by remember { mutableStateOf("listed") }
    var visibilityPolicy by remember { mutableStateOf("hidden") }

    TwilightAdaptiveModal(
        title = stringResource(Res.string.managed_create_room),
        subtitle = stringResource(Res.string.room_create_subtitle),
        headerIcon = TwilightIcons.Add,
        onDismiss = onDismiss,
        maxWidth = 500.dp,
        footer = {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.handCursor(),
            ) {
                Text(stringResource(Res.string.action_cancel))
            }
            Button(
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.handCursor(),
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
            supportingText = { Text("${name.length}/60") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= 280) description = it },
            label = { Text(stringResource(Res.string.managed_room_desc_label)) },
            supportingText = { Text("${description.length}/280") },
            shape = MaterialTheme.shapes.small,
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(Res.string.room_mode_section),
            color = colorScheme.primary,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        TwilightSegmentedListGroup {
            ModalOptionCard(
                index = 0,
                count = 3,
                title = stringResource(Res.string.room_mode_listed_title),
                description = stringResource(Res.string.room_mode_listed_desc),
                leadingIcon = TwilightIcons.PublicGlobe,
                selected = roomMode == "listed",
                onClick = { roomMode = "listed" },
            )
            ModalOptionCard(
                index = 1,
                count = 3,
                title = stringResource(Res.string.room_mode_link_title),
                description = stringResource(Res.string.room_mode_link_desc),
                leadingIcon = TwilightIcons.Hash,
                selected = roomMode == "link",
                onClick = { roomMode = "link" },
            )
            ModalOptionCard(
                index = 2,
                count = 3,
                title = stringResource(Res.string.room_mode_invite_title),
                description = stringResource(Res.string.room_mode_invite_desc),
                leadingIcon = TwilightIcons.Lock,
                selected = roomMode == "invite",
                onClick = { roomMode = "invite" },
            )
        }

        Text(
            text = stringResource(Res.string.room_visibility_section),
            color = colorScheme.primary,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        TwilightSegmentedListGroup {
            ModalOptionCard(
                index = 0,
                count = 3,
                title = stringResource(Res.string.visibility_hidden),
                description = stringResource(Res.string.room_visibility_hidden_desc),
                selected = visibilityPolicy == "hidden",
                onClick = { visibilityPolicy = "hidden" },
            )
            ModalOptionCard(
                index = 1,
                count = 3,
                title = stringResource(Res.string.visibility_offline),
                description = stringResource(Res.string.room_visibility_offline_desc),
                selected = visibilityPolicy == "offline",
                onClick = { visibilityPolicy = "offline" },
            )
            ModalOptionCard(
                index = 2,
                count = 3,
                title = stringResource(Res.string.visibility_online),
                description = stringResource(Res.string.room_visibility_online_desc),
                selected = visibilityPolicy == "online",
                onClick = { visibilityPolicy = "online" },
            )
        }
    }
}

/**
 * Unified Account Switcher modal with inline guest nickname editing.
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
    val colorScheme = MaterialTheme.colorScheme
    var editingGuestNick by remember { mutableStateOf(false) }
    var nickDraft by remember(guestNickname) { mutableStateOf(guestNickname) }

    TwilightAdaptiveModal(
        title = stringResource(Res.string.auth_account_switcher_title, serverName),
        subtitle = stringResource(Res.string.account_switcher_subtitle, serverName),
        headerIcon = TwilightIcons.SwapHoriz,
        onDismiss = onDismiss,
        maxWidth = 460.dp,
        footer = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.handCursor(),
            ) {
                Text(stringResource(Res.string.action_close))
            }
            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = onSignInSekaiPass,
                enabled = !authBusy,
                modifier = Modifier.handCursor(),
            ) {
                Text(
                    if (authBusy) {
                        stringResource(Res.string.auth_signing_in)
                    } else {
                        stringResource(Res.string.auth_sign_in_sekai_pass)
                    },
                )
            }
        },
    ) {
        TwilightSegmentedListGroup {
            accounts.forEachIndexed { idx, account ->
                val isActive = account.slotId == activeSlot
                val isGuest = account.accountType == AccountType.GUEST
                TwilightSelectableSegmentedListItem(
                    index = idx,
                    count = accounts.size,
                    selected = isActive,
                    onClick = { onSwitchAccount(account.slotId) },
                    containerColor = colorScheme.surfaceContainer,
                    leadingContent = {
                        UserAvatar(
                            displayName = account.displayName,
                            avatarUrl = account.avatarUrl,
                            size = 36.dp,
                            containerColor = if (isActive) colorScheme.primary else colorScheme.surfaceContainerHighest,
                            contentColor = if (isActive) colorScheme.onPrimary else colorScheme.onSurface,
                        )
                    },
                    headlineContent = {
                        Text(
                            text = account.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    supportingContent = {
                        Text(
                            text = if (isGuest) {
                                stringResource(Res.string.status_guest_mode)
                            } else {
                                stringResource(Res.string.auth_sekai_pass_badge)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    },
                    trailingContent = {
                        if (isGuest) {
                            TextButton(onClick = { editingGuestNick = !editingGuestNick }) {
                                Text(
                                    text = stringResource(Res.string.account_guest_edit_nick),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        } else {
                            TextButton(
                                onClick = { onSignOutAccount(account.slotId) },
                                colors = TwilightButtonDefaults.destructiveTextColors(),
                            ) {
                                Text(
                                    text = stringResource(Res.string.auth_sign_out),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    },
                )
            }
        }

        TwilightAnimatedVisibility(visible = editingGuestNick, expandVertically = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = nickDraft,
                    onValueChange = { if (it.length <= 32) nickDraft = it },
                    label = { Text(stringResource(Res.string.settings_guest_nickname)) },
                    shape = MaterialTheme.shapes.small,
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

/**
 * Managed Room visibility consent dialog using segmented single-choice option cards.
 */
@Composable
fun VisibilityConsentDialog(
    requirement: VisibilityConsentRequirement,
    onConfirmVisibility: (String) -> Unit,
    onLeaveRoom: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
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
            TextButton(
                onClick = onLeaveRoom,
                modifier = Modifier.handCursor(),
            ) {
                Text(stringResource(Res.string.action_cancel))
            }
            Button(
                onClick = { onConfirmVisibility(selected) },
                modifier = Modifier.handCursor(),
            ) {
                Text(stringResource(Res.string.action_confirm))
            }
        },
    ) {
        Text(
            text = stringResource(Res.string.managed_visibility_desc, requirement.requiredPolicy),
            color = colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        TwilightSegmentedListGroup {
            requirement.allowedChoices.forEachIndexed { idx, choice ->
                val (label, desc) = when (choice) {
                    "online" -> stringResource(Res.string.visibility_online) to stringResource(Res.string.room_visibility_online_desc)
                    "offline" -> stringResource(Res.string.visibility_offline) to stringResource(Res.string.room_visibility_offline_desc)
                    else -> stringResource(Res.string.visibility_hidden) to stringResource(Res.string.room_visibility_hidden_desc)
                }
                ModalOptionCard(
                    index = idx,
                    count = requirement.allowedChoices.size,
                    title = label,
                    description = desc,
                    selected = selected == choice,
                    onClick = { selected = choice },
                )
            }
        }
    }
}

@Composable
fun FullscreenImagePreviewDialog(
    imageUrl: String,
    saveBusy: Boolean = false,
    onSaveOriginal: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val isTouch = LocalUiDensity.current.isTouch
    val viewerColors = remember { mediaViewerColors() }
    val uriHandler = LocalUriHandler.current
    val platformContext = LocalPlatformContext.current
    var scale by remember(imageUrl) { mutableStateOf(1f) }
    var rotation by remember(imageUrl) { mutableStateOf(0f) }
    var offset by remember(imageUrl) { mutableStateOf(Offset.Zero) }
    var chromeVisible by remember(imageUrl) { mutableStateOf(true) }
    var showingOriginal by remember(imageUrl) { mutableStateOf(false) }
    var originalLoading by remember(imageUrl) { mutableStateOf(false) }
    var originalReady by remember(imageUrl) { mutableStateOf(false) }

    val originalUrl = remember(imageUrl) {
        SekaiResourceResolver.resolveOriginalImageUrl(imageUrl)
    }
    val previewUrl = remember(imageUrl) {
        SekaiResourceResolver.resolvePreviewImageUrl(imageUrl, width = 1600)
    }
    val hasDistinctOriginal = previewUrl != originalUrl
    val downloadUrl = originalUrl
    val fallbackTitle = stringResource(Res.string.image_preview_default_title)
    val imageTitle = remember(originalUrl, fallbackTitle) {
        extractImageFilename(originalUrl).ifBlank { fallbackTitle }
    }

    val previewRequest = remember(platformContext, previewUrl) {
        ImageRequest.Builder(platformContext)
            .data(previewUrl)
            .build()
    }
    val originalRequest = remember(platformContext, originalUrl) {
        ImageRequest.Builder(platformContext)
            .data(originalUrl)
            .size(Size.ORIGINAL)
            .build()
    }

    fun triggerSaveOriginal() {
        if (onSaveOriginal != null) {
            onSaveOriginal(originalUrl)
        } else {
            try {
                uriHandler.openUri(downloadUrl)
            } catch (_: Exception) {
                // Ignore unhandled system URI schemes
            }
        }
    }

    fun toggleOriginalQuality() {
        val next = !showingOriginal
        showingOriginal = next
        if (!next) {
            originalLoading = false
        } else if (!originalReady) {
            originalLoading = true
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(viewerColors.canvas)
                .pointerInput(imageUrl) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Scroll) {
                                val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                if (dy != 0f) {
                                    scale = (scale * if (dy < 0f) 1.15f else 0.87f).coerceIn(0.5f, 5f)
                                    if (scale <= 1f) offset = Offset.Zero
                                }
                            }
                        }
                    }
                }
                .pointerInput(imageUrl) {
                    detectTapGestures(
                        onTap = { chromeVisible = !chromeVisible },
                        onDoubleTap = {
                            if (scale > 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        },
                    )
                }
                .pointerInput(imageUrl) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.5f, 5f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val transformModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = rotation
                    translationX = offset.x
                    translationY = offset.y
                }

            // Keep preview visible until the full-resolution original finishes decoding
            if (!showingOriginal || !hasDistinctOriginal || !originalReady) {
                AsyncImage(
                    model = if (hasDistinctOriginal) previewRequest else originalRequest,
                    contentDescription = imageTitle,
                    contentScale = ContentScale.Fit,
                    modifier = transformModifier,
                )
            }
            if (showingOriginal && hasDistinctOriginal) {
                AsyncImage(
                    model = originalRequest,
                    contentDescription = imageTitle,
                    contentScale = ContentScale.Fit,
                    onLoading = {
                        originalLoading = true
                    },
                    onSuccess = {
                        originalLoading = false
                        originalReady = true
                    },
                    onError = {
                        originalLoading = false
                        originalReady = false
                    },
                    modifier = transformModifier,
                )
            }

            // Dark translucent top bar (tap canvas to show/hide)
            TwilightAnimatedVisibility(
                visible = chromeVisible,
                fast = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                        color = viewerColors.chromeContainer,
                        contentColor = viewerColors.chromeContent,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TwilightIconButton(
                                onClick = onDismiss,
                                icon = if (isTouch) TwilightIcons.ArrowBack else TwilightIcons.Close,
                                contentDescription = stringResource(
                                    if (isTouch) Res.string.action_back else Res.string.action_close,
                                ),
                                tint = viewerColors.chromeContent,
                                containerColor = Color.Transparent,
                                compact = true,
                            )
                            Text(
                                text = imageTitle,
                                color = viewerColors.chromeContent,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (originalLoading) {
                                Box(
                                    modifier = Modifier.padding(end = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TwilightLoadingIndicator(size = 18.dp)
                                }
                            }
                        }
                    }
                }
            }

            // Platform-adapted dark translucent bottom toolbar (tap canvas to show/hide)
            TwilightAnimatedVisibility(
                visible = chromeVisible,
                fast = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = viewerColors.chromeContainer,
                    contentColor = viewerColors.chromeContent,
                ) {
                    if (isTouch) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (hasDistinctOriginal) {
                                MediaViewerPillAction(
                                    label = stringResource(
                                        if (showingOriginal) Res.string.image_viewing_original else Res.string.image_view_original,
                                    ),
                                    icon = TwilightIcons.HighQuality,
                                    active = showingOriginal,
                                    activeContainer = viewerColors.chromeActiveContainer,
                                    activeContent = viewerColors.chromeActiveContent,
                                    contentColor = viewerColors.chromeContent,
                                    onClick = ::toggleOriginalQuality,
                                )
                            }
                            if (saveBusy) {
                                Box(
                                    modifier = Modifier.size(38.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TwilightLoadingIndicator(size = 18.dp)
                                }
                            } else {
                                MediaViewerPillAction(
                                    label = stringResource(Res.string.image_download),
                                    icon = TwilightIcons.Download,
                                    active = false,
                                    activeContainer = viewerColors.chromeActiveContainer,
                                    activeContent = viewerColors.chromeActiveContent,
                                    contentColor = viewerColors.chromeContent,
                                    onClick = ::triggerSaveOriginal,
                                )
                            }
                            MediaViewerPillAction(
                                label = stringResource(Res.string.image_rotate),
                                icon = TwilightIcons.RotateRight,
                                active = false,
                                activeContainer = viewerColors.chromeActiveContainer,
                                activeContent = viewerColors.chromeActiveContent,
                                contentColor = viewerColors.chromeContent,
                                onClick = { rotation = (rotation + 90f) % 360f },
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TwilightIconButton(
                                onClick = {
                                    scale = (scale / 1.25f).coerceIn(0.5f, 5f)
                                    if (scale <= 1f) offset = Offset.Zero
                                },
                                icon = TwilightIcons.ZoomOut,
                                contentDescription = stringResource(Res.string.image_zoom_out),
                                tint = viewerColors.chromeContent,
                                containerColor = Color.Transparent,
                                compact = true,
                            )
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 32.dp)
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${(scale * 100).toInt()}%",
                                    color = viewerColors.chromeContent,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            TwilightIconButton(
                                onClick = { scale = (scale * 1.25f).coerceIn(0.5f, 5f) },
                                icon = TwilightIcons.ZoomIn,
                                contentDescription = stringResource(Res.string.image_zoom_in),
                                tint = viewerColors.chromeContent,
                                containerColor = Color.Transparent,
                                compact = true,
                            )
                            TwilightIconButton(
                                onClick = { rotation = (rotation + 90f) % 360f },
                                icon = TwilightIcons.RotateRight,
                                contentDescription = stringResource(Res.string.image_rotate),
                                tint = viewerColors.chromeContent,
                                containerColor = Color.Transparent,
                                compact = true,
                            )
                            TwilightIconButton(
                                onClick = {
                                    scale = 1f
                                    rotation = 0f
                                    offset = Offset.Zero
                                },
                                icon = TwilightIcons.FitScreen,
                                contentDescription = stringResource(Res.string.image_reset_view),
                                tint = viewerColors.chromeContent,
                                containerColor = Color.Transparent,
                                compact = true,
                            )
                            if (hasDistinctOriginal) {
                                MediaViewerPillAction(
                                    label = stringResource(
                                        if (showingOriginal) Res.string.image_viewing_original else Res.string.image_view_original,
                                    ),
                                    icon = TwilightIcons.HighQuality,
                                    active = showingOriginal,
                                    activeContainer = viewerColors.chromeActiveContainer,
                                    activeContent = viewerColors.chromeActiveContent,
                                    contentColor = viewerColors.chromeContent,
                                    onClick = ::toggleOriginalQuality,
                                )
                            }
                            if (saveBusy) {
                                Box(
                                    modifier = Modifier.size(34.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TwilightLoadingIndicator(size = 18.dp)
                                }
                            } else {
                                TwilightIconButton(
                                    onClick = ::triggerSaveOriginal,
                                    icon = TwilightIcons.Download,
                                    contentDescription = stringResource(Res.string.image_save_original),
                                    tint = viewerColors.chromeContent,
                                    containerColor = Color.Transparent,
                                    compact = true,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaViewerPillAction(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeContainer: Color,
    activeContent: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) activeContainer else Color.Transparent,
        contentColor = if (active) activeContent else contentColor,
        modifier = Modifier.handCursor(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun extractImageFilename(url: String): String {
    val clean = url.substringBefore('#').substringBefore('?').trimEnd('/')
    val segment = clean.substringAfterLast('/', "")
    if (segment.isBlank()) return ""
    return decodePercentSafe(segment)
}

private fun decodePercentSafe(raw: String): String {
    if ('%' !in raw) return raw
    val bytes = ArrayList<Byte>(raw.length)
    var i = 0
    while (i < raw.length) {
        val ch = raw[i]
        if (ch == '%' && i + 2 < raw.length) {
            val hi = raw[i + 1].digitToIntOrNull(16)
            val lo = raw[i + 2].digitToIntOrNull(16)
            if (hi != null && lo != null) {
                bytes.add(((hi shl 4) or lo).toByte())
                i += 3
                continue
            }
        }
        val encoded = ch.toString().encodeToByteArray()
        for (b in encoded) bytes.add(b)
        i++
    }
    return runCatching { bytes.toByteArray().decodeToString() }.getOrDefault(raw)
}
