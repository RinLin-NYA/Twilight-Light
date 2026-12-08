/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.baseplate

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.MAX_CHAT_MESSAGE_UTF16
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.dm.SocialPerson
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomInfo
import moe.asahinahotaru.twilight.light.renderer.compose.RichMessageView
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.ui.components.AccountSwitcherDialog
import moe.asahinahotaru.twilight.light.ui.components.AddServerDialog
import moe.asahinahotaru.twilight.light.ui.components.CreateManagedRoomDialog
import moe.asahinahotaru.twilight.light.ui.components.FullscreenImagePreviewDialog
import moe.asahinahotaru.twilight.light.ui.components.JoinRoomDialog
import moe.asahinahotaru.twilight.light.ui.components.SettingsDialog
import moe.asahinahotaru.twilight.light.ui.components.StickerPickerPanel
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.components.VisibilityConsentDialog
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.TwilightTheme
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_dismiss
import twilight_light.shared.generated.resources.auth_requires_sekai_pass
import twilight_light.shared.generated.resources.auth_sekai_pass_badge
import twilight_light.shared.generated.resources.auth_sign_in_sekai_pass
import twilight_light.shared.generated.resources.auth_signing_in
import twilight_light.shared.generated.resources.chat_empty_timeline
import twilight_light.shared.generated.resources.chat_input_placeholder
import twilight_light.shared.generated.resources.chat_load_older
import twilight_light.shared.generated.resources.chat_loading_older
import twilight_light.shared.generated.resources.chat_message_failed
import twilight_light.shared.generated.resources.chat_message_pending
import twilight_light.shared.generated.resources.chat_reply
import twilight_light.shared.generated.resources.chat_replying_to
import twilight_light.shared.generated.resources.chat_send
import twilight_light.shared.generated.resources.chat_stickers
import twilight_light.shared.generated.resources.chat_upload
import twilight_light.shared.generated.resources.chat_uploading
import twilight_light.shared.generated.resources.dm_accept
import twilight_light.shared.generated.resources.dm_add_friend
import twilight_light.shared.generated.resources.dm_open_chat
import twilight_light.shared.generated.resources.dm_reject
import twilight_light.shared.generated.resources.dm_request_pending_banner
import twilight_light.shared.generated.resources.dm_search_action
import twilight_light.shared.generated.resources.dm_search_people_hint
import twilight_light.shared.generated.resources.dm_select_hint
import twilight_light.shared.generated.resources.managed_create_room
import twilight_light.shared.generated.resources.managed_room_join
import twilight_light.shared.generated.resources.managed_room_leave
import twilight_light.shared.generated.resources.managed_select_hint
import twilight_light.shared.generated.resources.member_guest_badge
import twilight_light.shared.generated.resources.member_mobile_badge
import twilight_light.shared.generated.resources.members_offline_header
import twilight_light.shared.generated.resources.members_online_header
import twilight_light.shared.generated.resources.nav_custom_rooms
import twilight_light.shared.generated.resources.nav_dm_conversations_section
import twilight_light.shared.generated.resources.nav_dm_tab
import twilight_light.shared.generated.resources.nav_friends_section
import twilight_light.shared.generated.resources.nav_join_room
import twilight_light.shared.generated.resources.nav_lobby_managed_rooms
import twilight_light.shared.generated.resources.nav_managed_rooms_tab
import twilight_light.shared.generated.resources.nav_members
import twilight_light.shared.generated.resources.nav_my_managed_rooms
import twilight_light.shared.generated.resources.nav_official_rooms
import twilight_light.shared.generated.resources.nav_public_rooms_tab
import twilight_light.shared.generated.resources.nav_settings
import twilight_light.shared.generated.resources.status_connected
import twilight_light.shared.generated.resources.status_connecting
import twilight_light.shared.generated.resources.status_disconnected
import twilight_light.shared.generated.resources.status_error
import twilight_light.shared.generated.resources.status_guest_mode
import twilight_light.shared.generated.resources.status_reconnecting
import kotlin.time.Instant

