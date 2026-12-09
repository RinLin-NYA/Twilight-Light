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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.ui.chat.ChannelHeaderBar
import moe.asahinahotaru.twilight.light.ui.chat.ChatComposerBar
import moe.asahinahotaru.twilight.light.ui.chat.MessageTimeline
import moe.asahinahotaru.twilight.light.ui.components.TimelineScrollRegistry
import moe.asahinahotaru.twilight.light.ui.components.localizedVoiceNotice
import moe.asahinahotaru.twilight.light.ui.kit.horizontalResizeCursor
import moe.asahinahotaru.twilight.light.ui.members.MemberSidebar
import moe.asahinahotaru.twilight.light.ui.sidebar.AccountAndVoiceDock
import moe.asahinahotaru.twilight.light.ui.sidebar.ChannelSidebar
import moe.asahinahotaru.twilight.light.ui.sidebar.ServerRail
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_dismiss
import twilight_light.shared.generated.resources.dm_accept
import twilight_light.shared.generated.resources.dm_allow_incoming
import twilight_light.shared.generated.resources.dm_reaccept_action
import twilight_light.shared.generated.resources.dm_refused_banner
import twilight_light.shared.generated.resources.dm_reject
import twilight_light.shared.generated.resources.dm_rejected_banner
import twilight_light.shared.generated.resources.dm_request_pending_banner
import twilight_light.shared.generated.resources.managed_room_archived_banner

/**
 * Modern Discord-inspired desktop multi-pane shell:
 * unified `frameBg` backdrop hosting 16dp rounded independent Channel Sidebar, Chat Surface,
 * and Member Sidebar cards with draggable width resize handles (double-click to reset) and
 * a floating bottom Account + Voice dock.
 */
@Composable
fun DesktopBaseplate(
    state: TwilightUiState,
    store: TwilightAppStore,
    scrollRegistry: TimelineScrollRegistry,
    windowWidth: Dp,
) {
    val colors = LocalTwilightColors.current
    val density = LocalDensity.current
    val isWideForPersistentMembers = windowWidth >= 1080.dp

    val defaultSidebarWidth = 316.dp
    var sidebarWidth by remember { mutableStateOf(defaultSidebarWidth) }

    val defaultMemberWidth = 248.dp
    var memberWidth by remember { mutableStateOf(defaultMemberWidth) }
    var mediumMembersOverlayOpen by remember { mutableStateOf(false) }

    val canHaveMembers = state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES
    val showPersistentMembers = canHaveMembers && isWideForPersistentMembers && state.showMembersPane
    val showOverlayMembers = canHaveMembers && !isWideForPersistentMembers && mediumMembersOverlayOpen

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.frameBg)
            .safeDrawingPadding()
            .padding(top = 8.dp, bottom = 8.dp, end = 8.dp),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left Sidebar: ServerRail + ChannelSidebar above a dedicated independent bottom AccountAndVoiceDock region
            Column(
                modifier = Modifier
                    .width(sidebarWidth)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    ServerRail(
                        servers = state.servers,
                        activeServerId = state.activeServer.id,
                        isDmSelected = state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES,
                        dmUnreadCount = state.dmConversations.filterNot { it.hidden }.sumOf { it.unread },
                        bottomDockPadding = 8.dp,
                        onSelectDms = { store.selectWorkspaceSection(WorkspaceSection.DIRECT_MESSAGES) },
                        onSelectServer = store::selectServer,
                        onEditServer = store::openEditServerDialog,
                        onAddServer = store::openAddServerDialog,
                    )
                    ChannelSidebar(
                        state = state,
                        store = store,
                        bottomDockPadding = 12.dp,
                        onCloseMobileDrawer = null,
                        modifier = Modifier.weight(1f),
                    )
                }

                AccountAndVoiceDock(
                    state = state,
                    store = store,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Draggable sidebar resize handle (double-click to reset)
            PaneResizeHandle(
                onDeltaPx = { deltaPx ->
                    val deltaDp = with(density) { deltaPx.toDp() }
                    sidebarWidth = (sidebarWidth + deltaDp).coerceIn(248.dp, 440.dp)
                },
                onReset = { sidebarWidth = defaultSidebarWidth },
            )

            // Main 16dp rounded Chat Surface card
            ChatCardSurface(
                state = state,
                store = store,
                scrollRegistry = scrollRegistry,
                isCompact = false,
                isTouchPlatform = false,
                membersPaneActive = showPersistentMembers || showOverlayMembers,
                onOpenNavDrawer = null,
                onToggleMembers = {
                    if (isWideForPersistentMembers) {
                        store.toggleMembersPane()
                    } else {
                        mediumMembersOverlayOpen = !mediumMembersOverlayOpen
                    }
                },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )

            // Persistent resizable Member Sidebar on >= 1080dp
            AnimatedVisibility(
                visible = showPersistentMembers,
                enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut(),
            ) {
                Row(modifier = Modifier.fillMaxHeight()) {
                    PaneResizeHandle(
                        onDeltaPx = { deltaPx ->
                            val deltaDp = with(density) { deltaPx.toDp() }
                            memberWidth = (memberWidth - deltaDp).coerceIn(200.dp, 340.dp)
                        },
                        onReset = { memberWidth = defaultMemberWidth },
                    )
                    MemberSidebar(
                        onlineMembers = state.onlineMembers,
                        offlineMembers = state.offlineMembers,
                        memberListStyle = state.memberListStyle,
                        onMentionMember = { member ->
                            store.openProfileCard(member)
                        },
                        modifier = Modifier.width(memberWidth),
                    )
                }
            }
        }

        // Slide-out overlay Member Drawer on medium windows (600..1080dp)
        AnimatedVisibility(
            visible = showOverlayMembers,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { mediumMembersOverlayOpen = false },
            )
        }
        AnimatedVisibility(
            visible = showOverlayMembers,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            MemberSidebar(
                onlineMembers = state.onlineMembers,
                offlineMembers = state.offlineMembers,
                memberListStyle = state.memberListStyle,
                onMentionMember = { member ->
                    store.openProfileCard(member)
                    mediumMembersOverlayOpen = false
                },
                onCloseOverlay = { mediumMembersOverlayOpen = false },
                modifier = Modifier.width(268.dp).fillMaxHeight(),
            )
        }
    }
}

