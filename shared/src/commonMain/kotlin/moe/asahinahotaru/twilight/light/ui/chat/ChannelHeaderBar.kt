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
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.chat_action_copy_channel_id
import twilight_light.shared.generated.resources.alert_level_all
import twilight_light.shared.generated.resources.alert_level_default
import twilight_light.shared.generated.resources.alert_level_mentions
import twilight_light.shared.generated.resources.alert_level_muted
import twilight_light.shared.generated.resources.channel_alert_level_menu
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
 * Compact 48dp Discord-style channel header bar with vector channel icons,
 * inline voice join/status pill, connection dot, and members drawer toggle.
 */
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
    val colors = LocalTwilightColors.current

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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isCompact) Modifier.statusBarsPadding() else Modifier)
            .height(48.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isCompact && onOpenNavDrawer != null) {
            HeaderIconButton(
                icon = TwilightIcons.Menu,
                contentDescription = null,
                active = false,
                onClick = onOpenNavDrawer,
            )
        }

        // Channel type icon or DM peer avatar
        when (state.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> {
                Icon(
                    imageVector = TwilightIcons.Hash,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
            WorkspaceSection.MANAGED_ROOMS -> {
                val isPrivate = state.activeManagedRoom?.joinPolicy != "open"
                Icon(
                    imageVector = if (isPrivate) TwilightIcons.Lock else TwilightIcons.Hash,
                    contentDescription = null,
                    tint = colors.textMuted,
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
                        containerColor = colors.accentMuted,
                        contentColor = colors.accent,
                        modifier = Modifier
                            .handCursor()
                            .clickable { store.openProfileCard(peer) },
                    )
                } else {
                    Icon(
                        imageVector = TwilightIcons.ChatBubble,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }

        Text(
            text = title,
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (subtitle.isNotBlank() && !isCompact) {
            Box(
                modifier = Modifier
                    .size(width = 1.dp, height = 16.dp)
                    .background(colors.divider),
            )
            Text(
                text = subtitle,
                color = colors.textMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        // Leave managed room icon button
        if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS && state.activeManagedRoomId != null) {
            HeaderIconButton(
                icon = TwilightIcons.Logout,
                contentDescription = stringResource(Res.string.managed_room_leave),
                active = false,
                tintOverride = colors.danger,
                onClick = { store.leaveManagedRoom(state.activeManagedRoomId) },
            )
        }

        // Voice join / active indicator pill (only when voice is enabled or active in this public room)
        if (state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS) {
            val voice = state.voice
            if (voice.available || voice.joined || voice.members.isNotEmpty()) {
                val bg = when {
                    voice.joined -> colors.online.copy(alpha = 0.2f)
                    voice.members.isNotEmpty() -> colors.accentMuted
                    else -> colors.elevatedBg
                }
                val fg = when {
                    voice.joined -> colors.online
                    voice.members.isNotEmpty() -> colors.accent
                    else -> colors.textSecondary
                }
                val label = when {
                    voice.joined -> stringResource(Res.string.voice_active_count, voice.members.size.coerceAtLeast(1))
                    voice.busy -> stringResource(Res.string.voice_joining)
                    voice.members.isNotEmpty() -> stringResource(Res.string.voice_active_count, voice.members.size)
                    else -> stringResource(Res.string.voice_join_button)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(bg)
                        .handCursor()
                        .clickable(enabled = !voice.busy) {
                            if (voice.joined) {
                                store.openSettings(SettingsTab.VOICE_AUDIO)
                            } else {
                                store.joinVoice()
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = TwilightIcons.VolumeUp,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = label,
                        color = fg,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Subtle connection status indicator (clickable for room visibility toggle when signed in)
        var showVisibilityMenu by remember { mutableStateOf(false) }
        val canChangeVisibility = state.isAuthenticated &&
            state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES &&
            state.connectionState == RoomConnectionState.CONNECTED
        Box {
            Box(
                modifier = if (canChangeVisibility) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .handCursor()
                        .clickable { showVisibilityMenu = true }
                } else {
                    Modifier
                },
            ) {
                ConnectionStatusPill(state.connectionState, compact = isCompact)
            }
            DropdownMenu(
                expanded = showVisibilityMenu,
                onDismissRequest = { showVisibilityMenu = false },
                containerColor = colors.elevatedBg,
            ) {
                listOf(
                    "online" to stringResource(Res.string.visibility_online),
                    "offline" to stringResource(Res.string.visibility_offline),
                    "hidden" to stringResource(Res.string.visibility_hidden),
                ).forEach { (vis, label) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (state.roomVisibility == vis) "✓ $label" else label,
                                color = if (state.roomVisibility == vis) colors.accent else colors.textPrimary,
                            )
                        },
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
            HeaderIconButton(
                icon = if (effectiveLevel == AlertLevel.MUTED) TwilightIcons.NotificationsOff else TwilightIcons.Notifications,
                contentDescription = stringResource(Res.string.channel_alert_level_menu),
                active = state.showInboxDialog || showBellMenu,
                tintOverride = if (effectiveLevel == AlertLevel.MUTED) colors.danger else null,
                badgeCount = unreadInboxCount.takeIf { it > 0 },
                onClick = { showBellMenu = true },
            )
            DropdownMenu(
                expanded = showBellMenu,
                onDismissRequest = { showBellMenu = false },
                containerColor = colors.elevatedBg,
            ) {
                DropdownMenuItem(
                    text = {
                        val suffix = if (unreadInboxCount > 0) " ($unreadInboxCount)" else ""
                        Text(
                            text = "${stringResource(Res.string.inbox_title)}$suffix",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    onClick = {
                        showBellMenu = false
                        store.setShowInboxDialog(true)
                    },
                )
                androidx.compose.material3.HorizontalDivider(color = colors.divider)
                val levelOptions: List<Pair<AlertLevel?, String>> = listOf(
                    null to stringResource(Res.string.alert_level_default),
                    AlertLevel.ALL to stringResource(Res.string.alert_level_all),
                    AlertLevel.MENTIONS_ONLY to stringResource(Res.string.alert_level_mentions),
                    AlertLevel.MUTED to stringResource(Res.string.alert_level_muted),
                )
                for ((lvl, lvlLabel) in levelOptions) {
                    val selected = overrideLevel == lvl
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (selected) "✓ $lvlLabel" else lvlLabel,
                                color = when {
                                    selected && lvl == AlertLevel.MUTED -> colors.danger
                                    selected -> colors.accent
                                    else -> colors.textPrimary
                                },
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            showBellMenu = false
                            store.setRoomAlertLevel(currentChannelKey, lvl)
                        },
                    )
                }
                androidx.compose.material3.HorizontalDivider(color = colors.divider)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(Res.string.settings_tab_notifications_presence),
                            color = colors.textSecondary,
                        )
                    },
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
                                color = colors.accent,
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
        HeaderIconButton(
            icon = TwilightIcons.Search,
            contentDescription = stringResource(Res.string.search_messages_title),
            active = state.showMessageSearchDialog,
            onClick = { store.setShowMessageSearchDialog(true) },
        )

        // Managed Room settings/admin button
        if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS && state.activeManagedRoom != null) {
            HeaderIconButton(
                icon = TwilightIcons.Settings,
                contentDescription = stringResource(Res.string.managed_room_settings_title),
                active = state.showManagedRoomSettingsDialog,
                onClick = { store.setShowManagedRoomSettingsDialog(true) },
            )
        }

        // DM options menu (Profile, Refuse Incoming, Hide/Unhide)
        val activeDm = state.activeDmConversation
        if (state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES && activeDm != null) {
            var showDmMenu by remember { mutableStateOf(false) }
            Box {
                HeaderIconButton(
                    icon = TwilightIcons.MoreVert,
                    contentDescription = stringResource(Res.string.nav_dm_tab),
                    active = showDmMenu,
                    onClick = { showDmMenu = true },
                )
                DropdownMenu(
                    expanded = showDmMenu,
                    onDismissRequest = { showDmMenu = false },
                    containerColor = colors.elevatedBg,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.profile_view_action), color = colors.textPrimary) },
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
                                color = if (activeDm.refuseIncoming) colors.online else colors.danger,
                            )
                        },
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
                                color = colors.textSecondary,
                            )
                        },
                        onClick = {
                            showDmMenu = false
                            store.setDmHidden(activeDm.id, !activeDm.hidden)
                        },
                    )
                }
            }
        }

        // Members drawer toggle button
        if (state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES) {
            HeaderIconButton(
                icon = TwilightIcons.People,
                contentDescription = stringResource(Res.string.nav_members),
                active = membersPaneActive,
                badgeCount = state.onlineMembers.size.takeIf { it > 0 && !isCompact },
                onClick = onToggleMembers,
            )
        }
    }
}

