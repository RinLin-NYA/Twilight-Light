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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil3.compose.AsyncImage
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertClassifier
import moe.asahinahotaru.twilight.light.protocol.alerts.SendShortcutMode
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.MAX_CHAT_MESSAGE_UTF16
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionProtocol
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogIndex
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiEntry
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerEntry
import moe.asahinahotaru.twilight.light.ui.components.MentionAutocompletePopup
import moe.asahinahotaru.twilight.light.ui.components.RoleplayIdentityBar
import moe.asahinahotaru.twilight.light.ui.components.StickerPickerPanel
import moe.asahinahotaru.twilight.light.ui.components.TwilightAutocompletePopupShell
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.LocalUiDensity
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconToggleButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightLoadingIndicator
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListGroup
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSelectableSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightTooltip
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightDpAsState
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightFloatAsState
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_mention
import twilight_light.shared.generated.resources.chat_preview_code
import twilight_light.shared.generated.resources.chat_preview_file
import twilight_light.shared.generated.resources.chat_preview_image
import twilight_light.shared.generated.resources.chat_preview_spoiler
import twilight_light.shared.generated.resources.chat_replying_to
import twilight_light.shared.generated.resources.chat_send
import twilight_light.shared.generated.resources.chat_stickers
import twilight_light.shared.generated.resources.chat_upload
import twilight_light.shared.generated.resources.composer_format_bold
import twilight_light.shared.generated.resources.composer_format_code
import twilight_light.shared.generated.resources.composer_format_italic
import twilight_light.shared.generated.resources.composer_format_quote
import twilight_light.shared.generated.resources.composer_format_spoiler
import twilight_light.shared.generated.resources.composer_format_strikethrough
import twilight_light.shared.generated.resources.composer_format_toolbar
import twilight_light.shared.generated.resources.composer_placeholder_dm
import twilight_light.shared.generated.resources.composer_placeholder_room
import twilight_light.shared.generated.resources.composer_redo
import twilight_light.shared.generated.resources.composer_undo
import kotlin.math.roundToInt

