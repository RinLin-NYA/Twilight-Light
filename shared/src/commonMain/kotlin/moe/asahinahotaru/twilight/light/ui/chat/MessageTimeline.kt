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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.alerts.ChatDisplayPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.DoubleTapMessageAction
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageFoldPolicy
import moe.asahinahotaru.twilight.light.protocol.alerts.TimestampFormatMode
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionKind
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageIdentityBadge
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageIdentityResolver
import moe.asahinahotaru.twilight.light.renderer.compose.RichMessageView
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.ui.components.JumpToLatestButton
import moe.asahinahotaru.twilight.light.ui.components.NakoStreamingCard
import moe.asahinahotaru.twilight.light.ui.components.TimelineScrollAction
import moe.asahinahotaru.twilight.light.ui.components.TimelineScrollEngine
import moe.asahinahotaru.twilight.light.ui.components.TimelineScrollRegistry
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.components.isViewportAtBottom
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_copy_text
import twilight_light.shared.generated.resources.action_mention
import twilight_light.shared.generated.resources.chat_action_copy_message_id
import twilight_light.shared.generated.resources.chat_action_view_profile
import twilight_light.shared.generated.resources.chat_empty_timeline
import twilight_light.shared.generated.resources.chat_load_older
import twilight_light.shared.generated.resources.chat_loading_older
import twilight_light.shared.generated.resources.chat_reply
import twilight_light.shared.generated.resources.chat_resume_reading_pill
import twilight_light.shared.generated.resources.dm_select_hint
import twilight_light.shared.generated.resources.managed_select_hint
import twilight_light.shared.generated.resources.message_fold_collapse
import twilight_light.shared.generated.resources.message_fold_expand
import twilight_light.shared.generated.resources.nako_ai_badge
import twilight_light.shared.generated.resources.nako_forwarded_by
import twilight_light.shared.generated.resources.roleplay_badge
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

private const val MESSAGE_GROUP_WINDOW_MS = 7L * 60L * 1000L

/**
 * Determines whether [current] should visually fold into [prior] (hiding duplicate avatar/header)
 * following Discord's 7-minute consecutive-author grouping rule while respecting Nightcord
 * roleplay and AI forwarded identities.
 */
fun shouldGroupMessages(
    prior: CachedMessageModel?,
    current: CachedMessageModel,
    serverProfile: ServerProfile,
): Boolean {
    if (prior == null) return false
    if (current.content.contains("<\$SEKAI:Reply:")) return false
    val delta = current.createdAtMs - prior.createdAtMs
    if (delta < 0L || delta > MESSAGE_GROUP_WINDOW_MS) return false

    val sameAccount = if (!prior.senderId.isNullOrBlank() && !current.senderId.isNullOrBlank()) {
        prior.senderId == current.senderId
    } else {
        prior.senderName == current.senderName
    }
    if (!sameAccount) return false

    val priorIdentity = MessageIdentityResolver.resolve(prior, serverProfile)
    val currentIdentity = MessageIdentityResolver.resolve(current, serverProfile)
    return priorIdentity.displayAuthor == currentIdentity.displayAuthor &&
        priorIdentity.badge == currentIdentity.badge &&
        priorIdentity.displayAvatarUrl == currentIdentity.displayAvatarUrl
}