@Composable
private fun ConnectionStatusPill(
    connectionState: RoomConnectionState,
    compact: Boolean,
) {
    val colors = LocalTwilightColors.current
    val (dotColor, label) = when (connectionState) {
        RoomConnectionState.CONNECTED -> colors.online to stringResource(Res.string.status_connected)
        RoomConnectionState.CONNECTING -> colors.idle to stringResource(Res.string.status_connecting)
        RoomConnectionState.RECONNECTING -> colors.idle to stringResource(Res.string.status_reconnecting)
        RoomConnectionState.ERROR -> colors.danger to stringResource(Res.string.status_error)
        RoomConnectionState.DISCONNECTED -> colors.textMuted to stringResource(Res.string.status_disconnected)
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(dotColor.copy(alpha = 0.14f))
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 4.dp),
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

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    contentDescription: String?,
    active: Boolean,
    tintOverride: Color? = null,
    badgeCount: Int? = null,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val tint = tintOverride ?: when {
        active -> colors.textPrimary
        isHovered -> colors.textPrimary
        else -> colors.textSecondary
    }
    val bg = when {
        active -> colors.selectedBg
        isHovered -> colors.hoverBg
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = if (badgeCount != null) 8.dp else 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp),
        )
        if (badgeCount != null) {
            Text(
                text = badgeCount.toString(),
                color = tint,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
