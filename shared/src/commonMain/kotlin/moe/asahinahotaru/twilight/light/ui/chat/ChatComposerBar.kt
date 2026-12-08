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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.MAX_CHAT_MESSAGE_UTF16
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionProtocol
import moe.asahinahotaru.twilight.light.ui.components.MentionAutocompletePopup
import moe.asahinahotaru.twilight.light.ui.components.RoleplayIdentityBar
import moe.asahinahotaru.twilight.light.ui.components.StickerPickerPanel
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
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
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val hasActiveChannel = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> true
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoomId != null
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmId != null
    }
    if (!hasActiveChannel) return

    val textFieldState = rememberTextFieldState(initialText = state.draftText)
    LaunchedEffect(state.draftText) {
        if (state.draftText != textFieldState.text.toString()) {
            textFieldState.setTextAndPlaceCursorAtEnd(state.draftText)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { currentText ->
            if (currentText != state.draftText) {
                store.updateDraft(currentText)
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
        val query = activeMentionQuery ?: return
        val (updatedText, nextCursor) = MentionProtocol.applyCandidate(currentText, query, candidate)
        textFieldState.edit {
            replace(0, length, updatedText)
            selection = TextRange(nextCursor.coerceIn(0, updatedText.length))
        }
        store.updateDraft(updatedText)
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
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AnimatedVisibility(visible = state.showStickerPicker) {
            StickerPickerPanel(
                stickers = state.stickers,
                loading = state.stickersLoading,
                onSelect = store::insertStickerIntoDraft,
            )
        }

        if (activeMentionQuery != null && mentionCandidates.isNotEmpty()) {
            MentionAutocompletePopup(
                candidates = mentionCandidates,
                selectedIndex = selectedMentionIndex.coerceIn(0, mentionCandidates.lastIndex),
                onSelect = ::acceptMentionCandidate,
            )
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

        // Main unified rounded capsule
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colors.elevatedBg,
            border = BorderStroke(
                width = 1.dp,
                color = if (tooLong) colors.danger.copy(alpha = 0.7f) else colors.divider,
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
                // Left circular + attachment upload button (shows progress ring while uploading)
                val uploadProgress = state.uploadProgress
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.highestBg.copy(alpha = 0.7f))
                        .then(if (uploadProgress == null) Modifier.handCursor() else Modifier)
                        .clickable(enabled = uploadProgress == null) { store.pickAndUploadFile() },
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
                            tint = colors.textSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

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
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accent),
                        outputTransformation = highlightTransformation,
                        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 5),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                                // Mention popup keyboard navigation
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
                                // Enter sends; Shift+Enter inserts newline
                                if (keyEvent.key == Key.Enter && !keyEvent.isShiftPressed) {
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

                // Mention '@' trigger button
                ComposerIconButton(
                    icon = TwilightIcons.AlternateEmail,
                    contentDescription = stringResource(Res.string.action_mention),
                    active = activeMentionQuery != null,
                    onClick = {
                        val before = currentText.substring(0, cursorPos)
                        val after = currentText.substring(cursorPos)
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
