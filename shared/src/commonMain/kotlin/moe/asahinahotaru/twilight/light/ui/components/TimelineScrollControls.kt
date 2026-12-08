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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.chat_jump_to_latest
import twilight_light.shared.generated.resources.chat_jump_to_latest_new

/**
 * Pure decision outcome for timeline viewport positioning.
 *
 * Notice there is intentionally no animated-scroll action: jumping to the latest
 * message must happen instantaneously (`scrollToItem`) rather than sweeping across
 * intermediate messages.
 */
enum class TimelineScrollAction {
    /** Preserve the user's current reading position untouched. */
    KEEP_POSITION,
    /** Jump directly to the bottom anchor without scroll animation. */
    JUMP_TO_BOTTOM,
}

/**
 * Immutable tracking snapshot for a single channel's message timeline.
 */
data class TimelineScrollSnapshot(
    val hasInitialPositioned: Boolean = false,
    val lastKnownMessageIds: Set<String> = emptySet(),
    val lastTailMessageId: String? = null,
    val lastTailCreatedAtMs: Long = Long.MIN_VALUE,
    val lastTailWasPending: Boolean = false,
    val lastProcessedItemCount: Int = 0,
    val unreadNewCount: Int = 0,
    val wasAtBottom: Boolean = true,
)

data class TimelineScrollUpdate(
    val snapshot: TimelineScrollSnapshot,
    val action: TimelineScrollAction,
)

/**
 * Pure state machine deciding whether the message list should stay put, increment
 * unread new-message count, or jump directly to the bottom.
 */
object TimelineScrollEngine {
    fun onMessagesUpdated(
        previous: TimelineScrollSnapshot,
        messages: List<CachedMessageModel>,
        totalListItems: Int,
        isUserScrolling: Boolean,
        currentUserId: String?,
        currentDisplayName: String,
        hasActiveStreaming: Boolean,
    ): TimelineScrollUpdate {
        if (messages.isEmpty() && !hasActiveStreaming) {
            return TimelineScrollUpdate(
                snapshot = previous.copy(lastProcessedItemCount = totalListItems),
                action = TimelineScrollAction.KEEP_POSITION,
            )
        }

        val currentIds = messages.mapTo(HashSet(messages.size)) { it.messageId }
        val latestMessage = messages.lastOrNull()

        // First non-empty batch for this channel: land directly on the latest message.
        if (!previous.hasInitialPositioned) {
            return TimelineScrollUpdate(
                snapshot = TimelineScrollSnapshot(
                    hasInitialPositioned = true,
                    lastKnownMessageIds = currentIds,
                    lastTailMessageId = latestMessage?.messageId,
                    lastTailCreatedAtMs = latestMessage?.createdAtMs ?: Long.MIN_VALUE,
                    lastTailWasPending = latestMessage?.deliveryState == DeliveryState.PENDING,
                    lastProcessedItemCount = totalListItems,
                    unreadNewCount = 0,
                    wasAtBottom = true,
                ),
                action = TimelineScrollAction.JUMP_TO_BOTTOM,
            )
        }

        // Determine newly appended tail messages (ignoring older history prepended at the top).
        val prevTailIndex = previous.lastTailMessageId?.let { tailId ->
            messages.indexOfLast { it.messageId == tailId }
        } ?: -1

        val newlyAppended = if (prevTailIndex >= 0) {
            messages.subList(prevTailIndex + 1, messages.size)
                .filter { it.messageId !in previous.lastKnownMessageIds }
        } else {
            messages.filter { msg ->
                msg.messageId !in previous.lastKnownMessageIds &&
                    (previous.lastTailCreatedAtMs == Long.MIN_VALUE || msg.createdAtMs >= previous.lastTailCreatedAtMs)
            }
        }

        if (newlyAppended.isEmpty()) {
            // Either no new tail messages arrived (e.g. window resize, older history prepended,
            // presence update) or streaming text updated in place.
            val streamNeedsSnap = hasActiveStreaming && previous.wasAtBottom && !isUserScrolling
            return TimelineScrollUpdate(
                snapshot = previous.copy(
                    lastKnownMessageIds = currentIds,
                    lastTailMessageId = latestMessage?.messageId ?: previous.lastTailMessageId,
                    lastTailCreatedAtMs = latestMessage?.createdAtMs ?: previous.lastTailCreatedAtMs,
                    lastTailWasPending = latestMessage?.deliveryState == DeliveryState.PENDING,
                    lastProcessedItemCount = totalListItems,
                ),
                action = if (streamNeedsSnap) {
                    TimelineScrollAction.JUMP_TO_BOTTOM
                } else {
                    TimelineScrollAction.KEEP_POSITION
                },
            )
        }

        val hasOwnPendingSend = newlyAppended.any { it.deliveryState == DeliveryState.PENDING }
        if (hasOwnPendingSend) {
            return TimelineScrollUpdate(
                snapshot = previous.copy(
                    lastKnownMessageIds = currentIds,
                    lastTailMessageId = latestMessage?.messageId,
                    lastTailCreatedAtMs = latestMessage?.createdAtMs ?: previous.lastTailCreatedAtMs,
                    lastTailWasPending = latestMessage?.deliveryState == DeliveryState.PENDING,
                    lastProcessedItemCount = totalListItems,
                    unreadNewCount = 0,
                    wasAtBottom = true,
                ),
                action = TimelineScrollAction.JUMP_TO_BOTTOM,
            )
        }

        val isOwnConfirmationEcho = previous.lastTailWasPending &&
            prevTailIndex < 0 &&
            newlyAppended.all { msg ->
                (currentUserId != null && msg.senderId == currentUserId) ||
                    (currentDisplayName.isNotBlank() && msg.senderName == currentDisplayName)
            }

        if (isOwnConfirmationEcho) {
            val shouldSnap = previous.wasAtBottom && !isUserScrolling
            return TimelineScrollUpdate(
                snapshot = previous.copy(
                    lastKnownMessageIds = currentIds,
                    lastTailMessageId = latestMessage?.messageId,
                    lastTailCreatedAtMs = latestMessage?.createdAtMs ?: previous.lastTailCreatedAtMs,
                    lastTailWasPending = false,
                    lastProcessedItemCount = totalListItems,
                    wasAtBottom = if (shouldSnap) true else previous.wasAtBottom,
                ),
                action = if (shouldSnap) {
                    TimelineScrollAction.JUMP_TO_BOTTOM
                } else {
                    TimelineScrollAction.KEEP_POSITION
                },
            )
        }

        // Incoming message(s) from other users (or reconnect catch-up).
        val shouldStickToBottom = previous.wasAtBottom && !isUserScrolling
        return if (shouldStickToBottom) {
            TimelineScrollUpdate(
                snapshot = previous.copy(
                    lastKnownMessageIds = currentIds,
                    lastTailMessageId = latestMessage?.messageId,
                    lastTailCreatedAtMs = latestMessage?.createdAtMs ?: previous.lastTailCreatedAtMs,
                    lastTailWasPending = false,
                    lastProcessedItemCount = totalListItems,
                    unreadNewCount = 0,
                    wasAtBottom = true,
                ),
                action = TimelineScrollAction.JUMP_TO_BOTTOM,
            )
        } else {
            TimelineScrollUpdate(
                snapshot = previous.copy(
                    lastKnownMessageIds = currentIds,
                    lastTailMessageId = latestMessage?.messageId,
                    lastTailCreatedAtMs = latestMessage?.createdAtMs ?: previous.lastTailCreatedAtMs,
                    lastTailWasPending = false,
                    lastProcessedItemCount = totalListItems,
                    unreadNewCount = previous.unreadNewCount + newlyAppended.size,
                    wasAtBottom = false,
                ),
                action = TimelineScrollAction.KEEP_POSITION,
            )
        }
    }