@Composable
fun MessageTimeline(
    state: TwilightUiState,
    store: TwilightAppStore,
    scrollRegistry: TimelineScrollRegistry,
    isTouchPlatform: Boolean,
    bottomOverlayPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val coroutineScope = rememberCoroutineScope()
    val messagesByTs = remember(state.messages) { state.messages.associateBy { it.createdAtMs } }
    val messagesBySeq = remember(state.messages) {
        buildMap<Long, CachedMessageModel> {
            for (msg in state.messages) {
                if (msg.channelKind == "MANAGED_ROOM" || msg.channelKind == "DM") {
                    val seq = msg.messageId.substringAfterLast('_').toLongOrNull()
                    if (seq != null && seq > 0L) put(seq, msg)
                }
            }
        }
    }

    val channelKey = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> "pub:${state.activeRoomId}"
        WorkspaceSection.MANAGED_ROOMS -> "mgd:${state.activeManagedRoomId}"
        WorkspaceSection.DIRECT_MESSAGES -> "dm:${state.activeDmId}"
    }
    val channelScopeKey = "${state.activeServer.id}:${state.activeSlot.accountKey}:$channelKey"

    val hasActiveChannel = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> true
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoomId != null
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmId != null
    }

    val activeStreaming = state.nakoStreaming?.takeIf { s ->
        state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS &&
            s.targetChannelKind == AccountCacheRepository.CHANNEL_ROOM &&
            s.targetChannelId == state.activeRoomId
    }

    val hasTimelineItems = state.messages.isNotEmpty() || activeStreaming != null
    val totalListItems = if (!hasTimelineItems) {
        0
    } else {
        (if (state.hasMoreHistory) 1 else 0) +
            state.messages.size +
            (if (activeStreaming != null) 1 else 0) +
            1 // trailing bottom anchor spacer
    }

    val scrollEntry = remember(scrollRegistry, channelScopeKey) {
        scrollRegistry.getOrCreate(channelScopeKey, totalListItems)
    }
    val listState = scrollEntry.listState
    val currentUserId = state.currentUser?.id ?: state.activeSlot.accountKey.takeIf { state.isAuthenticated }
    val currentDisplayName = state.activeDisplayName

    LaunchedEffect(channelScopeKey, listState) {
        snapshotFlow {
            Triple(
                listState.isViewportAtBottom(),
                listState.layoutInfo.totalItemsCount,
                listState.isScrollInProgress,
            )
        }
            .distinctUntilChanged()
            .collect { (atBottom, layoutCount, scrolling) ->
                store.setTimelineAtBottom(atBottom)
                scrollEntry.snapshot = TimelineScrollEngine.onViewportPositionChanged(
                    previous = scrollEntry.snapshot,
                    isAtBottom = atBottom,
                    layoutItemCount = layoutCount,
                    isUserScrolling = scrolling,
                )
            }
    }

    LaunchedEffect(
        channelScopeKey,
        state.messages.size,
        state.messages.lastOrNull()?.messageId,
        state.messages.lastOrNull()?.deliveryState,
        activeStreaming?.content?.length,
        totalListItems,
    ) {
        val update = TimelineScrollEngine.onMessagesUpdated(
            previous = scrollEntry.snapshot,
            messages = state.messages,
            totalListItems = totalListItems,
            isUserScrolling = listState.isScrollInProgress,
            currentUserId = currentUserId,
            currentDisplayName = currentDisplayName,
            hasActiveStreaming = activeStreaming != null,
        )
        scrollEntry.snapshot = update.snapshot
        if (update.action == TimelineScrollAction.JUMP_TO_BOTTOM && totalListItems > 0) {
            listState.scrollToItem((totalListItems - 1).coerceAtLeast(0))
        }
    }

    // Auto-load older history seamlessly when scrolling near the top
    val autoLoadEnabled = state.chatDisplayPreferences.autoLoadHistoryOnTop
    LaunchedEffect(channelScopeKey, listState, autoLoadEnabled) {
        if (!autoLoadEnabled) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { firstVisible ->
                val current = store.state.value
                if (firstVisible <= 2 &&
                    current.hasMoreHistory &&
                    !current.loadingOlderHistory &&
                    current.messages.isNotEmpty()
                ) {
                    store.loadOlderHistory()
                }
            }
    }

    // Preserve exact reading viewport when older messages prepend at the top
    var prevFirstMessageId by remember(channelScopeKey) { mutableStateOf<String?>(null) }
    var prevMessageCount by remember(channelScopeKey) { mutableIntStateOf(0) }
    LaunchedEffect(channelScopeKey, state.messages.firstOrNull()?.messageId, state.messages.size) {
        val previousFirst = prevFirstMessageId
        val currentFirst = state.messages.firstOrNull()?.messageId
        val currentCount = state.messages.size
        if (previousFirst != null && currentFirst != null && previousFirst != currentFirst && currentCount > prevMessageCount) {
            val shiftedIndex = state.messages.indexOfFirst { it.messageId == previousFirst }
            if (shiftedIndex > 0) {
                val headerOffset = if (state.hasMoreHistory) 1 else 0
                val currentOffset = listState.firstVisibleItemScrollOffset
                listState.scrollToItem(
                    index = (shiftedIndex + headerOffset).coerceAtLeast(0),
                    scrollOffset = currentOffset,
                )
            }
        }
        prevFirstMessageId = currentFirst
        prevMessageCount = currentCount
    }

    // Debounced persistence of reading position anchor for cross-restart resume
    val rememberReading = state.chatDisplayPreferences.rememberReadingPosition
    LaunchedEffect(channelScopeKey, listState, rememberReading) {
        if (!rememberReading) return@LaunchedEffect
        snapshotFlow {
            val headerOffset = if (store.state.value.hasMoreHistory) 1 else 0
            val visible = listState.layoutInfo.visibleItemsInfo
            val msgs = store.state.value.messages
            val lastMsgIndex = visible
                .map { it.index - headerOffset }
                .filter { it in msgs.indices }
                .maxOrNull()
            lastMsgIndex?.let { msgs[it].messageId to msgs[it].createdAtMs }
        }
            .distinctUntilChanged()
            .collectLatest { anchor ->
                if (anchor != null) {
                    delay(650L)
                    store.saveCurrentReadingAnchor(anchor.first, anchor.second)
                }
            }
    }

    var highlightedMessageId by remember(channelScopeKey) { mutableStateOf<String?>(null) }
    LaunchedEffect(state.jumpToMessageId, state.messages.size, state.hasMoreHistory) {
        val targetId = state.jumpToMessageId ?: return@LaunchedEffect
        val idx = state.messages.indexOfFirst { it.messageId == targetId }
        store.clearJumpToMessage()
        if (idx >= 0) {
            val headerOffset = if (state.hasMoreHistory) 1 else 0
            listState.scrollToItem((idx + headerOffset).coerceAtLeast(0))
            highlightedMessageId = targetId
            delay(1800L)
            if (highlightedMessageId == targetId) {
                highlightedMessageId = null
            }
        }
    }

    if (!hasActiveChannel) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS) {
                    stringResource(Res.string.managed_select_hint)
                } else {
                    stringResource(Res.string.dm_select_hint)
                },
                color = colors.textMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }

    if (!hasTimelineItems) {
        Box(
            modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(Res.string.chat_empty_timeline),
                color = colors.textMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }

    val resumeAnchor = state.savedReadingAnchor?.takeIf { anchor ->
        rememberReading &&
            state.messages.size > 4 &&
            state.messages.indexOfFirst { it.messageId == anchor.anchorMessageId }.let { idx ->
                idx >= 0 && idx < state.messages.lastIndex - 2
            }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = if (resumeAnchor != null) 48.dp else 12.dp,
                bottom = 12.dp + bottomOverlayPadding,
            ),
        ) {
            if (state.hasMoreHistory) {
                item(key = "load-older-history") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.elevatedBg,
                            border = BorderStroke(1.dp, colors.divider.copy(alpha = 0.5f)),
                        ) {
                            TextButton(
                                onClick = store::loadOlderHistory,
                                enabled = !state.loadingOlderHistory,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (state.loadingOlderHistory) {
                                        stringResource(Res.string.chat_loading_older)
                                    } else {
                                        stringResource(Res.string.chat_load_older)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }

            itemsIndexed(
                items = state.messages,
                key = { _, msg -> msg.messageId },
            ) { index, message ->
                val prior = if (index > 0) state.messages[index - 1] else null
                val grouped = remember(prior?.messageId, message.messageId, state.activeServer.id) {
                    shouldGroupMessages(prior, message, state.activeServer)
                }
                DiscordMessageRow(
                    message = message,
                    isGrouped = grouped,
                    density = state.messageDensity,
                    displayPrefs = state.chatDisplayPreferences,
                    serverProfile = state.activeServer,
                    currentUserId = currentUserId,
                    currentDisplayName = currentDisplayName,
                    isTouchPlatform = isTouchPlatform,
                    developerMode = state.developerMode,
                    lookupReply = { ts -> messagesByTs[ts] },
                    lookupReplyBySeq = { seq -> messagesBySeq[seq] },
                    isHighlighted = message.messageId == highlightedMessageId,
                    onJumpToReply = { targetId -> store.requestJumpToMessage(targetId) },
                    onReply = { store.setReplyTarget(message) },
                    onCopyText = { copyTextToPlatformClipboard(message.content) },
                    onMentionUser = { uid, display ->
                        store.insertMentionIntoDraft(
                            MentionCandidate(
                                kind = MentionKind.USER,
                                id = uid,
                                displayName = display,
                            ),
                        )
                    },
                    onOpenProfile = { msg ->
                        val known = state.presence.onlineMembers.firstOrNull {
                            (!msg.senderId.isNullOrBlank() && it.id == msg.senderId) || it.displayName == msg.senderName
                        } ?: state.presence.offlineMembers.firstOrNull {
                            !msg.senderId.isNullOrBlank() && it.id == msg.senderId
                        } ?: ChatUserProfile(
                            id = msg.senderId.orEmpty(),
                            displayName = msg.senderName,
                            authenticated = !msg.senderId.isNullOrBlank(),
                            avatarUrl = msg.senderAvatarUrl,
                        )
                        store.openProfileCard(known)
                    },
                    onRetryFailed = { store.retryFailedMessage(message) },
                    onImageClick = store::setPreviewImageUrl,
                )
            }

            if (activeStreaming != null) {
                item(key = "nako-streaming-preview") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        NakoStreamingCard(
                            streaming = activeStreaming,
                            serverProfile = state.activeServer,
                            onStop = store::cancelNakoStreaming,
                            onOpenImage = store::setPreviewImageUrl,
                        )
                    }
                }
            }

            item(key = "timeline-bottom-anchor") {
                Spacer(modifier = Modifier.height(1.dp))
            }
        }

        // Floating top MD3E "Jump to last read" pill when returning to a channel with saved anchor
        AnimatedVisibility(
            visible = resumeAnchor != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp),
        ) {
            resumeAnchor?.let { anchor ->
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.chat_resume_reading_pill),
                            color = colors.onPrimaryContainer,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .handCursor()
                                .clickable {
                                    store.requestJumpToMessage(anchor.anchorMessageId)
                                    store.dismissReadingAnchorBanner()
                                },
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.onPrimaryContainer.copy(alpha = 0.14f))
                                .handCursor()
                                .clickable(onClick = store::dismissReadingAnchorBanner),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = TwilightIcons.Close,
                                contentDescription = stringResource(Res.string.action_close),
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }

        val unreadNewCount = scrollEntry.snapshot.unreadNewCount
        val showJumpToLatest = unreadNewCount > 0 || !scrollEntry.snapshot.wasAtBottom
        JumpToLatestButton(
            visible = showJumpToLatest,
            unreadNewCount = unreadNewCount,
            onClick = {
                scrollEntry.snapshot = TimelineScrollEngine.onManualJumpToLatest(
                    previous = scrollEntry.snapshot,
                    totalListItems = totalListItems,
                )
                coroutineScope.launch {
                    if (totalListItems > 0) {
                        listState.scrollToItem((totalListItems - 1).coerceAtLeast(0))
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp + bottomOverlayPadding),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun DiscordMessageRow(
    message: CachedMessageModel,
    isGrouped: Boolean,
    density: MessageDensity,
    displayPrefs: ChatDisplayPreferences,
    serverProfile: ServerProfile,
    currentUserId: String?,
    currentDisplayName: String,
    isTouchPlatform: Boolean,
    developerMode: Boolean,
    lookupReply: (Long) -> CachedMessageModel?,
    lookupReplyBySeq: (Long) -> CachedMessageModel?,
    isHighlighted: Boolean,
    onJumpToReply: (String) -> Unit,
    onReply: () -> Unit,
    onCopyText: () -> Unit,
    onMentionUser: (String, String) -> Unit,
    onOpenProfile: (CachedMessageModel) -> Unit,
    onRetryFailed: () -> Unit,
    onImageClick: (String) -> Unit,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val identity = remember(message.messageId, message.content, message.senderName, message.senderAvatarUrl, serverProfile.origin) {
        MessageIdentityResolver.resolve(message, serverProfile)
    }
    val mentionsMe = remember(message.content, currentUserId, currentDisplayName) {
        MentionProtocol.isMentioningMe(message.content, currentUserId, currentDisplayName)
    }

    val isCompact = density == MessageDensity.COMPACT
    val avatarSize = if (isCompact) 26.dp else 38.dp
    val topSpacing = when {
        isGrouped -> 0.dp
        isCompact -> 8.dp
        else -> 14.dp
    }
    val verticalPad = when {
        isGrouped && isCompact -> 1.dp
        isGrouped -> 1.5.dp
        isCompact -> 2.dp
        else -> 2.5.dp
    }

    var isHovered by remember { mutableStateOf(false) }
    var showContextMenu by remember { mutableStateOf(false) }
    val swipeOffsetX = remember { Animatable(0f) }

    val rowBg by animateColorAsState(
        targetValue = when {
            isHighlighted -> colors.accent.copy(alpha = 0.24f)
            mentionsMe && isHovered -> colors.mentionBg.copy(alpha = 0.34f)
            mentionsMe -> colors.mentionBg
            isHovered || showContextMenu -> colors.hoverBg
            else -> Color.Transparent
        },
        animationSpec = tween(160),
    )
    val mentionBarColor = colors.mentionBar

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topSpacing)
            .zIndex(if (isHovered || showContextMenu) 5f else 0f)
            .pointerInput(message.messageId, isTouchPlatform) {
                if (!isTouchPlatform) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            when (event.type) {
                                PointerEventType.Enter -> isHovered = true
                                PointerEventType.Exit -> isHovered = false
                                PointerEventType.Press -> {
                                    if (event.buttons.isSecondaryPressed) {
                                        showContextMenu = true
                                    }
                                }
                            }
                        }
                    }
                }
            }
            .then(
                if (isTouchPlatform) {
                    val doubleTapHandler: (() -> Unit)? = when (displayPrefs.doubleTapAction) {
                        DoubleTapMessageAction.NONE -> null
                        DoubleTapMessageAction.REPLY -> onReply
                        DoubleTapMessageAction.COPY -> onCopyText
                    }
                    Modifier
                        .combinedClickable(
                            onClick = {},
                            onDoubleClick = doubleTapHandler,
                            onLongClick = { showContextMenu = true },
                        )
                        .then(
                            if (displayPrefs.swipeToReplyEnabled) {
                                Modifier.pointerInput(message.messageId, reduceMotion) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                            if (over < 0f) change.consume()
                                        } ?: return@awaitEachGesture
                                        var lastX = dragStart.position.x
                                        var crossedThreshold = false
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) break
                                            val dx = change.position.x - lastX
                                            lastX = change.position.x
                                            if (dx != 0f) {
                                                val next = (swipeOffsetX.value + dx).coerceIn(-96f, 0f)
                                                if (!crossedThreshold && next <= -56f) {
                                                    crossedThreshold = true
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                                scope.launch { swipeOffsetX.snapTo(next) }
                                            }
                                            change.consume()
                                        }
                                        val triggered = swipeOffsetX.value <= -56f
                                        val reboundSpec: AnimationSpec<Float> = if (reduceMotion) {
                                            snap()
                                        } else {
                                            spring(stiffness = Spring.StiffnessMediumLow)
                                        }
                                        scope.launch {
                                            if (triggered) onReply()
                                            swipeOffsetX.animateTo(0f, reboundSpec)
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            },
                        )
                } else {
                    Modifier
                },
            ),
    ) {
        // Mobile swipe-to-reply indicator icon
        val swipeFraction = (-swipeOffsetX.value / 56f).coerceIn(0f, 1f)
        if (swipeFraction > 0.05f) {
            Icon(
                imageVector = TwilightIcons.Reply,
                contentDescription = stringResource(Res.string.chat_reply),
                tint = if (swipeFraction >= 1f) colors.accent else colors.textMuted,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 18.dp)
                    .size(20.dp)
                    .graphicsLayer {
                        val s = 0.7f + 0.4f * swipeFraction
                        scaleX = s
                        scaleY = s
                        alpha = swipeFraction
                    },
            )
        }

        // Main row content
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) }
                .background(rowBg)
                .drawBehind {
                    if (mentionsMe) {
                        drawRect(
                            color = mentionBarColor,
                            topLeft = Offset.Zero,
                            size = Size(width = 3.dp.toPx(), height = size.height),
                        )
                    }
                }
                .padding(horizontal = 16.dp, vertical = verticalPad),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // Left gutter: full avatar on group head, hover-only HH:mm on grouped continuations
            if (!isGrouped) {
                UserAvatar(
                    displayName = identity.displayAuthor,
                    avatarUrl = identity.displayAvatarUrl,
                    size = avatarSize,
                    containerColor = when (identity.badge) {
                        MessageIdentityBadge.AI -> colors.accent
                        MessageIdentityBadge.ROLEPLAY -> colors.idle.copy(alpha = 0.25f)
                        MessageIdentityBadge.NONE -> colors.accentMuted
                    },
                    contentColor = when (identity.badge) {
                        MessageIdentityBadge.AI -> colors.onAccent
                        MessageIdentityBadge.ROLEPLAY -> colors.idle
                        MessageIdentityBadge.NONE -> colors.accent
                    },
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .handCursor()
                        .clickable { onOpenProfile(message) },
                )
            } else {
                Box(
                    modifier = Modifier
                        .width(avatarSize)
                        .padding(top = 3.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    if (isHovered) {
                        Text(
                            text = formatShortClock(message.createdAtMs, displayPrefs.timestampFormat),
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (!isGrouped) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = identity.displayAuthor,
                            color = when (identity.badge) {
                                MessageIdentityBadge.AI -> colors.accent
                                MessageIdentityBadge.ROLEPLAY -> colors.idle
                                MessageIdentityBadge.NONE -> colors.textPrimary
                            },
                            style = if (isCompact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .handCursor()
                                .clickable { onOpenProfile(message) },
                        )
                        when (identity.badge) {
                            MessageIdentityBadge.AI -> {
                                IdentityTag(
                                    text = stringResource(Res.string.nako_ai_badge),
                                    bg = colors.accent,
                                    fg = colors.onAccent,
                                )
                                identity.forwardedBy?.let { forwarder ->
                                    Text(
                                        text = stringResource(Res.string.nako_forwarded_by, forwarder),
                                        color = colors.textMuted,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            MessageIdentityBadge.ROLEPLAY -> {
                                IdentityTag(
                                    text = stringResource(Res.string.roleplay_badge),
                                    bg = colors.idle.copy(alpha = 0.2f),
                                    fg = colors.idle,
                                )
                            }
                            MessageIdentityBadge.NONE -> Unit
                        }
                        Text(
                            text = formatTimestamp(message.createdAtMs, displayPrefs.timestampFormat),
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        if (message.deliveryState == DeliveryState.PENDING) {
                            Text(
                                text = "…",
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        } else if (message.deliveryState == DeliveryState.FAILED) {
                            Text(
                                text = "↻ !",
                                color = colors.danger,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.danger.copy(alpha = 0.14f))
                                    .handCursor()
                                    .clickable(onClick = onRetryFailed)
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }

                val shouldFold = remember(message.messageId, identity.displayContent, displayPrefs.foldLongMessages) {
                    displayPrefs.foldLongMessages && MessageFoldPolicy.shouldFold(identity.displayContent)
                }
                var expandedLong by remember(message.messageId) { mutableStateOf(false) }
                val effectiveContent = if (shouldFold && !expandedLong) {
                    identity.displayContent.lineSequence().take(5).joinToString("\n").take(260) + "…"
                } else {
                    identity.displayContent
                }

                RichMessageView(
                    rawContent = effectiveContent,
                    serverProfile = serverProfile,
                    collapseCodeBlocksByDefault = displayPrefs.collapseCodeBlocksByDefault,
                    maskSpoilersByDefault = displayPrefs.maskSpoilersByDefault,
                    lookupReplyMessage = lookupReply,
                    lookupReplyBySeq = lookupReplyBySeq,
                    onJumpToReply = onJumpToReply,
                    currentUserId = currentUserId,
                    currentDisplayName = currentDisplayName,
                    onMentionClick = { mention ->
                        if (mention.mentionType != "all") {
                            onMentionUser(mention.payload, mention.display ?: mention.payload)
                        }
                    },
                    onImageClick = onImageClick,
                )

                if (shouldFold) {
                    Text(
                        text = if (expandedLong) {
                            stringResource(Res.string.message_fold_collapse)
                        } else {
                            stringResource(Res.string.message_fold_expand)
                        },
                        color = colors.accent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .handCursor()
                            .clickable { expandedLong = !expandedLong }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }
        }

        // Desktop floating MD3E connected ButtonGroup quick-action toolbar on hover
        if (!isTouchPlatform && isHovered && !showContextMenu) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 16.dp)
                    .offset(y = (-12).dp),
                shape = CircleShape,
                color = colors.elevatedBg,
                border = BorderStroke(1.dp, colors.divider.copy(alpha = 0.55f)),
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HoverActionIcon(
                        icon = TwilightIcons.Reply,
                        contentDescription = stringResource(Res.string.chat_reply),
                        shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp, topEnd = 5.dp, bottomEnd = 5.dp),
                        onClick = onReply,
                    )
                    HoverActionIcon(
                        icon = TwilightIcons.ContentCopy,
                        contentDescription = stringResource(Res.string.action_copy_text),
                        shape = RoundedCornerShape(5.dp),
                        onClick = onCopyText,
                    )
                    HoverActionIcon(
                        icon = TwilightIcons.AlternateEmail,
                        contentDescription = stringResource(Res.string.action_mention),
                        shape = RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp, topEnd = 16.dp, bottomEnd = 16.dp),
                        onClick = { onMentionUser(message.senderId.orEmpty(), message.senderName) },
                    )
                }
            }
        }

        // Context menu: Desktop DropdownMenu vs Mobile MD3E ModalBottomSheet segmented action cards
        if (!isTouchPlatform) {
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(end = 24.dp)) {
                DropdownMenu(
                    expanded = showContextMenu,
                    onDismissRequest = { showContextMenu = false },
                    containerColor = colors.elevatedBg,
                    shape = RoundedCornerShape(18.dp),
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.chat_reply), color = colors.textPrimary) },
                        leadingIcon = {
                            Icon(TwilightIcons.Reply, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showContextMenu = false
                            onReply()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.action_copy_text), color = colors.textPrimary) },
                        leadingIcon = {
                            Icon(TwilightIcons.ContentCopy, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showContextMenu = false
                            onCopyText()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.action_mention), color = colors.textPrimary) },
                        leadingIcon = {
                            Icon(TwilightIcons.AlternateEmail, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showContextMenu = false
                            onMentionUser(message.senderId.orEmpty(), message.senderName)
                        },
                    )
                    if (developerMode) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.chat_action_copy_message_id), color = colors.accent) },
                            leadingIcon = {
                                Icon(TwilightIcons.ContentCopy, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                showContextMenu = false
                                copyTextToPlatformClipboard(message.messageId)
                            },
                        )
                    }
                }
            }
        } else if (showContextMenu) {
            val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
            ModalBottomSheet(
                onDismissRequest = { showContextMenu = false },
                sheetState = sheetState,
                containerColor = colors.elevatedBg,
                contentColor = colors.textPrimary,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 18.dp, end = 18.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Compact message preview card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = colors.sidebarBg,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = identity.displayAuthor,
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatTimestamp(message.createdAtMs, displayPrefs.timestampFormat),
                                    color = colors.textMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Text(
                                text = identity.displayContent.ifBlank { message.content },
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Segmented connected MD3E action cards
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MessageSheetActionCard(
                            icon = TwilightIcons.Reply,
                            label = stringResource(Res.string.chat_reply),
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 5.dp, bottomEnd = 5.dp),
                            onClick = {
                                showContextMenu = false
                                onReply()
                            },
                        )
                        MessageSheetActionCard(
                            icon = TwilightIcons.ContentCopy,
                            label = stringResource(Res.string.action_copy_text),
                            shape = RoundedCornerShape(5.dp),
                            onClick = {
                                showContextMenu = false
                                onCopyText()
                            },
                        )
                        MessageSheetActionCard(
                            icon = TwilightIcons.AlternateEmail,
                            label = stringResource(Res.string.action_mention),
                            shape = RoundedCornerShape(5.dp),
                            onClick = {
                                showContextMenu = false
                                onMentionUser(message.senderId.orEmpty(), message.senderName)
                            },
                        )
                        MessageSheetActionCard(
                            icon = TwilightIcons.People,
                            label = stringResource(Res.string.chat_action_view_profile),
                            shape = if (developerMode) {
                                RoundedCornerShape(5.dp)
                            } else {
                                RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                            },
                            onClick = {
                                showContextMenu = false
                                onOpenProfile(message)
                            },
                        )
                        if (developerMode) {
                            MessageSheetActionCard(
                                icon = TwilightIcons.ContentCopy,
                                label = stringResource(Res.string.chat_action_copy_message_id),
                                shape = RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                                onClick = {
                                    showContextMenu = false
                                    copyTextToPlatformClipboard(message.messageId)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageSheetActionCard(
    icon: ImageVector,
    label: String,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = colors.highestBg,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun IdentityTag(
    text: String,
    bg: Color,
    fg: Color,
) {
    Text(
        text = text,
        color = fg,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun HoverActionIcon(
    icon: ImageVector,
    contentDescription: String?,
    shape: RoundedCornerShape = CircleShape,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .background(if (isHovered) colors.highestBg else colors.sidebarBg.copy(alpha = 0.6f))
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isHovered) colors.accent else colors.textSecondary,
            modifier = Modifier.size(16.dp),
        )
    }
}

internal fun formatTimestamp(
    epochMs: Long,
    mode: TimestampFormatMode = TimestampFormatMode.SMART_RELATIVE,
    nowMs: Long = Clock.System.now().toEpochMilliseconds(),
): String {
    val tz = TimeZone.currentSystemDefault()
    val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(tz)
    val nowDt = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(tz)
    val yr = dt.year.toString().padStart(4, '0')
    val mo = dt.month.number.toString().padStart(2, '0')
    val day = dt.day.toString().padStart(2, '0')
    val hr24 = dt.hour.toString().padStart(2, '0')
    val min = dt.minute.toString().padStart(2, '0')
    val clock12 = format12HourClock(dt.hour, dt.minute)

    return when (mode) {
        TimestampFormatMode.SMART_RELATIVE -> {
            val sameDay = dt.year == nowDt.year && dt.month == nowDt.month && dt.day == nowDt.day
            if (sameDay) "$hr24:$min" else "$mo-$day $hr24:$min"
        }
        TimestampFormatMode.HOUR_24 -> "$mo-$day $hr24:$min"
        TimestampFormatMode.HOUR_12 -> "$mo-$day $clock12"
        TimestampFormatMode.FULL_DATE_TIME -> "$yr-$mo-$day $hr24:$min"
    }
}

private fun formatShortClock(
    epochMs: Long,
    mode: TimestampFormatMode = TimestampFormatMode.SMART_RELATIVE,
): String {
    val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    return if (mode == TimestampFormatMode.HOUR_12) {
        format12HourClock(dt.hour, dt.minute)
    } else {
        val hr = dt.hour.toString().padStart(2, '0')
        val min = dt.minute.toString().padStart(2, '0')
        "$hr:$min"
    }
}

private fun format12HourClock(hour24: Int, minute: Int): String {
    val suffix = if (hour24 < 12) "AM" else "PM"
    val hr12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    val min = minute.toString().padStart(2, '0')
    return "$hr12:$min $suffix"
}