@Composable
fun TwilightMainScreen(
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
) {
    LaunchedEffect(store) {
        store.start()
    }
    val state by store.state.collectAsState()

    TwilightTheme(preset = state.themePreset) {
        val colors = LocalTwilightColors.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.railBg)
                .safeDrawingPadding(),
        ) {
            val isExpanded = maxWidth >= 840.dp
            if (isExpanded) {
                DesktopFourPaneShell(state = state, store = store)
            } else {
                MobileDualDrawerShell(state = state, store = store)
            }
        }

        if (state.showAddServerDialog) {
            AddServerDialog(
                onDismiss = { store.setShowAddServerDialog(false) },
                onAdd = { name, chatUrl, origin, authIssuer, oauthClientId, stickerUrl, mediaUrl ->
                    store.addServer(name, chatUrl, origin, authIssuer, oauthClientId, stickerUrl, mediaUrl)
                },
            )
        }
        if (state.showJoinRoomDialog) {
            JoinRoomDialog(
                onDismiss = { store.setShowJoinRoomDialog(false) },
                onJoin = { roomId -> store.selectRoom(roomId) },
            )
        }
        if (state.showCreateManagedRoomDialog) {
            CreateManagedRoomDialog(
                onDismiss = { store.setShowCreateManagedRoomDialog(false) },
                onCreate = { name, desc, discoverability, joinPolicy, visibilityPolicy ->
                    store.createManagedRoom(name, desc, discoverability, joinPolicy, visibilityPolicy)
                },
            )
        }
        if (state.showAccountSwitcherDialog) {
            AccountSwitcherDialog(
                serverName = state.activeServer.name,
                activeSlot = state.activeSlot,
                accounts = state.accountsForServer,
                authBusy = state.authBusy,
                onSwitchAccount = store::switchAccount,
                onSignInSekaiPass = store::signInWithSekaiPass,
                onSignOutAccount = store::signOutAccount,
                onDismiss = { store.setShowAccountSwitcherDialog(false) },
            )
        }
        if (state.showSettingsDialog) {
            SettingsDialog(
                activeServer = state.activeServer,
                activeSlot = state.activeSlot,
                platformInfo = platformInfo,
                currentNickname = state.guestNickname,
                activeTheme = state.themePreset,
                onSelectTheme = store::setThemePreset,
                onSaveNickname = store::updateGuestNickname,
                onSaveServerOAuth = store::updateServerOAuthConfig,
                onDeleteServer = store::deleteServer,
                onDismiss = { store.setShowSettingsDialog(false) },
            )
        }
        state.visibilityConsent?.let { requirement ->
            VisibilityConsentDialog(
                requirement = requirement,
                onConfirmVisibility = store::confirmManagedVisibility,
                onLeaveRoom = { store.selectWorkspaceSection(WorkspaceSection.PUBLIC_ROOMS) },
            )
        }
        state.previewImageUrl?.let { url ->
            FullscreenImagePreviewDialog(
                imageUrl = url,
                onDismiss = { store.setPreviewImageUrl(null) },
            )
        }
    }
}

