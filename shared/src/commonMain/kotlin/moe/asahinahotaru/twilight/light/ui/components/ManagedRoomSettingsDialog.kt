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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomMemberRecord
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSummary
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.LocalUiDensity
import moe.asahinahotaru.twilight.light.ui.kit.TwilightBannerTone
import moe.asahinahotaru.twilight.light.ui.kit.TwilightButtonDefaults
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightInlineBanner
import moe.asahinahotaru.twilight.light.ui.kit.TwilightLoadingIndicator
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListGroup
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStaticSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import moe.asahinahotaru.twilight.light.ui.theme.settingsCanvasColor
import moe.asahinahotaru.twilight.light.ui.theme.settingsCardColor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_copy
import twilight_light.shared.generated.resources.action_save
import twilight_light.shared.generated.resources.managed_room_actions_section
import twilight_light.shared.generated.resources.managed_room_archive_action
import twilight_light.shared.generated.resources.managed_room_archive_confirm
import twilight_light.shared.generated.resources.managed_room_archive_desc
import twilight_light.shared.generated.resources.managed_room_archived_badge
import twilight_light.shared.generated.resources.managed_room_ban
import twilight_light.shared.generated.resources.managed_room_banned_section
import twilight_light.shared.generated.resources.managed_room_copy_link
import twilight_light.shared.generated.resources.managed_room_default_visibility_section
import twilight_light.shared.generated.resources.managed_room_desc_label
import twilight_light.shared.generated.resources.managed_room_discover_listed
import twilight_light.shared.generated.resources.managed_room_discover_unlisted
import twilight_light.shared.generated.resources.managed_room_discoverability_section
import twilight_light.shared.generated.resources.managed_room_info_section
import twilight_light.shared.generated.resources.managed_room_invite_create
import twilight_light.shared.generated.resources.managed_room_invite_created_hint
import twilight_light.shared.generated.resources.managed_room_invite_empty
import twilight_light.shared.generated.resources.managed_room_invite_expiry_section
import twilight_light.shared.generated.resources.managed_room_invite_max_uses_section
import twilight_light.shared.generated.resources.managed_room_invite_revoke
import twilight_light.shared.generated.resources.managed_room_join_invite
import twilight_light.shared.generated.resources.managed_room_join_open
import twilight_light.shared.generated.resources.managed_room_join_policy_section
import twilight_light.shared.generated.resources.managed_room_kick
import twilight_light.shared.generated.resources.managed_room_leave
import twilight_light.shared.generated.resources.managed_room_member_actions
import twilight_light.shared.generated.resources.managed_room_name_label
import twilight_light.shared.generated.resources.managed_room_owner_badge
import twilight_light.shared.generated.resources.managed_room_privacy_section
import twilight_light.shared.generated.resources.managed_room_readonly_hint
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

