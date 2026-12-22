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

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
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
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertClassifier
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageFoldPolicy
import moe.asahinahotaru.twilight.light.protocol.alerts.TimestampFormatMode
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.LockedToken
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionKind
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageIdentityBadge
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageIdentityResolver
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageRevisionPolicy
import moe.asahinahotaru.twilight.light.protocol.chatroom.ReactionProtocol
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogIndex
import moe.asahinahotaru.twilight.light.renderer.compose.LocalRevealedSpoilerMessages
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
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightLoadingIndicator
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListGroup
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightColorAsState
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_copy_text
import twilight_light.shared.generated.resources.action_mention
import twilight_light.shared.generated.resources.chat_action_add_reaction
import twilight_light.shared.generated.resources.chat_action_copy_message_id
import twilight_light.shared.generated.resources.chat_action_edit
import twilight_light.shared.generated.resources.chat_action_recall
import twilight_light.shared.generated.resources.chat_action_view_profile
import twilight_light.shared.generated.resources.chat_edited_tag
import twilight_light.shared.generated.resources.chat_empty_timeline
import twilight_light.shared.generated.resources.chat_load_older
import twilight_light.shared.generated.resources.chat_loading_older
import twilight_light.shared.generated.resources.chat_preview_code
import twilight_light.shared.generated.resources.chat_preview_file
import twilight_light.shared.generated.resources.chat_preview_image
import twilight_light.shared.generated.resources.chat_preview_spoiler
import twilight_light.shared.generated.resources.chat_recalled_placeholder
import twilight_light.shared.generated.resources.chat_reply
import twilight_light.shared.generated.resources.chat_resume_reading_pill
import twilight_light.shared.generated.resources.chat_revision_history_title
import twilight_light.shared.generated.resources.chat_unverified_placeholder
import twilight_light.shared.generated.resources.chat_welcome_dm_subtitle
import twilight_light.shared.generated.resources.chat_welcome_room_subtitle
import twilight_light.shared.generated.resources.dm_open_conversations_action
import twilight_light.shared.generated.resources.dm_select_hint
import twilight_light.shared.generated.resources.dm_select_hint_mobile
import twilight_light.shared.generated.resources.managed_open_rooms_action
import twilight_light.shared.generated.resources.managed_select_hint
import twilight_light.shared.generated.resources.managed_select_hint_mobile
import twilight_light.shared.generated.resources.message_fold_collapse
import twilight_light.shared.generated.resources.message_fold_expand
import twilight_light.shared.generated.resources.nako_ai_badge
import twilight_light.shared.generated.resources.nako_forwarded_by
import twilight_light.shared.generated.resources.nav_dm_tab
import twilight_light.shared.generated.resources.nav_managed_rooms_tab
import twilight_light.shared.generated.resources.roleplay_badge
import twilight_light.shared.generated.resources.status_error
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
    onOpenNavDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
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
    // Always 1 leading header item when timeline is mounted:
    // either "load-older-history" (when hasMoreHistory) or "channel-welcome-header" (when at top of history).
    val leadingHeaderCount = if (hasTimelineItems) 1 else 0
    val totalListItems = if (!hasTimelineItems) {
        0
    } else {
        leadingHeaderCount +
            state.messages.size +
            (if (activeStreaming != null) 1 else 0) +
            1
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

    var prevFirstMessageId by remember(channelScopeKey) { mutableStateOf<String?>(null) }
    var prevMessageCount by remember(channelScopeKey) { mutableIntStateOf(0) }
    LaunchedEffect(channelScopeKey, state.messages.firstOrNull()?.messageId, state.messages.size) {
        val previousFirst = prevFirstMessageId
        val currentFirst = state.messages.firstOrNull()?.messageId
        val currentCount = state.messages.size
        if (previousFirst != null && currentFirst != null && previousFirst != currentFirst && currentCount > prevMessageCount) {
            val shiftedIndex = state.messages.indexOfFirst { it.messageId == previousFirst }
            if (shiftedIndex > 0) {
                val currentOffset = listState.firstVisibleItemScrollOffset
                listState.scrollToItem(
                    index = (shiftedIndex + leadingHeaderCount).coerceAtLeast(0),
                    scrollOffset = currentOffset,
                )
            }
        }
        prevFirstMessageId = currentFirst
        prevMessageCount = currentCount
    }

    val rememberReading = state.chatDisplayPreferences.rememberReadingPosition
    LaunchedEffect(channelScopeKey, listState, rememberReading) {
        if (!rememberReading) return@LaunchedEffect
        snapshotFlow {
            val headerOffset = 1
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
    var highlightNonce by remember(channelScopeKey) { mutableIntStateOf(0) }
    LaunchedEffect(state.jumpToMessageId, state.messages.size, state.hasMoreHistory) {
        val targetId = state.jumpToMessageId ?: return@LaunchedEffect
        val idx = state.messages.indexOfFirst { it.messageId == targetId }
        store.clearJumpToMessage()
        if (idx >= 0) {
            listState.scrollToItem((idx + leadingHeaderCount).coerceAtLeast(0))
            highlightedMessageId = targetId
            highlightNonce += 1
        }
    }
    LaunchedEffect(highlightedMessageId, highlightNonce) {
        val activeId = highlightedMessageId ?: return@LaunchedEffect
        delay(1000L)
        if (highlightedMessageId == activeId) {
            highlightedMessageId = null
        }
    }

    if (!hasActiveChannel) {
        val isManaged = state.workspaceSection == WorkspaceSection.MANAGED_ROOMS
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = colorScheme.secondaryContainer,
                    contentColor = colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isManaged) TwilightIcons.PublicGlobe else TwilightIcons.ChatBubble,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (isManaged) Res.string.nav_managed_rooms_tab else Res.string.nav_dm_tab,
                    ),
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = when {
                        isManaged && onOpenNavDrawer != null -> stringResource(Res.string.managed_select_hint_mobile)
                        isManaged -> stringResource(Res.string.managed_select_hint)
                        onOpenNavDrawer != null -> stringResource(Res.string.dm_select_hint_mobile)
                        else -> stringResource(Res.string.dm_select_hint)
                    },
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                if (onOpenNavDrawer != null) {
                    FilledTonalButton(
                        onClick = onOpenNavDrawer,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        modifier = Modifier.padding(top = 4.dp).handCursor(),
                    ) {
                        Icon(
                            imageVector = TwilightIcons.Menu,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isManaged) {
                                    Res.string.managed_open_rooms_action
                                } else {
                                    Res.string.dm_open_conversations_action
                                },
                            ),
                        )
                    }
                }
            }
        }
        return
    }

    if (!hasTimelineItems) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(bottom = bottomOverlayPadding),
            verticalArrangement = Arrangement.Bottom,
        ) {
            ChannelWelcomeHeader(state = state)
            Text(
                text = stringResource(Res.string.chat_empty_timeline),
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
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

    val revealedSpoilerMessages = remember(channelScopeKey) { mutableStateMapOf<String, Boolean>() }

    CompositionLocalProvider(LocalRevealedSpoilerMessages provides revealedSpoilerMessages) {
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
                        FilledTonalButton(
                            onClick = store::loadOlderHistory,
                            enabled = !state.loadingOlderHistory,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            if (state.loadingOlderHistory) {
                                TwilightLoadingIndicator(size = 16.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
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
            } else {
                item(key = "channel-welcome-header") {
                    ChannelWelcomeHeader(state = state)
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
                val isEditingThis = state.editingMessageId == message.messageId
                val nowMs = Clock.System.now().toEpochMilliseconds()
                val roomWritable = when (message.channelKind) {
                    AccountCacheRepository.CHANNEL_ROOM -> true
                    AccountCacheRepository.CHANNEL_MANAGED_ROOM -> state.activeManagedRoom?.status != "archived"
                    AccountCacheRepository.CHANNEL_DM -> state.activeDmConversation?.let {
                        it.state == "accepted" && !it.refuseIncoming
                    } == true
                    else -> false
                }
                val isPlainChannel = message.channelKind == AccountCacheRepository.CHANNEL_DM
                val canEditMsg = MessageRevisionPolicy.canEdit(
                    message = message,
                    actorId = currentUserId,
                    nowMs = nowMs,
                    plain = isPlainChannel,
                    roomWritable = roomWritable,
                )
                val canRecallMsg = MessageRevisionPolicy.canRecall(
                    message = message,
                    actorId = currentUserId,
                    nowMs = nowMs,
                    roomWritable = roomWritable,
                )
                val canReactMsg = state.isAuthenticated &&
                    roomWritable &&
                    (message.channelKind == AccountCacheRepository.CHANNEL_ROOM ||
                        message.channelKind == AccountCacheRepository.CHANNEL_MANAGED_ROOM) &&
                    message.deliveryState == DeliveryState.SENT &&
                    !message.recalled &&
                    !message.unverified

                DiscordMessageRow(
                    message = message,
                    isGrouped = grouped,
                    density = state.messageDensity,
                    displayPrefs = state.chatDisplayPreferences,
                    serverProfile = state.activeServer,
                    emojiCatalog = state.emojiCatalog,
                    recentReactionEmojis = state.recentReactionEmojis,
                    currentUserId = currentUserId,
                    currentDisplayName = currentDisplayName,
                    isTouchPlatform = isTouchPlatform,
                    developerMode = state.developerMode,
                    canEdit = canEditMsg,
                    canRecall = canRecallMsg,
                    canReact = canReactMsg,
                    isEditing = isEditingThis,
                    editingPrefix = if (isEditingThis) state.editingPrefix else "",
                    editingParts = if (isEditingThis) state.editingParts else emptyList(),
                    editingLocks = if (isEditingThis) state.editingLocks else emptyList(),
                    editingError = if (isEditingThis) state.editingError else null,
                    editingBusy = isEditingThis && state.editingBusy,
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
                    onStartEdit = { store.startEditingMessage(message) },
                    onEditPartChange = store::updateEditingPart,
                    onSaveEdit = store::submitEditingMessage,
                    onCancelEdit = store::cancelEditingMessage,
                    onRecall = { store.requestRecallMessage(message) },
                    onOpenRevisionHistory = { store.openRevisionHistory(message) },
                    onToggleReaction = { emoji -> store.toggleReaction(message, emoji) },
                    onOpenReactionPicker = { store.openReactionPicker(message) },
                    onOpenReactionDetails = { initialEmoji -> store.openReactionDetails(message, initialEmoji) },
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

        // Floating top MD3E "Jump to last read" pill
        TwilightAnimatedVisibility(
            visible = resumeAnchor != null,
            fast = true,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp),
        ) {
            resumeAnchor?.let { anchor ->
                Surface(
                    onClick = {
                        store.requestJumpToMessage(anchor.anchorMessageId)
                        store.dismissReadingAnchorBanner()
                    },
                    modifier = Modifier.handCursor(),
                    shape = CircleShape,
                    color = colorScheme.primaryContainer,
                    contentColor = colorScheme.onPrimaryContainer,
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.chat_resume_reading_pill),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TwilightIconButton(
                            onClick = store::dismissReadingAnchorBanner,
                            icon = TwilightIcons.Close,
                            contentDescription = stringResource(Res.string.action_close),
                            tint = colorScheme.onPrimaryContainer,
                            compact = true,
                            iconSize = 15.dp,
                        )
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
}

private data class MessageSheetAction(
    val icon: ImageVector,
    val label: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun DiscordMessageRow(
    message: CachedMessageModel,
    isGrouped: Boolean,
    density: MessageDensity,
    displayPrefs: ChatDisplayPreferences,
    serverProfile: ServerProfile,
    emojiCatalog: EmojiCatalogIndex,
    recentReactionEmojis: List<String>,
    currentUserId: String?,
    currentDisplayName: String,
    isTouchPlatform: Boolean,
    developerMode: Boolean,
    canEdit: Boolean,
    canRecall: Boolean,
    canReact: Boolean,
    isEditing: Boolean,
    editingPrefix: String,
    editingParts: List<String>,
    editingLocks: List<LockedToken>,
    editingError: String?,
    editingBusy: Boolean,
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
    onStartEdit: () -> Unit,
    onEditPartChange: (Int, String) -> Unit,
    onSaveEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onRecall: () -> Unit,
    onOpenRevisionHistory: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onOpenReactionPicker: () -> Unit,
    onOpenReactionDetails: (String?) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val reboundSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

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

    var wasHighlighted by remember(message.messageId) { mutableStateOf(isHighlighted) }
    val fadingOutFromHighlight = wasHighlighted && !isHighlighted
    LaunchedEffect(isHighlighted) {
        if (isHighlighted) {
            wasHighlighted = true
        } else if (wasHighlighted) {
            delay(650L)
            wasHighlighted = false
        }
    }

    val hoverTint = colorScheme.onSurface.copy(alpha = if (extended.isDark) 0.06f else 0.04f)
    val rowBg by animateTwilightColorAsState(
        targetValue = when {
            isHighlighted -> colorScheme.primary.copy(alpha = 0.22f)
            mentionsMe && isHovered -> extended.mentionContainer.copy(alpha = 0.34f)
            mentionsMe -> extended.mentionContainer
            isHovered || showContextMenu -> hoverTint
            else -> Color.Transparent
        },
        fast = !fadingOutFromHighlight,
        slow = fadingOutFromHighlight,
    )
    val mentionBarColor = extended.mentionIndicator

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
                                Modifier.pointerInput(message.messageId, reboundSpec) {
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
        val swipeFraction = (-swipeOffsetX.value / 56f).coerceIn(0f, 1f)
        if (swipeFraction > 0.05f) {
            Icon(
                imageVector = TwilightIcons.Reply,
                contentDescription = stringResource(Res.string.chat_reply),
                tint = if (swipeFraction >= 1f) colorScheme.primary else colorScheme.onSurfaceVariant,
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
            if (!isGrouped) {
                UserAvatar(
                    displayName = identity.displayAuthor,
                    avatarUrl = identity.displayAvatarUrl,
                    size = avatarSize,
                    containerColor = when (identity.badge) {
                        MessageIdentityBadge.AI -> colorScheme.primaryContainer
                        MessageIdentityBadge.ROLEPLAY -> colorScheme.tertiaryContainer
                        MessageIdentityBadge.NONE -> colorScheme.secondaryContainer
                    },
                    contentColor = when (identity.badge) {
                        MessageIdentityBadge.AI -> colorScheme.onPrimaryContainer
                        MessageIdentityBadge.ROLEPLAY -> colorScheme.onTertiaryContainer
                        MessageIdentityBadge.NONE -> colorScheme.onSecondaryContainer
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
                            color = colorScheme.onSurfaceVariant,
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
                                MessageIdentityBadge.AI -> colorScheme.primary
                                MessageIdentityBadge.ROLEPLAY -> colorScheme.tertiary
                                MessageIdentityBadge.NONE -> colorScheme.onSurface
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
                                TwilightStatusBadge(
                                    text = stringResource(Res.string.nako_ai_badge),
                                    icon = TwilightIcons.AutoAwesome,
                                    containerColor = colorScheme.primaryContainer,
                                    contentColor = colorScheme.onPrimaryContainer,
                                )
                                identity.forwardedBy?.let { forwarder ->
                                    Text(
                                        text = stringResource(Res.string.nako_forwarded_by, forwarder),
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            MessageIdentityBadge.ROLEPLAY -> {
                                TwilightStatusBadge(
                                    text = stringResource(Res.string.roleplay_badge),
                                    containerColor = colorScheme.tertiaryContainer,
                                    contentColor = colorScheme.onTertiaryContainer,
                                )
                            }
                            MessageIdentityBadge.NONE -> Unit
                        }
                        Text(
                            text = formatTimestamp(message.createdAtMs, displayPrefs.timestampFormat),
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        if (message.deliveryState == DeliveryState.PENDING) {
                            TwilightLoadingIndicator(size = 12.dp)
                        } else if (message.deliveryState == DeliveryState.FAILED) {
                            TwilightCompactActionChip(
                                label = stringResource(Res.string.status_error),
                                icon = TwilightIcons.Refresh,
                                destructive = true,
                                onClick = onRetryFailed,
                            )
                        }
                    }
                }

                val imagePlaceholder = stringResource(Res.string.chat_preview_image)
                val filePlaceholder = stringResource(Res.string.chat_preview_file)
                val codePlaceholder = stringResource(Res.string.chat_preview_code)
                val spoilerPlaceholder = stringResource(Res.string.chat_preview_spoiler)
                val shouldFold = remember(message.messageId, identity.displayContent, displayPrefs.foldLongMessages) {
                    !message.recalled && !message.unverified &&
                        displayPrefs.foldLongMessages && MessageFoldPolicy.shouldFold(identity.displayContent)
                }
                var expandedLong by remember(message.messageId) { mutableStateOf(false) }
                val effectiveContent = if (shouldFold && !expandedLong) {
                    MessageAlertClassifier.plainPreview(
                        rawContent = identity.displayContent,
                        maxLen = 260,
                        spoilerPlaceholder = spoilerPlaceholder,
                        imagePlaceholder = imagePlaceholder,
                        filePlaceholder = filePlaceholder,
                        codePlaceholder = codePlaceholder,
                    )
                } else {
                    identity.displayContent
                }

                when {
                    message.recalled -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(vertical = 1.dp),
                        ) {
                            Icon(
                                imageVector = TwilightIcons.Undo,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(Res.string.chat_recalled_placeholder),
                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.bodySmall,
                                fontStyle = FontStyle.Italic,
                            )
                        }
                    }
                    message.unverified -> {
                        Text(
                            text = stringResource(Res.string.chat_unverified_placeholder),
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                        )
                    }
                    isEditing -> {
                        InlineMessageEditor(
                            prefix = editingPrefix,
                            parts = editingParts,
                            locks = editingLocks,
                            error = editingError,
                            busy = editingBusy,
                            isTouchPlatform = isTouchPlatform,
                            onPartChange = onEditPartChange,
                            onSave = onSaveEdit,
                            onCancel = onCancelEdit,
                        )
                    }
                    else -> {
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
                            messageId = message.messageId,
                        )

                        if (message.version > 0) {
                            Surface(
                                onClick = onOpenRevisionHistory,
                                shape = MaterialTheme.shapes.extraSmall,
                                color = Color.Transparent,
                                contentColor = colorScheme.onSurfaceVariant,
                                modifier = Modifier.handCursor(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = TwilightIcons.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = stringResource(Res.string.chat_edited_tag),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }

                        if (shouldFold) {
                            Surface(
                                onClick = { expandedLong = !expandedLong },
                                modifier = Modifier.handCursor(),
                                shape = MaterialTheme.shapes.extraSmall,
                                color = Color.Transparent,
                                contentColor = colorScheme.primary,
                            ) {
                                Text(
                                    text = if (expandedLong) {
                                        stringResource(Res.string.message_fold_collapse)
                                    } else {
                                        stringResource(Res.string.message_fold_expand)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                        }

                        if (message.reactions.isNotEmpty() &&
                            (message.channelKind == AccountCacheRepository.CHANNEL_ROOM ||
                                message.channelKind == AccountCacheRepository.CHANNEL_MANAGED_ROOM)
                        ) {
                            MessageReactionBar(
                                reactions = message.reactions,
                                emojiCatalog = emojiCatalog,
                                currentUserId = currentUserId,
                                canReact = canReact,
                                onToggleReaction = onToggleReaction,
                                onOpenPicker = onOpenReactionPicker,
                                onOpenDetails = onOpenReactionDetails,
                            )
                        }
                    }
                }
            }
        }

        // Desktop native MD3E HorizontalFloatingToolbar quick-action bar on hover.
        // Wrapped in a zero-footprint layout modifier so hovering NEVER alters message row height or shifts neighbors.
        if (!isTouchPlatform && isHovered && !showContextMenu && !isEditing && !message.recalled && !message.unverified) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            constraints.copy(minWidth = 0, minHeight = 0),
                        )
                        val endPadPx = 16.dp.roundToPx()
                        val topOffsetPx = (-16).dp.roundToPx()
                        layout(0, 0) {
                            placeable.placeRelative(
                                x = -placeable.width - endPadPx,
                                y = topOffsetPx,
                            )
                        }
                    },
            ) {
                HorizontalFloatingToolbar(
                    expanded = true,
                ) {
                    if (canReact) {
                        TwilightIconButton(
                            onClick = onOpenReactionPicker,
                            icon = TwilightIcons.AddReaction,
                            contentDescription = stringResource(Res.string.chat_action_add_reaction),
                            compact = true,
                            iconSize = 16.dp,
                        )
                    }
                    TwilightIconButton(
                        onClick = onReply,
                        icon = TwilightIcons.Reply,
                        contentDescription = stringResource(Res.string.chat_reply),
                        compact = true,
                        iconSize = 16.dp,
                    )
                    if (canEdit) {
                        TwilightIconButton(
                            onClick = onStartEdit,
                            icon = TwilightIcons.Edit,
                            contentDescription = stringResource(Res.string.chat_action_edit),
                            compact = true,
                            iconSize = 16.dp,
                        )
                    }
                    if (canRecall) {
                        TwilightIconButton(
                            onClick = onRecall,
                            icon = TwilightIcons.Delete,
                            contentDescription = stringResource(Res.string.chat_action_recall),
                            tint = colorScheme.error,
                            compact = true,
                            iconSize = 16.dp,
                        )
                    }
                    TwilightIconButton(
                        onClick = onCopyText,
                        icon = TwilightIcons.ContentCopy,
                        contentDescription = stringResource(Res.string.action_copy_text),
                        compact = true,
                        iconSize = 16.dp,
                    )
                    TwilightIconButton(
                        onClick = { onMentionUser(message.senderId.orEmpty(), message.senderName) },
                        icon = TwilightIcons.AlternateEmail,
                        contentDescription = stringResource(Res.string.action_mention),
                        compact = true,
                        iconSize = 16.dp,
                    )
                }
            }
        }

        // Context menu: Desktop DropdownMenu vs Mobile MD3E ModalBottomSheet segmented actions
        if (!isTouchPlatform) {
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(end = 24.dp)) {
                DropdownMenu(
                    expanded = showContextMenu,
                    onDismissRequest = { showContextMenu = false },
                    containerColor = colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    if (canReact) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.chat_action_add_reaction), color = colorScheme.onSurface) },
                            leadingIcon = {
                                Icon(TwilightIcons.AddReaction, null, tint = colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showContextMenu = false
                                onOpenReactionPicker()
                            },
                        )
                    }
                    if (!message.recalled && !message.unverified) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.chat_reply), color = colorScheme.onSurface) },
                            leadingIcon = {
                                Icon(TwilightIcons.Reply, null, tint = colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showContextMenu = false
                                onReply()
                            },
                        )
                    }
                    if (canEdit) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.chat_action_edit), color = colorScheme.onSurface) },
                            leadingIcon = {
                                Icon(TwilightIcons.Edit, null, tint = colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showContextMenu = false
                                onStartEdit()
                            },
                        )
                    }
                    if (message.version > 0 && !message.recalled) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.chat_revision_history_title), color = colorScheme.onSurface) },
                            leadingIcon = {
                                Icon(TwilightIcons.History, null, tint = colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showContextMenu = false
                                onOpenRevisionHistory()
                            },
                        )
                    }
                    if (!message.recalled && !message.unverified) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.action_copy_text), color = colorScheme.onSurface) },
                            leadingIcon = {
                                Icon(TwilightIcons.ContentCopy, null, tint = colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showContextMenu = false
                                onCopyText()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.action_mention), color = colorScheme.onSurface) },
                        leadingIcon = {
                            Icon(TwilightIcons.AlternateEmail, null, tint = colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .clip(MaterialTheme.shapes.small)
                            .handCursor(),
                        onClick = {
                            showContextMenu = false
                            onMentionUser(message.senderId.orEmpty(), message.senderName)
                        },
                    )
                    if (canRecall) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.chat_action_recall), color = colorScheme.error) },
                            leadingIcon = {
                                Icon(TwilightIcons.Delete, null, tint = colorScheme.error, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showContextMenu = false
                                onRecall()
                            },
                        )
                    }
                    if (developerMode) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.chat_action_copy_message_id), color = colorScheme.primary) },
                            leadingIcon = {
                                Icon(TwilightIcons.ContentCopy, null, tint = colorScheme.primary, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showContextMenu = false
                                copyTextToPlatformClipboard(message.messageId)
                            },
                        )
                    }
                }
            }
        } else if (showContextMenu) {
            val sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
            val sheetImagePh = stringResource(Res.string.chat_preview_image)
            val sheetFilePh = stringResource(Res.string.chat_preview_file)
            val sheetCodePh = stringResource(Res.string.chat_preview_code)
            val sheetSpoilerPh = stringResource(Res.string.chat_preview_spoiler)
            ModalBottomSheet(
                onDismissRequest = { showContextMenu = false },
                sheetState = sheetState,
                containerColor = colorScheme.surfaceContainerHigh,
                contentColor = colorScheme.onSurface,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                val replyLabel = stringResource(Res.string.chat_reply)
                val editLabel = stringResource(Res.string.chat_action_edit)
                val historyLabel = stringResource(Res.string.chat_revision_history_title)
                val recallLabel = stringResource(Res.string.chat_action_recall)
                val copyLabel = stringResource(Res.string.action_copy_text)
                val mentionLabel = stringResource(Res.string.action_mention)
                val profileLabel = stringResource(Res.string.chat_action_view_profile)
                val copyIdLabel = stringResource(Res.string.chat_action_copy_message_id)
                val replyIcon = TwilightIcons.Reply
                val editIcon = TwilightIcons.Edit
                val historyIcon = TwilightIcons.History
                val deleteIcon = TwilightIcons.Delete
                val copyIcon = TwilightIcons.ContentCopy
                val mentionIcon = TwilightIcons.AlternateEmail
                val peopleIcon = TwilightIcons.People

                val actions = buildList {
                    if (!message.recalled && !message.unverified) {
                        add(MessageSheetAction(replyIcon, replyLabel) { showContextMenu = false; onReply() })
                    }
                    if (canEdit) {
                        add(MessageSheetAction(editIcon, editLabel) { showContextMenu = false; onStartEdit() })
                    }
                    if (message.version > 0 && !message.recalled) {
                        add(MessageSheetAction(historyIcon, historyLabel) { showContextMenu = false; onOpenRevisionHistory() })
                    }
                    if (!message.recalled && !message.unverified) {
                        add(MessageSheetAction(copyIcon, copyLabel) { showContextMenu = false; onCopyText() })
                    }
                    add(MessageSheetAction(mentionIcon, mentionLabel) {
                        showContextMenu = false
                        onMentionUser(message.senderId.orEmpty(), message.senderName)
                    })
                    add(MessageSheetAction(peopleIcon, profileLabel) { showContextMenu = false; onOpenProfile(message) })
                    if (canRecall) {
                        add(MessageSheetAction(deleteIcon, recallLabel, destructive = true) {
                            showContextMenu = false
                            onRecall()
                        })
                    }
                    if (developerMode) {
                        add(MessageSheetAction(copyIcon, copyIdLabel) {
                            showContextMenu = false
                            copyTextToPlatformClipboard(message.messageId)
                        })
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canReact) {
                        QuickReactionStrip(
                            recentEmojis = recentReactionEmojis,
                            emojiCatalog = emojiCatalog,
                            activeEmoji = ReactionProtocol.currentReactionOf(message.reactions, currentUserId),
                            onSelectEmoji = { emoji ->
                                showContextMenu = false
                                onToggleReaction(emoji)
                            },
                            onOpenFullPicker = {
                                showContextMenu = false
                                onOpenReactionPicker()
                            },
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = colorScheme.surfaceContainer,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = identity.displayAuthor,
                                    color = colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatTimestamp(message.createdAtMs, displayPrefs.timestampFormat),
                                    color = colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Text(
                                text = when {
                                    message.recalled -> stringResource(Res.string.chat_recalled_placeholder)
                                    message.unverified -> stringResource(Res.string.chat_unverified_placeholder)
                                    else -> MessageAlertClassifier.plainPreview(
                                        rawContent = identity.displayContent.ifBlank { message.content },
                                        maxLen = 120,
                                        spoilerPlaceholder = sheetSpoilerPh,
                                        imagePlaceholder = sheetImagePh,
                                        filePlaceholder = sheetFilePh,
                                        codePlaceholder = sheetCodePh,
                                    )
                                },
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    TwilightSegmentedListGroup {
                        actions.forEachIndexed { idx, action ->
                            TwilightSegmentedListItem(
                                index = idx,
                                count = actions.size,
                                onClick = action.onClick,
                                containerColor = colorScheme.surfaceContainerHighest,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                leadingContent = {
                                    Icon(
                                        imageVector = action.icon,
                                        contentDescription = null,
                                        tint = if (action.destructive) colorScheme.error else colorScheme.primary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                },
                                headlineContent = {
                                    Text(
                                        text = action.label,
                                        color = if (action.destructive) colorScheme.error else colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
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
private fun ChannelWelcomeHeader(
    state: TwilightUiState,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDm = state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES
    val dmPeer = state.activeDmConversation?.peer
    val roomName = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> state.activeRoom.name
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoom?.name.orEmpty()
        WorkspaceSection.DIRECT_MESSAGES -> dmPeer?.displayName?.ifBlank { dmPeer.id }.orEmpty()
    }
    val roomDescription = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> state.activeRoom.description
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoom?.description.orEmpty()
        WorkspaceSection.DIRECT_MESSAGES -> dmPeer?.bio.orEmpty()
    }
    val subtitle = roomDescription.ifBlank {
        if (isDm) {
            stringResource(Res.string.chat_welcome_dm_subtitle, roomName)
        } else {
            stringResource(Res.string.chat_welcome_room_subtitle, roomName)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isDm && dmPeer != null) {
            val resolvedAvatar = remember(
                dmPeer,
                state.friends,
                state.socialSearchResults,
                state.onlineMembers,
                state.offlineMembers,
                state.messages,
            ) {
                resolvePeerAvatarUrl(dmPeer, state)
            }
            UserAvatar(
                displayName = roomName,
                avatarUrl = resolvedAvatar,
                size = 52.dp,
                containerColor = colorScheme.secondaryContainer,
                contentColor = colorScheme.onSecondaryContainer,
            )
        } else {
            val isPrivate = state.workspaceSection == WorkspaceSection.MANAGED_ROOMS &&
                state.activeManagedRoom?.joinPolicy != "open"
            Surface(
                shape = MaterialTheme.shapes.large,
                color = colorScheme.secondaryContainer,
                contentColor = colorScheme.onSecondaryContainer,
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPrivate) TwilightIcons.Lock else TwilightIcons.Hash,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }

        Text(
            text = if (isDm) roomName else "#$roomName",
            color = colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            color = colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        HorizontalDivider(
            color = colorScheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier.padding(top = 6.dp),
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