/**
 * Material 3 Expressive floating pill chat composer with integrated reply/roleplay/format
 * banners, floating emoji & sticker popup above the input bar, live syntax highlighting for
 * `@mentions`, `/commands`, and `<$SEKAI:...>`, unified [TwilightIconButton]/[TwilightIconToggleButton]
 * actions, and [MaterialTheme.motionScheme]-driven send animation.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatComposerBar(
    state: TwilightUiState,
    store: TwilightAppStore,
    isTouchPlatform: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val uiDensity = LocalUiDensity.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val hasActiveChannel = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> true
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoomId != null
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmId != null
    }
    if (!hasActiveChannel) return

    LaunchedEffect(state.showStickerPicker, isTouchPlatform) {
        if (isTouchPlatform && state.showStickerPicker) {
            keyboardController?.hide()
        }
    }

    val composerChannelKey = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> "pub:${state.activeRoomId}"
        WorkspaceSection.MANAGED_ROOMS -> "mgd:${state.activeManagedRoomId}"
        WorkspaceSection.DIRECT_MESSAGES -> "dm:${state.activeDmId}"
    }
    val textFieldState = rememberTextFieldState(initialText = state.draftText)
    val undoHistory = remember(composerChannelKey) { ComposerUndoHistory(state.draftText) }
    var undoVersion by remember(composerChannelKey) { mutableIntStateOf(0) }
    var applyingHistory by remember(composerChannelKey) { mutableStateOf(false) }
    var prevUploadPlaceholder by remember(composerChannelKey) { mutableStateOf<String?>(null) }

    LaunchedEffect(state.draftText, state.activeUploadPlaceholder, composerChannelKey) {
        val authoritativeDraft = store.state.value.draftText
        val prevPh = prevUploadPlaceholder
        val nextPh = state.activeUploadPlaceholder
        prevUploadPlaceholder = nextPh
        if (authoritativeDraft != textFieldState.text.toString()) {
            applyingHistory = true
            try {
                val previousText = textFieldState.text.toString()
                textFieldState.setTextAndPlaceCursorAtEnd(authoritativeDraft)
                if (prevPh != null && nextPh == null && prevPh in previousText && prevPh !in authoritativeDraft) {
                    val phStart = previousText.indexOf(prevPh)
                    val prefixBefore = previousText.substring(0, phStart)
                    val suffixAfter = previousText.substring(phStart + prevPh.length)
                    val replacement = if (authoritativeDraft.startsWith(prefixBefore) &&
                        authoritativeDraft.endsWith(suffixAfter) &&
                        authoritativeDraft.length >= prefixBefore.length + suffixAfter.length
                    ) {
                        authoritativeDraft.substring(prefixBefore.length, authoritativeDraft.length - suffixAfter.length)
                    } else {
                        ""
                    }
                    undoHistory.resolvePlaceholder(prevPh, replacement)
                } else if (authoritativeDraft.isEmpty()) {
                    undoHistory.reset("")
                } else {
                    undoHistory.recordProgrammaticEdit(authoritativeDraft)
                }
                undoVersion++
            } finally {
                applyingHistory = false
            }
        }
    }
    LaunchedEffect(textFieldState, composerChannelKey) {
        snapshotFlow {
            Triple(
                textFieldState.text.toString(),
                textFieldState.selection.start,
                textFieldState.selection.end,
            )
        }.collect { (editorText, selStart, selEnd) ->
            if (!applyingHistory) {
                undoHistory.recordUserEdit(editorText, selStart, selEnd)
                undoVersion++
            }
            if (editorText != store.state.value.draftText) {
                store.updateDraft(editorText)
            }
        }
    }

    fun applyProgrammaticDraft(updated: String, cursor: Int) {
        applyingHistory = true
        try {
            val clamped = cursor.coerceIn(0, updated.length)
            textFieldState.edit {
                replace(0, length, updated)
                selection = TextRange(clamped)
            }
            undoHistory.recordProgrammaticEdit(updated, clamped, clamped)
            undoVersion++
        } finally {
            applyingHistory = false
        }
        store.updateDraft(updated)
    }

    fun performUndo(): Boolean {
        val snap = undoHistory.undo() ?: return false
        applyingHistory = true
        try {
            textFieldState.edit {
                replace(0, length, snap.text)
                selection = TextRange(
                    snap.selectionStart.coerceIn(0, snap.text.length),
                    snap.selectionEnd.coerceIn(0, snap.text.length),
                )
            }
            undoVersion++
        } finally {
            applyingHistory = false
        }
        store.updateDraft(snap.text)
        return true
    }

    fun performRedo(): Boolean {
        val snap = undoHistory.redo() ?: return false
        applyingHistory = true
        try {
            textFieldState.edit {
                replace(0, length, snap.text)
                selection = TextRange(
                    snap.selectionStart.coerceIn(0, snap.text.length),
                    snap.selectionEnd.coerceIn(0, snap.text.length),
                )
            }
            undoVersion++
        } finally {
            applyingHistory = false
        }
        store.updateDraft(snap.text)
        return true
    }

    val currentText = textFieldState.text.toString()
    val cursorPos = textFieldState.selection.start.coerceIn(0, currentText.length)
    val activeMentionQuery = remember(currentText, cursorPos) {
        MentionProtocol.findActiveQuery(currentText, cursorPos)
    }
    val recentSenders = remember(state.messages) {
        state.messages.asReversed().map { msg ->
            ChatUserProfile(
                id = msg.senderId.orEmpty(),
                displayName = msg.senderName,
                authenticated = !msg.senderId.isNullOrBlank(),
                avatarUrl = msg.senderAvatarUrl,
            )
        }
    }
    val mentionCandidates = remember(
        activeMentionQuery,
        state.onlineMembers,
        state.offlineMembers,
        recentSenders,
        state.workspaceSection,
    ) {
        if (activeMentionQuery == null) {
            emptyList()
        } else {
            MentionProtocol.buildCandidates(
                onlineMembers = state.onlineMembers,
                offlineMembers = state.offlineMembers,
                recentSenders = recentSenders,
                allowEveryone = state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES,
                query = activeMentionQuery.query,
            )
        }
    }
    var selectedMentionIndex by remember(activeMentionQuery?.query, mentionCandidates.size) {
        mutableIntStateOf(0)
    }

    fun acceptMentionCandidate(candidate: MentionCandidate) {
        val text = textFieldState.text.toString()
        val cursor = textFieldState.selection.start.coerceIn(0, text.length)
        val query = MentionProtocol.findActiveQuery(text, cursor) ?: activeMentionQuery ?: return
        val (updatedText, nextCursor) = MentionProtocol.applyCandidate(text, query, candidate)
        applyProgrammaticDraft(updatedText, nextCursor)
    }

    val activeEmojiTrigger = remember(currentText, cursorPos, activeMentionQuery) {
        if (activeMentionQuery != null) null else findInlineTrigger(currentText, cursorPos, ':')
    }
    val emojiCandidates = remember(activeEmojiTrigger, state.emojiCatalog) {
        val q = activeEmojiTrigger?.second ?: return@remember emptyList()
        if (q.isEmpty()) emptyList() else state.emojiCatalog.search(q, limit = 8)
    }
    var selectedEmojiIndex by remember(activeEmojiTrigger?.second, emojiCandidates.size) {
        mutableIntStateOf(0)
    }
    fun acceptEmojiCandidate(entry: EmojiEntry) {
        val text = textFieldState.text.toString()
        val cursor = textFieldState.selection.start.coerceIn(0, text.length)
        val trigger = findInlineTrigger(text, cursor, ':') ?: activeEmojiTrigger ?: return
        val start = trigger.first.coerceIn(0, cursor)
        val insertion = ":${entry.shortcode}: "
        val updated = text.substring(0, start) + insertion + text.substring(cursor)
        val nextCursor = start + insertion.length
        applyProgrammaticDraft(updated, nextCursor)
    }

    val activeStickerTrigger = remember(currentText, cursorPos, activeMentionQuery, activeEmojiTrigger) {
        if (activeMentionQuery != null || activeEmojiTrigger != null) null else findInlineTrigger(currentText, cursorPos, '[')
    }
    val stickerCandidates = remember(activeStickerTrigger, state.stickers) {
        val q = activeStickerTrigger?.second?.lowercase() ?: return@remember emptyList()
        if (q.isEmpty() || state.stickers.isEmpty()) {
            emptyList()
        } else {
            state.stickers.filter { item ->
                item.searchKey.contains(q) ||
                    EmojiCatalogIndex.stickerCategoryLabel(item.category).lowercase().contains(q)
            }.take(6)
        }
    }
    var selectedStickerIndex by remember(activeStickerTrigger?.second, stickerCandidates.size) {
        mutableIntStateOf(0)
    }
    fun acceptStickerCandidate(entry: StickerEntry) {
        val text = textFieldState.text.toString()
        val cursor = textFieldState.selection.start.coerceIn(0, text.length)
        val trigger = findInlineTrigger(text, cursor, '[') ?: activeStickerTrigger ?: return
        val start = trigger.first.coerceIn(0, cursor)
        val insertion = "[${entry.code}] "
        val updated = text.substring(0, start) + insertion + text.substring(cursor)
        val nextCursor = start + insertion.length
        applyProgrammaticDraft(updated, nextCursor)
    }

    var showFormatToolbar by remember(state.chatDisplayPreferences.expandFormatToolbarByDefault) {
        mutableStateOf(state.chatDisplayPreferences.expandFormatToolbarByDefault)
    }

    fun wrapSelection(prefix: String, suffix: String = prefix) {
        val text = textFieldState.text.toString()
        val sel = textFieldState.selection
        val start = minOf(sel.start, sel.end).coerceIn(0, text.length)
        val end = maxOf(sel.start, sel.end).coerceIn(start, text.length)
        val selected = text.substring(start, end)
        val updated = text.substring(0, start) + prefix + selected + suffix + text.substring(end)
        val nextCursor = if (selected.isEmpty()) start + prefix.length else start + prefix.length + selected.length + suffix.length
        applyProgrammaticDraft(updated, nextCursor)
    }

    fun prefixCurrentLine(prefix: String) {
        val text = textFieldState.text.toString()
        val cursor = textFieldState.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val updated = text.substring(0, lineStart) + prefix + text.substring(lineStart)
        val nextCursor = cursor + prefix.length
        applyProgrammaticDraft(updated, nextCursor)
    }

    val placeholderText = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> stringResource(Res.string.composer_placeholder_room, state.activeRoom.name)
        WorkspaceSection.MANAGED_ROOMS -> stringResource(
            Res.string.composer_placeholder_room,
            state.activeManagedRoom?.name.orEmpty(),
        )
        WorkspaceSection.DIRECT_MESSAGES -> {
            val dmPeer = state.activeDmConversation?.peer
            stringResource(
                Res.string.composer_placeholder_dm,
                dmPeer?.displayName?.ifBlank { dmPeer.id }.orEmpty(),
            )
        }
    }

    val effectiveLen = ChatRoomProtocol.utf16Length(state.draftText) + state.effectiveRoleplayPrefixLength
    val tooLong = effectiveLen > MAX_CHAT_MESSAGE_UTF16
    val canSend = state.draftText.isNotBlank() && !tooLong
    val showCounter = effectiveLen >= 180

    val primaryColor = colorScheme.primary
    val highlightTransformation = remember(primaryColor) {
        ComposerHighlightTransformation(primaryColor)
    }

    val composerFocusRequester = remember { FocusRequester() }

    fun insertMentionTrigger() {
        val text = textFieldState.text.toString()
        val cursor = textFieldState.selection.start.coerceIn(0, text.length)
        val before = text.substring(0, cursor)
        val after = text.substring(cursor)
        val prefix = if (before.isNotEmpty() && !before.last().isWhitespace()) " @" else "@"
        val updated = "$before$prefix$after"
        val nextCursor = before.length + prefix.length
        applyProgrammaticDraft(updated, nextCursor)
        if (state.showStickerPicker) {
            store.setShowStickerPicker(false)
        }
        try {
            composerFocusRequester.requestFocus()
            keyboardController?.show()
        } catch (_: Exception) {
            // Best-effort focus & keyboard request
        }
    }

    val hasComposerHeader = state.replyTarget != null || showFormatToolbar || state.isInRoleplayRoom
    val composerShape = if (hasComposerHeader) MaterialTheme.shapes.large else MaterialTheme.shapes.extraLarge
    var composerCardHeightPx by remember { mutableIntStateOf(0) }
    val popupGapPx = with(density) { if (isTouchPlatform) 6.dp.roundToPx() else 10.dp.roundToPx() }
    val contentSizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    val horizontalInset = if (isTouchPlatform) 14.dp else 12.dp

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        if (activeMentionQuery != null && mentionCandidates.isNotEmpty()) {
            Box(modifier = Modifier.padding(horizontal = horizontalInset, vertical = 4.dp)) {
                MentionAutocompletePopup(
                    candidates = mentionCandidates,
                    selectedIndex = selectedMentionIndex.coerceIn(0, mentionCandidates.lastIndex),
                    onSelect = ::acceptMentionCandidate,
                )
            }
        } else if (emojiCandidates.isNotEmpty()) {
            Box(modifier = Modifier.padding(horizontal = horizontalInset, vertical = 4.dp)) {
                InlineEmojiAutocompletePopup(
                    candidates = emojiCandidates,
                    selectedIndex = selectedEmojiIndex.coerceIn(0, emojiCandidates.lastIndex),
                    onSelect = ::acceptEmojiCandidate,
                )
            }
        } else if (stickerCandidates.isNotEmpty()) {
            Box(modifier = Modifier.padding(horizontal = horizontalInset, vertical = 4.dp)) {
                InlineStickerAutocompletePopup(
                    candidates = stickerCandidates,
                    selectedIndex = selectedStickerIndex.coerceIn(0, stickerCandidates.lastIndex),
                    onSelect = ::acceptStickerCandidate,
                )
            }
        }

        // Canvas-matched vertical fade scrim behind the floating composer so timeline messages
        // never peek under/around the rounded pill — even when the soft keyboard (IME) is open.
        // Applying imePadding() before the gradient keeps the fade anchored to the composer height
        // rather than stretching across the keyboard inset.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .background(
                    Brush.verticalGradient(
                        0.0f to colorScheme.surface.copy(alpha = 0f),
                        0.20f to colorScheme.surface.copy(alpha = 0.96f),
                        0.38f to colorScheme.surface,
                        1.0f to colorScheme.surface,
                    ),
                )
                .navigationBarsPadding()
                .padding(
                    start = horizontalInset,
                    end = horizontalInset,
                    top = 12.dp,
                    bottom = 10.dp,
                ),
        ) {
            if (state.showStickerPicker) {
                Popup(
                    alignment = if (isTouchPlatform) Alignment.BottomCenter else Alignment.BottomEnd,
                    offset = IntOffset(0, -(composerCardHeightPx + popupGapPx)),
                    onDismissRequest = { store.setShowStickerPicker(false) },
                    properties = PopupProperties(focusable = true),
                ) {
                    StickerPickerPanel(
                        stickers = state.stickers,
                        loading = state.stickersLoading,
                        onSelect = store::insertStickerIntoDraft,
                        emojiCatalog = state.emojiCatalog,
                        onSelectEmoji = store::insertEmojiIntoDraft,
                        isTouchPlatform = isTouchPlatform,
                        onDismiss = { store.setShowStickerPicker(false) },
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { composerCardHeightPx = it.height },
                shape = composerShape,
                color = colorScheme.surfaceContainer,
                contentColor = colorScheme.onSurface,
                shadowElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = contentSizeSpec),
                ) {
                    // Integrated Reply header
                    state.replyTarget?.let { target ->
                        val replyPrefix = stringResource(Res.string.chat_replying_to, target.senderName)
                        val replyExcerpt = MessageAlertClassifier.plainPreview(
                            rawContent = target.content,
                            maxLen = 48,
                            spoilerPlaceholder = stringResource(Res.string.chat_preview_spoiler),
                            imagePlaceholder = stringResource(Res.string.chat_preview_image),
                            filePlaceholder = stringResource(Res.string.chat_preview_file),
                            codePlaceholder = stringResource(Res.string.chat_preview_code),
                        )
                        val replyAnnotated: AnnotatedString = remember(
                            replyPrefix,
                            replyExcerpt,
                            colorScheme.onSurface,
                            colorScheme.onSurfaceVariant,
                        ) {
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)) {
                                    append(replyPrefix)
                                }
                                if (replyExcerpt.isNotBlank()) {
                                    withStyle(SpanStyle(color = colorScheme.onSurfaceVariant)) {
                                        append(": ")
                                        append(replyExcerpt)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = TwilightIcons.Reply,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = replyAnnotated,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TwilightIconButton(
                                onClick = { store.setReplyTarget(null) },
                                icon = TwilightIcons.Close,
                                contentDescription = stringResource(Res.string.action_close),
                                compact = true,
                                iconSize = 15.dp,
                            )
                        }
                    }

                    // Integrated Roleplay identity strip
                    if (state.isInRoleplayRoom) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp),
                        ) {
                            RoleplayIdentityBar(
                                serverProfile = state.activeServer,
                                selfDisplayName = state.activeDisplayName,
                                selfAvatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                                activeRole = state.roleplayActiveRole,
                                onOpenSelector = { store.setShowRoleplayDialog(true) },
                                onClearRole = { store.selectRoleplayRole(null) },
                            )
                        }
                    }

                    // Integrated Material Symbols Rounded Markdown formatting strip (with scrollable Undo / Redo)
                    TwilightAnimatedVisibility(visible = showFormatToolbar, expandVertically = true, fast = true) {
                        val canUndoNow = remember(undoVersion) { undoHistory.canUndo }
                        val canRedoNow = remember(undoVersion) { undoHistory.canRedo }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CompositionLocalProvider(
                                LocalMinimumInteractiveComponentSize provides if (isTouchPlatform) 38.dp else Dp.Unspecified,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TwilightIconButton(
                                        onClick = { wrapSelection("**") },
                                        icon = TwilightIcons.FormatBold,
                                        contentDescription = stringResource(Res.string.composer_format_bold),
                                        compact = true,
                                        iconSize = 18.dp,
                                    )
                                    TwilightIconButton(
                                        onClick = { wrapSelection("*") },
                                        icon = TwilightIcons.FormatItalic,
                                        contentDescription = stringResource(Res.string.composer_format_italic),
                                        compact = true,
                                        iconSize = 18.dp,
                                    )
                                    TwilightIconButton(
                                        onClick = { wrapSelection("~~") },
                                        icon = TwilightIcons.FormatStrikethrough,
                                        contentDescription = stringResource(Res.string.composer_format_strikethrough),
                                        compact = true,
                                        iconSize = 18.dp,
                                    )
                                    TwilightIconButton(
                                        onClick = { wrapSelection("||") },
                                        icon = TwilightIcons.VisibilityOff,
                                        contentDescription = stringResource(Res.string.composer_format_spoiler),
                                        compact = true,
                                        iconSize = 18.dp,
                                    )
                                    TwilightIconButton(
                                        onClick = { wrapSelection("`") },
                                        icon = TwilightIcons.Code,
                                        contentDescription = stringResource(Res.string.composer_format_code),
                                        compact = true,
                                        iconSize = 18.dp,
                                    )
                                    TwilightIconButton(
                                        onClick = { prefixCurrentLine("> ") },
                                        icon = TwilightIcons.FormatQuote,
                                        contentDescription = stringResource(Res.string.composer_format_quote),
                                        compact = true,
                                        iconSize = 18.dp,
                                    )
                                    if (isTouchPlatform) {
                                        TwilightIconButton(
                                            onClick = ::insertMentionTrigger,
                                            icon = TwilightIcons.AlternateEmail,
                                            contentDescription = stringResource(Res.string.action_mention),
                                            compact = true,
                                            iconSize = 18.dp,
                                        )
                                    }
                                    VerticalDivider(
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .height(18.dp),
                                        color = colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    )
                                    TwilightIconButton(
                                        onClick = { performUndo() },
                                        icon = TwilightIcons.Undo,
                                        contentDescription = stringResource(Res.string.composer_undo),
                                        enabled = canUndoNow,
                                        compact = true,
                                        iconSize = 18.dp,
                                    )
                                    TwilightIconButton(
                                        onClick = { performRedo() },
                                        icon = TwilightIcons.Redo,
                                        contentDescription = stringResource(Res.string.composer_redo),
                                        enabled = canRedoNow,
                                        compact = true,
                                        iconSize = 18.dp,
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = colorScheme.outlineVariant.copy(alpha = 0.45f),
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                    }

                    val isComposerLocked = (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS &&
                        state.activeManagedRoom?.status == "archived") ||
                        (state.workspaceSection == WorkspaceSection.DIRECT_MESSAGES &&
                            state.activeDmConversation?.let { dm ->
                                dm.state == "rejected" ||
                                    dm.refuseIncoming ||
                                    (dm.state == "pending" && dm.initiator != state.activeSlot.accountKey)
                            } == true)

                    val uploadSupported = state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS
                    val uploadProgress = state.uploadProgress
                    val uploadEnabled = uploadSupported && uploadProgress == null && !isComposerLocked
                    val sendButtonSize = uiDensity.composerButtonSize

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (isTouchPlatform) 54.dp else 48.dp, max = 164.dp),
                    ) {
                        CompositionLocalProvider(
                            LocalMinimumInteractiveComponentSize provides if (isTouchPlatform) sendButtonSize else Dp.Unspecified,
                        ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = if (isTouchPlatform) 54.dp else 48.dp)
                                .padding(
                                    horizontal = if (isTouchPlatform) 6.dp else 6.dp,
                                    vertical = if (isTouchPlatform) 6.dp else 4.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isTouchPlatform) 2.dp else 2.dp),
                        ) {
                            // Attachment upload button / progress
                            if (uploadProgress != null) {
                                Box(
                                    modifier = Modifier.size(sendButtonSize),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (uploadProgress <= 0.01f) {
                                        TwilightLoadingIndicator(size = 24.dp)
                                    } else {
                                        CircularProgressIndicator(
                                            progress = { uploadProgress.coerceIn(0f, 1f) },
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp,
                                            color = colorScheme.primary,
                                        )
                                        Text(
                                            text = "${(uploadProgress * 100f).roundToInt()}",
                                            color = colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            } else {
                                TwilightIconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        store.pickAndUploadFile()
                                    },
                                    icon = TwilightIcons.Add,
                                    contentDescription = stringResource(Res.string.chat_upload),
                                    enabled = uploadEnabled,
                                    iconSize = 21.dp,
                                )
                            }

                            // Frameless multiline BasicTextField with live @mention & /command highlighting
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(
                                        start = if (isTouchPlatform) 2.dp else 6.dp,
                                        end = 2.dp,
                                        top = 6.dp,
                                        bottom = 6.dp,
                                    ),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (currentText.isEmpty()) {
                                    Text(
                                        text = placeholderText,
                                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    state = textFieldState,
                                    enabled = !isComposerLocked,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = if (isComposerLocked) {
                                            colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        } else {
                                            colorScheme.onSurface
                                        },
                                    ),
                                    cursorBrush = SolidColor(colorScheme.primary),
                                    outputTransformation = highlightTransformation,
                                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 5),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(composerFocusRequester)
                                        .onPreviewKeyEvent { keyEvent ->
                                            if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                                            if (activeMentionQuery != null && mentionCandidates.isNotEmpty()) {
                                                when (keyEvent.key) {
                                                    Key.DirectionDown -> {
                                                        selectedMentionIndex = (selectedMentionIndex + 1) % mentionCandidates.size
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    Key.DirectionUp -> {
                                                        selectedMentionIndex =
                                                            (selectedMentionIndex - 1 + mentionCandidates.size) % mentionCandidates.size
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    Key.Tab, Key.Enter -> {
                                                        val target = mentionCandidates[
                                                            selectedMentionIndex.coerceIn(0, mentionCandidates.lastIndex),
                                                        ]
                                                        acceptMentionCandidate(target)
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    Key.Escape -> {
                                                        val escaped = "$currentText "
                                                        textFieldState.setTextAndPlaceCursorAtEnd(escaped)
                                                        store.updateDraft(escaped)
                                                        return@onPreviewKeyEvent true
                                                    }
                                                }
                                            } else if (emojiCandidates.isNotEmpty()) {
                                                when (keyEvent.key) {
                                                    Key.DirectionDown -> {
                                                        selectedEmojiIndex = (selectedEmojiIndex + 1) % emojiCandidates.size
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    Key.DirectionUp -> {
                                                        selectedEmojiIndex =
                                                            (selectedEmojiIndex - 1 + emojiCandidates.size) % emojiCandidates.size
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    Key.Tab, Key.Enter -> {
                                                        acceptEmojiCandidate(emojiCandidates[selectedEmojiIndex.coerceIn(0, emojiCandidates.lastIndex)])
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    Key.Escape -> {
                                                        val escaped = "$currentText "
                                                        textFieldState.setTextAndPlaceCursorAtEnd(escaped)
                                                        store.updateDraft(escaped)
                                                        return@onPreviewKeyEvent true
                                                    }
                                                }
                                            } else if (stickerCandidates.isNotEmpty()) {
                                                when (keyEvent.key) {
                                                    Key.DirectionDown -> {
                                                        selectedStickerIndex = (selectedStickerIndex + 1) % stickerCandidates.size
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    Key.DirectionUp -> {
                                                        selectedStickerIndex =
                                                            (selectedStickerIndex - 1 + stickerCandidates.size) % stickerCandidates.size
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    Key.Tab, Key.Enter -> {
                                                        acceptStickerCandidate(stickerCandidates[selectedStickerIndex.coerceIn(0, stickerCandidates.lastIndex)])
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    Key.Escape -> {
                                                        val escaped = "$currentText "
                                                        textFieldState.setTextAndPlaceCursorAtEnd(escaped)
                                                        store.updateDraft(escaped)
                                                        return@onPreviewKeyEvent true
                                                    }
                                                }
                                            }

                                            if (keyEvent.key == Key.Escape) {
                                                if (state.showStickerPicker) {
                                                    store.setShowStickerPicker(false)
                                                    return@onPreviewKeyEvent true
                                                }
                                                if (state.replyTarget != null) {
                                                    store.setReplyTarget(null)
                                                    return@onPreviewKeyEvent true
                                                }
                                            }

                                            val mod = keyEvent.isCtrlPressed || keyEvent.isMetaPressed
                                            if (mod && !isComposerLocked) {
                                                when {
                                                    keyEvent.key == Key.Z && !keyEvent.isShiftPressed -> {
                                                        performUndo()
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    (keyEvent.key == Key.Y && !keyEvent.isShiftPressed) ||
                                                        (keyEvent.key == Key.Z && keyEvent.isShiftPressed) -> {
                                                        performRedo()
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    keyEvent.key == Key.B -> {
                                                        wrapSelection("**")
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    keyEvent.key == Key.I -> {
                                                        wrapSelection("*")
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    keyEvent.key == Key.X && keyEvent.isShiftPressed -> {
                                                        wrapSelection("~~")
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    keyEvent.key == Key.E -> {
                                                        wrapSelection("`")
                                                        return@onPreviewKeyEvent true
                                                    }
                                                }
                                            }

                                            if (keyEvent.key == Key.V && (keyEvent.isCtrlPressed || keyEvent.isMetaPressed)) {
                                                return@onPreviewKeyEvent if (store.hasClipboardMedia()) {
                                                    store.pasteClipboardMedia()
                                                    true
                                                } else {
                                                    false
                                                }
                                            }

                                            val sendShortcut = state.chatDisplayPreferences.sendShortcut
                                            val triggerSend = when (sendShortcut) {
                                                SendShortcutMode.ENTER_TO_SEND ->
                                                    keyEvent.key == Key.Enter && !keyEvent.isShiftPressed
                                                SendShortcutMode.CTRL_ENTER_TO_SEND ->
                                                    keyEvent.key == Key.Enter && (keyEvent.isCtrlPressed || keyEvent.isMetaPressed)
                                            }
                                            if (triggerSend) {
                                                if (canSend) {
                                                    store.sendCurrentDraft()
                                                }
                                                true
                                            } else {
                                                false
                                            }
                                        },
                                )
                            }

                            // Formatting toolbar toggle button
                            TwilightIconToggleButton(
                                checked = showFormatToolbar,
                                onCheckedChange = { showFormatToolbar = it },
                                icon = TwilightIcons.TextFormat,
                                contentDescription = stringResource(Res.string.composer_format_toolbar),
                                tonal = showFormatToolbar,
                            )

                            // Mention '@' trigger button: smoothly collapses on mobile while typing to give the text field breathing room
                            // (still reachable by typing '@' or opening the formatting bar).
                            val showInlineMention = !isTouchPlatform || state.draftText.isBlank()
                            val mentionSlotWidth by animateTwilightDpAsState(
                                targetValue = if (showInlineMention) sendButtonSize else 0.dp,
                                fast = true,
                            )
                            val mentionScale by animateTwilightFloatAsState(
                                targetValue = if (showInlineMention) 1f else 0f,
                                fast = true,
                            )
                            if (mentionSlotWidth > 1.dp) {
                                Box(
                                    modifier = Modifier
                                        .width(mentionSlotWidth)
                                        .height(sendButtonSize)
                                        .graphicsLayer {
                                            scaleX = mentionScale
                                            scaleY = mentionScale
                                            alpha = mentionScale.coerceIn(0f, 1f)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TwilightIconToggleButton(
                                        checked = activeMentionQuery != null,
                                        onCheckedChange = { insertMentionTrigger() },
                                        icon = TwilightIcons.AlternateEmail,
                                        contentDescription = stringResource(Res.string.action_mention),
                                        tonal = activeMentionQuery != null,
                                    )
                                }
                            }

                            // Floating Sticker & Emoji popup toggle button
                            TwilightIconToggleButton(
                                checked = state.showStickerPicker,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    store.toggleStickerPicker()
                                },
                                icon = TwilightIcons.Sticker,
                                contentDescription = stringResource(Res.string.chat_stickers),
                                tonal = state.showStickerPicker,
                            )

                            // Expressive FilledIconButton send action
                            val showSendSlot = !isTouchPlatform || state.draftText.isNotBlank()
                            val sendSlotWidth by animateTwilightDpAsState(
                                targetValue = if (showSendSlot) sendButtonSize else 0.dp,
                                fast = true,
                            )
                            val sendScale by animateTwilightFloatAsState(
                                targetValue = if (showSendSlot) 1f else 0f,
                                fast = true,
                            )
                            if (sendSlotWidth > 1.dp) {
                                Box(
                                    modifier = Modifier
                                        .width(sendSlotWidth)
                                        .height(sendButtonSize),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TwilightTooltip(tooltip = stringResource(Res.string.chat_send)) {
                                        FilledIconButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                store.sendCurrentDraft()
                                            },
                                            enabled = canSend && !isComposerLocked,
                                            shape = CircleShape,
                                            colors = IconButtonDefaults.filledIconButtonColors(
                                                containerColor = colorScheme.primary,
                                                contentColor = colorScheme.onPrimary,
                                                disabledContainerColor = colorScheme.surfaceContainerHighest,
                                                disabledContentColor = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                            ),
                                            modifier = Modifier
                                                .size(sendButtonSize)
                                                .then(if (canSend && !isComposerLocked) Modifier.handCursor() else Modifier)
                                                .graphicsLayer {
                                                    scaleX = sendScale
                                                    scaleY = sendScale
                                                    alpha = sendScale.coerceIn(0f, 1f)
                                                },
                                        ) {
                                            Icon(
                                                imageVector = TwilightIcons.Send,
                                                contentDescription = stringResource(Res.string.chat_send),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }

                        if (showCounter) {
                            Text(
                                text = "${MAX_CHAT_MESSAGE_UTF16 - effectiveLen}",
                                color = if (tooLong) colorScheme.error else colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(end = 14.dp, top = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private class ComposerHighlightTransformation(
    private val accentColor: Color,
) : OutputTransformation {
    private val highlightRegex = Regex(
        "(<\\\$SEKAI:[^>]+>|(?<=^|\\s)@[^\\s]+|^/[a-zA-Z0-9_-]+)",
    )

    override fun TextFieldBuffer.transformOutput() {
        val raw = asCharSequence()
        if (raw.isEmpty()) return
        val spanStyle = SpanStyle(
            color = accentColor,
            fontWeight = FontWeight.SemiBold,
            background = accentColor.copy(alpha = 0.14f),
        )
        for (match in highlightRegex.findAll(raw)) {
            addStyle(spanStyle, match.range.first, match.range.last + 1)
        }
    }
}

private fun findInlineTrigger(text: String, cursorPos: Int, triggerChar: Char): Pair<Int, String>? {
    if (cursorPos <= 0 || cursorPos > text.length) return null
    val prefix = text.substring(0, cursorPos)
    val triggerIdx = prefix.lastIndexOf(triggerChar)
    if (triggerIdx < 0) return null
    if (triggerIdx > 0 && !prefix[triggerIdx - 1].isWhitespace()) return null
    val query = prefix.substring(triggerIdx + 1)
    if (query.any { it.isWhitespace() || it == ':' || it == ']' }) return null
    return triggerIdx to query
}

@Composable
private fun InlineEmojiAutocompletePopup(
    candidates: List<EmojiEntry>,
    selectedIndex: Int,
    onSelect: (EmojiEntry) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    TwilightAutocompletePopupShell {
        TwilightSegmentedListGroup {
            candidates.forEachIndexed { idx, entry ->
                val selected = idx == selectedIndex
                TwilightSelectableSegmentedListItem(
                    index = idx,
                    count = candidates.size,
                    selected = selected,
                    onClick = { onSelect(entry) },
                    containerColor = colorScheme.surfaceContainer,
                    leadingContent = {
                        AsyncImage(
                            model = entry.url,
                            contentDescription = ":${entry.shortcode}:",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    headlineContent = {
                        Text(
                            text = ":${entry.shortcode}:",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    trailingContent = {
                        Text(
                            text = EmojiCatalogIndex.categoryDisplayLabel(entry.category),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun InlineStickerAutocompletePopup(
    candidates: List<StickerEntry>,
    selectedIndex: Int,
    onSelect: (StickerEntry) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    TwilightAutocompletePopupShell {
        TwilightSegmentedListGroup {
            candidates.forEachIndexed { idx, entry ->
                val selected = idx == selectedIndex
                TwilightSelectableSegmentedListItem(
                    index = idx,
                    count = candidates.size,
                    selected = selected,
                    onClick = { onSelect(entry) },
                    containerColor = colorScheme.surfaceContainer,
                    leadingContent = {
                        AsyncImage(
                            model = entry.imageUrl,
                            contentDescription = entry.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(30.dp),
                        )
                    },
                    headlineContent = {
                        Text(
                            text = "[${entry.code}]",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    trailingContent = {
                        Text(
                            text = EmojiCatalogIndex.stickerCategoryLabel(entry.category),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                )
            }
        }
    }
}
