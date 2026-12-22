/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.sidebar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.connection.RoomConnectionPool
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceMemberSnapshot
import moe.asahinahotaru.twilight.light.ui.chat.resolvePeerAvatarUrl
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.LocalUiDensity
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightColorAsState
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightFloatAsState
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.kit.twilightMorphingShape
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.auth_requires_sekai_pass
import twilight_light.shared.generated.resources.dm_accept
import twilight_light.shared.generated.resources.dm_add_friend
import twilight_light.shared.generated.resources.dm_cancel_request
import twilight_light.shared.generated.resources.dm_filter_chats
import twilight_light.shared.generated.resources.dm_filter_hidden
import twilight_light.shared.generated.resources.dm_filter_requests
import twilight_light.shared.generated.resources.dm_open_chat
import twilight_light.shared.generated.resources.dm_reject
import twilight_light.shared.generated.resources.dm_search_action
import twilight_light.shared.generated.resources.dm_search_people_hint
import twilight_light.shared.generated.resources.dm_search_people_short_hint
import twilight_light.shared.generated.resources.dm_unhide_conversation
import twilight_light.shared.generated.resources.managed_create_room
import twilight_light.shared.generated.resources.managed_room_invite_join_title
import twilight_light.shared.generated.resources.managed_room_join
import twilight_light.shared.generated.resources.nav_custom_rooms
import twilight_light.shared.generated.resources.nav_dm_conversations_section
import twilight_light.shared.generated.resources.nav_dm_tab
import twilight_light.shared.generated.resources.nav_friends_section
import twilight_light.shared.generated.resources.nav_join_room
import twilight_light.shared.generated.resources.nav_lobby_managed_rooms
import twilight_light.shared.generated.resources.nav_my_managed_rooms
import twilight_light.shared.generated.resources.nav_official_rooms
import twilight_light.shared.generated.resources.profile_share_card
import twilight_light.shared.generated.resources.profile_view_action
import twilight_light.shared.generated.resources.quick_switcher_button
import twilight_light.shared.generated.resources.quick_switcher_button_touch
import twilight_light.shared.generated.resources.server_menu_add
import twilight_light.shared.generated.resources.server_menu_edit
import twilight_light.shared.generated.resources.server_menu_refresh
import twilight_light.shared.generated.resources.sidebar_pin_room_watch
import twilight_light.shared.generated.resources.sidebar_unpin_room_watch

/**
 * `shapes.large` (20dp) tonal channel/DM sidebar card with motion-animated collapsible categories,
 * unified M3E controls, native [FilterChip] DM tabs, and native [Badge] unread indicators.
 */