    fun onViewportPositionChanged(
        previous: TimelineScrollSnapshot,
        isAtBottom: Boolean,
        layoutItemCount: Int,
        isUserScrolling: Boolean,
    ): TimelineScrollSnapshot {
        // Ignore transient bottom-loss while new items were just laid out before
        // onMessagesUpdated has processed the new count.
        if (!isUserScrolling && layoutItemCount != previous.lastProcessedItemCount && !isAtBottom) {
            return previous
        }
        return if (isAtBottom) {
            previous.copy(
                wasAtBottom = true,
                unreadNewCount = 0,
            )
        } else {
            previous.copy(wasAtBottom = false)
        }
    }

    fun onManualJumpToLatest(
        previous: TimelineScrollSnapshot,
        totalListItems: Int,
    ): TimelineScrollSnapshot = previous.copy(
        unreadNewCount = 0,
        wasAtBottom = true,
        lastProcessedItemCount = totalListItems,
    )
}

/**
 * Checks whether the viewport is currently at (or within [tolerancePx] of) the bottom
 * anchor item of the message list.
 */
fun LazyListState.isViewportAtBottom(tolerancePx: Int = 24): Boolean {
    if (!canScrollForward) return true
    val info = layoutInfo
    val total = info.totalItemsCount
    if (total == 0) return true
    val lastVisible = info.visibleItemsInfo.lastOrNull() ?: return false
    if (lastVisible.index < total - 1) return false
    val contentBottomLimit = info.viewportEndOffset - info.afterContentPadding
    val lastItemBottom = lastVisible.offset + lastVisible.size
    return lastItemBottom <= contentBottomLimit + tolerancePx
}

@Stable
class ChannelTimelineScrollEntry(
    val listState: LazyListState,
) {
    var snapshot by mutableStateOf(TimelineScrollSnapshot())
}

/**
 * Hoisted registry retaining per-channel [LazyListState] and scroll tracking across
 * responsive layout switches (Desktop <-> Compact), window resizes, and locale/scale updates.
 */
@Stable
class TimelineScrollRegistry(
    private val maxEntries: Int = 48,
) {
    private val entries = LinkedHashMap<String, ChannelTimelineScrollEntry>()

    fun getOrCreate(channelScopeKey: String, initialTotalItems: Int): ChannelTimelineScrollEntry {
        val existing = entries[channelScopeKey]
        if (existing != null) {
            return existing
        }
        val initialIndex = (initialTotalItems - 1).coerceAtLeast(0)
        val created = ChannelTimelineScrollEntry(
            listState = LazyListState(firstVisibleItemIndex = initialIndex),
        )
        entries[channelScopeKey] = created
        if (entries.size > maxEntries) {
            val oldestKey = entries.keys.firstOrNull { it != channelScopeKey }
            if (oldestKey != null) {
                entries.remove(oldestKey)
            }
        }
        return created
    }
}

@Composable
fun JumpToLatestButton(
    visible: Boolean,
    unreadNewCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val hasUnread = unreadNewCount > 0
    val label = if (hasUnread) {
        stringResource(Res.string.chat_jump_to_latest_new, unreadNewCount)
    } else {
        stringResource(Res.string.chat_jump_to_latest)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (hasUnread) colors.accent else colors.elevatedBg,
            border = if (hasUnread) null else BorderStroke(1.dp, colors.divider),
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .clickable(onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    color = if (hasUnread) Color.White else colors.textPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}
