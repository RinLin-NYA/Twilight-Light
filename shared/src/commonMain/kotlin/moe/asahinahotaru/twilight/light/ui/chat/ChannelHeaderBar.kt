/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertLevel
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconToggleButton
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightFloatAsState
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.alert_level_all
import twilight_light.shared.generated.resources.alert_level_default
import twilight_light.shared.generated.resources.alert_level_mentions
import twilight_light.shared.generated.resources.alert_level_muted
import twilight_light.shared.generated.resources.channel_menu_notifications
import twilight_light.shared.generated.resources.channel_menu_visibility
import twilight_light.shared.generated.resources.chat_action_copy_channel_id
import twilight_light.shared.generated.resources.dm_allow_incoming
import twilight_light.shared.generated.resources.dm_hide_conversation
import twilight_light.shared.generated.resources.dm_refuse_incoming
import twilight_light.shared.generated.resources.dm_unhide_conversation
import twilight_light.shared.generated.resources.inbox_title
import twilight_light.shared.generated.resources.managed_room_leave
import twilight_light.shared.generated.resources.managed_room_settings_title
import twilight_light.shared.generated.resources.nav_dm_tab
import twilight_light.shared.generated.resources.nav_managed_rooms_tab
import twilight_light.shared.generated.resources.nav_members
import twilight_light.shared.generated.resources.nav_more_options
import twilight_light.shared.generated.resources.nav_open_drawer
import twilight_light.shared.generated.resources.profile_view_action
import twilight_light.shared.generated.resources.search_messages_title
import twilight_light.shared.generated.resources.settings_tab_notifications_presence
import twilight_light.shared.generated.resources.visibility_hidden
import twilight_light.shared.generated.resources.visibility_offline
import twilight_light.shared.generated.resources.visibility_online
import twilight_light.shared.generated.resources.voice_active_count
import twilight_light.shared.generated.resources.voice_join_button
import twilight_light.shared.generated.resources.voice_joining

/**
 * Resolves a user's avatar URL by falling back to known friends, search results,
 * room presence rosters, and recent timeline messages when a DM peer snapshot omits it.
 */
internal fun resolvePeerAvatarUrl(
    peer: ChatUserProfile,
    state: TwilightUiState,
): String? {
    peer.avatarUrl?.takeIf { it.isNotBlank() }?.let { return it }
    val targetId = peer.id.takeIf { it.isNotBlank() }
    val targetUsername = peer.username.takeIf { it.isNotBlank() }
    val targetName = peer.displayName.takeIf { it.isNotBlank() }
    fun matches(candidate: ChatUserProfile): Boolean =
        (targetId != null && candidate.id == targetId) ||
            (targetUsername != null && candidate.username.equals(targetUsername, ignoreCase = true)) ||
            (targetName != null && candidate.displayName == targetName)

    state.currentUser?.takeIf { matches(it) }?.avatarUrl?.takeIf { it.isNotBlank() }?.let { return it }
    state.friends.firstOrNull { matches(it.profile) }?.profile?.avatarUrl?.takeIf { it.isNotBlank() }?.let { return it }
    state.socialSearchResults.firstOrNull { matches(it.profile) }?.profile?.avatarUrl?.takeIf { it.isNotBlank() }?.let { return it }
    state.onlineMembers.firstOrNull { matches(it) }?.avatarUrl?.takeIf { it.isNotBlank() }?.let { return it }
    state.offlineMembers.firstOrNull { matches(it) }?.avatarUrl?.takeIf { it.isNotBlank() }?.let { return it }
    state.messages.asReversed().firstOrNull { msg ->
        (targetId != null && msg.senderId == targetId) ||
            (targetName != null && msg.senderName == targetName)
    }?.senderAvatarUrl?.takeIf { it.isNotBlank() }?.let { return it }
    return null
}