@Composable
fun ChannelSidebar(
    state: TwilightUiState,
    store: TwilightAppStore,
    bottomDockPadding: Dp,
    onCloseMobileDrawer: (() -> Unit)?,
    isEdgeToEdgeDrawer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isTouch = LocalUiDensity.current.isTouch || onCloseMobileDrawer != null
    val isDmMode = state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES

    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surfaceContainerLow,
        contentColor = colorScheme.onSurface,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top 48dp header (clickable server dropdown menu when in Server mode)
            var showServerMenu by remember { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .then(
                            if (!isDmMode) {
                                Modifier.handCursor().clickable { showServerMenu = true }
                            } else {
                                Modifier
                            },
                        )
                        .padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (isDmMode) stringResource(Res.string.nav_dm_tab) else state.activeServer.name,
                                color = colorScheme.onSurface,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!isDmMode) {
                                Icon(
                                    imageVector = TwilightIcons.ExpandMore,
                                    contentDescription = stringResource(Res.string.server_menu_edit),
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        if (isDmMode) {
                            Text(
                                text = state.activeServer.name,
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!isDmMode) {
                        TwilightIconButton(
                            onClick = store::refreshManagedRooms,
                            icon = TwilightIcons.Refresh,
                            contentDescription = stringResource(Res.string.server_menu_refresh),
                            compact = true,
                        )
                    } else if (state.isAuthenticated) {
                        TwilightIconButton(
                            onClick = store::refreshSocialAndDms,
                            icon = TwilightIcons.Refresh,
                            contentDescription = stringResource(Res.string.server_menu_refresh),
                            compact = true,
                        )
                    }
                }
                if (!isDmMode) {
                    DropdownMenu(
                        expanded = showServerMenu,
                        onDismissRequest = { showServerMenu = false },
                        shape = MaterialTheme.shapes.medium,
                        containerColor = colorScheme.surfaceContainerHigh,
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.server_menu_edit), color = colorScheme.onSurface) },
                            leadingIcon = {
                                Icon(
                                    imageVector = TwilightIcons.Settings,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showServerMenu = false
                                store.openEditServerDialog(state.activeServer)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.server_menu_refresh), color = colorScheme.onSurface) },
                            leadingIcon = {
                                Icon(
                                    imageVector = TwilightIcons.Refresh,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showServerMenu = false
                                store.refreshManagedRooms()
                            },
                        )
                        HorizontalDivider(color = colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.server_menu_add), color = colorScheme.primary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = TwilightIcons.Add,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showServerMenu = false
                                store.openAddServerDialog()
                            },
                        )
                    }
                }
            }

            // Ctrl+K Quick Switcher search pill
            Surface(
                onClick = { store.setShowQuickSwitcher(true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .padding(bottom = 10.dp)
                    .handCursor(),
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh,
                contentColor = colorScheme.onSurfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = TwilightIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isTouch) Res.string.quick_switcher_button_touch else Res.string.quick_switcher_button,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))

            if (isDmMode) {
                DirectMessagesSidebarContent(
                    state = state,
                    store = store,
                    bottomDockPadding = bottomDockPadding,
                    onCloseMobileDrawer = onCloseMobileDrawer,
                    modifier = Modifier.weight(1f),
                )
            } else {
                ServerRoomsSidebarContent(
                    state = state,
                    store = store,
                    bottomDockPadding = bottomDockPadding,
                    onCloseMobileDrawer = onCloseMobileDrawer,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ServerRoomsSidebarContent(
    state: TwilightUiState,
    store: TwilightAppStore,
    bottomDockPadding: Dp,
    onCloseMobileDrawer: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val officialRooms = state.rooms.filter { it.kind == "official" }
    val customRooms = state.rooms.filter { it.kind != "official" }

    var officialExpanded by rememberSaveable { mutableStateOf(true) }
    var customExpanded by rememberSaveable { mutableStateOf(true) }
    var myManagedExpanded by rememberSaveable { mutableStateOf(true) }
    var lobbyExpanded by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = bottomDockPadding),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Official Public Rooms category
        item(key = "cat-official") {
            CategoryHeaderRow(
                title = stringResource(Res.string.nav_official_rooms),
                expanded = officialExpanded,
                onToggle = { officialExpanded = !officialExpanded },
            )
            TwilightAnimatedVisibility(visible = officialExpanded, expandVertically = true, fast = true) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (room in officialRooms) {
                        val channelKey = RoomConnectionPool.publicKey(room.id)
                        val selected = state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS && room.id == state.activeRoomId
                        val voiceMembersForRoom = if (state.voice.roomId == room.id) state.voice.members else emptyList()
                        val joinedThisVoice = state.voice.joined && state.voice.roomId == room.id
                        val unreadCount = state.roomUnreadCounts[channelKey] ?: 0
                        val isPinnedWatch = channelKey in state.pinnedWatchChannels
                        val isConnectedWatch = state.roomConnectionStates[channelKey] == RoomConnectionState.CONNECTED ||
                            (selected && state.connectionState == RoomConnectionState.CONNECTED)
                        ChannelEntryRow(
                            icon = TwilightIcons.Hash,
                            label = room.name,
                            selected = selected,
                            unreadCount = unreadCount,
                            isPinnedWatch = isPinnedWatch,
                            isConnectedWatch = isConnectedWatch,
                            onTogglePinWatch = { store.togglePinWatchChannel(channelKey) },
                            trailingBadge = voiceMembersForRoom.size.takeIf { it > 0 }?.toString(),
                            trailingBadgeColor = if (joinedThisVoice) extended.online else colorScheme.primary,
                            onClick = {
                                store.selectRoom(room.id)
                                onCloseMobileDrawer?.invoke()
                            },
                        )
                        if (voiceMembersForRoom.isNotEmpty()) {
                            Column(
                                modifier = Modifier.padding(start = 26.dp, top = 2.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                for (member in voiceMembersForRoom) {
                                    IndentedVoiceMemberRow(
                                        member = member,
                                        isSelf = member.memberId == state.voice.selfMemberId,
                                        isSpeaking = member.memberId in state.voice.speakingMemberIds,
                                        onClick = {
                                            if (state.voice.joined) {
                                                store.openSettings(SettingsTab.VOICE_AUDIO)
                                            } else {
                                                store.selectRoom(room.id)
                                                onCloseMobileDrawer?.invoke()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom Public Rooms category
        item(key = "cat-custom") {
            Spacer(modifier = Modifier.height(6.dp))
            CategoryHeaderRow(
                title = stringResource(Res.string.nav_custom_rooms),
                expanded = customExpanded,
                onToggle = { customExpanded = !customExpanded },
                actionIcon = TwilightIcons.Add,
                actionDescription = stringResource(Res.string.nav_join_room),
                onAction = { store.setShowJoinRoomDialog(true) },
            )
            TwilightAnimatedVisibility(visible = customExpanded, expandVertically = true, fast = true) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (room in customRooms) {
                        val channelKey = RoomConnectionPool.publicKey(room.id)
                        val selected = state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS && room.id == state.activeRoomId
                        val voiceMembersForRoom = if (state.voice.roomId == room.id) state.voice.members else emptyList()
                        val joinedThisVoice = state.voice.joined && state.voice.roomId == room.id
                        val unreadCount = state.roomUnreadCounts[channelKey] ?: 0
                        val isPinnedWatch = channelKey in state.pinnedWatchChannels
                        val isConnectedWatch = state.roomConnectionStates[channelKey] == RoomConnectionState.CONNECTED ||
                            (selected && state.connectionState == RoomConnectionState.CONNECTED)
                        ChannelEntryRow(
                            icon = TwilightIcons.Hash,
                            label = room.name,
                            selected = selected,
                            unreadCount = unreadCount,
                            isPinnedWatch = isPinnedWatch,
                            isConnectedWatch = isConnectedWatch,
                            onTogglePinWatch = { store.togglePinWatchChannel(channelKey) },
                            trailingBadge = voiceMembersForRoom.size.takeIf { it > 0 }?.toString(),
                            trailingBadgeColor = if (joinedThisVoice) extended.online else colorScheme.primary,
                            onClick = {
                                store.selectRoom(room.id)
                                onCloseMobileDrawer?.invoke()
                            },
                        )
                    }
                }
            }
        }

        // My Managed Rooms category
        item(key = "cat-my-managed") {
            Spacer(modifier = Modifier.height(6.dp))
            CategoryHeaderRow(
                title = stringResource(Res.string.nav_my_managed_rooms),
                expanded = myManagedExpanded,
                onToggle = { myManagedExpanded = !myManagedExpanded },
                actionIcon = if (state.isAuthenticated) TwilightIcons.Add else null,
                actionDescription = stringResource(Res.string.managed_create_room),
                onAction = { store.setShowCreateManagedRoomDialog(true) },
            )
            TwilightAnimatedVisibility(visible = myManagedExpanded, expandVertically = true, fast = true) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (!state.isAuthenticated) {
                        Text(
                            text = stringResource(Res.string.auth_requires_sekai_pass),
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    } else {
                        for (room in state.myManagedRooms) {
                            val channelKey = RoomConnectionPool.managedKey(room.id)
                            val selected = state.workspaceSection == WorkspaceSection.MANAGED_ROOMS &&
                                room.id == state.activeManagedRoomId
                            val isPrivate = room.joinPolicy != "open"
                            val unreadCount = state.roomUnreadCounts[channelKey] ?: 0
                            val isConnectedWatch = state.roomConnectionStates[channelKey] == RoomConnectionState.CONNECTED ||
                                (selected && state.connectionState == RoomConnectionState.CONNECTED)
                            ChannelEntryRow(
                                icon = if (isPrivate) TwilightIcons.Lock else TwilightIcons.Hash,
                                label = room.name,
                                selected = selected,
                                unreadCount = unreadCount,
                                isPinnedWatch = false,
                                isConnectedWatch = isConnectedWatch,
                                onTogglePinWatch = null,
                                onClick = {
                                    if (state.workspaceSection != WorkspaceSection.MANAGED_ROOMS) {
                                        store.selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS)
                                    }
                                    store.selectManagedRoom(room.id)
                                    onCloseMobileDrawer?.invoke()
                                },
                            )
                        }
                        Surface(
                            onClick = { store.setShowJoinByInviteDialog(true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .handCursor(),
                            shape = CircleShape,
                            color = Color.Transparent,
                            contentColor = colorScheme.primary,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = TwilightIcons.PersonAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(Res.string.managed_room_invite_join_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Public Lobby Managed Rooms category (count only unjoined discoverable rooms)
        val joinedManagedIds = state.myManagedRooms.mapTo(HashSet()) { it.id }
        val discoverableLobbyRooms = state.lobbyManagedRooms.filterNot { it.id in joinedManagedIds }
        if (discoverableLobbyRooms.isNotEmpty()) {
            item(key = "cat-lobby") {
                Spacer(modifier = Modifier.height(6.dp))
                CategoryHeaderRow(
                    title = "${stringResource(Res.string.nav_lobby_managed_rooms)} (${discoverableLobbyRooms.size})",
                    expanded = lobbyExpanded,
                    onToggle = { lobbyExpanded = !lobbyExpanded },
                )
                TwilightAnimatedVisibility(visible = lobbyExpanded, expandVertically = true, fast = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (room in discoverableLobbyRooms) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = TwilightIcons.PublicGlobe,
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = room.name,
                                        color = colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (state.isAuthenticated) {
                                    TwilightCompactActionChip(
                                        label = stringResource(Res.string.managed_room_join),
                                        selected = true,
                                        onClick = {
                                            if (state.workspaceSection != WorkspaceSection.MANAGED_ROOMS) {
                                                store.selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS)
                                            }
                                            store.joinManagedRoom(room.id)
                                            onCloseMobileDrawer?.invoke()
                                        },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DirectMessagesSidebarContent(
    state: TwilightUiState,
    store: TwilightAppStore,
    bottomDockPadding: Dp,
    onCloseMobileDrawer: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val isCompactDrawer = LocalUiDensity.current.isTouch || onCloseMobileDrawer != null
    var friendsExpanded by rememberSaveable { mutableStateOf(true) }
    var dmsExpanded by rememberSaveable { mutableStateOf(true) }

    if (!state.isAuthenticated) {
        Box(
            modifier = modifier.fillMaxWidth().padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(Res.string.auth_requires_sekai_pass),
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        return
    }

    var dmFilter by remember { mutableStateOf("chats") }
    val selfId = state.activeSlot.accountKey
    val activeDms = remember(state.dmConversations, selfId) {
        state.dmConversations.filter { conv ->
            !conv.hidden && conv.state != "rejected" && !(conv.state == "pending" && conv.initiator != selfId)
        }
    }
    val requestDms = remember(state.dmConversations, selfId) {
        state.dmConversations.filter { conv ->
            !conv.hidden && (conv.state == "rejected" || (conv.state == "pending" && conv.initiator != selfId))
        }
    }
    val hiddenDms = remember(state.dmConversations) {
        state.dmConversations.filter { it.hidden }
    }
    val displayedDms = when (dmFilter) {
        "requests" -> requestDms
        "hidden" -> hiddenDms
        else -> activeDms
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = bottomDockPadding),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Add friend inline search bar
        item(key = "friend-search") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = TwilightIcons.PersonAdd,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    val searchState = rememberTextFieldState(initialText = state.socialSearchQuery)
                    LaunchedEffect(state.socialSearchQuery) {
                        val authoritative = store.state.value.socialSearchQuery
                        if (authoritative != searchState.text.toString()) {
                            searchState.setTextAndPlaceCursorAtEnd(authoritative)
                        }
                    }
                    LaunchedEffect(searchState) {
                        snapshotFlow { searchState.text.toString() }.collect { q ->
                            if (q != store.state.value.socialSearchQuery) store.updateSocialSearchQuery(q)
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchState.text.isEmpty()) {
                            Text(
                                text = stringResource(
                                    if (isCompactDrawer) {
                                        Res.string.dm_search_people_short_hint
                                    } else {
                                        Res.string.dm_search_people_hint
                                    },
                                ),
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            state = searchState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = colorScheme.onSurface),
                            cursorBrush = SolidColor(colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    TwilightCompactActionChip(
                        label = stringResource(Res.string.dm_search_action),
                        selected = true,
                        onClick = { store.searchPeople() },
                    )
                }
            }
        }

        if (state.socialSearchResults.isNotEmpty()) {
            items(state.socialSearchResults, key = { "search:${it.profile.id}" }) { result ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        UserAvatar(
                            displayName = result.profile.displayName.ifBlank { result.profile.id },
                            avatarUrl = result.profile.avatarUrl,
                            size = 24.dp,
                            containerColor = colorScheme.primaryContainer,
                            contentColor = colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = result.profile.displayName.ifBlank { result.profile.id },
                            color = colorScheme.onSurface,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .handCursor()
                                .clickable { store.openProfileCard(result.profile) },
                        )
                        when (result.state) {
                            "friends", "friend" -> {
                                TwilightCompactActionChip(
                                    label = stringResource(Res.string.dm_open_chat),
                                    emphasized = true,
                                    onClick = {
                                        store.openDmWithPeer(result.profile.id)
                                        onCloseMobileDrawer?.invoke()
                                    },
                                )
                            }
                            "incoming" -> {
                                TwilightCompactActionChip(
                                    label = stringResource(Res.string.dm_accept),
                                    emphasized = true,
                                    onClick = { store.performFriendAction(result.profile.id, "accept", result.requestId) },
                                )
                            }
                            "outgoing" -> {
                                TwilightCompactActionChip(
                                    label = stringResource(Res.string.dm_cancel_request),
                                    onClick = { store.performFriendAction(result.profile.id, "cancel", result.requestId) },
                                )
                            }
                            else -> {
                                TwilightCompactActionChip(
                                    label = stringResource(Res.string.dm_add_friend),
                                    selected = true,
                                    onClick = { store.performFriendAction(result.profile.id, "request") },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Unified M3E SingleChoiceSegmentedButtonRow DM tabs (Chats / Requests / Hidden)
        item(key = "dm-filter-tabs") {
            val filterOptions = listOf(
                Triple("chats", stringResource(Res.string.dm_filter_chats), activeDms.size),
                Triple("requests", stringResource(Res.string.dm_filter_requests), requestDms.size),
                Triple("hidden", stringResource(Res.string.dm_filter_hidden), hiddenDms.size),
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
            ) {
                filterOptions.forEachIndexed { idx, (key, label, count) ->
                    val selected = dmFilter == key
                    SegmentedButton(
                        selected = selected,
                        onClick = { dmFilter = key },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = filterOptions.size),
                        icon = {},
                        modifier = Modifier.handCursor(),
                        label = {
                            Text(
                                text = if (count > 0) "$label $count" else label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        // DM Conversations
        item(key = "cat-dms") {
            Spacer(modifier = Modifier.height(2.dp))
            CategoryHeaderRow(
                title = "${stringResource(Res.string.nav_dm_conversations_section)} (${displayedDms.size})",
                expanded = dmsExpanded,
                onToggle = { dmsExpanded = !dmsExpanded },
            )
            TwilightAnimatedVisibility(visible = dmsExpanded, expandVertically = true, fast = true) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (conv in displayedDms) {
                        val selected = conv.id == state.activeDmId
                        val rowBg by animateTwilightColorAsState(
                            targetValue = if (selected) colorScheme.secondaryContainer else Color.Transparent,
                            fast = true,
                        )
                        Surface(
                            onClick = {
                                store.selectDmConversation(conv.id)
                                onCloseMobileDrawer?.invoke()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .handCursor(),
                            shape = CircleShape,
                            color = rowBg,
                            contentColor = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                val resolvedAvatar = remember(
                                    conv.peer,
                                    state.friends,
                                    state.socialSearchResults,
                                    state.onlineMembers,
                                    state.offlineMembers,
                                    state.messages,
                                ) {
                                    resolvePeerAvatarUrl(conv.peer, state)
                                }
                                UserAvatar(
                                    displayName = conv.peer.displayName.ifBlank { conv.peer.id },
                                    avatarUrl = resolvedAvatar,
                                    size = 30.dp,
                                    containerColor = if (selected) colorScheme.primary else colorScheme.surfaceContainerHigh,
                                    contentColor = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.peer.displayName.ifBlank { conv.peer.id },
                                        color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (conv.state == "pending" || conv.state == "rejected") {
                                        Text(
                                            text = conv.state,
                                            color = if (conv.state == "rejected") colorScheme.error else extended.idle,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                                if (conv.hidden) {
                                    TwilightCompactActionChip(
                                        label = stringResource(Res.string.dm_unhide_conversation),
                                        selected = true,
                                        onClick = { store.setDmHidden(conv.id, false) },
                                    )
                                } else if (conv.unread > 0) {
                                    Badge(
                                        containerColor = colorScheme.error,
                                        contentColor = colorScheme.onError,
                                    ) {
                                        Text(if (conv.unread > 99) "99+" else conv.unread.toString())
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Friends section
        item(key = "cat-friends") {
            Spacer(modifier = Modifier.height(6.dp))
            CategoryHeaderRow(
                title = "${stringResource(Res.string.nav_friends_section)} (${state.friends.size})",
                expanded = friendsExpanded,
                onToggle = { friendsExpanded = !friendsExpanded },
                actionIcon = if (state.isAuthenticated) TwilightIcons.Share else null,
                actionDescription = if (state.isAuthenticated) stringResource(Res.string.profile_share_card) else null,
                onAction = if (state.isAuthenticated) {
                    {
                        val selfProfile = state.currentUser?.takeIf { it.id.isNotBlank() }
                            ?: moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile(
                                id = state.activeSlot.accountKey,
                                displayName = state.activeDisplayName,
                                authenticated = true,
                                avatarUrl = state.activeAccountRecord?.avatarUrl,
                                online = true,
                            )
                        store.openProfileCard(selfProfile)
                    }
                } else {
                    null
                },
            )
            TwilightAnimatedVisibility(visible = friendsExpanded, expandVertically = true, fast = true) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (person in state.friends) {
                        Surface(
                            onClick = {
                                if (person.state == "friends" || person.state == "friend") {
                                    store.openDmWithPeer(person.profile.id)
                                    onCloseMobileDrawer?.invoke()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .handCursor(),
                            shape = MaterialTheme.shapes.extraSmall,
                            color = Color.Transparent,
                            contentColor = colorScheme.onSurfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                UserAvatar(
                                    displayName = person.profile.displayName.ifBlank { person.profile.id },
                                    avatarUrl = person.profile.avatarUrl,
                                    size = 26.dp,
                                    containerColor = colorScheme.surfaceContainerHigh,
                                    contentColor = colorScheme.onSurface,
                                )
                                Text(
                                    text = person.profile.displayName.ifBlank { person.profile.id },
                                    color = colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                when (person.state) {
                                    "incoming" -> {
                                        TwilightCompactActionChip(
                                            label = stringResource(Res.string.dm_accept),
                                            emphasized = true,
                                            onClick = { store.performFriendAction(person.profile.id, "accept", person.requestId) },
                                        )
                                        TwilightCompactActionChip(
                                            label = stringResource(Res.string.dm_reject),
                                            destructive = true,
                                            onClick = { store.performFriendAction(person.profile.id, "decline", person.requestId) },
                                        )
                                    }
                                    "outgoing" -> {
                                        TwilightCompactActionChip(
                                            label = stringResource(Res.string.dm_cancel_request),
                                            onClick = { store.performFriendAction(person.profile.id, "cancel", person.requestId) },
                                        )
                                    }
                                    "friends", "friend" -> {
                                        TwilightIconButton(
                                            onClick = { store.openProfileCard(person.profile) },
                                            icon = TwilightIcons.MoreVert,
                                            contentDescription = stringResource(Res.string.profile_view_action),
                                            compact = true,
                                            iconSize = 16.dp,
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
}

@Composable
private fun CategoryHeaderRow(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    actionIcon: ImageVector? = null,
    actionDescription: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val chevronRotation by animateTwilightFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        fast = true,
    )
    Surface(
        onClick = onToggle,
        modifier = Modifier
            .fillMaxWidth()
            .handCursor(),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = TwilightIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier
                        .size(14.dp)
                        .rotate(chevronRotation),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (actionIcon != null && onAction != null) {
                TwilightIconButton(
                    onClick = onAction,
                    icon = actionIcon,
                    contentDescription = actionDescription,
                    compact = true,
                    iconSize = 16.dp,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelEntryRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    unreadCount: Int = 0,
    isPinnedWatch: Boolean = false,
    isConnectedWatch: Boolean = false,
    onTogglePinWatch: (() -> Unit)? = null,
    trailingBadge: String? = null,
    trailingBadgeColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    var showContextMenu by remember { mutableStateOf(false) }
    val bgColor by animateTwilightColorAsState(
        targetValue = if (selected) colorScheme.secondaryContainer else Color.Transparent,
        fast = true,
    )
    val contentTint by animateTwilightColorAsState(
        targetValue = when {
            selected -> colorScheme.onSecondaryContainer
            unreadCount > 0 -> colorScheme.onSurface
            else -> colorScheme.onSurfaceVariant
        },
        fast = true,
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .handCursor()
                .then(
                    if (onTogglePinWatch != null) {
                        Modifier.pointerInput(onTogglePinWatch) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                        showContextMenu = true
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    },
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = if (onTogglePinWatch != null) {
                        { showContextMenu = true }
                    } else {
                        null
                    },
                ),
            shape = CircleShape,
            color = bgColor,
            contentColor = contentTint,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected || unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isConnectedWatch) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(extended.online),
                    )
                }
                if (unreadCount > 0) {
                    Badge(
                        containerColor = colorScheme.error,
                        contentColor = colorScheme.onError,
                    ) {
                        Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                    }
                }
                if (trailingBadge != null) {
                    TwilightStatusBadge(
                        text = trailingBadge,
                        icon = TwilightIcons.VolumeUp,
                        containerColor = trailingBadgeColor.copy(alpha = 0.2f),
                        contentColor = trailingBadgeColor,
                        shape = CircleShape,
                    )
                }
                if (onTogglePinWatch != null && isPinnedWatch) {
                    TwilightIconButton(
                        onClick = onTogglePinWatch,
                        icon = TwilightIcons.Keep,
                        contentDescription = stringResource(Res.string.sidebar_unpin_room_watch),
                        compact = true,
                        iconSize = 14.dp,
                        tint = colorScheme.primary,
                    )
                }
            }
        }

        if (onTogglePinWatch != null) {
            DropdownMenu(
                expanded = showContextMenu,
                onDismissRequest = { showContextMenu = false },
                shape = MaterialTheme.shapes.medium,
                containerColor = colorScheme.surfaceContainerHigh,
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(
                                if (isPinnedWatch) {
                                    Res.string.sidebar_unpin_room_watch
                                } else {
                                    Res.string.sidebar_pin_room_watch
                                },
                            ),
                            color = colorScheme.onSurface,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = TwilightIcons.Keep,
                            contentDescription = null,
                            tint = if (isPinnedWatch) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .clip(MaterialTheme.shapes.small)
                        .handCursor(),
                    onClick = {
                        showContextMenu = false
                        onTogglePinWatch()
                    },
                )
            }
        }
    }
}

@Composable
private fun IndentedVoiceMemberRow(
    member: VoiceMemberSnapshot,
    isSelf: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .handCursor(),
        shape = MaterialTheme.shapes.extraSmall,
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .then(
                        if (isSpeaking) {
                            Modifier.border(2.dp, extended.online, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                UserAvatar(
                    displayName = member.user.displayName.ifBlank { member.memberId },
                    avatarUrl = member.user.avatarUrl,
                    size = 18.dp,
                    containerColor = if (isSpeaking) extended.online else colorScheme.primary,
                    contentColor = colorScheme.onPrimary,
                )
            }
            Text(
                text = member.user.displayName.ifBlank { member.memberId },
                color = if (isSpeaking) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isSpeaking || isSelf) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (member.microphone) TwilightIcons.Mic else TwilightIcons.MicOff,
                contentDescription = null,
                tint = if (member.microphone) extended.online else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}