/**
 * Official Material Design 3 Expressive managed room management modal:
 * - Mobile: Full-Screen Dialog (`TopAppBar` with Close + Save action, sticky M3 `PrimaryScrollableTabRow`,
 *   grouped Expressive cards, and Connected `ToggleButton` groups).
 * - Desktop: Spacious 640dp M3E modal dialog with sticky native `PrimaryTabRow` and bottom action bar.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ManagedRoomSettingsDialog(
    room: ManagedRoomSummary,
    state: TwilightUiState,
    store: TwilightAppStore,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val isTouch = LocalUiDensity.current.isTouch
    val cardColor = if (isTouch) settingsCardColor() else colorScheme.surfaceContainerLow
    val tabContainerColor = if (isTouch) settingsCanvasColor() else colorScheme.surfaceContainerHigh

    val selfId = state.activeSlot.accountKey
    val isOwner = state.activeManagedRoomRole == "owner" || room.ownerId == selfId
    val isArchived = room.status == "archived"
    val canEdit = isOwner && !isArchived

    LaunchedEffect(room.id) {
        store.refreshManagedRoomAdminData()
    }

    val fallbackMembers = remember(state.onlineMembers, state.offlineMembers) {
        (state.onlineMembers + state.offlineMembers)
            .distinctBy { it.id.ifBlank { it.displayName } }
            .map { member ->
                ManagedRoomMemberRecord(
                    id = member.id,
                    displayName = member.displayName,
                    username = member.username,
                    avatarUrl = member.avatarUrl,
                    authenticated = member.authenticated,
                    status = "active",
                )
            }
    }
    val activeMembers = remember(state.managedRoomMembersList, fallbackMembers) {
        val loaded = state.managedRoomMembersList.filter { it.status != "banned" }
        if (loaded.isNotEmpty()) loaded else fallbackMembers
    }
    val bannedMembers = remember(state.managedRoomMembersList) {
        state.managedRoomMembersList.filter { it.status == "banned" }
    }

    val visibleTabs = buildList {
        add(ManagedRoomTab.OVERVIEW to stringResource(Res.string.managed_room_tab_overview))
        if (isOwner) {
            add(ManagedRoomTab.INVITES to "${stringResource(Res.string.managed_room_tab_invites)} (${state.managedRoomInvites.size})")
        }
        add(ManagedRoomTab.MEMBERS to "${stringResource(Res.string.managed_room_tab_members)} (${activeMembers.size})")
        if (isOwner && !isArchived) {
            add(ManagedRoomTab.DANGER to stringResource(Res.string.managed_room_tab_danger))
        }
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { visibleTabs.size })
    val scope = rememberCoroutineScope()
    val pagerScrollSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        snapAnimationSpec = pagerScrollSpec,
        snapPositionalThreshold = 0.35f,
    )
    val activeTab = visibleTabs.getOrNull(pagerState.currentPage)?.first ?: ManagedRoomTab.OVERVIEW

    var name by remember(room.id, room.revision) { mutableStateOf(room.name) }
    var description by remember(room.id, room.revision) { mutableStateOf(room.description) }
    var discoverability by remember(room.id, room.revision) { mutableStateOf(room.discoverability) }
    var joinPolicy by remember(room.id, room.revision) { mutableStateOf(room.joinPolicy) }
    var visibilityPolicy by remember(room.id, room.revision) { mutableStateOf(room.visibilityPolicy) }
    var inviteExpirySec by remember { mutableStateOf(86400L) }
    var inviteMaxUses by remember { mutableIntStateOf(5) }
    var confirmArchive by remember { mutableStateOf(false) }
    var copiedBanner by remember { mutableStateOf(false) }

    val isDirty = name.trim() != room.name ||
        description.trim() != room.description ||
        discoverability != room.discoverability ||
        joinPolicy != room.joinPolicy ||
        visibilityPolicy != room.visibilityPolicy

    val saveEnabled = !state.managedRoomAdminBusy && name.trim().isNotBlank() && isDirty
    fun performSave() {
        store.updateManagedRoomSettings(
            name = name.trim(),
            description = description.trim(),
            discoverability = discoverability,
            joinPolicy = joinPolicy,
            visibilityPolicy = visibilityPolicy,
        )
    }

    TwilightFullScreenDialog(
        title = stringResource(Res.string.managed_room_settings_title),
        subtitle = room.name,
        headerIcon = TwilightIcons.Settings,
        onDismiss = onDismiss,
        desktopMaxWidth = 640.dp,
        desktopMaxBodyHeight = 520.dp,
        scrollableBody = false,
        topBarActions = {
            if (isArchived) {
                TwilightStatusBadge(
                    text = stringResource(Res.string.managed_room_archived_badge),
                    containerColor = colorScheme.errorContainer,
                    contentColor = colorScheme.onErrorContainer,
                )
            }
            if (isTouch && activeTab == ManagedRoomTab.OVERVIEW && canEdit) {
                FilledTonalButton(
                    enabled = saveEnabled,
                    onClick = ::performSave,
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.action_save))
                }
            }
        },
        stickyHeader = {
            TwilightPrimaryTabBar(
                tabs = visibleTabs.map { it.second },
                selectedIndex = pagerState.currentPage,
                pagerState = pagerState,
                onSelect = { targetIndex ->
                    scope.launch {
                        pagerState.animateScrollToPage(
                            page = targetIndex,
                            animationSpec = pagerScrollSpec,
                        )
                    }
                },
                containerColor = tabContainerColor,
            )
        },
        desktopFooter = {
            if (activeTab == ManagedRoomTab.OVERVIEW && !isOwner) {
                TextButton(
                    onClick = {
                        store.leaveManagedRoom(room.id)
                        onDismiss()
                    },
                    colors = TwilightButtonDefaults.destructiveTextColors(),
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.managed_room_leave))
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.handCursor(),
            ) {
                Text(stringResource(Res.string.action_close))
            }
            if (activeTab == ManagedRoomTab.OVERVIEW && canEdit) {
                Button(
                    enabled = saveEnabled,
                    onClick = ::performSave,
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.action_save))
                }
            }
        },
    ) {
        val pageHorizontalPad = if (isTouch) 16.dp else 24.dp
        val pageVerticalPad = if (isTouch) 14.dp else 16.dp
        HorizontalPager(
            state = pagerState,
            flingBehavior = pagerFlingBehavior,
            overscrollEffect = null,
            beyondViewportPageCount = 1,
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { pageIndex ->
            val pageTab = visibleTabs.getOrNull(pageIndex)?.first ?: ManagedRoomTab.OVERVIEW
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = pageHorizontalPad, vertical = pageVerticalPad),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (pageTab) {
            ManagedRoomTab.OVERVIEW -> {
                if (!isOwner && !isArchived) {
                    TwilightInlineBanner(
                        message = stringResource(Res.string.managed_room_readonly_hint),
                        icon = TwilightIcons.Info,
                        tone = TwilightBannerTone.INFO,
                    )
                }

                // Section 1: Room Details card
                ManagedSettingsSectionHeader(stringResource(Res.string.managed_room_info_section))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = cardColor,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { if (canEdit) name = it.take(60) },
                            label = { Text(stringResource(Res.string.managed_room_name_label)) },
                            readOnly = !canEdit,
                            shape = MaterialTheme.shapes.small,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { if (canEdit) description = it.take(280) },
                            label = { Text(stringResource(Res.string.managed_room_desc_label)) },
                            readOnly = !canEdit,
                            shape = MaterialTheme.shapes.small,
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Section 2: Visibility & Access card with MD3E Connected ButtonGroups
                ManagedSettingsSectionHeader(stringResource(Res.string.managed_room_privacy_section))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = cardColor,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(Res.string.managed_room_discoverability_section),
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            TwilightConnectedButtonGroup(
                                options = listOf(
                                    "listed" to stringResource(Res.string.managed_room_discover_listed),
                                    "unlisted" to stringResource(Res.string.managed_room_discover_unlisted),
                                ),
                                selected = discoverability,
                                enabled = canEdit,
                                onSelect = { value ->
                                    discoverability = value
                                    if (value == "listed") joinPolicy = "open"
                                },
                            )
                        }

                        if (discoverability == "unlisted") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(Res.string.managed_room_join_policy_section),
                                    color = colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                TwilightConnectedButtonGroup(
                                    options = listOf(
                                        "open" to stringResource(Res.string.managed_room_join_open),
                                        "invite" to stringResource(Res.string.managed_room_join_invite),
                                    ),
                                    selected = joinPolicy,
                                    enabled = canEdit,
                                    onSelect = { joinPolicy = it },
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(Res.string.managed_room_default_visibility_section),
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            TwilightConnectedButtonGroup(
                                options = listOf(
                                    "hidden" to stringResource(Res.string.visibility_hidden),
                                    "offline" to stringResource(Res.string.visibility_offline),
                                    "online" to stringResource(Res.string.visibility_online),
                                ),
                                selected = visibilityPolicy,
                                enabled = canEdit,
                                onSelect = { visibilityPolicy = it },
                            )
                        }
                    }
                }

                // Section 3: Room Actions segmented group
                ManagedSettingsSectionHeader(stringResource(Res.string.managed_room_actions_section))
                val actionCount = if (!isOwner && isTouch) 2 else 1
                TwilightSegmentedListGroup {
                    TwilightSegmentedListItem(
                        index = 0,
                        count = actionCount,
                        containerColor = cardColor,
                        onClick = {
                            copyTextToPlatformClipboard("${state.activeServer.origin.trimEnd('/')}/?room=${room.id}")
                            copiedBanner = true
                        },
                        leadingContent = {
                            Icon(
                                imageVector = if (copiedBanner) TwilightIcons.Check else TwilightIcons.ContentCopy,
                                contentDescription = null,
                                tint = if (copiedBanner) extended.online else colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        headlineContent = {
                            Text(
                                text = stringResource(Res.string.managed_room_copy_link),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                        },
                    )
                    if (!isOwner && isTouch) {
                        TwilightSegmentedListItem(
                            index = 1,
                            count = actionCount,
                            containerColor = cardColor,
                            contentColor = colorScheme.error,
                            onClick = {
                                store.leaveManagedRoom(room.id)
                                onDismiss()
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = TwilightIcons.Logout,
                                    contentDescription = null,
                                    tint = colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            headlineContent = {
                                Text(
                                    text = stringResource(Res.string.managed_room_leave),
                                    color = colorScheme.error,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                            },
                        )
                    }
                }
            }

            ManagedRoomTab.INVITES -> {
                if (!isArchived) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = cardColor,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(Res.string.managed_room_invite_expiry_section),
                                    color = colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                TwilightConnectedButtonGroup(
                                    options = listOf(3600L to "1h", 86400L to "24h", 604800L to "7d"),
                                    selected = inviteExpirySec,
                                    onSelect = { inviteExpirySec = it },
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(Res.string.managed_room_invite_max_uses_section),
                                    color = colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                TwilightConnectedButtonGroup(
                                    options = listOf(1 to "1x", 5 to "5x", 20 to "20x", 50 to "50x"),
                                    selected = inviteMaxUses,
                                    onSelect = { inviteMaxUses = it },
                                )
                            }
                            Button(
                                enabled = !state.managedRoomAdminBusy,
                                onClick = { store.createManagedRoomInvite(inviteExpirySec, inviteMaxUses) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .handCursor(),
                            ) {
                                Text(stringResource(Res.string.managed_room_invite_create))
                            }
                        }
                    }
                }

                state.managedRoomCreatedInviteUrl?.let { url ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = colorScheme.primaryContainer.copy(alpha = 0.55f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.managed_room_invite_created_hint),
                                color = colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.labelLarge,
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
                            FilledTonalButton(
                                onClick = { copyTextToPlatformClipboard(url) },
                                modifier = Modifier.handCursor(),
                            ) {
                                Icon(
                                    imageVector = TwilightIcons.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(Res.string.action_copy))
                            }
                        }
                    }
                }

                if (state.managedRoomInvites.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = cardColor,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(Res.string.managed_room_invite_empty),
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                } else {
                    TwilightSegmentedListGroup {
                        state.managedRoomInvites.forEachIndexed { idx, invite ->
                            TwilightStaticSegmentedListItem(
                                index = idx,
                                count = state.managedRoomInvites.size,
                                containerColor = cardColor,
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
                                        modifier = Modifier.handCursor(),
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
                if (state.managedRoomAdminBusy && activeMembers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        TwilightLoadingIndicator(size = 24.dp)
                    }
                } else {
                    TwilightSegmentedListGroup {
                        activeMembers.forEachIndexed { idx, member ->
                            val memberIsOwner = member.id == room.ownerId
                            TwilightStaticSegmentedListItem(
                                index = idx,
                                count = activeMembers.size,
                                containerColor = cardColor,
                                leadingContent = {
                                    UserAvatar(
                                        displayName = member.displayName.ifBlank { member.id },
                                        avatarUrl = member.avatarUrl,
                                        size = 36.dp,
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
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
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
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else {
                                    null
                                },
                                trailingContent = if (isOwner && !memberIsOwner && !isArchived) {
                                    {
                                        var showMemberActions by remember(member.id) { mutableStateOf(false) }
                                        Box {
                                            TwilightIconButton(
                                                onClick = { showMemberActions = true },
                                                icon = TwilightIcons.MoreVert,
                                                contentDescription = stringResource(Res.string.managed_room_member_actions),
                                                compact = true,
                                            )
                                            DropdownMenu(
                                                expanded = showMemberActions,
                                                onDismissRequest = { showMemberActions = false },
                                                shape = MaterialTheme.shapes.medium,
                                                containerColor = colorScheme.surfaceContainerHigh,
                                            ) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = stringResource(Res.string.managed_room_transfer),
                                                            color = colorScheme.primary,
                                                            fontWeight = FontWeight.Medium,
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = TwilightIcons.SwapHoriz,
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
                                                        showMemberActions = false
                                                        store.transferManagedRoomOwnership(member.id)
                                                    },
                                                )
                                                HorizontalDivider(color = colorScheme.outlineVariant)
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = stringResource(Res.string.managed_room_kick),
                                                            color = colorScheme.onSurface,
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = TwilightIcons.Logout,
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
                                                        showMemberActions = false
                                                        store.moderateManagedRoomMember(member.id, "remove")
                                                    },
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = stringResource(Res.string.managed_room_ban),
                                                            color = colorScheme.error,
                                                            fontWeight = FontWeight.Medium,
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = TwilightIcons.ErrorOutline,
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
                                                        showMemberActions = false
                                                        store.moderateManagedRoomMember(member.id, "ban")
                                                    },
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }

                if (isOwner && bannedMembers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${stringResource(Res.string.managed_room_banned_section)} (${bannedMembers.size})",
                        color = colorScheme.error,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    TwilightSegmentedListGroup {
                        bannedMembers.forEachIndexed { idx, banned ->
                            TwilightStaticSegmentedListItem(
                                index = idx,
                                count = bannedMembers.size,
                                containerColor = cardColor,
                                headlineContent = {
                                    Text(
                                        text = banned.displayName.ifBlank { banned.id },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingContent = {
                                    TextButton(
                                        enabled = !state.managedRoomAdminBusy,
                                        onClick = { store.moderateManagedRoomMember(banned.id, "unban") },
                                        modifier = Modifier.handCursor(),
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
                    shape = MaterialTheme.shapes.large,
                    color = colorScheme.errorContainer.copy(alpha = 0.5f),
                    contentColor = colorScheme.onErrorContainer,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = TwilightIcons.ErrorOutline,
                                contentDescription = null,
                                tint = colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(Res.string.managed_room_archive_action),
                                color = colorScheme.error,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = stringResource(Res.string.managed_room_archive_desc),
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (!confirmArchive) {
                            OutlinedButton(
                                onClick = { confirmArchive = true },
                                colors = TwilightButtonDefaults.destructiveOutlinedColors(),
                                border = TwilightButtonDefaults.destructiveBorder(),
                                modifier = Modifier.handCursor(),
                            ) {
                                Text(stringResource(Res.string.managed_room_archive_action))
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !state.managedRoomAdminBusy,
                                    colors = TwilightButtonDefaults.destructiveColors(),
                                    onClick = store::archiveActiveManagedRoom,
                                    modifier = Modifier.handCursor(),
                                ) {
                                    Text(stringResource(Res.string.managed_room_archive_confirm))
                                }
                                TextButton(
                                    onClick = { confirmArchive = false },
                                    modifier = Modifier.handCursor(),
                                ) {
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

@Composable
private fun ManagedSettingsSectionHeader(title: String) {
    Text(
        text = title,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}