@Composable
internal fun ChatCardSurface(
    state: TwilightUiState,
    store: TwilightAppStore,
    scrollRegistry: TimelineScrollRegistry,
    isCompact: Boolean,
    isTouchPlatform: Boolean,
    membersPaneActive: Boolean,
    onOpenNavDrawer: (() -> Unit)?,
    onToggleMembers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current

    Surface(
        modifier = modifier,
        shape = if (isCompact) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp),
        color = colors.chatBg,
        tonalElevation = 0.dp,
        border = if (!isCompact && colors.isAmoled) {
            BorderStroke(1.dp, colors.divider.copy(alpha = 0.45f))
        } else {
            null
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ChannelHeaderBar(
                state = state,
                store = store,
                isCompact = isCompact,
                membersPaneActive = membersPaneActive,
                onOpenNavDrawer = onOpenNavDrawer,
                onToggleMembers = onToggleMembers,
            )
            HorizontalDivider(color = colors.divider.copy(alpha = 0.65f))

            // Voice error/status notice banner (only shown when there is an active notice)
            if (state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS) {
                state.voice.noticeCode?.let { code ->
                    val isWarning = code == "network_recovering" || code == "cleanup_pending"
                    val tint = if (isWarning) colors.idle else colors.danger
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tint.copy(alpha = 0.14f))
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = localizedVoiceNotice(code),
                            color = tint,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = store::dismissVoiceNotice) {
                            Text(stringResource(Res.string.action_dismiss))
                        }
                    }
                }
            }

            // General error/status banner
            state.statusBanner?.let { banner ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.danger.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 5.dp),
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

            // Archived Managed Room read-only banner
            if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS &&
                state.activeManagedRoom?.status == "archived"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.elevatedBg)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.managed_room_archived_banner),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // DM pending / rejected / refused banners
            val activeDm = state.activeDmConversation
            if (state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES && activeDm != null) {
                if (activeDm.state == "pending" && activeDm.initiator != state.activeSlot.accountKey) {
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
                } else if (activeDm.state == "rejected") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.elevatedBg)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.dm_rejected_banner),
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = { store.respondToDmRequest(activeDm.id, accept = true) }) {
                            Text(stringResource(Res.string.dm_reaccept_action))
                        }
                    }
                } else if (activeDm.refuseIncoming) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.danger.copy(alpha = 0.12f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.dm_refused_banner),
                            color = colors.danger,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = { store.setDmRefuseIncoming(activeDm.id, false) }) {
                            Text(stringResource(Res.string.dm_allow_incoming))
                        }
                    }
                }
            }

            val localDensity = LocalDensity.current
            var composerHeightPx by remember { mutableIntStateOf(0) }
            val composerOverlayDp = with(localDensity) { composerHeightPx.toDp() }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                MessageTimeline(
                    state = state,
                    store = store,
                    scrollRegistry = scrollRegistry,
                    isTouchPlatform = isTouchPlatform,
                    bottomOverlayPadding = composerOverlayDp,
                    modifier = Modifier.fillMaxSize(),
                )

                ChatComposerBar(
                    state = state,
                    store = store,
                    isTouchPlatform = isTouchPlatform,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { composerHeightPx = it.height },
                )
            }
        }
    }
}

@Composable
private fun PaneResizeHandle(
    onDeltaPx: (Float) -> Unit,
    onReset: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isDragging by remember { mutableStateOf(false) }
    val active = isHovered || isDragging

    val pillWidth by animateDpAsState(
        targetValue = if (isDragging) 5.dp else 4.dp,
        animationSpec = if (reduceMotion) snap() else tween(140),
    )
    val pillHeight by animateDpAsState(
        targetValue = when {
            isDragging -> 56.dp
            isHovered -> 44.dp
            else -> 28.dp
        },
        animationSpec = if (reduceMotion) snap() else tween(160),
    )
    val pillColor by animateColorAsState(
        targetValue = when {
            isDragging -> colors.accent
            isHovered -> colors.accent.copy(alpha = 0.78f)
            else -> colors.divider.copy(alpha = 0.45f)
        },
        animationSpec = if (reduceMotion) snap() else tween(160),
    )

    Box(
        modifier = Modifier
            .width(12.dp)
            .fillMaxHeight()
            .hoverable(interactionSource)
            .horizontalResizeCursor()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onReset() })
            }
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState(onDelta = onDeltaPx),
                onDragStarted = { isDragging = true },
                onDragStopped = { isDragging = false },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(if (active) pillWidth else 3.dp)
                .height(pillHeight)
                .clip(CircleShape)
                .background(pillColor),
        )
    }
}
