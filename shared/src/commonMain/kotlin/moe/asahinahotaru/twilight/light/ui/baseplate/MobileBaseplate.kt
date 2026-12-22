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

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.ui.components.TimelineScrollRegistry
import moe.asahinahotaru.twilight.light.ui.members.MemberSidebar
import moe.asahinahotaru.twilight.light.ui.sidebar.AccountAndVoiceDock
import moe.asahinahotaru.twilight.light.ui.sidebar.ChannelSidebar
import moe.asahinahotaru.twilight.light.ui.sidebar.ServerRail
import moe.asahinahotaru.twilight.light.ui.theme.PlatformBackHandler
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Three-panel horizontal gesture shell for compact / mobile viewports:
 * - Swipe right (or tap menu icon) -> Left ServerRail + ChannelSidebar + floating Account/Voice dock
 * - Center -> Active Chat surface
 * - Swipe left (or tap members icon) -> Right MemberSidebar
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MobileBaseplate(
    state: TwilightUiState,
    store: TwilightAppStore,
    scrollRegistry: TimelineScrollRegistry,
    isTouchPlatform: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val canOpenMembers = state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.surfaceContainer),
    ) {
        val leftWidthDp = (maxWidth * 0.84f).coerceIn(280.dp, 360.dp)
        val rightWidthDp = (maxWidth * 0.78f).coerceIn(240.dp, 320.dp)
        val leftWidthPx = with(density) { leftWidthDp.toPx() }
        val rightWidthPx = with(density) { rightWidthDp.toPx() }

        // 0f = center chat, +leftWidthPx = left nav open, -rightWidthPx = right members open
        val offsetX = remember { Animatable(0f) }

        fun openLeft() {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            scope.launch { offsetX.animateTo(leftWidthPx, motionSpec) }
        }

        fun openRight() {
            if (!canOpenMembers) return
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            scope.launch { offsetX.animateTo(-rightWidthPx, motionSpec) }
        }

        fun closeToCenter() {
            scope.launch { offsetX.animateTo(0f, motionSpec) }
        }

        // Ensure side drawers are closed cleanly whenever Settings opens so returning from
        // Settings lands directly on the chat canvas instead of a stuck open drawer.
        LaunchedEffect(state.showSettingsDialog) {
            if (state.showSettingsDialog && abs(offsetX.value) > 1f) {
                offsetX.snapTo(0f)
            }
        }

        val currentOffset = offsetX.value
        val scrimAlpha = when {
            currentOffset > 0f -> (currentOffset / leftWidthPx).coerceIn(0f, 1f) * 0.45f
            currentOffset < 0f -> (-currentOffset / rightWidthPx).coerceIn(0f, 1f) * 0.45f
            else -> 0f
        }

        PlatformBackHandler(
            enabled = !state.showSettingsDialog && abs(currentOffset) > 10f,
            onBack = ::closeToCenter,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(canOpenMembers, leftWidthPx, rightWidthPx) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount ->
                            val minX = if (canOpenMembers) -rightWidthPx else 0f
                            val next = (offsetX.value + dragAmount).coerceIn(minX, leftWidthPx)
                            scope.launch { offsetX.snapTo(next) }
                        },
                        onDragEnd = {
                            val v = offsetX.value
                            val target = when {
                                v > leftWidthPx * 0.35f -> leftWidthPx
                                canOpenMembers && v < -rightWidthPx * 0.35f -> -rightWidthPx
                                else -> 0f
                            }
                            scope.launch { offsetX.animateTo(target, motionSpec) }
                        },
                        onDragCancel = {
                            scope.launch { offsetX.animateTo(0f, motionSpec) }
                        },
                    )
                },
        ) {
            // Left Drawer Pane: Unified MD3E surfaceContainer rail + status bar backdrop,
            // with inverted lighter surfaceContainerLow rounded card for ChannelSidebar below status bar
            if (currentOffset > 1f) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(leftWidthDp)
                        .fillMaxHeight()
                        .background(colorScheme.surfaceContainer),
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
                            onEditServer = { server ->
                                closeToCenter()
                                store.openEditServerDialog(server)
                            },
                            onAddServer = {
                                closeToCenter()
                                store.openAddServerDialog()
                            },
                            isEdgeToEdgeDrawer = true,
                        )
                        ChannelSidebar(
                            state = state,
                            store = store,
                            bottomDockPadding = 12.dp,
                            onCloseMobileDrawer = ::closeToCenter,
                            modifier = Modifier
                                .weight(1f)
                                .statusBarsPadding()
                                .padding(top = 6.dp, end = 8.dp),
                        )
                    }
                    AccountAndVoiceDock(
                        state = state,
                        store = store,
                        onBeforeOpenSettings = ::closeToCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 8.dp),
                    )
                }
            }

            // Right Members Pane: Unified surfaceContainer backdrop with rounded surfaceContainerLow card below status bar
            if (canOpenMembers && currentOffset < -1f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(rightWidthDp)
                        .fillMaxHeight()
                        .background(colorScheme.surfaceContainer),
                ) {
                    MemberSidebar(
                        onlineMembers = state.onlineMembers,
                        offlineMembers = state.offlineMembers,
                        memberListStyle = state.memberListStyle,
                        onMentionMember = { member ->
                            store.openProfileCard(member)
                            closeToCenter()
                        },
                        onCloseOverlay = ::closeToCenter,
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }

            // Center Chat Panel (slides horizontally with gesture)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(currentOffset.roundToInt(), 0) },
            ) {
                ChatCardSurface(
                    state = state,
                    store = store,
                    scrollRegistry = scrollRegistry,
                    isCompact = true,
                    isTouchPlatform = isTouchPlatform,
                    membersPaneActive = currentOffset < -10f,
                    onOpenNavDrawer = {
                        if (currentOffset > 10f) closeToCenter() else openLeft()
                    },
                    onToggleMembers = {
                        if (currentOffset < -10f) closeToCenter() else openRight()
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Dimmed scrim over center chat while a side panel is open; tap to snap back
                if (abs(currentOffset) > 4f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colorScheme.scrim.copy(alpha = scrimAlpha))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = ::closeToCenter,
                            ),
                    )
                }
            }
        }
    }
}