@Composable
private fun DesktopFourPaneShell(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current
    Row(modifier = Modifier.fillMaxSize()) {
        ServerRailPane(
            servers = state.servers,
            activeServerId = state.activeServer.id,
            onSelectServer = store::selectServer,
            onAddServer = { store.setShowAddServerDialog(true) },
        )
        ChannelSidebarPane(
            state = state,
            store = store,
            onCloseMobileDrawer = null,
            modifier = Modifier.width(256.dp).fillMaxHeight(),
        )
        ChatWorkspacePane(
            state = state,
            store = store,
            isCompact = false,
            onOpenNavDrawer = null,
            onToggleMembers = store::toggleMembersPane,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        AnimatedVisibility(
            visible = state.showMembersPane && state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES,
        ) {
            Row(modifier = Modifier.fillMaxHeight()) {
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(colors.divider))
                MembersSidebarPane(
                    onlineMembers = state.onlineMembers,
                    offlineMembers = state.offlineMembers,
                    modifier = Modifier.width(236.dp).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun MobileDualDrawerShell(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    var showMobileMembers by remember { mutableStateOf(false) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = colors.sidebarBg,
                modifier = Modifier.width(324.dp),
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    ServerRailPane(
                        servers = state.servers,
                        activeServerId = state.activeServer.id,
                        onSelectServer = store::selectServer,
                        onAddServer = {
                            coroutineScope.launch { drawerState.close() }
                            store.setShowAddServerDialog(true)
                        },
                    )
                    ChannelSidebarPane(
                        state = state,
                        store = store,
                        onCloseMobileDrawer = { coroutineScope.launch { drawerState.close() } },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ChatWorkspacePane(
                state = state,
                store = store,
                isCompact = true,
                onOpenNavDrawer = { coroutineScope.launch { drawerState.open() } },
                onToggleMembers = { showMobileMembers = !showMobileMembers },
                modifier = Modifier.fillMaxSize(),
            )
            if (showMobileMembers && state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { showMobileMembers = false },
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Column(
                        modifier = Modifier
                            .width(260.dp)
                            .fillMaxHeight()
                            .background(colors.sidebarBg)
                            .clickable(enabled = false) {},
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(Res.string.nav_members),
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            TextButton(onClick = { showMobileMembers = false }) {
                                Text(stringResource(Res.string.action_close))
                            }
                        }
                        HorizontalDivider(color = colors.divider)
                        MembersSidebarPane(
                            onlineMembers = state.onlineMembers,
                            offlineMembers = state.offlineMembers,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerRailPane(
    servers: List<ServerProfile>,
    activeServerId: String,
    onSelectServer: (String) -> Unit,
    onAddServer: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Column(
        modifier = Modifier
            .width(72.dp)
            .fillMaxHeight()
            .background(colors.railBg)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "TL",
                color = colors.onAccent,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        HorizontalDivider(modifier = Modifier.width(32.dp), color = colors.divider)

        LazyColumn(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(servers, key = { it.id }) { server ->
                val isSelected = server.id == activeServerId
                val initials = server.name.trim().take(2).uppercase().ifEmpty { "NC" }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(if (isSelected) 32.dp else 0.dp)
                            .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                            .background(colors.accent),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(if (isSelected) RoundedCornerShape(16.dp) else CircleShape)
                            .background(if (isSelected) colors.accent else colors.elevatedBg)
                            .clickable { onSelectServer(server.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = initials,
                            color = if (isSelected) colors.onAccent else colors.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            item {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.elevatedBg)
                        .border(1.dp, colors.divider, CircleShape)
                        .clickable(onClick = onAddServer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+",
                        color = colors.online,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelSidebarPane(
    state: TwilightUiState,
    store: TwilightAppStore,
    onCloseMobileDrawer: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current

    Column(
        modifier = modifier.background(colors.sidebarBg),
    ) {
        // Server header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = state.activeServer.name,
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            ConnectionDot(state.connectionState)
        }
        HorizontalDivider(color = colors.divider)

        // Section Switcher (Public / Community / DMs)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SectionTabPill(
                label = stringResource(Res.string.nav_public_rooms_tab),
                selected = state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS,
                onClick = { store.selectWorkspaceSection(WorkspaceSection.PUBLIC_ROOMS) },
                modifier = Modifier.weight(1f),
            )
            SectionTabPill(
                label = stringResource(Res.string.nav_managed_rooms_tab),
                selected = state.workspaceSection == WorkspaceSection.MANAGED_ROOMS,
                onClick = { store.selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS) },
                modifier = Modifier.weight(1f),
            )
            val unreadTotal = state.dmConversations.sumOf { it.unread }
            val dmLabel = if (unreadTotal > 0) {
                "${stringResource(Res.string.nav_dm_tab)} ($unreadTotal)"
            } else {
                stringResource(Res.string.nav_dm_tab)
            }
            SectionTabPill(
                label = dmLabel,
                selected = state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES,
                onClick = { store.selectWorkspaceSection(WorkspaceSection.DIRECT_MESSAGES) },
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(color = colors.divider)

        // Section list body
        when (state.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> PublicRoomsSidebarList(
                state = state,
                onSelectRoom = { roomId ->
                    store.selectRoom(roomId)
                    onCloseMobileDrawer?.invoke()
                },
                onJoinCustomRoom = {
                    onCloseMobileDrawer?.invoke()
                    store.setShowJoinRoomDialog(true)
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            WorkspaceSection.MANAGED_ROOMS -> ManagedRoomsSidebarList(
                state = state,
                store = store,
                onCloseMobileDrawer = onCloseMobileDrawer,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            WorkspaceSection.DIRECT_MESSAGES -> DirectMessagesSidebarList(
                state = state,
                store = store,
                onCloseMobileDrawer = onCloseMobileDrawer,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }

        // Bottom Account Bar (Hot Switcher + Settings)
        HorizontalDivider(color = colors.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.railBg.copy(alpha = 0.7f))
                .clickable {
                    onCloseMobileDrawer?.invoke()
                    store.setShowAccountSwitcherDialog(true)
                }
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UserAvatar(
                displayName = state.activeDisplayName,
                avatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                size = 34.dp,
                containerColor = if (state.isAuthenticated) colors.online else colors.accent,
                contentColor = colors.onAccent,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.activeDisplayName,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (state.isAuthenticated) {
                        stringResource(Res.string.auth_sekai_pass_badge)
                    } else {
                        stringResource(Res.string.status_guest_mode)
                    },
                    color = if (state.isAuthenticated) colors.online else colors.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Text(
                text = stringResource(Res.string.nav_settings),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.elevatedBg)
                    .clickable {
                        onCloseMobileDrawer?.invoke()
                        store.setShowSettingsDialog(true)
                    }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun SectionTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) colors.accent else colors.elevatedBg)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else colors.textSecondary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PublicRoomsSidebarList(
    state: TwilightUiState,
    onSelectRoom: (String) -> Unit,
    onJoinCustomRoom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val officialRooms = state.rooms.filter { it.kind == "official" }
    val customRooms = state.rooms.filter { it.kind != "official" }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Text(
                text = stringResource(Res.string.nav_official_rooms),
                color = colors.textMuted,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        items(officialRooms, key = { it.id }) { room ->
            RoomChannelRow(
                room = room,
                selected = room.id == state.activeRoomId,
                onClick = { onSelectRoom(room.id) },
            )
        }

        if (customRooms.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(Res.string.nav_custom_rooms),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            items(customRooms, key = { it.id }) { room ->
                RoomChannelRow(
                    room = room,
                    selected = room.id == state.activeRoomId,
                    onClick = { onSelectRoom(room.id) },
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onJoinCustomRoom,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("+ ${stringResource(Res.string.nav_join_room)}")
            }
        }
    }
}

@Composable
private fun ManagedRoomsSidebarList(
    state: TwilightUiState,
    store: TwilightAppStore,
    onCloseMobileDrawer: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!state.isAuthenticated) {
            item {
                AuthRequiredCard(
                    authBusy = state.authBusy,
                    onSignIn = store::signInWithSekaiPass,
                )
            }
        } else {
            item {
                OutlinedButton(
                    onClick = {
                        onCloseMobileDrawer?.invoke()
                        store.setShowCreateManagedRoomDialog(true)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("+ ${stringResource(Res.string.managed_create_room)}")
                }
            }
            if (state.myManagedRooms.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(Res.string.nav_my_managed_rooms),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                items(state.myManagedRooms, key = { "my:${it.id}" }) { room ->
                    val selected = room.id == state.activeManagedRoomId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) colors.elevatedBg else Color.Transparent)
                            .clickable {
                                store.selectManagedRoom(room.id)
                                onCloseMobileDrawer?.invoke()
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "#",
                            color = if (selected) colors.textPrimary else colors.textMuted,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = room.name,
                            color = if (selected) colors.textPrimary else colors.textSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        if (state.lobbyManagedRooms.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(Res.string.nav_lobby_managed_rooms),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            val joinedIds = state.myManagedRooms.map { it.id }.toSet()
            items(state.lobbyManagedRooms.filterNot { it.id in joinedIds }, key = { "lobby:${it.id}" }) { room ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.elevatedBg.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = room.name,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (room.description.isNotBlank()) {
                            Text(
                                text = room.description,
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (state.isAuthenticated) {
                        Text(
                            text = stringResource(Res.string.managed_room_join),
                            color = colors.accent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    store.joinManagedRoom(room.id)
                                    onCloseMobileDrawer?.invoke()
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectMessagesSidebarList(
    state: TwilightUiState,
    store: TwilightAppStore,
    onCloseMobileDrawer: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    if (!state.isAuthenticated) {
        Box(modifier = modifier.padding(12.dp)) {
            AuthRequiredCard(authBusy = state.authBusy, onSignIn = store::signInWithSekaiPass)
        }
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = state.socialSearchQuery,
                    onValueChange = store::updateSocialSearchQuery,
                    placeholder = {
                        Text(
                            text = stringResource(Res.string.dm_search_people_hint),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = store::searchPeople) {
                    Text(stringResource(Res.string.dm_search_action))
                }
            }
        }

        if (state.socialSearchResults.isNotEmpty()) {
            items(state.socialSearchResults, key = { "search:${it.profile.id}" }) { person ->
                SocialPersonRow(
                    person = person,
                    onAdd = { store.performFriendAction(person.profile.id, "request") },
                    onAccept = { store.performFriendAction(person.profile.id, "accept", person.requestId) },
                    onDecline = { store.performFriendAction(person.profile.id, "decline", person.requestId) },
                    onMessage = {
                        store.openDmWithPeer(person.profile.id, sourceType = "friend")
                        onCloseMobileDrawer?.invoke()
                    },
                )
            }
        }

        if (state.dmConversations.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(Res.string.nav_dm_conversations_section),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            items(state.dmConversations, key = { "dm:${it.id}" }) { conv ->
                val selected = conv.id == state.activeDmId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) colors.elevatedBg else Color.Transparent)
                        .clickable {
                            store.selectDmConversation(conv.id)
                            onCloseMobileDrawer?.invoke()
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UserAvatar(
                        displayName = conv.peer.displayName.ifBlank { conv.peer.id },
                        avatarUrl = conv.peer.avatarUrl,
                        size = 26.dp,
                        containerColor = colors.elevatedBg,
                        contentColor = if (selected) colors.textPrimary else colors.textMuted,
                    )
                    Text(
                        text = conv.peer.displayName.ifBlank { conv.peer.id },
                        color = if (selected) colors.textPrimary else colors.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (conv.unread > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.danger)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = conv.unread.toString(),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        if (state.friends.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(Res.string.nav_friends_section),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            items(state.friends, key = { "friend:${it.profile.id}" }) { person ->
                SocialPersonRow(
                    person = person,
                    onAdd = { store.performFriendAction(person.profile.id, "request") },
                    onAccept = { store.performFriendAction(person.profile.id, "accept", person.requestId) },
                    onDecline = { store.performFriendAction(person.profile.id, "decline", person.requestId) },
                    onMessage = {
                        store.openDmWithPeer(person.profile.id, sourceType = "friend")
                        onCloseMobileDrawer?.invoke()
                    },
                )
            }
        }
    }
}

@Composable
private fun SocialPersonRow(
    person: SocialPerson,
    onAdd: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onMessage: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(colors.elevatedBg.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        UserAvatar(
            displayName = person.profile.displayName.ifBlank { person.profile.id },
            avatarUrl = person.profile.avatarUrl,
            size = 24.dp,
            containerColor = colors.sidebarBg,
            contentColor = colors.textSecondary,
        )
        Text(
            text = person.profile.displayName.ifBlank { person.profile.id },
            color = colors.textPrimary,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        when (person.state) {
            "friends" -> Text(
                text = stringResource(Res.string.dm_open_chat),
                color = colors.accent,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.clickable(onClick = onMessage).padding(4.dp),
            )
            "incoming" -> {
                Text(
                    text = stringResource(Res.string.dm_accept),
                    color = colors.online,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable(onClick = onAccept).padding(4.dp),
                )
                Text(
                    text = stringResource(Res.string.dm_reject),
                    color = colors.danger,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable(onClick = onDecline).padding(4.dp),
                )
            }
            "outgoing" -> Text(
                text = "…",
                color = colors.textMuted,
                style = MaterialTheme.typography.labelSmall,
            )
            else -> Text(
                text = stringResource(Res.string.dm_add_friend),
                color = colors.accent,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.clickable(onClick = onAdd).padding(4.dp),
            )
        }
    }
}

@Composable
private fun AuthRequiredCard(
    authBusy: Boolean,
    onSignIn: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.elevatedBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(Res.string.auth_requires_sekai_pass),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        Button(
            onClick = onSignIn,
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
}

@Composable
private fun RoomChannelRow(
    room: OfficialRoomInfo,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) colors.elevatedBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "#",
            color = if (selected) colors.textPrimary else colors.textMuted,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = room.name,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ChatWorkspacePane(
    state: TwilightUiState,
    store: TwilightAppStore,
    isCompact: Boolean,
    onOpenNavDrawer: (() -> Unit)?,
    onToggleMembers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val listState = rememberLazyListState()
    val messagesByTs = remember(state.messages) { state.messages.associateBy { it.createdAtMs } }

    val channelKey = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> "pub:${state.activeRoomId}"
        WorkspaceSection.MANAGED_ROOMS -> "mgd:${state.activeManagedRoomId}"
        WorkspaceSection.DIRECT_MESSAGES -> "dm:${state.activeDmId}"
    }

    LaunchedEffect(state.messages.lastOrNull()?.messageId, channelKey) {
        if (state.messages.isNotEmpty() && !state.loadingOlderHistory) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val headerTitle = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> "# ${state.activeRoom.name}"
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoom?.let { "# ${it.name}" }
            ?: stringResource(Res.string.nav_managed_rooms_tab)
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmConversation?.let {
            "@ ${it.peer.displayName.ifBlank { it.peer.id }}"
        } ?: stringResource(Res.string.nav_dm_tab)
    }
    val headerSubtitle = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> state.activeRoom.description
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoom?.description.orEmpty()
        WorkspaceSection.DIRECT_MESSAGES -> ""
    }
    val hasActiveChannel = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> true
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoomId != null
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmId != null
    }

    Column(modifier = modifier.background(colors.chatBg)) {
        // Channel header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isCompact && onOpenNavDrawer != null) {
                Text(
                    text = "☰",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenNavDrawer)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
            Text(
                text = headerTitle,
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (headerSubtitle.isNotBlank() && !isCompact) {
                Text(
                    text = headerSubtitle,
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS && state.activeManagedRoomId != null) {
                TextButton(onClick = { store.leaveManagedRoom(state.activeManagedRoomId) }) {
                    Text(stringResource(Res.string.managed_room_leave), color = colors.danger)
                }
            }

            ConnectionStatusBadge(state.connectionState)

            if (state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES) {
                Text(
                    text = "${stringResource(Res.string.nav_members)} (${state.onlineMembers.size})",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.elevatedBg)
                        .clickable(onClick = onToggleMembers)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
        }
        HorizontalDivider(color = colors.divider)

        // Error / notice banner
        state.statusBanner?.let { banner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.danger.copy(alpha = 0.16f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = banner,
                    color = colors.danger,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = store::dismissBanner) {
                    Text(stringResource(Res.string.action_dismiss))
                }
            }
        }

        // DM pending request action banner
        val activeDm = state.activeDmConversation
        if (state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES &&
            activeDm != null &&
            activeDm.state == "pending" &&
            activeDm.initiator != state.activeSlot.accountKey
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.accentMuted)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(Res.string.dm_request_pending_banner),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { store.respondToDmRequest(activeDm.id, accept = true) }) {
                    Text(stringResource(Res.string.dm_accept))
                }
                OutlinedButton(onClick = { store.respondToDmRequest(activeDm.id, accept = false) }) {
                    Text(stringResource(Res.string.dm_reject))
                }
            }
        }

        // Message timeline
        if (!hasActiveChannel) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS) {
                        stringResource(Res.string.managed_select_hint)
                    } else {
                        stringResource(Res.string.dm_select_hint)
                    },
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else if (state.messages.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(Res.string.chat_empty_timeline),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.hasMoreHistory) {
                    item(key = "load-older-history") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            TextButton(
                                onClick = store::loadOlderHistory,
                                enabled = !state.loadingOlderHistory,
                            ) {
                                Text(
                                    if (state.loadingOlderHistory) {
                                        stringResource(Res.string.chat_loading_older)
                                    } else {
                                        stringResource(Res.string.chat_load_older)
                                    },
                                )
                            }
                        }
                    }
                }
                items(state.messages, key = { it.messageId }) { message ->
                    ChatMessageRow(
                        message = message,
                        serverProfile = state.activeServer,
                        lookupReply = { ts -> messagesByTs[ts] },
                        onReply = { store.setReplyTarget(message) },
                        onImageClick = store::setPreviewImageUrl,
                    )
                }
            }
        }

        // Composer section
        if (hasActiveChannel) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedVisibility(visible = state.showStickerPicker) {
                    StickerPickerPanel(
                        stickers = state.stickers,
                        loading = state.stickersLoading,
                        onSelect = store::insertStickerIntoDraft,
                    )
                }

                state.replyTarget?.let { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.sidebarBg)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${stringResource(Res.string.chat_replying_to, target.senderName)}: ${target.content.take(40)}",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "✕",
                            color = colors.textMuted,
                            modifier = Modifier
                                .clickable { store.setReplyTarget(null) }
                                .padding(horizontal = 6.dp),
                        )
                    }
                }

                val replyPrefixLen = if (state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS) {
                    state.replyTarget?.let { "<\$SEKAI:Reply::${it.createdAtMs}> ".length } ?: 0
                } else {
                    0
                }
                val totalUtf16 = ChatRoomProtocol.utf16Length(state.draftText) + replyPrefixLen
                val overLimit = totalUtf16 > MAX_CHAT_MESSAGE_UTF16
                val inputTargetName = when (state.workspaceSection) {
                    WorkspaceSection.PUBLIC_ROOMS -> state.activeRoom.name
                    WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoom?.name.orEmpty()
                    WorkspaceSection.DIRECT_MESSAGES -> state.activeDmConversation?.peer?.displayName.orEmpty()
                }
                val canSend = state.draftText.isNotBlank() && !overLimit &&
                    (state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES ||
                        state.connectionState == RoomConnectionState.CONNECTED)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TextButton(
                        onClick = store::pickAndUploadFile,
                        enabled = state.uploadProgress == null,
                    ) {
                        val pct = state.uploadProgress?.let { (it * 100).toInt().coerceIn(0, 100) }
                        Text(
                            if (pct != null) {
                                stringResource(Res.string.chat_uploading, pct)
                            } else {
                                stringResource(Res.string.chat_upload)
                            },
                        )
                    }
                    TextButton(onClick = store::toggleStickerPicker) {
                        Text(stringResource(Res.string.chat_stickers))
                    }
                    OutlinedTextField(
                        value = state.draftText,
                        onValueChange = store::updateDraft,
                        placeholder = {
                            Text(stringResource(Res.string.chat_input_placeholder, inputTargetName))
                        },
                        isError = overLimit,
                        supportingText = {
                            Text(
                                text = "$totalUtf16 / $MAX_CHAT_MESSAGE_UTF16",
                                color = if (overLimit) colors.danger else colors.textMuted,
                            )
                        },
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown &&
                                    keyEvent.key == Key.V &&
                                    (keyEvent.isCtrlPressed || keyEvent.isMetaPressed) &&
                                    store.hasClipboardMedia()
                                ) {
                                    store.pasteClipboardMedia()
                                    true
                                } else if (keyEvent.type == KeyEventType.KeyDown &&
                                    (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) &&
                                    !keyEvent.isShiftPressed
                                ) {
                                    if (canSend) {
                                        store.sendCurrentDraft()
                                    }
                                    true
                                } else {
                                    false
                                }
                            },
                    )
                    Button(
                        onClick = store::sendCurrentDraft,
                        enabled = canSend,
                    ) {
                        Text(stringResource(Res.string.chat_send))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageRow(
    message: CachedMessageModel,
    serverProfile: ServerProfile,
    lookupReply: (Long) -> CachedMessageModel?,
    onReply: () -> Unit,
    onImageClick: (String) -> Unit,
) {
    val colors = LocalTwilightColors.current
    val timeLabel = remember(message.createdAtMs) { formatMessageTimestamp(message.createdAtMs) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        UserAvatar(
            displayName = message.senderName,
            avatarUrl = message.senderAvatarUrl,
            size = 38.dp,
            containerColor = colors.elevatedBg,
            contentColor = colors.accent,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = message.senderName,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = timeLabel,
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
                when (message.deliveryState) {
                    DeliveryState.PENDING -> Text(
                        text = stringResource(Res.string.chat_message_pending),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    DeliveryState.FAILED -> Text(
                        text = stringResource(Res.string.chat_message_failed),
                        color = colors.danger,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    DeliveryState.SENT -> Unit
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(Res.string.chat_reply),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onReply)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }

            RichMessageView(
                rawContent = message.content,
                serverProfile = serverProfile,
                lookupReplyMessage = lookupReply,
                onImageClick = onImageClick,
            )
        }
    }
}

@Composable
private fun MembersSidebarPane(
    onlineMembers: List<ChatUserProfile>,
    offlineMembers: List<ChatUserProfile>,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    LazyColumn(
        modifier = modifier.background(colors.sidebarBg),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header-online") {
            Text(
                text = stringResource(Res.string.members_online_header, onlineMembers.size),
                color = colors.textMuted,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        items(onlineMembers, key = { "online:${it.id.ifBlank { it.displayName }}" }) { member ->
            MemberRosterRow(member = member, isOnline = true)
        }
        if (offlineMembers.isNotEmpty()) {
            item(key = "header-offline") {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(Res.string.members_offline_header, offlineMembers.size),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items(offlineMembers, key = { "offline:${it.id.ifBlank { it.displayName }}" }) { member ->
                MemberRosterRow(member = member, isOnline = false)
            }
        }
    }
}

@Composable
private fun MemberRosterRow(
    member: ChatUserProfile,
    isOnline: Boolean,
) {
    val colors = LocalTwilightColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.size(32.dp)) {
            UserAvatar(
                displayName = member.displayName,
                avatarUrl = member.avatarUrl,
                size = 32.dp,
                containerColor = if (isOnline) colors.elevatedBg else colors.elevatedBg.copy(alpha = 0.55f),
                contentColor = if (isOnline) colors.textPrimary else colors.textMuted,
                contentAlpha = if (isOnline) 1f else 0.55f,
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(if (isOnline) colors.online else colors.textMuted)
                    .border(1.5.dp, colors.sidebarBg, CircleShape),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.displayName.ifBlank { member.id },
                color = if (isOnline) colors.textPrimary else colors.textMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val badges = buildList {
                if (!member.authenticated) add(stringResource(Res.string.member_guest_badge))
                if (isOnline && member.isMobile) add(stringResource(Res.string.member_mobile_badge))
            }
            if (badges.isNotEmpty()) {
                Text(
                    text = badges.joinToString(" · "),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun ConnectionDot(state: RoomConnectionState) {
    val colors = LocalTwilightColors.current
    val dotColor = when (state) {
        RoomConnectionState.CONNECTED -> colors.online
        RoomConnectionState.CONNECTING, RoomConnectionState.RECONNECTING -> colors.idle
        RoomConnectionState.ERROR -> colors.danger
        RoomConnectionState.DISCONNECTED -> colors.textMuted
    }
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(dotColor),
    )
}

@Composable
private fun ConnectionStatusBadge(state: RoomConnectionState) {
    val colors = LocalTwilightColors.current
    val (label, dotColor) = when (state) {
        RoomConnectionState.CONNECTED -> stringResource(Res.string.status_connected) to colors.online
        RoomConnectionState.CONNECTING -> stringResource(Res.string.status_connecting) to colors.idle
        RoomConnectionState.RECONNECTING -> stringResource(Res.string.status_reconnecting) to colors.idle
        RoomConnectionState.ERROR -> stringResource(Res.string.status_error) to colors.danger
        RoomConnectionState.DISCONNECTED -> stringResource(Res.string.status_disconnected) to colors.textMuted
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.elevatedBg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
            Text(text = label, color = colors.textSecondary, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun formatMessageTimestamp(epochMs: Long): String {
    val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    val hh = dt.hour.toString().padStart(2, '0')
    val mm = dt.minute.toString().padStart(2, '0')
    return "${dt.month.number}/${dt.day} $hh:$mm"
}
