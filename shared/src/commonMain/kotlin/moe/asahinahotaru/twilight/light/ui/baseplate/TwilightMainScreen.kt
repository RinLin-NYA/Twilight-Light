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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.core.platform.ProvideAppLocale
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.ui.components.AccountSwitcherDialog
import moe.asahinahotaru.twilight.light.ui.components.CreateManagedRoomDialog
import moe.asahinahotaru.twilight.light.ui.components.FullscreenImagePreviewDialog
import moe.asahinahotaru.twilight.light.ui.components.InboxDialog
import moe.asahinahotaru.twilight.light.ui.components.JoinRoomDialog
import moe.asahinahotaru.twilight.light.ui.components.ManagedRoomSettingsDialog
import moe.asahinahotaru.twilight.light.ui.components.MessageSearchDialog
import moe.asahinahotaru.twilight.light.ui.components.QuickSwitcherDialog
import moe.asahinahotaru.twilight.light.ui.components.QuickSwitcherKind
import moe.asahinahotaru.twilight.light.ui.components.ReactionDetailsDialog
import moe.asahinahotaru.twilight.light.ui.components.ReactionPickerDialog
import moe.asahinahotaru.twilight.light.ui.components.RecallConfirmDialog
import moe.asahinahotaru.twilight.light.ui.components.RevisionHistoryDialog
import moe.asahinahotaru.twilight.light.ui.components.RoleplaySelectorDialog
import moe.asahinahotaru.twilight.light.ui.components.ServerProfileDialog
import moe.asahinahotaru.twilight.light.ui.components.TimelineScrollRegistry
import moe.asahinahotaru.twilight.light.ui.components.UserProfileDialog
import moe.asahinahotaru.twilight.light.ui.components.VisibilityConsentDialog
import moe.asahinahotaru.twilight.light.ui.kit.LocalUseExpandedLayout
import moe.asahinahotaru.twilight.light.ui.kit.ProvideUiDensity
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSnackbarHost
import moe.asahinahotaru.twilight.light.ui.settings.SettingsScreen
import moe.asahinahotaru.twilight.light.ui.theme.TwilightTheme
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_open
import twilight_light.shared.generated.resources.drop_files_overlay_subtitle
import twilight_light.shared.generated.resources.drop_files_overlay_title

/**
 * Root adaptive application shell hoisting per-channel timeline scroll state above
 * locale, density, and desktop/mobile layout transitions so reading position is never lost.
 */
