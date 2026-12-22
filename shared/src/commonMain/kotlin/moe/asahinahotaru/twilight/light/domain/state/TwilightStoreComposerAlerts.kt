/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.domain.state

import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.media.PlatformSoundEffects
import moe.asahinahotaru.twilight.light.core.media.SoundCue
import moe.asahinahotaru.twilight.light.core.platform.OsNotificationPayload
import moe.asahinahotaru.twilight.light.core.platform.PickedFile
import moe.asahinahotaru.twilight.light.core.text.CjkAutoSpacer
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertKind
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertLevel
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.FollowedMemberEntry
import moe.asahinahotaru.twilight.light.protocol.alerts.InboxAlertItem
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertClassifier
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageRevisionPolicy
import moe.asahinahotaru.twilight.light.protocol.chatroom.SekaiComposerRepair
import moe.asahinahotaru.twilight.light.protocol.chatroom.SpoilerIssue
import moe.asahinahotaru.twilight.light.protocol.connection.RoomConnectionPool
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiEntry
import moe.asahinahotaru.twilight.light.protocol.nako.NakoProtocol
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayCommand
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerEntry
import moe.asahinahotaru.twilight.light.renderer.ast.MessageSegment
import moe.asahinahotaru.twilight.light.renderer.parser.SekaiMessageParser
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Handles composer drafts, stickers/emojis, file uploads, message sending, reading anchors,
 * alert/DND preferences, inbox items, and presence alerts for [TwilightAppStore].
 */