/**
 * Material 3 Expressive channel [TopAppBar] with compact desktop height, mobile status-bar insets,
 * direct-to-inbox [BadgedBox] bell, consolidated overflow menu, and voice status chips.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelHeaderBar(
    state: TwilightUiState,
    store: TwilightAppStore,
    isCompact: Boolean,
    membersPaneActive: Boolean,
    onOpenNavDrawer: (() -> Unit)?,
    onToggleMembers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current

    val hasActiveChannel = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> true
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoomId != null
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmId != null
    }

    val title = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> state.activeRoom.name
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoom?.name
            ?: stringResource(Res.string.nav_managed_rooms_tab)
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmConversation?.let {
            it.peer.displayName.ifBlank { it.peer.id }
        } ?: stringResource(Res.string.nav_dm_tab)
    }
    val subtitle = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> state.activeRoom.description
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoom?.description.orEmpty()
        WorkspaceSection.DIRECT_MESSAGES -> ""
    }

    TopAppBar(
        modifier = modifier,
        expandedHeight = if (isCompact) 60.dp else 48.dp,
        windowInsets = if (isCompact) TopAppBarDefaults.windowInsets else WindowInsets(0.dp),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurfaceVariant,
            actionIconContentColor = colorScheme.onSurfaceVariant,
        ),
        navigationIcon = {
            if (isCompact && onOpenNavDrawer != null) {
                Box(
                    modifier = Modifier.padding(start = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TwilightIconButton(
                        onClick = onOpenNavDrawer,
                        icon = TwilightIcons.Menu,
                        contentDescription = stringResource(Res.string.nav_open_drawer),
                        compact = true,
                    )
                }
            }
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (state.workspaceSection) {
                    WorkspaceSection.PUBLIC_ROOMS -> {
                        Icon(
                            imageVector = TwilightIcons.Hash,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    WorkspaceSection.MANAGED_ROOMS -> {
                        val isPrivate = state.activeManagedRoom?.joinPolicy != "open"
                        Icon(
                            imageVector = if (isPrivate) TwilightIcons.Lock else TwilightIcons.Hash,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    WorkspaceSection.DIRECT_MESSAGES -> {
                        val peer = state.activeDmConversation?.peer
                        if (peer != null) {
                            val resolvedAvatar = remember(peer, state.friends, state.onlineMembers, state.offlineMembers) {
                                resolvePeerAvatarUrl(peer, state)
                            }
                            UserAvatar(
                                displayName = peer.displayName.ifBlank { peer.id },
                                avatarUrl = resolvedAvatar,
                                size = 24.dp,
                                containerColor = colorScheme.primaryContainer,
                                contentColor = colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .handCursor()
                                    .clickable { store.openProfileCard(peer) },
                            )
                        } else {
                            Icon(
                                imageVector = TwilightIcons.ChatBubble,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }

                Text(
                    text = title,
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (subtitle.isNotBlank() && !isCompact) {
                    VerticalDivider(
                        modifier = Modifier.height(16.dp),
                        color = colorScheme.outlineVariant,
                    )
                    Text(
                        text = subtitle,
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        },
        actions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 2.dp else 4.dp),
                modifier = Modifier.padding(end = 6.dp),
            ) {
                // Voice join / active status chip (public rooms only)
                if (state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS) {
                    val voice = state.voice
                    if (voice.available || voice.joined || voice.members.isNotEmpty()) {
                        val label = when {
                            voice.joined -> stringResource(Res.string.voice_active_count, voice.members.size.coerceAtLeast(1))
                            voice.busy -> stringResource(Res.string.voice_joining)
                            voice.members.isNotEmpty() -> stringResource(Res.string.voice_active_count, voice.members.size)
                            else -> stringResource(Res.string.voice_join_button)
                        }
                        TwilightCompactActionChip(
                            label = label,
                            icon = TwilightIcons.VolumeUp,
                            selected = voice.joined || voice.members.isNotEmpty(),
                            enabled = !voice.busy,
                            onClick = {
                                if (voice.joined) {
                                    store.openSettings(SettingsTab.VOICE_AUDIO)
                                } else {
                                    store.joinVoice()
                                }
                            },
                        )
                    }
                }

                // Bell icon -> Direct Inbox with unread badge
                val unreadInboxCount = state.inboxAlerts.count { it.unread }
                val currentChannelKey = when (state.workspaceSection) {
                    WorkspaceSection.PUBLIC_ROOMS -> "pub:${state.activeRoomId}"
                    WorkspaceSection.MANAGED_ROOMS -> "mgd:${state.activeManagedRoomId}"
                    WorkspaceSection.DIRECT_MESSAGES -> "dm:${state.activeDmId}"
                }
                val overrideLevel = state.alertPreferences.roomOverrides[currentChannelKey]
                val effectiveLevel = state.alertPreferences.effectiveLevelFor(currentChannelKey)
                BadgedBox(
                    badge = {
                        if (unreadInboxCount > 0) {
                            Badge(
                                containerColor = colorScheme.error,
                                contentColor = colorScheme.onError,
                            ) {
                                Text(if (unreadInboxCount > 99) "99+" else unreadInboxCount.toString())
                            }
                        }
                    },
                ) {
                    TwilightIconButton(
                        onClick = { store.setShowInboxDialog(true) },
                        icon = if (hasActiveChannel && effectiveLevel == AlertLevel.MUTED) {
                            TwilightIcons.NotificationsOff
                        } else {
                            TwilightIcons.Notifications
                        },
                        contentDescription = stringResource(Res.string.inbox_title),
                        tint = if (hasActiveChannel && effectiveLevel == AlertLevel.MUTED) colorScheme.error else null,
                        compact = true,
                    )
                }

                // In-room message search button (Ctrl/Cmd+F) — hidden when no channel/DM is active
                if (hasActiveChannel) {
                    TwilightIconButton(
                        onClick = { store.setShowMessageSearchDialog(true) },
                        icon = TwilightIcons.Search,
                        contentDescription = stringResource(Res.string.search_messages_title),
                        compact = true,
                    )
                }

                // Managed Room settings shortcut on spacious desktop bar
                if (!isCompact && state.workspaceSection == WorkspaceSection.MANAGED_ROOMS && state.activeManagedRoom != null) {
                    TwilightIconButton(
                        onClick = { store.setShowManagedRoomSettingsDialog(true) },
                        icon = TwilightIcons.Settings,
                        contentDescription = stringResource(Res.string.managed_room_settings_title),
                        compact = true,
                    )
                }

                // Members drawer toggle button with native Badge
                if (state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES && hasActiveChannel) {
                    val onlineCount = state.onlineMembers.size
                    BadgedBox(
                        badge = {
                            if (onlineCount > 0 && !isCompact) {
                                Badge(
                                    containerColor = colorScheme.secondaryContainer,
                                    contentColor = colorScheme.onSecondaryContainer,
                                ) {
                                    Text(onlineCount.toString())
                                }
                            }
                        },
                    ) {
                        TwilightIconToggleButton(
                            checked = membersPaneActive,
                            onCheckedChange = { onToggleMembers() },
                            icon = TwilightIcons.People,
                            contentDescription = stringResource(Res.string.nav_members),
                            tonal = membersPaneActive,
                            compact = true,
                        )
                    }
                }

                // Consolidated overflow menu (MoreVert) with expandable Level-1 -> Level-2 sections
                if (hasActiveChannel) {
                    var showOverflowMenu by remember { mutableStateOf(false) }
                    var expandedSection by remember { mutableStateOf<String?>(null) }
                    val activeDm = state.activeDmConversation
                    val canConfigureVisibility = state.isAuthenticated &&
                        state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES
                    val visibilityExpanded = expandedSection == "visibility"
                    val notificationsExpanded = expandedSection == "notifications"
                    val visibilityChevronRotation by animateTwilightFloatAsState(
                        targetValue = if (visibilityExpanded) 180f else 0f,
                        fast = true,
                        label = "overflowVisibilityChevron",
                    )
                    val notificationsChevronRotation by animateTwilightFloatAsState(
                        targetValue = if (notificationsExpanded) 180f else 0f,
                        fast = true,
                        label = "overflowNotificationsChevron",
                    )
                    val visibilityOptions: List<Pair<String, String>> = listOf(
                        "online" to stringResource(Res.string.visibility_online),
                        "offline" to stringResource(Res.string.visibility_offline),
                        "hidden" to stringResource(Res.string.visibility_hidden),
                    )
                    val levelOptions: List<Pair<AlertLevel?, String>> = listOf(
                        null to stringResource(Res.string.alert_level_default),
                        AlertLevel.ALL to stringResource(Res.string.alert_level_all),
                        AlertLevel.MENTIONS_ONLY to stringResource(Res.string.alert_level_mentions),
                        AlertLevel.MUTED to stringResource(Res.string.alert_level_muted),
                    )
                    Box {
                        TwilightIconButton(
                            onClick = {
                                expandedSection = null
                                showOverflowMenu = true
                            },
                            icon = TwilightIcons.MoreVert,
                            contentDescription = stringResource(Res.string.nav_more_options),
                            compact = true,
                        )
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = {
                                showOverflowMenu = false
                                expandedSection = null
                            },
                            shape = MaterialTheme.shapes.medium,
                            containerColor = colorScheme.surfaceContainerHigh,
                        ) {
                            // Level-1 Option 1: Per-channel Online Visibility (expands in-place with motion)
                            if (canConfigureVisibility) {
                                val visibilityDotColor = when (state.roomVisibility) {
                                    "offline" -> colorScheme.outline
                                    "hidden" -> Color.Transparent
                                    else -> extended.online
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(Res.string.channel_menu_visibility),
                                            color = colorScheme.onSurface,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier.size(18.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(visibilityDotColor)
                                                    .then(
                                                        if (state.roomVisibility == "hidden") {
                                                            Modifier.border(1.5.dp, colorScheme.outline, CircleShape)
                                                        } else {
                                                            Modifier
                                                        },
                                                    ),
                                            )
                                        }
                                    },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = TwilightIcons.ExpandMore,
                                            contentDescription = null,
                                            tint = colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .rotate(visibilityChevronRotation),
                                        )
                                    },
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(if (visibilityExpanded) colorScheme.surfaceContainerHighest else Color.Transparent)
                                        .handCursor(),
                                    onClick = {
                                        expandedSection = if (visibilityExpanded) null else "visibility"
                                    },
                                )

                                TwilightAnimatedVisibility(
                                    visible = visibilityExpanded,
                                    expandVertically = true,
                                    fast = true,
                                ) {
                                    Column {
                                        for ((code, visLabel) in visibilityOptions) {
                                            val selected = state.roomVisibility == code
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = visLabel,
                                                        color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    )
                                                },
                                                leadingIcon = {
                                                    if (selected) {
                                                        Icon(
                                                            imageVector = TwilightIcons.Check,
                                                            contentDescription = null,
                                                            tint = colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    } else {
                                                        Spacer(modifier = Modifier.size(18.dp))
                                                    }
                                                },
                                                modifier = Modifier
                                                    .padding(start = 18.dp, end = 6.dp, top = 1.dp, bottom = 1.dp)
                                                    .clip(MaterialTheme.shapes.small)
                                                    .background(if (selected) colorScheme.secondaryContainer else Color.Transparent)
                                                    .handCursor(),
                                                onClick = {
                                                    showOverflowMenu = false
                                                    expandedSection = null
                                                    store.setRoomVisibility(code)
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            // Level-1 Option 2: Per-channel Notification Level (expands in-place with motion)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(Res.string.channel_menu_notifications),
                                        color = colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (effectiveLevel == AlertLevel.MUTED) {
                                            TwilightIcons.NotificationsOff
                                        } else {
                                            TwilightIcons.Notifications
                                        },
                                        contentDescription = null,
                                        tint = if (effectiveLevel == AlertLevel.MUTED) colorScheme.error else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = TwilightIcons.ExpandMore,
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .rotate(notificationsChevronRotation),
                                    )
                                },
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(if (notificationsExpanded) colorScheme.surfaceContainerHighest else Color.Transparent)
                                    .handCursor(),
                                onClick = {
                                    expandedSection = if (notificationsExpanded) null else "notifications"
                                },
                            )

                            TwilightAnimatedVisibility(
                                visible = notificationsExpanded,
                                expandVertically = true,
                                fast = true,
                            ) {
                                Column {
                                    for ((lvl, lvlLabel) in levelOptions) {
                                        val selected = overrideLevel == lvl
                                        val selectedBg = if (lvl == AlertLevel.MUTED) {
                                            colorScheme.errorContainer
                                        } else {
                                            colorScheme.secondaryContainer
                                        }
                                        val selectedFg = if (lvl == AlertLevel.MUTED) {
                                            colorScheme.onErrorContainer
                                        } else {
                                            colorScheme.onSecondaryContainer
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = lvlLabel,
                                                    color = if (selected) selectedFg else colorScheme.onSurface,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                )
                                            },
                                            leadingIcon = {
                                                if (selected) {
                                                    Icon(
                                                        imageVector = TwilightIcons.Check,
                                                        contentDescription = null,
                                                        tint = selectedFg,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                } else {
                                                    Spacer(modifier = Modifier.size(18.dp))
                                                }
                                            },
                                            modifier = Modifier
                                                .padding(start = 18.dp, end = 6.dp, top = 1.dp, bottom = 1.dp)
                                                .clip(MaterialTheme.shapes.small)
                                                .background(if (selected) selectedBg else Color.Transparent)
                                                .handCursor(),
                                            onClick = {
                                                showOverflowMenu = false
                                                expandedSection = null
                                                store.setRoomAlertLevel(currentChannelKey, lvl)
                                            },
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = colorScheme.outlineVariant)

                            if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS && state.activeManagedRoom != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(Res.string.managed_room_settings_title),
                                            color = colorScheme.onSurface,
                                        )
                                    },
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
                                        showOverflowMenu = false
                                        store.setShowManagedRoomSettingsDialog(true)
                                    },
                                )
                            }

                            if (state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES && activeDm != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(Res.string.profile_view_action),
                                            color = colorScheme.onSurface,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = TwilightIcons.People,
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
                                        showOverflowMenu = false
                                        store.openProfileCard(activeDm.peer)
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (activeDm.refuseIncoming) {
                                                stringResource(Res.string.dm_allow_incoming)
                                            } else {
                                                stringResource(Res.string.dm_refuse_incoming)
                                            },
                                            color = if (activeDm.refuseIncoming) extended.online else colorScheme.error,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (activeDm.refuseIncoming) {
                                                TwilightIcons.Notifications
                                            } else {
                                                TwilightIcons.NotificationsOff
                                            },
                                            contentDescription = null,
                                            tint = if (activeDm.refuseIncoming) extended.online else colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .handCursor(),
                                    onClick = {
                                        showOverflowMenu = false
                                        store.setDmRefuseIncoming(activeDm.id, !activeDm.refuseIncoming)
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (activeDm.hidden) {
                                                stringResource(Res.string.dm_unhide_conversation)
                                            } else {
                                                stringResource(Res.string.dm_hide_conversation)
                                            },
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = TwilightIcons.VisibilityOff,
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
                                        showOverflowMenu = false
                                        store.setDmHidden(activeDm.id, !activeDm.hidden)
                                    },
                                )
                            }

                            if (state.developerMode) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(Res.string.chat_action_copy_channel_id),
                                            color = colorScheme.primary,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = TwilightIcons.ContentCopy,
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
                                        showOverflowMenu = false
                                        val rawId = when (state.workspaceSection) {
                                            WorkspaceSection.PUBLIC_ROOMS -> state.activeRoomId
                                            WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoomId.orEmpty()
                                            WorkspaceSection.DIRECT_MESSAGES -> state.activeDmId.orEmpty()
                                        }
                                        if (rawId.isNotBlank()) {
                                            copyTextToPlatformClipboard(rawId)
                                        }
                                    },
                                )
                            }

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(Res.string.settings_tab_notifications_presence),
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = TwilightIcons.Notifications,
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
                                    showOverflowMenu = false
                                    store.openSettings(SettingsTab.NOTIFICATIONS_PRESENCE)
                                },
                            )

                            if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS && state.activeManagedRoomId != null) {
                                HorizontalDivider(color = colorScheme.outlineVariant)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(Res.string.managed_room_leave),
                                            color = colorScheme.error,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = TwilightIcons.Logout,
                                            contentDescription = null,
                                            tint = colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .handCursor(),
                                    onClick = {
                                        showOverflowMenu = false
                                        store.leaveManagedRoom(state.activeManagedRoomId)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}
