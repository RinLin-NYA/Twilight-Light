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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSummary
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightButtonDefaults
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListGroup
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStaticSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_cancel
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

private enum class ManagedRoomTab {
    OVERVIEW,
    INVITES,
    MEMBERS,
    DANGER,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManagedRoomSettingsDialog(
    room: ManagedRoomSummary,
    state: TwilightUiState,
    store: TwilightAppStore,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val selfId = state.activeSlot.accountKey
    val isOwner = state.activeManagedRoomRole == "owner" || room.ownerId == selfId
    val isArchived = room.status == "archived"

    val visibleTabs = buildList {
        add(ManagedRoomTab.OVERVIEW to stringResource(Res.string.managed_room_tab_overview))
        if (isOwner) {
            add(ManagedRoomTab.INVITES to "${stringResource(Res.string.managed_room_tab_invites)} (${state.managedRoomInvites.size})")
        }
        add(ManagedRoomTab.MEMBERS to "${stringResource(Res.string.managed_room_tab_members)} (${state.managedRoomMembersList.size})")
        if (isOwner && !isArchived) {
            add(ManagedRoomTab.DANGER to stringResource(Res.string.managed_room_tab_danger))
        }
    }

    var selectedTabIndex by remember(room.id) { mutableIntStateOf(0) }
    val activeTab = visibleTabs.getOrNull(selectedTabIndex)?.first ?: ManagedRoomTab.OVERVIEW

    var name by remember(room.id, room.revision) { mutableStateOf(room.name) }
    var description by remember(room.id, room.revision) { mutableStateOf(room.description) }
    var discoverability by remember(room.id, room.revision) { mutableStateOf(room.discoverability) }
    var joinPolicy by remember(room.id, room.revision) { mutableStateOf(room.joinPolicy) }
    var visibilityPolicy by remember(room.id, room.revision) { mutableStateOf(room.visibilityPolicy) }
    var inviteExpirySec by remember { mutableStateOf(86400L) }
    var inviteMaxUses by remember { mutableIntStateOf(5) }
    var confirmArchive by remember { mutableStateOf(false) }
    var copiedBanner by remember { mutableStateOf(false) }

    TwilightModalDialog(
        title = stringResource(Res.string.managed_room_settings_title),
        subtitle = room.name,
        headerIcon = TwilightIcons.Settings,
        onDismiss = onDismiss,
        maxWidth = 560.dp,
        maxBodyHeight = 460.dp,
        headerActions = if (isArchived) {
            {
                TwilightStatusBadge(
                    text = stringResource(Res.string.managed_room_archived_badge),
                    containerColor = colorScheme.errorContainer,
                    contentColor = colorScheme.onErrorContainer,
                )
            }
        } else {
            null
        },
        footer = if (activeTab == ManagedRoomTab.OVERVIEW) {
            {
                OutlinedButton(
                    onClick = {
                        copyTextToPlatformClipboard("${state.activeServer.origin.trimEnd('/')}/?room=${room.id}")
                        copiedBanner = true
                    },
                ) {
                    if (copiedBanner) {
                        Icon(
                            imageVector = TwilightIcons.Check,
                            contentDescription = null,
                            tint = extended.online,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                    }
                    Text(stringResource(Res.string.managed_room_copy_link))
                }
                Spacer(modifier = Modifier.weight(1f))
                if (!isOwner) {
                    OutlinedButton(
                        onClick = {
                            store.leaveManagedRoom(room.id)
                            onDismiss()
                        },
                        colors = TwilightButtonDefaults.destructiveOutlinedColors(),
                        border = TwilightButtonDefaults.destructiveBorder(),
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
        } else {
            null
        },
    ) {
        ModalTabBar(
            tabs = visibleTabs.map { it.second },
            selectedIndex = selectedTabIndex.coerceIn(0, (visibleTabs.size - 1).coerceAtLeast(0)),
            onSelect = { selectedTabIndex = it },
        )

        when (activeTab) {
            ManagedRoomTab.OVERVIEW -> {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (isOwner && !isArchived) name = it.take(60) },
                    label = { Text(stringResource(Res.string.managed_room_name_label)) },
                    readOnly = !isOwner || isArchived,
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (isOwner && !isArchived) description = it.take(280) },
                    label = { Text(stringResource(Res.string.managed_room_desc_label)) },
                    readOnly = !isOwner || isArchived,
                    shape = MaterialTheme.shapes.small,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )

                val discoverOptions = listOf(
                    "listed" to stringResource(Res.string.managed_room_discover_listed),
                    "unlisted" to stringResource(Res.string.managed_room_discover_unlisted),
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    discoverOptions.forEachIndexed { idx, (value, label) ->
                        SegmentedButton(
                            selected = discoverability == value,
                            enabled = isOwner && !isArchived,
                            onClick = {
                                discoverability = value
                                if (value == "listed") joinPolicy = "open"
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = discoverOptions.size),
                            modifier = Modifier.handCursor(),
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }

                if (discoverability == "unlisted") {
                    val joinOptions = listOf(
                        "open" to stringResource(Res.string.managed_room_join_open),
                        "invite" to stringResource(Res.string.managed_room_join_invite),
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        joinOptions.forEachIndexed { idx, (value, label) ->
                            SegmentedButton(
                                selected = joinPolicy == value,
                                enabled = isOwner && !isArchived,
                                onClick = { joinPolicy = value },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = joinOptions.size),
                                modifier = Modifier.handCursor(),
                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }

                val visibilityOptions = listOf(
                    "hidden" to stringResource(Res.string.visibility_hidden),
                    "offline" to stringResource(Res.string.visibility_offline),
                    "online" to stringResource(Res.string.visibility_online),
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    visibilityOptions.forEachIndexed { idx, (policy, label) ->
                        SegmentedButton(
                            selected = visibilityPolicy == policy,
                            enabled = isOwner && !isArchived,
                            onClick = { visibilityPolicy = policy },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = visibilityOptions.size),
                            modifier = Modifier.handCursor(),
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }

            ManagedRoomTab.INVITES -> {
                if (!isArchived) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(3600L to "1h", 86400L to "24h", 604800L to "7d").forEach { (sec, label) ->
                            val selected = inviteExpirySec == sec
                            FilterChip(
                                selected = selected,
                                onClick = { inviteExpirySec = sec },
                                shape = CircleShape,
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = TwilightIcons.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = { Text(label) },
                                modifier = Modifier.handCursor(),
                            )
                        }
                        listOf(1, 5, 20, 50).forEach { uses ->
                            val selected = inviteMaxUses == uses
                            FilterChip(
                                selected = selected,
                                onClick = { inviteMaxUses = uses },
                                shape = CircleShape,
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = TwilightIcons.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = { Text("${uses}x") },
                                modifier = Modifier.handCursor(),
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
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = colorScheme.primaryContainer.copy(alpha = 0.45f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.managed_room_invite_created_hint),
                                color = colorScheme.primary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = url,
                                color = colorScheme.onSurface,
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
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    TwilightSegmentedListGroup {
                        state.managedRoomInvites.forEachIndexed { idx, invite ->
                            TwilightStaticSegmentedListItem(
                                index = idx,
                                count = state.managedRoomInvites.size,
                                containerColor = colorScheme.surfaceContainer,
                                headlineContent = {
                                    Text(
                                        text = invite.id.take(12),
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = "${invite.uses}/${invite.maxUses}",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                trailingContent = {
                                    TextButton(
                                        enabled = !state.managedRoomAdminBusy,
                                        colors = TwilightButtonDefaults.destructiveTextColors(),
                                        onClick = { store.revokeManagedRoomInvite(invite.id) },
                                    ) {
                                        Text(stringResource(Res.string.managed_room_invite_revoke))
                                    }
                                },
                            )
                        }
                    }
                }
            }

            ManagedRoomTab.MEMBERS -> {
                val activeMembers = state.managedRoomMembersList.filter { it.status != "banned" }
                val bannedMembers = state.managedRoomMembersList.filter { it.status == "banned" }

                TwilightSegmentedListGroup {
                    activeMembers.forEachIndexed { idx, member ->
                        val memberIsOwner = member.id == room.ownerId
                        TwilightStaticSegmentedListItem(
                            index = idx,
                            count = activeMembers.size,
                            containerColor = colorScheme.surfaceContainer,
                            leadingContent = {
                                UserAvatar(
                                    displayName = member.displayName.ifBlank { member.id },
                                    avatarUrl = member.avatarUrl,
                                    size = 30.dp,
                                    containerColor = colorScheme.primaryContainer,
                                    contentColor = colorScheme.onPrimaryContainer,
                                )
                            },
                            headlineContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = member.displayName.ifBlank { member.id },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (memberIsOwner) {
                                        TwilightStatusBadge(
                                            text = stringResource(Res.string.managed_room_owner_badge),
                                        )
                                    }
                                }
                            },
                            supportingContent = if (member.username.isNotBlank()) {
                                {
                                    Text(
                                        text = "@${member.username}",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            } else {
                                null
                            },
                            trailingContent = if (isOwner && !memberIsOwner && !isArchived) {
                                {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TwilightCompactActionChip(
                                            label = stringResource(Res.string.managed_room_transfer),
                                            selected = true,
                                            onClick = { store.transferManagedRoomOwnership(member.id) },
                                        )
                                        TwilightCompactActionChip(
                                            label = stringResource(Res.string.managed_room_kick),
                                            onClick = { store.moderateManagedRoomMember(member.id, "remove") },
                                        )
                                        TwilightCompactActionChip(
                                            label = stringResource(Res.string.managed_room_ban),
                                            destructive = true,
                                            onClick = { store.moderateManagedRoomMember(member.id, "ban") },
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                }

                if (isOwner && bannedMembers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${stringResource(Res.string.managed_room_banned_section)} (${bannedMembers.size})",
                        color = colorScheme.error,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TwilightSegmentedListGroup {
                        bannedMembers.forEachIndexed { idx, banned ->
                            TwilightStaticSegmentedListItem(
                                index = idx,
                                count = bannedMembers.size,
                                containerColor = colorScheme.surfaceContainer,
                                headlineContent = {
                                    Text(
                                        text = banned.displayName.ifBlank { banned.id },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingContent = {
                                    TextButton(
                                        enabled = !state.managedRoomAdminBusy,
                                        onClick = { store.moderateManagedRoomMember(banned.id, "unban") },
                                    ) {
                                        Text(stringResource(Res.string.managed_room_unban))
                                    }
                                },
                            )
                        }
                    }
                }
            }

            ManagedRoomTab.DANGER -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = colorScheme.errorContainer.copy(alpha = 0.45f),
                    contentColor = colorScheme.onErrorContainer,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.managed_room_archive_action),
                            color = colorScheme.error,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(Res.string.managed_room_archive_desc),
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (!confirmArchive) {
                            OutlinedButton(
                                onClick = { confirmArchive = true },
                                colors = TwilightButtonDefaults.destructiveOutlinedColors(),
                                border = TwilightButtonDefaults.destructiveBorder(),
                            ) {
                                Text(stringResource(Res.string.managed_room_archive_action))
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !state.managedRoomAdminBusy,
                                    colors = TwilightButtonDefaults.destructiveColors(),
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
