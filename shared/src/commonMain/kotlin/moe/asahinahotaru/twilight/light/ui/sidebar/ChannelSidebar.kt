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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceMemberSnapshot
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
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
import twilight_light.shared.generated.resources.quick_switcher_button
import twilight_light.shared.generated.resources.server_menu_add
import twilight_light.shared.generated.resources.server_menu_edit
import twilight_light.shared.generated.resources.server_menu_refresh

/**
 * 16dp rounded channel/DM sidebar card.
 *
 * - In Server mode: displays collapsible categories for Official Rooms, Custom Rooms,
 *   My Managed Rooms, and Public Lobby, with live indented voice participants + speaking rings
 *   directly under the active voice room.
 * - In DMs & Friends mode: displays friend search, pending requests, friends list, and DM threads.
 */
@Composable
fun ChannelSidebar(
    state: TwilightUiState,
    store: TwilightAppStore,
    bottomDockPadding: Dp,
    onCloseMobileDrawer: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val isDmMode = state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES

    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(20.dp),
        color = colors.sidebarBg,
        tonalElevation = 0.dp,
        border = if (colors.isAmoled) BorderStroke(1.dp, colors.divider.copy(alpha = 0.45f)) else null,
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
                        .padding(horizontal = 14.dp),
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
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!isDmMode) {
                                Icon(
                                    imageVector = TwilightIcons.ExpandMore,
                                    contentDescription = stringResource(Res.string.server_menu_edit),
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        if (isDmMode) {
                            Text(
                                text = state.activeServer.name,
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!isDmMode) {
                        SmallIconButton(
                            icon = TwilightIcons.Refresh,
                            contentDescription = stringResource(Res.string.server_menu_refresh),
                            tint = colors.textMuted,
                            onClick = store::refreshManagedRooms,
                        )
                    } else if (state.isAuthenticated) {
                        SmallIconButton(
                            icon = TwilightIcons.Refresh,
                            contentDescription = null,
                            tint = colors.textMuted,
                            onClick = store::refreshSocialAndDms,
                        )
                    }
                }
                if (!isDmMode) {
                    DropdownMenu(
                        expanded = showServerMenu,
                        onDismissRequest = { showServerMenu = false },
                        containerColor = colors.elevatedBg,
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.server_menu_edit), color = colors.textPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = TwilightIcons.Settings,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                showServerMenu = false
                                store.openEditServerDialog(state.activeServer)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.server_menu_refresh), color = colors.textPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = TwilightIcons.Refresh,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                showServerMenu = false
                                store.refreshManagedRooms()
                            },
                        )
                        HorizontalDivider(color = colors.divider)
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.server_menu_add), color = colors.accent) },
                            leadingIcon = {
                                Icon(
                                    imageVector = TwilightIcons.Add,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                showServerMenu = false
                                store.openAddServerDialog()
                            },
                        )
                    }
                }
            }

            // Ctrl+K Quick Switcher search pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .padding(bottom = 10.dp)
                    .clip(CircleShape)
                    .background(colors.elevatedBg.copy(alpha = 0.85f))
                    .handCursor()
                    .clickable { store.setShowQuickSwitcher(true) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = TwilightIcons.Search,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(Res.string.quick_switcher_button),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(color = colors.divider.copy(alpha = 0.6f))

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
    val colors = LocalTwilightColors.current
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
        }
        if (officialExpanded) {
            items(officialRooms, key = { "pub:${it.id}" }) { room ->
                val selected = state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS && room.id == state.activeRoomId
                val voiceMembersForRoom = if (state.voice.roomId == room.id) state.voice.members else emptyList()
                ChannelEntryRow(
                    icon = TwilightIcons.Hash,
                    label = room.name,
                    selected = selected,
                    trailingBadge = voiceMembersForRoom.size.takeIf { it > 0 }?.toString(),
                    trailingBadgeColor = if (state.voice.joined && state.voice.roomId == room.id) colors.online else colors.accent,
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
        }
        if (customExpanded) {
            items(customRooms, key = { "custom:${it.id}" }) { room ->
                val selected = state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS && room.id == state.activeRoomId
                val voiceMembersForRoom = if (state.voice.roomId == room.id) state.voice.members else emptyList()
                ChannelEntryRow(
                    icon = TwilightIcons.Hash,
                    label = room.name,
                    selected = selected,
                    trailingBadge = voiceMembersForRoom.size.takeIf { it > 0 }?.toString(),
                    trailingBadgeColor = colors.online,
                    onClick = {
                        store.selectRoom(room.id)
                        onCloseMobileDrawer?.invoke()
                    },
                )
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
        }
        if (myManagedExpanded) {
            if (!state.isAuthenticated) {
                item(key = "managed-auth-hint") {
                    Text(
                        text = stringResource(Res.string.auth_requires_sekai_pass),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            } else {
                items(state.myManagedRooms, key = { "mgd:${it.id}" }) { room ->
                    val selected = state.workspaceSection == WorkspaceSection.MANAGED_ROOMS &&
                        room.id == state.activeManagedRoomId
                    val isPrivate = room.joinPolicy != "open"
                    ChannelEntryRow(
                        icon = if (isPrivate) TwilightIcons.Lock else TwilightIcons.Hash,
                        label = room.name,
                        selected = selected,
                        onClick = {
                            if (state.workspaceSection != WorkspaceSection.MANAGED_ROOMS) {
                                store.selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS)
                            }
                            store.selectManagedRoom(room.id)
                            onCloseMobileDrawer?.invoke()
                        },
                    )
                }
                item(key = "managed-join-invite") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .handCursor()
                            .clickable { store.setShowJoinByInviteDialog(true) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = TwilightIcons.PersonAdd,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(Res.string.managed_room_invite_join_title),
                            color = colors.accent,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // Public Lobby Managed Rooms category
        if (state.lobbyManagedRooms.isNotEmpty()) {
            item(key = "cat-lobby") {
                Spacer(modifier = Modifier.height(6.dp))
                CategoryHeaderRow(
                    title = "${stringResource(Res.string.nav_lobby_managed_rooms)} (${state.lobbyManagedRooms.size})",
                    expanded = lobbyExpanded,
                    onToggle = { lobbyExpanded = !lobbyExpanded },
                )
            }
            if (lobbyExpanded) {
                val joinedIds = state.myManagedRooms.map { it.id }.toSet()
                items(state.lobbyManagedRooms.filterNot { it.id in joinedIds }, key = { "lobby:${it.id}" }) { room ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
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
                                tint = colors.textMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = room.name,
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (state.isAuthenticated) {
                            Text(
                                text = stringResource(Res.string.managed_room_join),
                                color = colors.accent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.accentMuted)
                                    .handCursor()
                                    .clickable {
                                        if (state.workspaceSection != WorkspaceSection.MANAGED_ROOMS) {
                                            store.selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS)
                                        }
                                        store.joinManagedRoom(room.id)
                                        onCloseMobileDrawer?.invoke()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectMessagesSidebarContent(
    state: TwilightUiState,
    store: TwilightAppStore,
    bottomDockPadding: Dp,
    onCloseMobileDrawer: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    var friendsExpanded by rememberSaveable { mutableStateOf(true) }
    var dmsExpanded by rememberSaveable { mutableStateOf(true) }

    if (!state.isAuthenticated) {
        Box(
            modifier = modifier.fillMaxWidth().padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(Res.string.auth_requires_sekai_pass),
                color = colors.textMuted,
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .clip(CircleShape)
                    .background(colors.elevatedBg.copy(alpha = 0.85f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = TwilightIcons.PersonAdd,
                    contentDescription = null,
                    tint = colors.textMuted,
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
                            text = stringResource(Res.string.dm_search_people_hint),
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        state = searchState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = stringResource(Res.string.dm_search_action),
                    color = colors.accent,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.accentMuted)
                        .handCursor()
                        .clickable { store.searchPeople() }
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }

        if (state.socialSearchResults.isNotEmpty()) {
            items(state.socialSearchResults, key = { "search:${it.profile.id}" }) { result ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.elevatedBg.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UserAvatar(
                        displayName = result.profile.displayName.ifBlank { result.profile.id },
                        avatarUrl = result.profile.avatarUrl,
                        size = 24.dp,
                        containerColor = colors.accentMuted,
                        contentColor = colors.accent,
                    )
                    Text(
                        text = result.profile.displayName.ifBlank { result.profile.id },
                        color = colors.textPrimary,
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
                            Text(
                                text = stringResource(Res.string.dm_open_chat),
                                color = colors.onAccent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.accent)
                                    .handCursor()
                                    .clickable {
                                        store.openDmWithPeer(result.profile.id)
                                        onCloseMobileDrawer?.invoke()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        "incoming" -> {
                            Text(
                                text = stringResource(Res.string.dm_accept),
                                color = colors.onAccent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.accent)
                                    .handCursor()
                                    .clickable { store.performFriendAction(result.profile.id, "accept", result.requestId) }
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        "outgoing" -> {
                            Text(
                                text = stringResource(Res.string.dm_cancel_request),
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.sidebarBg)
                                    .handCursor()
                                    .clickable { store.performFriendAction(result.profile.id, "cancel", result.requestId) }
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        else -> {
                            Text(
                                text = stringResource(Res.string.dm_add_friend),
                                color = colors.accent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.accentMuted)
                                    .handCursor()
                                    .clickable { store.performFriendAction(result.profile.id, "request") }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        // DM Filter Tabs (Chats / Requests / Hidden)
        item(key = "dm-filter-tabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    Triple("chats", stringResource(Res.string.dm_filter_chats), activeDms.size),
                    Triple("requests", stringResource(Res.string.dm_filter_requests), requestDms.size),
                    Triple("hidden", stringResource(Res.string.dm_filter_hidden), hiddenDms.size),
                ).forEach { (key, label, count) ->
                    val active = dmFilter == key
                    Text(
                        text = if (count > 0) "$label ($count)" else label,
                        color = if (active) colors.onSelected else colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.selectedBg else Color.Transparent)
                            .handCursor()
                            .clickable { dmFilter = key }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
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
        }
        if (dmsExpanded) {
            items(displayedDms, key = { "dm:${it.id}" }) { conv ->
                val selected = conv.id == state.activeDmId
                val reduceMotion = LocalReduceMotion.current
                val interactionSource = remember { MutableInteractionSource() }
                val isHovered by interactionSource.collectIsHoveredAsState()
                val rowBg by animateColorAsState(
                    targetValue = when {
                        selected -> colors.selectedBg
                        isHovered -> colors.hoverBg
                        else -> Color.Transparent
                    },
                    animationSpec = if (reduceMotion) snap() else tween(140),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(rowBg)
                        .hoverable(interactionSource)
                        .handCursor()
                        .clickable {
                            store.selectDmConversation(conv.id)
                            onCloseMobileDrawer?.invoke()
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    UserAvatar(
                        displayName = conv.peer.displayName.ifBlank { conv.peer.id },
                        avatarUrl = conv.peer.avatarUrl,
                        size = 30.dp,
                        containerColor = if (selected) colors.accent else colors.elevatedBg,
                        contentColor = if (selected) colors.onAccent else colors.textPrimary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = conv.peer.displayName.ifBlank { conv.peer.id },
                            color = if (selected) colors.onSelected else colors.textSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (conv.state == "pending" || conv.state == "rejected") {
                            Text(
                                text = conv.state,
                                color = if (conv.state == "rejected") colors.danger else colors.idle,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    if (conv.hidden) {
                        Text(
                            text = stringResource(Res.string.dm_unhide_conversation),
                            color = colors.accent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.accentMuted)
                                .handCursor()
                                .clickable { store.setDmHidden(conv.id, false) }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    } else if (conv.unread > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.danger)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (conv.unread > 99) "99+" else conv.unread.toString(),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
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
            )
        }
        if (friendsExpanded) {
            items(state.friends, key = { "fr:${it.profile.id}:${it.state}" }) { person ->
                val interactionSource = remember { MutableInteractionSource() }
                val isHovered by interactionSource.collectIsHoveredAsState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isHovered) colors.hoverBg else Color.Transparent)
                        .hoverable(interactionSource)
                        .handCursor()
                        .clickable {
                            if (person.state == "friends" || person.state == "friend") {
                                store.openDmWithPeer(person.profile.id)
                                onCloseMobileDrawer?.invoke()
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UserAvatar(
                        displayName = person.profile.displayName.ifBlank { person.profile.id },
                        avatarUrl = person.profile.avatarUrl,
                        size = 26.dp,
                        containerColor = colors.elevatedBg,
                        contentColor = colors.textPrimary,
                    )
                    Text(
                        text = person.profile.displayName.ifBlank { person.profile.id },
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (person.state == "incoming") {
                        Text(
                            text = stringResource(Res.string.dm_accept),
                            color = colors.onAccent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.accent)
                                .handCursor()
                                .clickable { store.performFriendAction(person.profile.id, "accept", person.requestId) }
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                        Text(
                            text = stringResource(Res.string.dm_reject),
                            color = colors.danger,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.danger.copy(alpha = 0.14f))
                                .handCursor()
                                .clickable { store.performFriendAction(person.profile.id, "decline", person.requestId) }
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    } else if (person.state == "outgoing") {
                        Text(
                            text = stringResource(Res.string.dm_cancel_request),
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.elevatedBg)
                                .handCursor()
                                .clickable { store.performFriendAction(person.profile.id, "cancel", person.requestId) }
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    } else if (person.state == "friends" || person.state == "friend") {
                        Icon(
                            imageVector = TwilightIcons.MoreVert,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .handCursor()
                                .clickable { store.openProfileCard(person.profile) }
                                .padding(3.dp),
                        )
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
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(180),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .handCursor()
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 6.dp),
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
                tint = colors.textMuted,
                modifier = Modifier
                    .size(14.dp)
                    .rotate(chevronRotation),
            )
            Text(
                text = title,
                color = colors.textMuted,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (actionIcon != null && onAction != null) {
            SmallIconButton(
                icon = actionIcon,
                contentDescription = actionDescription,
                tint = colors.textMuted,
                onClick = onAction,
            )
        }
    }
}

@Composable
private fun ChannelEntryRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    trailingBadge: String? = null,
    trailingBadgeColor: Color = LocalTwilightColors.current.accent,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> colors.selectedBg
            isHovered -> colors.hoverBg
            else -> Color.Transparent
        },
        animationSpec = if (reduceMotion) snap() else tween(140),
    )
    val contentTint by animateColorAsState(
        targetValue = when {
            selected -> colors.onSelected
            isHovered -> colors.textPrimary
            else -> colors.textSecondary
        },
        animationSpec = if (reduceMotion) snap() else tween(140),
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            selected -> colors.onSelected
            isHovered -> colors.textPrimary
            else -> colors.textMuted
        },
        animationSpec = if (reduceMotion) snap() else tween(140),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(bgColor)
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(17.dp),
        )
        Text(
            text = label,
            color = contentTint,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailingBadge != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(trailingBadgeColor.copy(alpha = 0.2f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = TwilightIcons.VolumeUp,
                    contentDescription = null,
                    tint = trailingBadgeColor,
                    modifier = Modifier.size(11.dp),
                )
                Text(
                    text = trailingBadge,
                    color = trailingBadgeColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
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
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (isHovered) colors.hoverBg else Color.Transparent)
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick)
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
                        Modifier.border(2.dp, colors.online, CircleShape)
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
                containerColor = if (isSpeaking) colors.online else colors.accent,
                contentColor = Color.White,
            )
        }
        Text(
            text = member.user.displayName.ifBlank { member.memberId },
            color = if (isSpeaking) colors.textPrimary else colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isSpeaking || isSelf) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (member.microphone) TwilightIcons.Mic else TwilightIcons.MicOff,
            contentDescription = null,
            tint = if (member.microphone) colors.online else colors.textMuted,
            modifier = Modifier.size(13.dp),
        )
    }
}

@Composable
private fun SmallIconButton(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (isHovered) colors.hoverBg else Color.Transparent)
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isHovered) colors.textPrimary else tint,
            modifier = Modifier.size(16.dp),
        )
    }
}