@Composable
fun TwilightMainScreen(
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
    isDragOverFiles: Boolean = false,
    topWindowBar: (@Composable () -> Unit)? = null,
) {
    LaunchedEffect(store) {
        store.start()
    }
    val state by store.state.collectAsState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(state.showSettingsDialog) {
        if (state.showSettingsDialog) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }
    val scrollRegistry = remember { TimelineScrollRegistry() }
    val snackbarHostState = remember { SnackbarHostState() }
    val baseDensity = LocalDensity.current
    val effectiveDensity = remember(baseDensity, state.uiScaleOverride, state.fontScale, platformInfo.isMobile) {
        val override = state.uiScaleOverride
        val targetDensity = if (override != null) {
            if (platformInfo.isMobile) baseDensity.density * override else override
        } else {
            baseDensity.density
        }
        val targetFontScale = (baseDensity.fontScale * state.fontScale).coerceIn(0.65f, 2.2f)
        Density(density = targetDensity, fontScale = targetFontScale)
    }

    ProvideAppLocale(language = state.appLanguage) {
        CompositionLocalProvider(LocalDensity provides effectiveDensity) {
            TwilightTheme(
                preset = state.themePreset,
                themeMode = state.themeMode,
                paletteStyle = state.themePaletteStyle,
                customSeedArgb = state.customSeedColorArgb,
                amoledPureBlack = state.amoledPureBlack,
                reduceMotion = state.reduceMotion,
            ) {
                ProvideUiDensity(isTouchPlatform = platformInfo.isMobile) {
                    val colorScheme = MaterialTheme.colorScheme
                    val openActionLabel = stringResource(Res.string.action_open)

                    // Route transient incoming alert notifications through Material 3 SnackbarHost
                    val activeAlert = state.activeAlertToast
                    LaunchedEffect(activeAlert?.id) {
                        if (activeAlert != null) {
                            val result = snackbarHostState.showSnackbar(
                                message = "${activeAlert.senderName}: ${activeAlert.preview}",
                                actionLabel = openActionLabel,
                                withDismissAction = true,
                                duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                store.openInboxAlert(activeAlert)
                            }
                            store.dismissAlertToast()
                        }
                    }

                    // Route transient status/error feedback through Material 3 SnackbarHost
                    val activeStatusBanner = state.statusBanner
                    LaunchedEffect(activeStatusBanner) {
                        if (!activeStatusBanner.isNullOrBlank()) {
                            snackbarHostState.showSnackbar(
                                message = activeStatusBanner,
                                withDismissAction = true,
                                duration = SnackbarDuration.Short,
                            )
                            store.dismissBanner()
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colorScheme.surfaceContainer)
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when {
                                    keyEvent.key == Key.K && (keyEvent.isCtrlPressed || keyEvent.isMetaPressed) -> {
                                        store.toggleQuickSwitcher()
                                        true
                                    }
                                    keyEvent.key == Key.F && (keyEvent.isCtrlPressed || keyEvent.isMetaPressed) -> {
                                        store.setShowMessageSearchDialog(!state.showMessageSearchDialog)
                                        true
                                    }
                                    keyEvent.key == Key.Escape && state.showMessageSearchDialog -> {
                                        store.setShowMessageSearchDialog(false)
                                        true
                                    }
                                    keyEvent.key == Key.Escape && state.showSettingsDialog -> {
                                        store.setShowSettingsDialog(false)
                                        true
                                    }
                                    else -> false
                                }
                            },
                    ) {
                        if (topWindowBar != null) {
                            topWindowBar()
                        }
                        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxSize()) {
                            val useDesktopLayout = if (platformInfo.isMobile) {
                                maxWidth >= 840.dp
                            } else {
                                maxWidth >= 600.dp
                            }

                            CompositionLocalProvider(LocalUseExpandedLayout provides useDesktopLayout) {
                                if (useDesktopLayout) {
                                    DesktopBaseplate(
                                        state = state,
                                        store = store,
                                        scrollRegistry = scrollRegistry,
                                        windowWidth = maxWidth,
                                    )
                                } else {
                                    MobileBaseplate(
                                        state = state,
                                        store = store,
                                        scrollRegistry = scrollRegistry,
                                        isTouchPlatform = platformInfo.isMobile,
                                    )
                                }

                            // Full-screen MD3E Settings overlay
                            TwilightAnimatedVisibility(
                                visible = state.showSettingsDialog,
                                fast = false,
                            ) {
                                SettingsScreen(
                                    state = state,
                                    store = store,
                                    platformInfo = platformInfo,
                                    onClose = { store.setShowSettingsDialog(false) },
                                )
                            }

                            // Desktop file drag-and-drop overlay
                            TwilightAnimatedVisibility(
                                visible = isDragOverFiles,
                                fast = true,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colorScheme.scrim.copy(alpha = 0.65f))
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.large,
                                        color = colorScheme.surfaceContainerHigh,
                                        contentColor = colorScheme.onSurface,
                                        border = BorderStroke(2.dp, colorScheme.primary),
                                        shadowElevation = 12.dp,
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = stringResource(Res.string.drop_files_overlay_title),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colorScheme.onSurface,
                                            )
                                            Text(
                                                text = stringResource(Res.string.drop_files_overlay_subtitle),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            // Secondary modals & SearchBars
                            if (state.showQuickSwitcher) {
                                QuickSwitcherDialog(
                                    state = state,
                                    onDismiss = { store.setShowQuickSwitcher(false) },
                                    onSelect = { item ->
                                        store.setShowQuickSwitcher(false)
                                        when (item.kind) {
                                            QuickSwitcherKind.SERVER -> store.selectServer(item.id)
                                            QuickSwitcherKind.PUBLIC_ROOM -> store.selectRoom(item.id)
                                            QuickSwitcherKind.MANAGED_ROOM -> {
                                                store.selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS)
                                                store.selectManagedRoom(item.id)
                                            }
                                            QuickSwitcherKind.DIRECT_MESSAGE -> {
                                                store.selectWorkspaceSection(WorkspaceSection.DIRECT_MESSAGES)
                                                store.selectDmConversation(item.id)
                                            }
                                            QuickSwitcherKind.FRIEND -> {
                                                store.selectWorkspaceSection(WorkspaceSection.DIRECT_MESSAGES)
                                                store.openDmWithPeer(item.id)
                                            }
                                        }
                                    },
                                )
                            }
                            if (state.showRoleplayDialog) {
                                RoleplaySelectorDialog(
                                    serverProfile = state.activeServer,
                                    selfDisplayName = state.activeDisplayName,
                                    selfAvatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                                    customRoles = state.roleplayCustomRoles,
                                    activeRole = state.roleplayActiveRole,
                                    onSelectRole = store::selectRoleplayRole,
                                    onAddCustomRole = store::addRoleplayCustomRole,
                                    onRemoveCustomRole = store::removeRoleplayCustomRole,
                                    onDismiss = { store.setShowRoleplayDialog(false) },
                                )
                            }
                            if (state.showServerDialog) {
                                ServerProfileDialog(
                                    existingServer = state.editingServerProfile,
                                    testBusy = state.serverTestBusy,
                                    testResult = state.serverTestResult,
                                    onTestConnection = store::testServerConnectivity,
                                    onSave = store::saveServerProfile,
                                    onDelete = store::deleteServer,
                                    onDismiss = store::dismissServerDialog,
                                )
                            }
                            if (state.showJoinRoomDialog) {
                                JoinRoomDialog(
                                    initialTab = state.joinRoomInitialTab,
                                    state = state,
                                    store = store,
                                    onDismiss = { store.setShowJoinRoomDialog(false) },
                                    onJoinPublicRoom = { roomId -> store.selectRoom(roomId) },
                                    onCreatePrivateRoom = store::createRandomPrivateRoom,
                                )
                            }
                            if (state.showCreateManagedRoomDialog) {
                                CreateManagedRoomDialog(
                                    onDismiss = { store.setShowCreateManagedRoomDialog(false) },
                                    onCreate = { name, desc, discoverability, joinPolicy, visibilityPolicy ->
                                        store.createManagedRoom(name, desc, discoverability, joinPolicy, visibilityPolicy)
                                    },
                                )
                            }
                            if (state.showAccountSwitcherDialog) {
                                AccountSwitcherDialog(
                                    serverName = state.activeServer.name,
                                    activeSlot = state.activeSlot,
                                    accounts = state.accountsForServer,
                                    guestNickname = state.guestNickname,
                                    authBusy = state.authBusy,
                                    onSwitchAccount = store::switchAccount,
                                    onSaveGuestNickname = store::updateGuestNickname,
                                    onSignInSekaiPass = store::signInWithSekaiPass,
                                    onSignOutAccount = store::signOutAccount,
                                    onDismiss = { store.setShowAccountSwitcherDialog(false) },
                                )
                            }
                            state.visibilityConsent?.let { requirement ->
                                VisibilityConsentDialog(
                                    requirement = requirement,
                                    onConfirmVisibility = store::confirmManagedVisibility,
                                    onLeaveRoom = { store.selectWorkspaceSection(WorkspaceSection.PUBLIC_ROOMS) },
                                )
                            }
                            state.previewImageUrl?.let { url ->
                                FullscreenImagePreviewDialog(
                                    imageUrl = url,
                                    saveBusy = state.imageSaveBusy,
                                    onSaveOriginal = store::saveOriginalImage,
                                    onDismiss = { store.setPreviewImageUrl(null) },
                                )
                            }
                            state.revisionHistoryTarget?.let { target ->
                                RevisionHistoryDialog(
                                    target = target,
                                    versions = state.revisionHistoryVersions,
                                    loading = state.revisionHistoryLoading,
                                    error = state.revisionHistoryError,
                                    onDismiss = store::dismissRevisionHistory,
                                )
                            }
                            state.recallConfirmMessage?.let { target ->
                                RecallConfirmDialog(
                                    message = target,
                                    busy = state.recallBusy,
                                    onConfirm = store::confirmRecallMessage,
                                    onDismiss = store::dismissRecallDialog,
                                )
                            }
                            state.reactionPickerTarget?.let { target ->
                                val selfId = state.currentUser?.id ?: state.activeSlot.accountKey.takeIf { state.isAuthenticated }
                                ReactionPickerDialog(
                                    target = target,
                                    recentEmojis = state.recentReactionEmojis,
                                    emojiCatalog = state.emojiCatalog,
                                    currentUserId = selfId,
                                    onSelectEmoji = { emoji -> store.toggleReaction(target, emoji) },
                                    onDismiss = store::dismissReactionPicker,
                                )
                            }
                            state.reactionDetailsTarget?.let { target ->
                                ReactionDetailsDialog(
                                    target = target,
                                    initialEmoji = state.reactionDetailsInitialEmoji,
                                    emojiCatalog = state.emojiCatalog,
                                    state = state,
                                    onDismiss = store::dismissReactionDetails,
                                )
                            }
                            if (state.showManagedRoomSettingsDialog) {
                                state.activeManagedRoom?.let { managedRoom ->
                                    ManagedRoomSettingsDialog(
                                        room = managedRoom,
                                        state = state,
                                        store = store,
                                        onDismiss = { store.setShowManagedRoomSettingsDialog(false) },
                                    )
                                }
                            }
                            state.activeProfileCard?.let { card ->
                                UserProfileDialog(
                                    card = card,
                                    state = state,
                                    store = store,
                                    onDismiss = store::dismissProfileCard,
                                )
                            }
                            if (state.showMessageSearchDialog) {
                                MessageSearchDialog(
                                    messages = state.messages,
                                    onlineMembers = state.onlineMembers,
                                    offlineMembers = state.offlineMembers,
                                    onJumpToMessage = store::requestJumpToMessage,
                                    onDismiss = { store.setShowMessageSearchDialog(false) },
                                )
                            }
                            if (state.showInboxDialog) {
                                InboxDialog(
                                    items = state.inboxAlerts,
                                    onSelectAlert = store::openInboxAlert,
                                    onMarkAllRead = store::markAllInboxRead,
                                    onClearAll = store::clearInboxAlerts,
                                    onDismiss = { store.setShowInboxDialog(false) },
                                )
                            }

                            // Unified Material 3 SnackbarHost for transient alerts & status errors
                            TwilightSnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                            }
                        }
                    }
                }
            }
        }
    }
}
