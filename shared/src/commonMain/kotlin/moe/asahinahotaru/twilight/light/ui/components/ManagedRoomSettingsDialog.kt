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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSummary
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_copy
import twilight_light.shared.generated.resources.action_save
import twilight_light.shared.generated.resources.managed_room_archive_action
import twilight_light.shared.generated.resources.managed_room_archive_confirm
import twilight_light.shared.generated.resources.managed_room_archive_desc
import twilight_light.shared.generated.resources.managed_room_archived_badge
import twilight_light.shared.generated.resources.managed_room_ban
import twilight_light.shared.generated.resources.managed_room_banned_section
import twilight_light.shared.generated.resources.managed_room_copy_link
import twilight_light.shared.generated.resources.managed_room_desc_label
import twilight_light.shared.generated.resources.managed_room_discover_listed
import twilight_light.shared.generated.resources.managed_room_discover_unlisted
import twilight_light.shared.generated.resources.managed_room_invite_create
import twilight_light.shared.generated.resources.managed_room_invite_created_hint
import twilight_light.shared.generated.resources.managed_room_invite_empty
import twilight_light.shared.generated.resources.managed_room_invite_join_button
import twilight_light.shared.generated.resources.managed_room_invite_join_hint
import twilight_light.shared.generated.resources.managed_room_invite_join_title
import twilight_light.shared.generated.resources.managed_room_invite_preview
import twilight_light.shared.generated.resources.managed_room_invite_revoke
import twilight_light.shared.generated.resources.managed_room_join_invite
import twilight_light.shared.generated.resources.managed_room_join_open
import twilight_light.shared.generated.resources.managed_room_kick
import twilight_light.shared.generated.resources.managed_room_leave
import twilight_light.shared.generated.resources.managed_room_name_label
import twilight_light.shared.generated.resources.managed_room_owner_badge
import twilight_light.shared.generated.resources.managed_room_settings_title
import twilight_light.shared.generated.resources.managed_room_tab_danger
import twilight_light.shared.generated.resources.managed_room_tab_invites
import twilight_light.shared.generated.resources.managed_room_tab_members
import twilight_light.shared.generated.resources.managed_room_tab_overview
import twilight_light.shared.generated.resources.managed_room_transfer
import twilight_light.shared.generated.resources.managed_room_unban
import twilight_light.shared.generated.resources.visibility_hidden
import twilight_light.shared.generated.resources.visibility_offline
import twilight_light.shared.generated.resources.visibility_online

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManagedRoomSettingsDialog(
    room: ManagedRoomSummary,
    state: TwilightUiState,
    store: TwilightAppStore,
    onDismiss: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val selfId = state.activeSlot.accountKey
    val isOwner = state.activeManagedRoomRole == "owner" || room.ownerId == selfId
    val isArchived = room.status == "archived"

    var selectedTab by remember(room.id) { mutableIntStateOf(0) }
    var name by remember(room.id, room.revision) { mutableStateOf(room.name) }
    var description by remember(room.id, room.revision) { mutableStateOf(room.description) }
    var discoverability by remember(room.id, room.revision) { mutableStateOf(room.discoverability) }
    var joinPolicy by remember(room.id, room.revision) { mutableStateOf(room.joinPolicy) }
    var visibilityPolicy by remember(room.id, room.revision) { mutableStateOf(room.visibilityPolicy) }
    var inviteExpirySec by remember { mutableStateOf(86400L) }
    var inviteMaxUses by remember { mutableIntStateOf(5) }
    var confirmArchive by remember { mutableStateOf(false) }
    var copiedBanner by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(min = 340.dp, max = 560.dp).fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.elevatedBg,
            border = BorderStroke(1.dp, colors.divider),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.managed_room_settings_title),
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            if (isArchived) {
                                Text(
                                    text = stringResource(Res.string.managed_room_archived_badge),
                                    color = colors.danger,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.danger.copy(alpha = 0.14f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = room.name,
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .handCursor()
                            .clickable(onClick = onDismiss)
                            .padding(4.dp),
                    )
                }

                // Tabs
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text(stringResource(Res.string.managed_room_tab_overview)) },
                    )
                    if (isOwner) {
                        FilterChip(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            label = {
                                Text("${stringResource(Res.string.managed_room_tab_invites)} (${state.managedRoomInvites.size})")
                            },
                        )
                    }
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = {
                            Text("${stringResource(Res.string.managed_room_tab_members)} (${state.managedRoomMembersList.size})")
                        },
                    )
                    if (isOwner && !isArchived) {
                        FilterChip(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            label = { Text(stringResource(Res.string.managed_room_tab_danger)) },
                        )
                    }
                }

                HorizontalDivider(color = colors.divider)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (selectedTab) {
                        0 -> {
                            // Room Overview & Settings
                            OutlinedTextField(
                                value = name,
                                onValueChange = { if (isOwner && !isArchived) name = it.take(60) },
                                label = { Text(stringResource(Res.string.managed_room_name_label)) },
                                readOnly = !isOwner || isArchived,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = description,
                                onValueChange = { if (isOwner && !isArchived) description = it.take(280) },
                                label = { Text(stringResource(Res.string.managed_room_desc_label)) },
                                readOnly = !isOwner || isArchived,
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = discoverability == "listed",
                                    enabled = isOwner && !isArchived,
                                    onClick = {
                                        discoverability = "listed"
                                        joinPolicy = "open"
                                    },
                                    label = { Text(stringResource(Res.string.managed_room_discover_listed)) },
                                )
                                FilterChip(
                                    selected = discoverability == "unlisted",
                                    enabled = isOwner && !isArchived,
                                    onClick = { discoverability = "unlisted" },
                                    label = { Text(stringResource(Res.string.managed_room_discover_unlisted)) },
                                )
                            }

                            if (discoverability == "unlisted") {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = joinPolicy == "open",
                                        enabled = isOwner && !isArchived,
                                        onClick = { joinPolicy = "open" },
                                        label = { Text(stringResource(Res.string.managed_room_join_open)) },
                                    )
                                    FilterChip(
                                        selected = joinPolicy == "invite",
                                        enabled = isOwner && !isArchived,
                                        onClick = { joinPolicy = "invite" },
                                        label = { Text(stringResource(Res.string.managed_room_join_invite)) },
                                    )
                                }
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "hidden" to stringResource(Res.string.visibility_hidden),
                                    "offline" to stringResource(Res.string.visibility_offline),
                                    "online" to stringResource(Res.string.visibility_online),
                                ).forEach { (policy, label) ->
                                    FilterChip(
                                        selected = visibilityPolicy == policy,
                                        enabled = isOwner && !isArchived,
                                        onClick = { visibilityPolicy = policy },
                                        label = { Text(label) },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        copyTextToPlatformClipboard("${state.activeServer.origin.trimEnd('/')}/?room=${room.id}")
                                        copiedBanner = true
                                    },
                                ) {
                                    Text(stringResource(Res.string.managed_room_copy_link))
                                }
                                if (copiedBanner) {
                                    Text(
                                        text = "✓",
                                        color = colors.online,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                if (!isOwner) {
                                    OutlinedButton(
                                        onClick = {
                                            store.leaveManagedRoom(room.id)
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                                    ) {
                                        Text(stringResource(Res.string.managed_room_leave))
                                    }
                                } else if (!isArchived) {
                                    Button(
                                        enabled = !state.managedRoomAdminBusy && name.isNotBlank(),
                                        onClick = {
                                            store.updateManagedRoomSettings(
                                                name = name,
                                                description = description,
                                                discoverability = discoverability,
                                                joinPolicy = joinPolicy,
                                                visibilityPolicy = visibilityPolicy,
                                            )
                                        },
                                    ) {
                                        Text(stringResource(Res.string.action_save))
                                    }
                                }
                            }
                        }

                        1 -> {
                            // Invites tab (owner only)
                            if (!isArchived) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    listOf(3600L to "1h", 86400L to "24h", 604800L to "7d").forEach { (sec, label) ->
                                        FilterChip(
                                            selected = inviteExpirySec == sec,
                                            onClick = { inviteExpirySec = sec },
                                            label = { Text(label) },
                                        )
                                    }
                                    listOf(1, 5, 20, 50).forEach { uses ->
                                        FilterChip(
                                            selected = inviteMaxUses == uses,
                                            onClick = { inviteMaxUses = uses },
                                            label = { Text("${uses}x") },
                                        )
                                    }
                                }
                                Button(
                                    enabled = !state.managedRoomAdminBusy,
                                    onClick = { store.createManagedRoomInvite(inviteExpirySec, inviteMaxUses) },
                                ) {
                                    Text(stringResource(Res.string.managed_room_invite_create))
                                }
                            }

                            state.managedRoomCreatedInviteUrl?.let { url ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.sidebarBg,
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.managed_room_invite_created_hint),
                                            color = colors.accent,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = url,
                                            color = colors.textPrimary,
                                            fontFamily = FontFamily.Monospace,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        OutlinedButton(
                                            onClick = { copyTextToPlatformClipboard(url) },
                                        ) {
                                            Text(stringResource(Res.string.action_copy))
                                        }
                                    }
                                }
                            }

                            if (state.managedRoomInvites.isEmpty()) {
                                Text(
                                    text = stringResource(Res.string.managed_room_invite_empty),
                                    color = colors.textMuted,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            } else {
                                for (invite in state.managedRoomInvites) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.sidebarBg)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = invite.id.take(12),
                                                color = colors.textPrimary,
                                                fontFamily = FontFamily.Monospace,
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                            Text(
                                                text = "${invite.uses}/${invite.maxUses}",
                                                color = colors.textMuted,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                        TextButton(
                                            enabled = !state.managedRoomAdminBusy,
                                            onClick = { store.revokeManagedRoomInvite(invite.id) },
                                        ) {
                                            Text(
                                                text = stringResource(Res.string.managed_room_invite_revoke),
                                                color = colors.danger,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            // Members & Bans
                            val activeMembers = state.managedRoomMembersList.filter { it.status != "banned" }
                            val bannedMembers = state.managedRoomMembersList.filter { it.status == "banned" }

                            for (member in activeMembers) {
                                val memberIsOwner = member.id == room.ownerId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.sidebarBg)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    UserAvatar(
                                        displayName = member.displayName.ifBlank { member.id },
                                        avatarUrl = member.avatarUrl,
                                        size = 28.dp,
                                        containerColor = colors.accentMuted,
                                        contentColor = colors.accent,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = member.displayName.ifBlank { member.id },
                                                color = colors.textPrimary,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (memberIsOwner) {
                                                Text(
                                                    text = stringResource(Res.string.managed_room_owner_badge),
                                                    color = colors.accent,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(colors.accentMuted)
                                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                        if (member.username.isNotBlank()) {
                                            Text(
                                                text = "@${member.username}",
                                                color = colors.textMuted,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                    if (isOwner && !memberIsOwner && !isArchived) {
                                        Text(
                                            text = stringResource(Res.string.managed_room_transfer),
                                            color = colors.accent,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.accentMuted)
                                                .handCursor()
                                                .clickable { store.transferManagedRoomOwnership(member.id) }
                                                .padding(horizontal = 7.dp, vertical = 4.dp),
                                        )
                                        Text(
                                            text = stringResource(Res.string.managed_room_kick),
                                            color = colors.textSecondary,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.elevatedBg)
                                                .handCursor()
                                                .clickable { store.moderateManagedRoomMember(member.id, "remove") }
                                                .padding(horizontal = 7.dp, vertical = 4.dp),
                                        )
                                        Text(
                                            text = stringResource(Res.string.managed_room_ban),
                                            color = colors.danger,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.danger.copy(alpha = 0.14f))
                                                .handCursor()
                                                .clickable { store.moderateManagedRoomMember(member.id, "ban") }
                                                .padding(horizontal = 7.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            if (isOwner && bannedMembers.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${stringResource(Res.string.managed_room_banned_section)} (${bannedMembers.size})",
                                    color = colors.danger,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                for (banned in bannedMembers) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.sidebarBg)
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = banned.displayName.ifBlank { banned.id },
                                            color = colors.textSecondary,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        TextButton(
                                            enabled = !state.managedRoomAdminBusy,
                                            onClick = { store.moderateManagedRoomMember(banned.id, "unban") },
                                        ) {
                                            Text(stringResource(Res.string.managed_room_unban))
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            // Danger Zone: Archive room
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.danger.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.45f)),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(Res.string.managed_room_archive_action),
                                        color = colors.danger,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = stringResource(Res.string.managed_room_archive_desc),
                                        color = colors.textSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    if (!confirmArchive) {
                                        OutlinedButton(
                                            onClick = { confirmArchive = true },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                                        ) {
                                            Text(stringResource(Res.string.managed_room_archive_action))
                                        }
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                enabled = !state.managedRoomAdminBusy,
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                                                onClick = store::archiveActiveManagedRoom,
                                            ) {
                                                Text(stringResource(Res.string.managed_room_archive_confirm))
                                            }
                                            TextButton(onClick = { confirmArchive = false }) {
                                                Text(stringResource(Res.string.action_cancel))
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
    }
}

@Composable
fun JoinByInviteDialog(
    state: TwilightUiState,
    store: TwilightAppStore,
    onDismiss: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    var rawInvite by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(min = 320.dp, max = 460.dp).fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.elevatedBg,
            border = BorderStroke(1.dp, colors.divider),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(Res.string.managed_room_invite_join_title),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedTextField(
                    value = rawInvite,
                    onValueChange = { rawInvite = it },
                    placeholder = { Text(stringResource(Res.string.managed_room_invite_join_hint)) },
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
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(Res.string.action_cancel))
                    }
                    OutlinedButton(
                        enabled = rawInvite.isNotBlank() && !state.invitePreviewBusy,
                        onClick = { store.previewManagedRoomInvite(rawInvite) },
                    ) {
                        Text(stringResource(Res.string.managed_room_invite_preview))
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Button(
                        enabled = rawInvite.isNotBlank() && !state.invitePreviewBusy,
                        onClick = { store.acceptManagedRoomInvite(rawInvite) },
                    ) {
                        Text(stringResource(Res.string.managed_room_invite_join_button))
                    }
                }
            }
        }
    }
}