internal class TwilightStoreComposerAlerts(
    private val store: TwilightAppStore,
) {
    private val state get() = store._state
    private val metaRepository get() = store.metaRepository
    private val cacheRepository get() = store.cacheRepository
    private val presenceDebounceJobs = mutableMapOf<String, Job>()

    fun updateDraft(text: String) {
        state.update { it.copy(draftText = text) }
    }

    fun setReplyTarget(message: CachedMessageModel?) {
        state.update { it.copy(replyTarget = message) }
    }

    fun insertStickerIntoDraft(sticker: StickerEntry) {
        val token = "[${sticker.code}]"
        state.update { current ->
            val next = if (current.draftText.isBlank()) token else "${current.draftText} $token"
            current.copy(draftText = next, showStickerPicker = false)
        }
    }

    fun insertEmojiIntoDraft(emoji: EmojiEntry) {
        val token = ":${emoji.shortcode}:"
        state.update { current ->
            val sep = if (current.draftText.isEmpty() || current.draftText.last().isWhitespace()) "" else " "
            current.copy(draftText = "${current.draftText}$sep$token ")
        }
    }

    fun setShowMessageSearchDialog(show: Boolean) {
        state.update { it.copy(showMessageSearchDialog = show) }
    }

    fun requestJumpToMessage(messageId: String) {
        state.update { it.copy(jumpToMessageId = messageId) }
    }

    fun clearJumpToMessage() {
        state.update { it.copy(jumpToMessageId = null) }
    }

    fun saveCurrentReadingAnchor(anchorMessageId: String, anchorCreatedAtMs: Long) {
        val current = state.value
        if (!current.chatDisplayPreferences.rememberReadingPosition) return
        val (kind, id) = store.activeChannelTuple(current) ?: return
        val now = Clock.System.now().toEpochMilliseconds()
        val slot = current.activeSlot
        val scope = store.accountScope ?: store.rootScope
        scope.launch {
            cacheRepository.saveReadingAnchorAsync(
                slotId = slot,
                channelKind = kind,
                channelId = id,
                anchorMessageId = anchorMessageId,
                anchorCreatedAtMs = anchorCreatedAtMs,
                nowMs = now,
            )
        }
    }

    fun dismissReadingAnchorBanner() {
        state.update { it.copy(savedReadingAnchor = null) }
    }

    fun updateAlertPreferences(transform: (AlertPreferences) -> AlertPreferences) {
        val next = transform(state.value.alertPreferences)
        metaRepository.setAlertPreferences(next)
        state.update { it.copy(alertPreferences = next) }
    }

    fun setRoomAlertLevel(channelKey: String, level: AlertLevel?) {
        updateAlertPreferences { prefs ->
            val updated = prefs.roomOverrides.toMutableMap()
            if (level == null) updated.remove(channelKey) else updated[channelKey] = level
            prefs.copy(roomOverrides = updated)
        }
    }

    fun setDndDuration(durationMs: Long) {
        val until = if (durationMs <= 0L) 0L else Clock.System.now().toEpochMilliseconds() + durationMs
        updateAlertPreferences { it.copy(dndUntilMs = until) }
    }

    fun setDndUntilTomorrow() {
        val tz = TimeZone.currentSystemDefault()
        val nowLdt = Instant.fromEpochMilliseconds(Clock.System.now().toEpochMilliseconds()).toLocalDateTime(tz)
        val tomorrowStart = LocalDate(nowLdt.year, nowLdt.month, nowLdt.day)
            .plus(DatePeriod(days = 1))
            .atStartOfDayIn(tz)
            .toEpochMilliseconds()
        updateAlertPreferences { it.copy(dndUntilMs = tomorrowStart) }
    }

    fun setDndPermanent() {
        updateAlertPreferences { it.copy(dndUntilMs = AlertPreferences.DND_PERMANENT_MS) }
    }

    fun previewAlertSound(cue: SoundCue = SoundCue.MENTION) {
        val prefs = state.value.alertPreferences
        PlatformSoundEffects.play(cue, prefs.soundVolume, bypassThrottle = true)
    }

    fun testAlertSound() = previewAlertSound(SoundCue.MENTION)

    fun toggleFollowMember(userId: String, displayName: String) {
        if (userId.isBlank()) return
        updateAlertPreferences { prefs ->
            val updated = prefs.followedMembers.toMutableMap()
            if (updated.containsKey(userId)) {
                updated.remove(userId)
            } else {
                updated[userId] = FollowedMemberEntry(
                    userId = userId,
                    displayName = displayName.ifBlank { userId },
                    online = true,
                    offline = true,
                )
            }
            prefs.copy(followedMembers = updated)
        }
    }

    fun unfollowMember(userId: String) {
        updateAlertPreferences { prefs ->
            val updated = prefs.followedMembers.toMutableMap()
            updated.remove(userId)
            prefs.copy(followedMembers = updated)
        }
    }

    fun setTimelineAtBottom(atBottom: Boolean) {
        if (state.value.isTimelineAtBottom != atBottom) {
            state.update { it.copy(isTimelineAtBottom = atBottom) }
        }
        if (atBottom) {
            val current = state.value
            when (current.workspaceSection) {
                WorkspaceSection.PUBLIC_ROOMS -> {
                    store.clearRoomUnread(RoomConnectionPool.publicKey(current.activeRoomId), current.activeRoomId)
                }
                WorkspaceSection.MANAGED_ROOMS -> {
                    current.activeManagedRoomId?.let { id ->
                        store.clearRoomUnread(RoomConnectionPool.managedKey(id), id)
                    }
                }
                WorkspaceSection.DIRECT_MESSAGES -> {
                    current.activeDmId?.let { id ->
                        store.notificationBridge.cancelForChannel("dm:$id")
                    }
                }
            }
        }
    }

    fun resetAllRoomAlertOverrides() {
        updateAlertPreferences { it.copy(roomOverrides = emptyMap()) }
    }

    internal fun cancelPresenceDebounceJobs() {
        presenceDebounceJobs.values.forEach { it.cancel() }
        presenceDebounceJobs.clear()
    }

    internal fun schedulePresenceAlert(
        userId: String,
        displayName: String,
        online: Boolean,
        channelKind: String,
        channelId: String,
        channelLabel: String,
    ) {
        if (userId.isBlank()) return
        val current = state.value
        val selfId = if (current.isAuthenticated) current.activeSlot.accountKey else current.currentUser?.id
        if (userId == selfId) return
        val scope = store.accountScope ?: return
        presenceDebounceJobs.remove(userId)?.cancel()
        val delayMs = if (online) 2_000L else 15_000L
        presenceDebounceJobs[userId] = scope.launch {
            delay(delayMs)
            presenceDebounceJobs.remove(userId)
            val snapshot = state.value
            val now = Clock.System.now().toEpochMilliseconds()
            val (showNotice, playSound) = snapshot.alertPreferences.shouldAlertPresence(userId, online, now)
            if (!showNotice && !playSound) return@launch
            if (playSound) {
                PlatformSoundEffects.play(
                    if (online) SoundCue.PRESENCE_ONLINE else SoundCue.PRESENCE_OFFLINE,
                    snapshot.alertPreferences.soundVolume,
                )
            }
            if (showNotice) {
                val label = displayName.ifBlank { snapshot.alertPreferences.followedMembers[userId]?.displayName ?: userId }
                val alert = InboxAlertItem(
                    id = "presence:$userId:$online:$now",
                    kind = if (online) AlertKind.PRESENCE_ONLINE else AlertKind.PRESENCE_OFFLINE,
                    channelKind = channelKind,
                    channelId = channelId,
                    channelLabel = channelLabel,
                    messageId = "",
                    senderName = label,
                    preview = if (online) "Online" else "Offline",
                    timestampMs = now,
                    unread = true,
                )
                state.update { st ->
                    st.copy(
                        inboxAlerts = (listOf(alert) + st.inboxAlerts).take(60),
                        activeAlertToast = alert,
                    )
                }
            }
        }
    }

    fun setShowInboxDialog(show: Boolean) {
        state.update { it.copy(showInboxDialog = show) }
    }

    fun markAllInboxRead() {
        state.update { s ->
            s.copy(inboxAlerts = s.inboxAlerts.map { it.copy(unread = false) })
        }
    }

    fun clearInboxAlerts() {
        state.update { it.copy(inboxAlerts = emptyList(), activeAlertToast = null) }
    }

    fun dismissAlertToast() {
        state.update { it.copy(activeAlertToast = null) }
    }

    fun openInboxAlert(item: InboxAlertItem) {
        state.update { s ->
            s.copy(
                activeAlertToast = null,
                inboxAlerts = s.inboxAlerts.map {
                    if (it.id == item.id) it.copy(unread = false) else it
                },
            )
        }
        when (item.channelKind) {
            AccountCacheRepository.CHANNEL_ROOM -> {
                if (state.value.workspaceSection != WorkspaceSection.PUBLIC_ROOMS || state.value.activeRoomId != item.channelId) {
                    store.selectRoom(item.channelId)
                }
            }
            AccountCacheRepository.CHANNEL_MANAGED_ROOM -> {
                if (state.value.workspaceSection != WorkspaceSection.MANAGED_ROOMS || state.value.activeManagedRoomId != item.channelId) {
                    store.selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS)
                    store.selectManagedRoom(item.channelId)
                }
            }
            AccountCacheRepository.CHANNEL_DM -> {
                if (state.value.workspaceSection != WorkspaceSection.DIRECT_MESSAGES || state.value.activeDmId != item.channelId) {
                    store.selectWorkspaceSection(WorkspaceSection.DIRECT_MESSAGES)
                    store.selectDmConversation(item.channelId)
                }
            }
        }
        if (item.messageId.isNotBlank()) {
            requestJumpToMessage(item.messageId)
        }
    }

    private suspend fun resolveReplyTargetIsSelfAsync(
        slot: AccountSlotId,
        message: CachedMessageModel,
        current: TwilightUiState,
    ): Boolean {
        val currentUserId = if (current.isAuthenticated) current.activeSlot.accountKey else current.currentUser?.id
        val parsed = SekaiMessageParser.parse(message.content)
        val replies = parsed.segments.filterIsInstance<MessageSegment.ReplyRef>()
        if (replies.isEmpty()) return false

        val activeTuple = store.activeChannelTuple(current)
        val isActiveChannel = activeTuple != null &&
            activeTuple.first == message.channelKind &&
            activeTuple.second == message.channelId

        val byTs = if (isActiveChannel) current.messages.associateBy { it.createdAtMs } else emptyMap()
        val bySeq = if (isActiveChannel) {
            buildMap<Long, CachedMessageModel> {
                for (m in current.messages) {
                    val seq = m.messageId.substringAfterLast('_').toLongOrNull()
                    if (seq != null && seq > 0L) put(seq, m)
                }
            }
        } else {
            emptyMap()
        }

        for (ref in replies) {
            val localTarget = if (ref.isSeq) bySeq[ref.timestampMs] else byTs[ref.timestampMs]
            val target = localTarget ?: run {
                val targetId = when {
                    message.channelKind == AccountCacheRepository.CHANNEL_ROOM && !ref.isSeq -> {
                        AccountCacheRepository.roomMessageId(message.channelId, ref.timestampMs)
                    }
                    message.channelKind == AccountCacheRepository.CHANNEL_MANAGED_ROOM && ref.isSeq -> {
                        AccountCacheRepository.managedMessageId(message.channelId, ref.timestampMs)
                    }
                    message.channelKind == AccountCacheRepository.CHANNEL_DM && ref.isSeq -> {
                        AccountCacheRepository.dmMessageId(message.channelId, ref.timestampMs)
                    }
                    else -> null
                }
                if (targetId != null) {
                    runCatching { cacheRepository.getMessageByIdAsync(slot, targetId) }.getOrNull()
                } else {
                    null
                }
            }
            if (target != null) {
                val matches = if (!currentUserId.isNullOrBlank()) {
                    target.senderId == currentUserId
                } else {
                    current.activeDisplayName.isNotBlank() &&
                        target.senderName.equals(current.activeDisplayName, ignoreCase = true)
                }
                if (matches) return true
            }
        }
        return false
    }

    /**
     * Records a background catch-up mention/reply/DM silently into `inboxAlerts` (unread badge only:
     * no toast storm, no sound, no OS notification).
     */
    internal suspend fun recordSilentCatchUpAlertAsync(
        slot: AccountSlotId,
        message: CachedMessageModel,
        channelKey: String,
        channelLabel: String,
        isDirectMessage: Boolean,
    ) {
        val current = state.value
        val currentUserId = if (current.isAuthenticated) current.activeSlot.accountKey else current.currentUser?.id
        val replyIsSelf = resolveReplyTargetIsSelfAsync(slot, message, current)
        val kind = MessageAlertClassifier.classify(
            content = message.content,
            senderId = message.senderId,
            senderName = message.senderName,
            currentUserId = currentUserId,
            currentDisplayName = current.activeDisplayName,
            isDirectMessage = isDirectMessage,
            repeated = false,
            replyTargetIsSelf = replyIsSelf,
        ) ?: return
        if (kind == AlertKind.MESSAGE) return

        val alert = InboxAlertItem(
            id = "catchup:${message.messageId}",
            kind = kind,
            channelKind = message.channelKind,
            channelId = message.channelId,
            channelLabel = channelLabel,
            messageId = message.messageId,
            senderName = message.senderName,
            preview = MessageAlertClassifier.plainPreview(message.content),
            timestampMs = message.createdAtMs,
            unread = true,
        )
        state.update { s ->
            if (s.inboxAlerts.any { it.messageId == message.messageId && it.channelId == message.channelId }) {
                return@update s
            }
            s.copy(inboxAlerts = (listOf(alert) + s.inboxAlerts).take(60))
        }
    }

    internal suspend fun processIncomingMessageAlertAsync(
        slot: AccountSlotId,
        message: CachedMessageModel,
        channelKey: String,
        channelLabel: String,
        isDirectMessage: Boolean,
        repeated: Boolean = false,
    ) {
        val current = state.value
        val currentUserId = if (current.isAuthenticated) current.activeSlot.accountKey else current.currentUser?.id
        val replyIsSelf = resolveReplyTargetIsSelfAsync(slot, message, current)
        val kind = MessageAlertClassifier.classify(
            content = message.content,
            senderId = message.senderId,
            senderName = message.senderName,
            currentUserId = currentUserId,
            currentDisplayName = current.activeDisplayName,
            isDirectMessage = isDirectMessage,
            repeated = repeated,
            replyTargetIsSelf = replyIsSelf,
        ) ?: return

        val now = Clock.System.now().toEpochMilliseconds()
        val prefs = current.alertPreferences
        val activeChannelKey = store.activeChannelKey(current)
        val isAppForeground = store.appLifecycleMonitor.isForeground.value
        val isActivelyViewingChannel = isAppForeground &&
            activeChannelKey == channelKey &&
            current.isTimelineAtBottom &&
            !current.showSettingsDialog

        val playSound = prefs.shouldPlaySound(kind, channelKey, now, isActivelyViewingChannel)
        val showNotice = prefs.shouldShowNotice(kind, channelKey, now, isActivelyViewingChannel)

        if (playSound) {
            val cue = when (kind) {
                AlertKind.MESSAGE -> SoundCue.MESSAGE
                AlertKind.REPLY -> SoundCue.REPLY
                AlertKind.EVERYONE -> SoundCue.EVERYONE
                else -> SoundCue.MENTION
            }
            PlatformSoundEffects.play(cue, prefs.soundVolume)
        }

        val preview = MessageAlertClassifier.plainPreview(message.content)
        if (kind != AlertKind.MESSAGE || showNotice) {
            val alert = InboxAlertItem(
                id = "${message.messageId}:$now",
                kind = kind,
                channelKind = message.channelKind,
                channelId = message.channelId,
                channelLabel = channelLabel,
                messageId = message.messageId,
                senderName = message.senderName,
                preview = preview,
                timestampMs = message.createdAtMs,
                unread = true,
            )
            state.update { s ->
                s.copy(
                    inboxAlerts = if (kind != AlertKind.MESSAGE) {
                        (listOf(alert) + s.inboxAlerts).take(60)
                    } else {
                        s.inboxAlerts
                    },
                    activeAlertToast = if (showNotice && isAppForeground) alert else s.activeAlertToast,
                )
            }
        }

        if (showNotice && (!isAppForeground || !isActivelyViewingChannel)) {
            val notificationId = (message.messageId.hashCode() and 0x7fffffff).coerceAtLeast(1)
            store.notificationBridge.showNotification(
                OsNotificationPayload(
                    id = notificationId,
                    channelKey = channelKey,
                    channelKind = message.channelKind,
                    channelId = message.channelId,
                    channelLabel = channelLabel,
                    messageId = message.messageId,
                    senderName = message.senderName,
                    preview = preview,
                    kind = kind,
                    hideContent = prefs.hideNotificationContent,
                ),
            )
        }
    }

    fun insertMentionIntoDraft(candidate: MentionCandidate) {
        val token = MentionProtocol.formatCandidate(candidate)
        state.update { current ->
            val base = current.draftText
            val sep = if (base.isEmpty() || base.last().isWhitespace()) "" else " "
            current.copy(draftText = "$base$sep$token ")
        }
    }

    fun hasClipboardMedia(): Boolean = store.clipboardMedia.hasMediaOrFile()

    fun pasteClipboardMedia() {
        if (state.value.uploadProgress != null) return
        val scope = store.accountScope ?: return
        scope.launch {
            val picked = runCatching { store.clipboardMedia.readMediaOrFile() }.getOrNull() ?: return@launch
            uploadPickedFile(picked)
        }
    }

    fun pickAndUploadFile() {
        val current = state.value
        if (current.uploadProgress != null) return
        if (current.workspaceSection != WorkspaceSection.PUBLIC_ROOMS) {
            state.update { it.copy(statusBanner = "File uploads are only supported in public rooms") }
            return
        }
        val scope = store.accountScope ?: return
        scope.launch {
            val picked = runCatching { store.filePicker.pickFile() }.getOrNull() ?: return@launch
            uploadPickedFile(picked)
        }
    }

    fun uploadExternalFile(file: PickedFile) {
        val current = state.value
        if (current.uploadProgress != null) return
        if (current.workspaceSection != WorkspaceSection.PUBLIC_ROOMS) {
            state.update { it.copy(statusBanner = "File uploads are only supported in public rooms") }
            return
        }
        val scope = store.accountScope ?: return
        scope.launch {
            uploadPickedFile(file)
        }
    }

    private suspend fun uploadPickedFile(picked: PickedFile) {
        val current = state.value
        val client = store.activeHttpClient ?: return
        val safeLabel = picked.name.replace(Regex("""[\r\n\[\]]"""), "").take(28).ifBlank { "file" }
        val placeholder = "[Uploading $safeLabel...]"
        state.update { s ->
            val sep = if (s.draftText.isBlank() || s.draftText.last().isWhitespace()) "" else " "
            s.copy(
                draftText = "${s.draftText}$sep$placeholder",
                uploadProgress = 0.01f,
                activeUploadPlaceholder = placeholder,
                statusBanner = null,
            )
        }
        try {
            val token = if (current.isAuthenticated) {
                runCatching { store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false) }.getOrNull()
            } else {
                null
            }
            val uploaded = store.storageV2Client.upload(
                server = current.activeServer,
                httpClient = client,
                fileName = picked.name,
                mimeType = picked.mimeType,
                bytes = picked.bytes,
                accessToken = token,
                onProgress = { progress ->
                    state.update { it.copy(uploadProgress = progress) }
                },
            )
            val tokenText = uploaded.toSekaiToken()
            state.update { s ->
                val nextDraft = if (placeholder in s.draftText) {
                    s.draftText.replaceFirst(placeholder, tokenText)
                } else if (s.draftText.isBlank()) {
                    tokenText
                } else {
                    "${s.draftText} $tokenText"
                }
                s.copy(draftText = nextDraft, uploadProgress = null, activeUploadPlaceholder = null)
            }
        } catch (e: Exception) {
            TwilightLogBuffer.error("Upload", "File upload failed for '${picked.name}': ${e.message}", e)
            state.update { s ->
                val cleaned = s.draftText
                    .replace(" $placeholder", "")
                    .replace("$placeholder ", "")
                    .replace(placeholder, "")
                s.copy(
                    draftText = cleaned,
                    uploadProgress = null,
                    activeUploadPlaceholder = null,
                    statusBanner = e.message ?: "File upload failed",
                )
            }
        }
    }

    fun sendCurrentDraft() {
        val current = state.value
        if (current.uploadProgress != null) {
            state.update { it.copy(statusBanner = "Please wait for the attachment upload to finish.") }
            return
        }
        val trimmed = current.draftText.trim()
        if (trimmed.isEmpty()) return

        val isPlainDm = current.workspaceSection == WorkspaceSection.DIRECT_MESSAGES
        val prepared = SekaiComposerRepair.prepareForSend(trimmed, plain = isPlainDm)
        if (prepared.emptyAfterCleanup) {
            state.update { it.copy(draftText = "") }
            return
        }
        if (prepared.spoilerIssue != null) {
            val errMsg = when (prepared.spoilerIssue) {
                SpoilerIssue.MULTILINE -> "Spoiler markers || cannot span multiple lines; wrap each line separately or escape with backticks `||`."
                SpoilerIssue.UNCLOSED -> "Unclosed spoiler marker || detected; close it with || or wrap in backticks `||`."
            }
            state.update { it.copy(statusBanner = errMsg) }
            return
        }

        val rawBody = if (current.chatDisplayPreferences.autoSpaceCjk && !prepared.text.startsWith("/")) {
            CjkAutoSpacer.format(prepared.text)
        } else {
            prepared.text
        }

        when (current.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> sendPublicRoomMessage(current, rawBody)
            WorkspaceSection.MANAGED_ROOMS -> sendManagedRoomMessage(current, rawBody)
            WorkspaceSection.DIRECT_MESSAGES -> sendDmMessage(current, rawBody)
        }
    }

    private fun sendPublicRoomMessage(current: TwilightUiState, rawBody: String) {
        val now = Clock.System.now().toEpochMilliseconds()

        // 1. Local /clear command resets Nako AI context cursor for this public room
        if (NakoProtocol.isClearCommand(rawBody)) {
            val scope = store.accountScope ?: store.rootScope
            scope.launch {
                cacheRepository.runDbOp("clearNakoAndDraft") {
                    cacheRepository.saveNakoClearTimestamp(current.activeSlot, "room:${current.activeRoomId}", now)
                    cacheRepository.saveDraft(current.activeSlot, AccountCacheRepository.CHANNEL_ROOM, current.activeRoomId, "", now)
                }
            }
            state.update {
                it.copy(
                    draftText = "",
                    replyTarget = null,
                    statusBanner = "Nako AI context cleared for #${current.activeRoom.name}.",
                )
            }
            return
        }

        // 2. Local /role convenience command in the roleplay room
        if (current.isInRoleplayRoom) {
            val roleCmd = RoleplayProtocol.parseRoleCommand(rawBody)
            if (roleCmd != null) {
                (store.accountScope ?: store.rootScope).launch {
                    cacheRepository.saveDraftAsync(current.activeSlot, AccountCacheRepository.CHANNEL_ROOM, current.activeRoomId, "", now)
                }
                when (roleCmd) {
                    RoleplayCommand.Clear -> {
                        store.nakoRoleplay.selectRoleplayRole(null)
                        state.update { it.copy(draftText = "", statusBanner = null) }
                    }
                    is RoleplayCommand.Select -> {
                        val existing = current.allRoleplayRoles.firstOrNull {
                            it.equals(roleCmd.roleName, ignoreCase = true)
                        }
                        if (existing != null) {
                            store.nakoRoleplay.selectRoleplayRole(existing)
                            state.update { it.copy(draftText = "", statusBanner = null) }
                        } else {
                            val err = store.nakoRoleplay.addRoleplayCustomRole(roleCmd.roleName)
                            state.update {
                                it.copy(
                                    draftText = if (err == null) "" else it.draftText,
                                    statusBanner = err,
                                )
                            }
                        }
                    }
                }
                return
            }
        }

        // 3. Detect in-room Nako AI trigger ONLY on self-hosted servers with a custom Nako endpoint
        val canCallNako = !current.activeServer.isOfficial && !current.activeServer.nakoBaseUrl.isNullOrBlank()
        val nakoTrigger = if (canCallNako) NakoProtocol.detectTrigger(rawBody) else null
        if (nakoTrigger != null) {
            if (nakoTrigger.prompt.isBlank()) {
                state.update {
                    it.copy(statusBanner = "Please enter a prompt for ${nakoTrigger.persona.displayName}.")
                }
                return
            }
            val replyPrefix = current.replyTarget?.let { target ->
                "<\$SEKAI:Reply::${target.createdAtMs}> "
            }.orEmpty()
            val userContent = replyPrefix + rawBody
            if (!ChatRoomProtocol.isValidMessage(userContent)) {
                state.update { it.copy(statusBanner = "Message exceeds 256 UTF-16 code units") }
                return
            }
            enqueuePublicRoomSend(current, userContent, now)
            store.nakoRoleplay.triggerRoomNakoReply(current, nakoTrigger)
            return
        }

        // 4. Standard public room message (with optional roleplay identity prefix)
        val replyPrefix = current.replyTarget?.let { target ->
            "<\$SEKAI:Reply::${target.createdAtMs}> "
        }.orEmpty()
        val encodedContent = RoleplayProtocol.encode(
            roomId = current.activeRoomId,
            activeRole = current.roleplayActiveRole,
            message = replyPrefix + rawBody,
        )

        if (!ChatRoomProtocol.isValidMessage(encodedContent)) {
            val prefixLen = current.effectiveRoleplayPrefixLength
            val msg = if (prefixLen > 0) {
                "Roleplay message exceeds ${256 - prefixLen} characters (prefix uses $prefixLen)."
            } else {
                "Message exceeds 256 UTF-16 code units"
            }
            state.update { it.copy(statusBanner = msg) }
            return
        }

        enqueuePublicRoomSend(current, encodedContent, now)
    }

    private fun enqueuePublicRoomSend(current: TwilightUiState, wireContent: String, now: Long) {
        val clientMessageId = ChatRoomProtocol.generateClientMessageId(now)
        val replyIds = MessageRevisionPolicy.extractReplyTargetIds(wireContent)
        val byTs = current.messages.associateBy { it.createdAtMs }
        val replyVersionsMap = buildMap {
            for (id in replyIds) {
                val target = byTs[id] ?: current.replyTarget?.takeIf { it.createdAtMs == id }
                if (target != null && !target.recalled) {
                    put(id, target.version)
                }
            }
        }
        val primaryReplyVersion = replyIds.firstOrNull()?.let { replyVersionsMap[it] }
        val pendingMsg = CachedMessageModel(
            messageId = AccountCacheRepository.pendingMessageId(clientMessageId),
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = current.activeRoomId,
            clientMessageId = clientMessageId,
            senderId = current.currentUser?.id ?: current.activeSlot.accountKey.takeIf { current.isAuthenticated },
            senderName = current.activeDisplayName,
            senderAvatarUrl = current.currentUser?.avatarUrl ?: current.activeAccountRecord?.avatarUrl,
            content = wireContent,
            createdAtMs = now,
            deliveryState = DeliveryState.PENDING,
            replyVersion = primaryReplyVersion,
            replyVersions = replyVersionsMap,
        )

        state.update {
            it.copy(
                messages = it.messages + pendingMsg,
                draftText = "",
                replyTarget = null,
                statusBanner = null,
            )
        }

        val activeScope = store.accountScope ?: return
        activeScope.launch {
            cacheRepository.runDbOp("enqueuePublicRoomSend") {
                cacheRepository.upsertMessage(current.activeSlot, pendingMsg)
                cacheRepository.saveDraft(current.activeSlot, AccountCacheRepository.CHANNEL_ROOM, current.activeRoomId, "", now)
            }
            val sent = store.roomConnectionPool?.publicSocket(current.activeRoomId)?.sendMessage(
                content = wireContent,
                clientMessageId = clientMessageId,
                replyVersion = primaryReplyVersion,
                replyVersions = replyVersionsMap.takeIf { it.size > 1 },
            ) == true
            if (!sent) {
                TwilightLogBuffer.warn("Send", "Failed to send public room message in '${current.activeRoomId}'")
                markMessageFailedAsync(current.activeSlot, pendingMsg)
            }
        }
    }

    private fun sendManagedRoomMessage(current: TwilightUiState, rawBody: String) {
        val roomId = current.activeManagedRoomId ?: return
        if (!ChatRoomProtocol.isValidMessage(rawBody)) {
            state.update { it.copy(statusBanner = "Message exceeds 256 UTF-16 code units") }
            return
        }
        val now = Clock.System.now().toEpochMilliseconds()
        val clientMessageId = ChatRoomProtocol.generateClientMessageId(now)
        val replyTarget = current.replyTarget?.takeUnless { it.recalled }
        val replySeq = replyTarget?.messageId?.substringAfterLast('_')?.toLongOrNull()
        val replyVersion = replyTarget?.version
        val pendingMsg = CachedMessageModel(
            messageId = AccountCacheRepository.pendingMessageId(clientMessageId),
            channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
            channelId = roomId,
            clientMessageId = clientMessageId,
            senderId = current.activeSlot.accountKey,
            senderName = current.activeDisplayName,
            senderAvatarUrl = current.activeAccountRecord?.avatarUrl,
            content = formatSeqReplyContent(replySeq, rawBody),
            createdAtMs = now,
            deliveryState = DeliveryState.PENDING,
            replyVersion = replyVersion,
        )

        state.update {
            it.copy(
                messages = it.messages + pendingMsg,
                draftText = "",
                replyTarget = null,
                statusBanner = null,
            )
        }

        val activeScope = store.accountScope ?: return
        activeScope.launch {
            cacheRepository.runDbOp("sendManagedRoomMessage") {
                cacheRepository.upsertMessage(current.activeSlot, pendingMsg)
                cacheRepository.saveDraft(current.activeSlot, AccountCacheRepository.CHANNEL_MANAGED_ROOM, roomId, "", now)
            }
            val (kind, payload) = resolveManagedOrDmPayload(rawBody)
            val sent = store.roomConnectionPool?.managedSocket(roomId)?.sendMessage(
                text = payload,
                clientMessageId = clientMessageId,
                replyToSeq = replySeq,
                kind = kind,
                replyVersion = replyVersion,
            ) == true
            if (!sent) {
                TwilightLogBuffer.warn("Send", "Failed to send managed room message in '$roomId'")
                markMessageFailedAsync(current.activeSlot, pendingMsg)
            }
        }
    }

    internal fun resolveManagedOrDmPayload(rawBody: String): Pair<String, String> {
        val trimmed = rawBody.trim()
        if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length > 3) {
            val inner = trimmed.substring(1, trimmed.lastIndex)
            val idx = inner.indexOf('_')
            if (idx > 0 && idx < inner.lastIndex && !inner.contains(' ') && !inner.contains(']')) {
                val cat = inner.substring(0, idx)
                val label = inner.substring(idx + 1)
                if (cat.all { it.isLetterOrDigit() || it == '-' }) {
                    return "sticker" to "$cat/$label"
                }
            }
        }
        return "text" to rawBody
    }

    private fun sendDmMessage(current: TwilightUiState, rawBody: String) {
        val convId = current.activeDmId ?: return
        if (!ChatRoomProtocol.isValidMessage(rawBody)) {
            state.update { it.copy(statusBanner = "Message exceeds 256 UTF-16 code units") }
            return
        }
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        val now = Clock.System.now().toEpochMilliseconds()
        val clientMessageId = ChatRoomProtocol.generateClientMessageId(now)
        val replyTarget = current.replyTarget?.takeUnless { it.recalled }
        val replySeq = replyTarget?.messageId?.substringAfterLast('_')?.toLongOrNull()
        val replyVersion = replyTarget?.version

        val pendingMsg = CachedMessageModel(
            messageId = AccountCacheRepository.pendingMessageId(clientMessageId),
            channelKind = AccountCacheRepository.CHANNEL_DM,
            channelId = convId,
            clientMessageId = clientMessageId,
            senderId = current.activeSlot.accountKey,
            senderName = current.activeDisplayName,
            senderAvatarUrl = current.activeAccountRecord?.avatarUrl,
            content = formatSeqReplyContent(replySeq, rawBody),
            createdAtMs = now,
            deliveryState = DeliveryState.PENDING,
            replyVersion = replyVersion,
        )

        state.update {
            it.copy(
                messages = it.messages + pendingMsg,
                draftText = "",
                replyTarget = null,
                statusBanner = null,
            )
        }

        scope.launch {
            cacheRepository.runDbOp("sendDmMessage") {
                cacheRepository.upsertMessage(current.activeSlot, pendingMsg)
                cacheRepository.saveDraft(current.activeSlot, AccountCacheRepository.CHANNEL_DM, convId, "", now)
            }
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val (kind, payload) = resolveManagedOrDmPayload(rawBody)
                val resp = store.socialAndDmClient.sendMessage(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    conversationId = convId,
                    text = payload,
                    clientMessageId = clientMessageId,
                    replyToSeq = replySeq,
                    kind = kind,
                    replyVersion = replyVersion,
                )
                resp.conversation?.let { conv ->
                    store.socialDm.cacheDmConversationAsync(current.activeSlot, conv, resp.revision)
                    store.socialDm.upsertDmInState(conv)
                }
                resp.message?.let { sent ->
                    store.socialDm.mergeDmMessagesAsync(current.activeSlot, convId, listOf(sent), state.value.hasMoreHistory)
                }
            } catch (e: Exception) {
                TwilightLogBuffer.error("Send", "DM send failed in '$convId': ${e.message}", e)
                markMessageFailedAsync(current.activeSlot, pendingMsg)
                state.update { it.copy(statusBanner = e.message ?: "Failed to send direct message") }
            }
        }
    }

    internal fun formatSeqReplyContent(replyToSeq: Long?, body: String): String {
        if (replyToSeq == null || replyToSeq <= 0L) return body
        if (body.startsWith("<\$SEKAI:Reply:")) return body
        return "<\$SEKAI:Reply:ref=seq:$replyToSeq> $body"
    }

    internal suspend fun markMessageFailedAsync(slot: AccountSlotId, pendingMsg: CachedMessageModel) {
        val failedMsg = pendingMsg.copy(deliveryState = DeliveryState.FAILED)
        cacheRepository.upsertMessageAsync(slot, failedMsg)
        state.update { s ->
            s.copy(
                messages = s.messages.map { m ->
                    if (m.messageId == pendingMsg.messageId) failedMsg else m
                },
            )
        }
    }
}
