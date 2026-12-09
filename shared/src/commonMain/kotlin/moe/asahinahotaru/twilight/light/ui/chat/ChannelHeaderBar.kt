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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertLevel
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconToggleButton
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.alert_level_all
import twilight_light.shared.generated.resources.alert_level_default
import twilight_light.shared.generated.resources.alert_level_mentions
import twilight_light.shared.generated.resources.alert_level_muted
import twilight_light.shared.generated.resources.channel_alert_level_menu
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
import twilight_light.shared.generated.resources.profile_view_action
import twilight_light.shared.generated.resources.search_messages_title
import twilight_light.shared.generated.resources.settings_tab_notifications_presence
import twilight_light.shared.generated.resources.status_connected
import twilight_light.shared.generated.resources.status_connecting
import twilight_light.shared.generated.resources.status_disconnected
import twilight_light.shared.generated.resources.status_error
import twilight_light.shared.generated.resources.status_reconnecting
import twilight_light.shared.generated.resources.visibility_hidden
import twilight_light.shared.generated.resources.visibility_offline
import twilight_light.shared.generated.resources.visibility_online
import twilight_light.shared.generated.resources.voice_active_count
import twilight_light.shared.generated.resources.voice_join_button
import twilight_light.shared.generated.resources.voice_joining

