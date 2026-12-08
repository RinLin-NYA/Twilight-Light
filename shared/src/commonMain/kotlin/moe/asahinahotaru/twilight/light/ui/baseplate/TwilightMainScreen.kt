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
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.MAX_CHAT_MESSAGE_UTF16
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomInfo
import moe.asahinahotaru.twilight.light.renderer.compose.RichMessageView
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.ui.components.AddServerDialog
import moe.asahinahotaru.twilight.light.ui.components.JoinRoomDialog
import moe.asahinahotaru.twilight.light.ui.components.SettingsDialog
import moe.asahinahotaru.twilight.light.ui.components.StickerPickerPanel
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.TwilightTheme
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_dismiss
import twilight_light.shared.generated.resources.chat_empty_timeline
import twilight_light.shared.generated.resources.chat_input_placeholder
import twilight_light.shared.generated.resources.chat_message_failed
import twilight_light.shared.generated.resources.chat_message_pending
import twilight_light.shared.generated.resources.chat_reply
import twilight_light.shared.generated.resources.chat_replying_to
import twilight_light.shared.generated.resources.chat_send
import twilight_light.shared.generated.resources.chat_stickers
import twilight_light.shared.generated.resources.member_guest_badge
import twilight_light.shared.generated.resources.member_mobile_badge
import twilight_light.shared.generated.resources.members_offline_header
import twilight_light.shared.generated.resources.members_online_header
import twilight_light.shared.generated.resources.nav_custom_rooms
import twilight_light.shared.generated.resources.nav_join_room
import twilight_light.shared.generated.resources.nav_members
import twilight_light.shared.generated.resources.nav_official_rooms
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
                onAdd = { name, chatUrl, origin, stickerUrl, mediaUrl ->
                    store.addServer(name, chatUrl, origin, stickerUrl, mediaUrl)
                },
            )
        }
        if (state.showJoinRoomDialog) {
            JoinRoomDialog(
                onDismiss = { store.setShowJoinRoomDialog(false) },
                onJoin = { roomId -> store.selectRoom(roomId) },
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
                onDeleteServer = store::deleteServer,
                onDismiss = { store.setShowSettingsDialog(false) },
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
            onSelectRoom = store::selectRoom,
            onJoinCustomRoom = { store.setShowJoinRoomDialog(true) },
            onOpenSettings = { store.setShowSettingsDialog(true) },
            modifier = Modifier.width(240.dp).fillMaxHeight(),
        )
        ChatWorkspacePane(
            state = state,
            store = store,
            isCompact = false,
            onOpenNavDrawer = null,
            onToggleMembers = store::toggleMembersPane,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        AnimatedVisibility(visible = state.showMembersPane) {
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
                modifier = Modifier.width(312.dp),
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
                        onSelectRoom = { roomId ->
                            store.selectRoom(roomId)
                            coroutineScope.launch { drawerState.close() }
                        },
                        onJoinCustomRoom = {
                            coroutineScope.launch { drawerState.close() }
                            store.setShowJoinRoomDialog(true)
                        },
                        onOpenSettings = {
                            coroutineScope.launch { drawerState.close() }
                            store.setShowSettingsDialog(true)
                        },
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
            if (showMobileMembers) {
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
        // Brand / Home pill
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
    onSelectRoom: (String) -> Unit,
    onJoinCustomRoom: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val officialRooms = state.rooms.filter { it.kind == "official" }
    val customRooms = state.rooms.filter { it.kind != "official" }

    Column(
        modifier = modifier.background(colors.sidebarBg),
    ) {
        // Server title header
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

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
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

        // Bottom account / guest bar
        HorizontalDivider(color = colors.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.railBg.copy(alpha = 0.7f))
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = state.guestNickname.take(1).uppercase(),
                    color = colors.onAccent,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.guestNickname,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(Res.string.status_guest_mode),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Text(
                text = stringResource(Res.string.nav_settings),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelSmall,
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

    LaunchedEffect(state.messages.size, state.activeRoomId) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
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
                text = "# ${state.activeRoom.name}",
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (state.activeRoom.description.isNotBlank() && !isCompact) {
                Text(
                    text = state.activeRoom.description,
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            ConnectionStatusBadge(state.connectionState)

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

        // Message timeline
        if (state.messages.isEmpty()) {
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
                items(state.messages, key = { it.messageId }) { message ->
                    ChatMessageRow(
                        message = message,
                        serverProfile = state.activeServer,
                        lookupReply = { ts -> messagesByTs[ts] },
                        onReply = { store.setReplyTarget(message) },
                    )
                }
            }
        }

        // Composer section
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

            val replyPrefixLen = state.replyTarget?.let { "<\$SEKAI:Reply::${it.createdAtMs}> ".length } ?: 0
            val totalUtf16 = ChatRoomProtocol.utf16Length(state.draftText) + replyPrefixLen
            val overLimit = totalUtf16 > MAX_CHAT_MESSAGE_UTF16

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = store::toggleStickerPicker) {
                    Text(stringResource(Res.string.chat_stickers))
                }
                OutlinedTextField(
                    value = state.draftText,
                    onValueChange = store::updateDraft,
                    placeholder = {
                        Text(stringResource(Res.string.chat_input_placeholder, state.activeRoom.name))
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
                                (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) &&
                                !keyEvent.isShiftPressed
                            ) {
                                if (!overLimit && state.draftText.isNotBlank()) {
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
                    enabled = state.draftText.isNotBlank() && !overLimit &&
                        state.connectionState == RoomConnectionState.CONNECTED,
                ) {
                    Text(stringResource(Res.string.chat_send))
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
) {
    val colors = LocalTwilightColors.current
    val timeLabel = remember(message.createdAtMs) { formatMessageTimestamp(message.createdAtMs) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.elevatedBg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = message.senderName.trim().take(1).uppercase().ifEmpty { "?" },
                color = colors.accent,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }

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
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isOnline) colors.elevatedBg else colors.elevatedBg.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = member.displayName.take(1).uppercase().ifEmpty { "?" },
                    color = if (isOnline) colors.textPrimary else colors.textMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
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
