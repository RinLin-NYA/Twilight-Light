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
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.alerts.SendShortcutMode
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.MAX_CHAT_MESSAGE_UTF16
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionProtocol
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogIndex
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiEntry
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerEntry
import moe.asahinahotaru.twilight.light.ui.components.MentionAutocompletePopup
import moe.asahinahotaru.twilight.light.ui.components.RoleplayIdentityBar
import moe.asahinahotaru.twilight.light.ui.components.StickerPickerPanel
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_mention
import twilight_light.shared.generated.resources.chat_replying_to
import twilight_light.shared.generated.resources.chat_send
import twilight_light.shared.generated.resources.chat_stickers
import twilight_light.shared.generated.resources.chat_upload
import twilight_light.shared.generated.resources.composer_placeholder_dm
import twilight_light.shared.generated.resources.composer_placeholder_room
import kotlin.math.roundToInt

/**
 * Modern Discord-style unified rounded capsule chat composer with live syntax highlighting
 * for `@mentions` and `/commands`, seamless top reply/roleplay strips, circular `+` attachment
 * button, vector action icons, and unobtrusive character counter above 180 chars.
 */
@Composable
fun ChatComposerBar(
    state: TwilightUiState,
    store: TwilightAppStore,
    isTouchPlatform: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val hasActiveChannel = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> true
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoomId != null
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmId != null
    }
    if (!hasActiveChannel) return

    // Learn OS keyboard height on mobile so switching to the sticker/emoji sheet feels seamless
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    var rememberedImeHeightDp by remember { mutableStateOf(280.dp) }
    LaunchedEffect(imeBottomPx) {
        val imeDp = with(density) { imeBottomPx.toDp() }
        if (imeDp >= 180.dp) {
            rememberedImeHeightDp = imeDp.coerceIn(240.dp, 360.dp)
        }
    }
    LaunchedEffect(state.showStickerPicker, isTouchPlatform) {
        if (isTouchPlatform && state.showStickerPicker) {
            keyboardController?.hide()
        }
    }

    val textFieldState = rememberTextFieldState(initialText = state.draftText)
    LaunchedEffect(state.draftText) {
        val authoritativeDraft = store.state.value.draftText
        if (authoritativeDraft != textFieldState.text.toString()) {
            textFieldState.setTextAndPlaceCursorAtEnd(authoritativeDraft)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { editorText ->
            if (editorText != store.state.value.draftText) {
                store.updateDraft(editorText)
            }
        }
    }

    val currentText = textFieldState.text.toString()
    val cursorPos = textFieldState.selection.start.coerceIn(0, currentText.length)
    val activeMentionQuery = remember(currentText, cursorPos) {
        MentionProtocol.findActiveQuery(currentText, cursorPos)
    }
    val recentSenders = remember(state.messages) {
        state.messages.asReversed().map { msg ->
            moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile(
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
        textFieldState.edit {
            replace(0, length, updatedText)
            selection = TextRange(nextCursor.coerceIn(0, updatedText.length))
        }
        store.updateDraft(updatedText)
    }

    // Inline :emoji autocomplete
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
        textFieldState.edit {
            replace(0, length, updated)
            selection = TextRange(nextCursor.coerceIn(0, updated.length))
        }
        store.updateDraft(updated)
    }

    // Inline [sticker autocomplete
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
        textFieldState.edit {
            replace(0, length, updated)
            selection = TextRange(nextCursor.coerceIn(0, updated.length))
        }
        store.updateDraft(updated)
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
        textFieldState.edit {
            replace(0, length, updated)
            selection = TextRange(nextCursor.coerceIn(0, updated.length))
        }
        store.updateDraft(updated)
    }

    fun prefixCurrentLine(prefix: String) {
        val text = textFieldState.text.toString()
        val cursor = textFieldState.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val updated = text.substring(0, lineStart) + prefix + text.substring(lineStart)
        val nextCursor = cursor + prefix.length
        textFieldState.edit {
            replace(0, length, updated)
            selection = TextRange(nextCursor.coerceIn(0, updated.length))
        }
        store.updateDraft(updated)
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

    val highlightTransformation = remember(colors.accent) {
        ComposerHighlightTransformation(colors.accent)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.26f to colors.chatBg.copy(alpha = 0.88f),
                    1f to colors.chatBg,
                ),
            )
            .navigationBarsPadding()
            .then(if (isTouchPlatform && state.showStickerPicker) Modifier else Modifier.imePadding())
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp)
            .animateContentSize(animationSpec = if (reduceMotion) snap() else tween(180)),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!isTouchPlatform) {
            AnimatedVisibility(visible = state.showStickerPicker) {
                StickerPickerPanel(
                    stickers = state.stickers,
                    loading = state.stickersLoading,
                    onSelect = store::insertStickerIntoDraft,
                    emojiCatalog = state.emojiCatalog,
                    onSelectEmoji = store::insertEmojiIntoDraft,
                    isTouchPlatform = false,
                )
            }
        }

        if (activeMentionQuery != null && mentionCandidates.isNotEmpty()) {
            MentionAutocompletePopup(
                candidates = mentionCandidates,
                selectedIndex = selectedMentionIndex.coerceIn(0, mentionCandidates.lastIndex),
                onSelect = ::acceptMentionCandidate,
            )
        } else if (emojiCandidates.isNotEmpty()) {
            InlineEmojiAutocompletePopup(
                candidates = emojiCandidates,
                selectedIndex = selectedEmojiIndex.coerceIn(0, emojiCandidates.lastIndex),
                onSelect = ::acceptEmojiCandidate,
            )
        } else if (stickerCandidates.isNotEmpty()) {
            InlineStickerAutocompletePopup(
                candidates = stickerCandidates,
                selectedIndex = selectedStickerIndex.coerceIn(0, stickerCandidates.lastIndex),
                onSelect = ::acceptStickerCandidate,
            )
        }

        AnimatedVisibility(visible = showFormatToolbar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.sidebarBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FormatToolbarChip(label = "B", bold = true) { wrapSelection("**") }
                FormatToolbarChip(label = "I", italic = true) { wrapSelection("*") }
                FormatToolbarChip(label = "S", strike = true) { wrapSelection("~~") }
                FormatToolbarChip(label = "||") { wrapSelection("||") }
                FormatToolbarChip(label = "</>", mono = true) { wrapSelection("`") }
                FormatToolbarChip(label = "> Quote") { prefixCurrentLine("> ") }
            }
        }

        // Attached Reply preview bar
        state.replyTarget?.let { target ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.sidebarBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = TwilightIcons.Reply,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "${stringResource(Res.string.chat_replying_to, target.senderName)}: ${target.content.take(48)}",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = TwilightIcons.Close,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .handCursor()
                        .clickable { store.setReplyTarget(null) },
                )
            }
        }

        if (state.isInRoleplayRoom) {
            RoleplayIdentityBar(
                serverProfile = state.activeServer,
                selfDisplayName = state.activeDisplayName,
                selfAvatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                activeRole = state.roleplayActiveRole,
                onOpenSelector = { store.setShowRoleplayDialog(true) },
                onClearRole = { store.selectRoleplayRole(null) },
            )
        }

        // Main unified rounded capsule (morphs smoothly when reply/format strips attach)
        val hasAttachedBanner = state.replyTarget != null || showFormatToolbar || state.isInRoleplayRoom
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(if (hasAttachedBanner) 20.dp else 26.dp),
            color = colors.elevatedBg,
            shadowElevation = 4.dp,
            border = BorderStroke(
                width = 1.dp,
                color = if (tooLong) colors.danger.copy(alpha = 0.75f) else colors.divider.copy(alpha = 0.55f),
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp, max = 160.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Left circular + attachment upload button (enabled only in public rooms)
                val uploadSupported = state.workspaceSection == WorkspaceSection.PUBLIC_ROOMS
                val uploadProgress = state.uploadProgress
                val uploadEnabled = uploadSupported && uploadProgress == null
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.highestBg.copy(alpha = if (uploadSupported) 0.7f else 0.3f))
                        .then(if (uploadEnabled) Modifier.handCursor() else Modifier)
                        .clickable(enabled = uploadEnabled) { store.pickAndUploadFile() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (uploadProgress != null) {
                        CircularProgressIndicator(
                            progress = { uploadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = colors.accent,
                        )
                        Text(
                            text = "${(uploadProgress * 100f).roundToInt()}",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    } else {
                        Icon(
                            imageVector = TwilightIcons.Add,
                            contentDescription = stringResource(Res.string.chat_upload),
                            tint = colors.textSecondary.copy(alpha = if (uploadSupported) 1f else 0.35f),
                            modifier = Modifier.size(19.dp),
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

                // Frameless multiline BasicTextField with live @mention & /command highlighting
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (currentText.isEmpty()) {
                        Text(
                            text = placeholderText,
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        state = textFieldState,
                        enabled = !isComposerLocked,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = if (isComposerLocked) colors.textMuted else colors.textPrimary,
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        outputTransformation = highlightTransformation,
                        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 5),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                                // Mention / Emoji / Sticker popup keyboard navigation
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

                                // Markdown formatting shortcuts (Ctrl/Cmd + B / I / Shift+X / E)
                                val mod = keyEvent.isCtrlPressed || keyEvent.isMetaPressed
                                if (mod && !isComposerLocked) {
                                    when {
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

                                // Ctrl/Cmd+V pastes clipboard image/file directly as Storage v2 attachment
                                if (keyEvent.key == Key.V && (keyEvent.isCtrlPressed || keyEvent.isMetaPressed)) {
                                    return@onPreviewKeyEvent if (store.hasClipboardMedia()) {
                                        store.pasteClipboardMedia()
                                        true
                                    } else {
                                        false
                                    }
                                }
                                // Send shortcut preference (Enter vs Ctrl/Cmd+Enter)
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

                // Subtle character counter (only shown when approaching the 256 UTF-16 cap)
                if (showCounter) {
                    Text(
                        text = "${MAX_CHAT_MESSAGE_UTF16 - effectiveLen}",
                        color = if (tooLong) colors.danger else colors.idle,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }

                // Formatting toolbar toggle button
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (showFormatToolbar) colors.accentMuted else Color.Transparent)
                        .handCursor()
                        .clickable { showFormatToolbar = !showFormatToolbar },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Aa",
                        color = if (showFormatToolbar) colors.accent else colors.textSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // Mention '@' trigger button
                ComposerIconButton(
                    icon = TwilightIcons.AlternateEmail,
                    contentDescription = stringResource(Res.string.action_mention),
                    active = activeMentionQuery != null,
                    onClick = {
                        val text = textFieldState.text.toString()
                        val cursor = textFieldState.selection.start.coerceIn(0, text.length)
                        val before = text.substring(0, cursor)
                        val after = text.substring(cursor)
                        val prefix = if (before.isNotEmpty() && !before.last().isWhitespace()) " @" else "@"
                        val updated = "$before$prefix$after"
                        val nextCursor = before.length + prefix.length
                        textFieldState.edit {
                            replace(0, length, updated)
                            selection = TextRange(nextCursor.coerceIn(0, updated.length))
                        }
                        store.updateDraft(updated)
                    },
                )

                // Sticker picker toggle button
                ComposerIconButton(
                    icon = TwilightIcons.Sticker,
                    contentDescription = stringResource(Res.string.chat_stickers),
                    active = state.showStickerPicker,
                    onClick = store::toggleStickerPicker,
                )

                // Circular Send button
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (canSend) colors.accent else colors.highestBg.copy(alpha = 0.6f))
                        .then(if (canSend) Modifier.handCursor() else Modifier)
                        .clickable(enabled = canSend) { store.sendCurrentDraft() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = TwilightIcons.Send,
                        contentDescription = stringResource(Res.string.chat_send),
                        tint = if (canSend) colors.onAccent else colors.textMuted,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }

        // Mobile IME-height-matched draggable expression/sticker sheet below the capsule
        if (isTouchPlatform) {
            AnimatedVisibility(visible = state.showStickerPicker) {
                StickerPickerPanel(
                    stickers = state.stickers,
                    loading = state.stickersLoading,
                    onSelect = store::insertStickerIntoDraft,
                    emojiCatalog = state.emojiCatalog,
                    onSelectEmoji = store::insertEmojiIntoDraft,
                    isTouchPlatform = true,
                    imeHeightDp = rememberedImeHeightDp,
                    onDismiss = store::toggleStickerPicker,
                )
            }
        }
    }
}

@Composable
private fun ComposerIconButton(
    icon: ImageVector,
    contentDescription: String?,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(
                when {
                    active -> colors.accentMuted
                    isHovered -> colors.hoverBg
                    else -> Color.Transparent
                },
            )
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) colors.accent else if (isHovered) colors.textPrimary else colors.textSecondary,
            modifier = Modifier.size(19.dp),
        )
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
private fun FormatToolbarChip(
    label: String,
    bold: Boolean = false,
    italic: Boolean = false,
    strike: Boolean = false,
    mono: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Text(
        text = label,
        color = colors.textPrimary,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
        textDecoration = if (strike) TextDecoration.LineThrough else TextDecoration.None,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.elevatedBg)
            .handCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun InlineEmojiAutocompletePopup(
    candidates: List<EmojiEntry>,
    selectedIndex: Int,
    onSelect: (EmojiEntry) -> Unit,
) {
    val colors = LocalTwilightColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.elevatedBg,
        border = BorderStroke(1.dp, colors.divider),
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            candidates.forEachIndexed { idx, entry ->
                val selected = idx == selectedIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) colors.selectedBg else Color.Transparent)
                        .handCursor()
                        .clickable { onSelect(entry) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        model = entry.url,
                        contentDescription = ":${entry.shortcode}:",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = ":${entry.shortcode}:",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = EmojiCatalogIndex.categoryDisplayLabel(entry.category),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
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
    val colors = LocalTwilightColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.elevatedBg,
        border = BorderStroke(1.dp, colors.divider),
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            candidates.forEachIndexed { idx, entry ->
                val selected = idx == selectedIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) colors.selectedBg else Color.Transparent)
                        .handCursor()
                        .clickable { onSelect(entry) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        model = entry.imageUrl,
                        contentDescription = entry.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(30.dp),
                    )
                    Text(
                        text = "[${entry.code}]",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = EmojiCatalogIndex.stickerCategoryLabel(entry.category),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}