/**
 * Material 3 Expressive channel [TopAppBar] with compact desktop height, mobile status-bar insets,
 * native [BadgedBox] unread/member counters, [TwilightIconButton] actions with tooltips, and
 * voice/connection status chips.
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
        expandedHeight = if (isCompact) 56.dp else 48.dp,
        windowInsets = if (isCompact) TopAppBarDefaults.windowInsets else WindowInsets(0.dp),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurfaceVariant,
            actionIconContentColor = colorScheme.onSurfaceVariant,
        ),
        navigationIcon = {
            if (isCompact && onOpenNavDrawer != null) {
                TwilightIconButton(
                    onClick = onOpenNavDrawer,
                    icon = TwilightIcons.Menu,
                    contentDescription = null,
                    compact = true,
                )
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
                            UserAvatar(
                                displayName = peer.displayName.ifBlank { peer.id },
                                avatarUrl = peer.avatarUrl,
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
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(end = 6.dp),
            ) {
                // Leave managed room action
                if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS && state.activeManagedRoomId != null) {
                    TwilightIconButton(
                        onClick = { store.leaveManagedRoom(state.activeManagedRoomId) },
                        icon = TwilightIcons.Logout,
                        contentDescription = stringResource(Res.string.managed_room_leave),
                        tint = colorScheme.error,
                        compact = true,
                    )
                }

                // Voice join / active status chip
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

                // Connection status pill (opens room visibility menu when signed in)
                var showVisibilityMenu by remember { mutableStateOf(false) }
                val canChangeVisibility = state.isAuthenticated &&
                    state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES &&
                    state.connectionState == RoomConnectionState.CONNECTED
                Box {
                    ConnectionStatusPill(
                        connectionState = state.connectionState,
                        compact = isCompact,
                        onClick = if (canChangeVisibility) {
                            { showVisibilityMenu = true }
                        } else {
                            null
                        },
                    )
                    DropdownMenu(
                        expanded = showVisibilityMenu,
                        onDismissRequest = { showVisibilityMenu = false },
                        shape = MaterialTheme.shapes.medium,
                        containerColor = colorScheme.surfaceContainerHigh,
                    ) {
                        listOf(
                            "online" to stringResource(Res.string.visibility_online),
                            "offline" to stringResource(Res.string.visibility_offline),
                            "hidden" to stringResource(Res.string.visibility_hidden),
                        ).forEach { (vis, label) ->
                            val selected = state.roomVisibility == vis
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = TwilightIcons.Check,
                                            contentDescription = null,
                                            tint = colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(if (selected) colorScheme.secondaryContainer else Color.Transparent)
                                    .handCursor(),
                                onClick = {
                                    showVisibilityMenu = false
                                    store.setRoomVisibility(vis)
                                },
                            )
                        }
                    }
                }

                // Channel Notification Level & Inbox bell dropdown
                val unreadInboxCount = state.inboxAlerts.count { it.unread }
                val currentChannelKey = when (state.workspaceSection) {
                    WorkspaceSection.PUBLIC_ROOMS -> "pub:${state.activeRoomId}"
                    WorkspaceSection.MANAGED_ROOMS -> "mgd:${state.activeManagedRoomId}"
                    WorkspaceSection.DIRECT_MESSAGES -> "dm:${state.activeDmId}"
                }
                val overrideLevel = state.alertPreferences.roomOverrides[currentChannelKey]
                val effectiveLevel = state.alertPreferences.effectiveLevelFor(currentChannelKey)
                var showBellMenu by remember { mutableStateOf(false) }
                Box {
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
                            onClick = { showBellMenu = true },
                            icon = if (effectiveLevel == AlertLevel.MUTED) {
                                TwilightIcons.NotificationsOff
                            } else {
                                TwilightIcons.Notifications
                            },
                            contentDescription = stringResource(Res.string.channel_alert_level_menu),
                            tint = if (effectiveLevel == AlertLevel.MUTED) colorScheme.error else null,
                            compact = true,
                        )
                    }
                    DropdownMenu(
                        expanded = showBellMenu,
                        onDismissRequest = { showBellMenu = false },
                        shape = MaterialTheme.shapes.medium,
                        containerColor = colorScheme.surfaceContainerHigh,
                    ) {
                        DropdownMenuItem(
                            text = {
                                val suffix = if (unreadInboxCount > 0) " ($unreadInboxCount)" else ""
                                Text(
                                    text = "${stringResource(Res.string.inbox_title)}$suffix",
                                    color = colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = TwilightIcons.Notifications,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                showBellMenu = false
                                store.setShowInboxDialog(true)
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                        )
                        HorizontalDivider(color = colorScheme.outlineVariant)
                        val levelOptions: List<Pair<AlertLevel?, String>> = listOf(
                            null to stringResource(Res.string.alert_level_default),
                            AlertLevel.ALL to stringResource(Res.string.alert_level_all),
                            AlertLevel.MENTIONS_ONLY to stringResource(Res.string.alert_level_mentions),
                            AlertLevel.MUTED to stringResource(Res.string.alert_level_muted),
                        )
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
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = TwilightIcons.Check,
                                            contentDescription = null,
                                            tint = selectedFg,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(if (selected) selectedBg else Color.Transparent)
                                    .handCursor(),
                                onClick = {
                                    showBellMenu = false
                                    store.setRoomAlertLevel(currentChannelKey, lvl)
                                },
                            )
                        }
                        HorizontalDivider(color = colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(Res.string.settings_tab_notifications_presence),
                                    color = colorScheme.onSurfaceVariant,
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
                                showBellMenu = false
                                store.openSettings(SettingsTab.NOTIFICATIONS_PRESENCE)
                            },
                        )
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
                                onClick = {
                                    showBellMenu = false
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
                    }
                }

                // In-room message search button (Ctrl/Cmd+F)
                TwilightIconButton(
                    onClick = { store.setShowMessageSearchDialog(true) },
                    icon = TwilightIcons.Search,
                    contentDescription = stringResource(Res.string.search_messages_title),
                    compact = true,
                )

                // Managed Room settings/admin button
                if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS && state.activeManagedRoom != null) {
                    TwilightIconButton(
                        onClick = { store.setShowManagedRoomSettingsDialog(true) },
                        icon = TwilightIcons.Settings,
                        contentDescription = stringResource(Res.string.managed_room_settings_title),
                        compact = true,
                    )
                }

                // DM options menu
                val activeDm = state.activeDmConversation
                if (state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES && activeDm != null) {
                    var showDmMenu by remember { mutableStateOf(false) }
                    Box {
                        TwilightIconButton(
                            onClick = { showDmMenu = true },
                            icon = TwilightIcons.MoreVert,
                            contentDescription = stringResource(Res.string.nav_dm_tab),
                            compact = true,
                        )
                        DropdownMenu(
                            expanded = showDmMenu,
                            onDismissRequest = { showDmMenu = false },
                            shape = MaterialTheme.shapes.medium,
                            containerColor = colorScheme.surfaceContainerHigh,
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.profile_view_action), color = colorScheme.onSurface) },
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .handCursor(),
                                onClick = {
                                    showDmMenu = false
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
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .handCursor(),
                                onClick = {
                                    showDmMenu = false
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
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .handCursor(),
                                onClick = {
                                    showDmMenu = false
                                    store.setDmHidden(activeDm.id, !activeDm.hidden)
                                },
                            )
                        }
                    }
                }

                // Members drawer toggle button with native Badge
                if (state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES) {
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
            }
        },
    )
}

@Composable
private fun ConnectionStatusPill(
    connectionState: RoomConnectionState,
    compact: Boolean,
    onClick: (() -> Unit)?,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val (dotColor, label) = when (connectionState) {
        RoomConnectionState.CONNECTED -> extended.online to stringResource(Res.string.status_connected)
        RoomConnectionState.CONNECTING -> extended.idle to stringResource(Res.string.status_connecting)
        RoomConnectionState.RECONNECTING -> extended.idle to stringResource(Res.string.status_reconnecting)
        RoomConnectionState.ERROR -> colorScheme.error to stringResource(Res.string.status_error)
        RoomConnectionState.DISCONNECTED -> colorScheme.onSurfaceVariant to stringResource(Res.string.status_disconnected)
    }

    val pillContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 7.dp else 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            if (!compact) {
                Text(
                    text = label,
                    color = dotColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = Modifier.handCursor(),
            shape = CircleShape,
            color = dotColor.copy(alpha = 0.14f),
            content = pillContent,
        )
    } else {
        Surface(
            shape = CircleShape,
            color = dotColor.copy(alpha = 0.14f),
            content = pillContent,
        )
    }
}
