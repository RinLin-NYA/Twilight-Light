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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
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
 * Material 3 Expressive floating pill chat composer with integrated reply/roleplay/format
 * banners, floating emoji & sticker popup above the input bar, live syntax highlighting for
 * `@mentions`, `/commands`, and `<$SEKAI:...>`, borderless action icons, and spring-animated
 * circular send button.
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

    val hasComposerHeader = state.replyTarget != null || showFormatToolbar || state.isInRoleplayRoom
    val composerShape = RoundedCornerShape(if (hasComposerHeader) 18.dp else 26.dp)
    var composerCardHeightPx by remember { mutableIntStateOf(0) }
    val popupGapPx = with(density) { 10.dp.roundToPx() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(
                start = if (isTouchPlatform) 14.dp else 12.dp,
                end = if (isTouchPlatform) 14.dp else 12.dp,
                top = 4.dp,
                bottom = 10.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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

        Box(modifier = Modifier.fillMaxWidth()) {
            // Floating Sticker & Emoji picker popup hovering directly above the composer bar
            if (state.showStickerPicker) {
                Popup(
                    alignment = if (isTouchPlatform) Alignment.BottomCenter else Alignment.BottomEnd,
                    offset = IntOffset(0, -(composerCardHeightPx + popupGapPx)),
                    onDismissRequest = { store.setShowStickerPicker(false) },
                    properties = PopupProperties(focusable = true),
                ) {
                    Box(
                        modifier = if (isTouchPlatform) {
                            Modifier.padding(horizontal = 12.dp)
                        } else {
                            Modifier
                        },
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
            }

            // Unified borderless, shadow-free Material 3 Expressive composer surface
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { composerCardHeightPx = it.height },
                shape = composerShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            animationSpec = if (reduceMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow),
                        ),
                ) {
                    // Integrated Reply header inside the composer surface
                    state.replyTarget?.let { target ->
                        val replyPrefix = stringResource(Res.string.chat_replying_to, target.senderName)
                        val replyExcerpt = target.content.take(48)
                        val replyAnnotated: AnnotatedString = remember(replyPrefix, replyExcerpt, colors.textPrimary, colors.textSecondary) {
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.textPrimary)) {
                                    append(replyPrefix)
                                }
                                if (replyExcerpt.isNotBlank()) {
                                    withStyle(SpanStyle(color = colors.textSecondary)) {
                                        append(": ")
                                        append(replyExcerpt)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = TwilightIcons.Reply,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = replyAnnotated,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { store.setReplyTarget(null) },
                                modifier = Modifier.size(26.dp).handCursor(),
                            ) {
                                Icon(
                                    imageVector = TwilightIcons.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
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

                    // Integrated Markdown formatting strip
                    AnimatedVisibility(visible = showFormatToolbar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp),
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

                    // Main input row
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
                    val actionButtonSize = if (isTouchPlatform) 34.dp else 36.dp
                    val sendButtonSize = if (isTouchPlatform) 34.dp else 36.dp

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (isTouchPlatform) 52.dp else 48.dp, max = 164.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = if (isTouchPlatform) 52.dp else 48.dp)
                                .padding(
                                    horizontal = if (isTouchPlatform) 8.dp else 6.dp,
                                    vertical = if (isTouchPlatform) 6.dp else 4.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isTouchPlatform) 4.dp else 2.dp),
                        ) {
                            // Borderless + attachment upload button (Lampcord MD3E style)
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    store.pickAndUploadFile()
                                },
                                enabled = uploadEnabled,
                                modifier = Modifier
                                    .size(actionButtonSize)
                                    .then(if (uploadEnabled) Modifier.handCursor() else Modifier),
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                ),
                            ) {
                                if (uploadProgress != null) {
                                    Box(contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            progress = { uploadProgress.coerceIn(0f, 1f) },
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "${(uploadProgress * 100f).roundToInt()}",
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = TwilightIcons.Add,
                                        contentDescription = stringResource(Res.string.chat_upload),
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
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
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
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

                                            // Escape closes sticker popup or cancels active reply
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

                            // Formatting toolbar toggle button
                            Box(
                                modifier = Modifier
                                    .size(actionButtonSize)
                                    .clip(CircleShape)
                                    .background(
                                        if (showFormatToolbar) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                    )
                                    .handCursor()
                                    .clickable { showFormatToolbar = !showFormatToolbar },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Aa",
                                    color = if (showFormatToolbar) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            // Mention '@' trigger button
                            ComposerIconButton(
                                icon = TwilightIcons.AlternateEmail,
                                contentDescription = stringResource(Res.string.action_mention),
                                active = activeMentionQuery != null,
                                buttonSize = actionButtonSize,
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

                            // Floating Sticker & Emoji popup toggle button
                            ComposerIconButton(
                                icon = TwilightIcons.Sticker,
                                contentDescription = stringResource(Res.string.chat_stickers),
                                active = state.showStickerPicker,
                                buttonSize = actionButtonSize,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    store.toggleStickerPicker()
                                },
                            )

                            // Expressive FilledIconButton send action (bounces in on mobile when non-empty)
                            val showSendSlot = !isTouchPlatform || state.draftText.isNotBlank()
                            val sendSlotWidth by animateDpAsState(
                                targetValue = if (showSendSlot) sendButtonSize else 0.dp,
                                animationSpec = if (reduceMotion) {
                                    snap()
                                } else {
                                    spring(dampingRatio = 0.50f, stiffness = 420f)
                                },
                            )
                            val sendScale by animateFloatAsState(
                                targetValue = if (showSendSlot) 1f else 0f,
                                animationSpec = if (reduceMotion) {
                                    snap()
                                } else {
                                    spring(dampingRatio = 0.50f, stiffness = 420f)
                                },
                            )
                            if (sendSlotWidth > 1.dp) {
                                Box(
                                    modifier = Modifier
                                        .width(sendSlotWidth)
                                        .height(sendButtonSize),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FilledIconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            store.sendCurrentDraft()
                                        },
                                        enabled = canSend && !isComposerLocked,
                                        shape = CircleShape,
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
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

                        // Unobtrusive top-right remaining character counter (shown >= 180 UTF-16 chars)
                        if (showCounter) {
                            Text(
                                text = "${MAX_CHAT_MESSAGE_UTF16 - effectiveLen}",
                                color = if (tooLong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun ComposerIconButton(
    icon: ImageVector,
    contentDescription: String?,
    active: Boolean,
    buttonSize: androidx.compose.ui.unit.Dp = 34.dp,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(
                when {
                    active -> MaterialTheme.colorScheme.secondaryContainer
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
            tint = when {
                active -> MaterialTheme.colorScheme.onSecondaryContainer
                isHovered -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(20.dp),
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
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .handCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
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
