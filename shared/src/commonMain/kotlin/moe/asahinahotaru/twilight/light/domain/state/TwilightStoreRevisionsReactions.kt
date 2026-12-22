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

import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.core.crypto.EncodingUtils
import moe.asahinahotaru.twilight.light.core.export.saveExportedBytesFile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertClassifier
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomServerEvent
import moe.asahinahotaru.twilight.light.protocol.chatroom.EditValidationResult
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageReactionGroup
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageRevisionPolicy
import moe.asahinahotaru.twilight.light.protocol.chatroom.PublicMessageChange
import moe.asahinahotaru.twilight.light.protocol.chatroom.ReactionProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ReactionUpdateItem
import moe.asahinahotaru.twilight.light.protocol.connection.RoomConnectionPool
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomEvent
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomMessage
import moe.asahinahotaru.twilight.light.storage.createPlatformDbLock
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.ChannelSyncCursorModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.storage.withLock
import kotlin.time.Clock

/**
 * Handles message editing, recall, revision history, emoji reactions, and original-image
 * downloads across Public Rooms, Managed Rooms, and Direct Messages for [TwilightAppStore].
 */
internal class TwilightStoreRevisionsReactions(
    private val store: TwilightAppStore,
) {
    private val state get() = store._state
    private val cacheRepository get() = store.cacheRepository
    private val metaRepository get() = store.metaRepository

    private enum class RevisionKind { EDIT, RECALL, VERSIONS }

    private data class PendingRevisionReq(
        val kind: RevisionKind,
        val messageId: String,
    )

    private data class PendingReactionReq(
        val messageId: String,
        val previous: List<MessageReactionGroup>,
    )

    private val reqLock = createPlatformDbLock()
    private val pendingRevisions = mutableMapOf<String, PendingRevisionReq>()
    private val pendingReactions = mutableMapOf<String, PendingReactionReq>()

    fun clearTransientState() {
        reqLock.withLock {
            pendingRevisions.clear()
            pendingReactions.clear()
        }
        state.update {
            it.copy(
                editingMessageId = null,
                editingChannelKey = null,
                editingOriginalText = "",
                editingParts = emptyList(),
                editingLocks = emptyList(),
                editingPrefix = "",
                editingIsPlain = false,
                editingError = null,
                editingBusy = false,
                revisionHistoryTarget = null,
                revisionHistoryVersions = emptyList(),
                revisionHistoryLoading = false,
                revisionHistoryError = null,
                recallConfirmMessage = null,
                recallBusy = false,
                reactionPickerTarget = null,
                reactionDetailsTarget = null,
                reactionDetailsInitialEmoji = null,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Inline Editing
    // -------------------------------------------------------------------------

    fun startEditingMessage(message: CachedMessageModel) {
        val current = state.value
        val actorId = resolveActorId(current)
        val isPlain = message.channelKind == AccountCacheRepository.CHANNEL_DM
        val writable = isChannelWritable(current, message.channelKind)
        val now = Clock.System.now().toEpochMilliseconds()
        if (!MessageRevisionPolicy.canEdit(message, actorId, now, plain = isPlain, roomWritable = writable)) {
            state.update { it.copy(statusBanner = MessageRevisionPolicy.friendlyErrorMessage("not_editable")) }
            return
        }
        val editableText = editableSourceFor(message)
        val layout = MessageRevisionPolicy.layout(editableText, plain = isPlain)
        val channelKey = channelKeyFor(message.channelKind, message.channelId)
        state.update {
            it.copy(
                editingMessageId = message.messageId,
                editingChannelKey = channelKey,
                editingOriginalText = editableText,
                editingParts = layout.parts,
                editingLocks = layout.locks,
                editingPrefix = layout.prefix,
                editingIsPlain = isPlain,
                editingError = null,
                editingBusy = false,
            )
        }
    }

    fun updateEditingPart(index: Int, value: String) {
        state.update { s ->
            if (s.editingMessageId == null || index !in s.editingParts.indices) return@update s
            val nextParts = s.editingParts.toMutableList()
            nextParts[index] = value
            s.copy(editingParts = nextParts, editingError = null)
        }
    }

    fun cancelEditingMessage() {
        state.update {
            it.copy(
                editingMessageId = null,
                editingChannelKey = null,
                editingOriginalText = "",
                editingParts = emptyList(),
                editingLocks = emptyList(),
                editingPrefix = "",
                editingIsPlain = false,
                editingError = null,
                editingBusy = false,
            )
        }
    }

    fun submitEditingMessage() {
        val current = state.value
        val messageId = current.editingMessageId ?: return
        if (current.editingBusy) return
        val message = current.messages.firstOrNull { it.messageId == messageId } ?: run {
            cancelEditingMessage()
            return
        }
        val validation = MessageRevisionPolicy.validateEdit(
            original = current.editingOriginalText,
            parts = current.editingParts,
            plain = current.editingIsPlain,
        )
        when (validation) {
            is EditValidationResult.Invalid -> {
                state.update { it.copy(editingError = MessageRevisionPolicy.friendlyErrorMessage(validation.code)) }
                return
            }
            is EditValidationResult.Valid -> {
                if (validation.text == current.editingOriginalText) {
                    cancelEditingMessage()
                    return
                }
            }
        }

        val scope = store.accountScope ?: return
        val operationId = ChatRoomProtocol.generateClientMessageId()
        val partsToSend = current.editingParts
        state.update { it.copy(editingBusy = true, editingError = null) }

        scope.launch {
            when (message.channelKind) {
                AccountCacheRepository.CHANNEL_ROOM -> {
                    val reqId = store.roomConnectionPool?.publicSocket(message.channelId)?.sendRevision(
                        target = message.createdAtMs,
                        action = "edit",
                        operationId = operationId,
                        version = message.version,
                        parts = partsToSend,
                    )
                    if (reqId == null) {
                        state.update { it.copy(editingBusy = false, editingError = "Connection unavailable.") }
                    } else {
                        reqLock.withLock { pendingRevisions[reqId] = PendingRevisionReq(RevisionKind.EDIT, message.messageId) }
                    }
                }
                AccountCacheRepository.CHANNEL_MANAGED_ROOM -> {
                    val seq = AccountCacheRepository.extractManagedSeq(message.channelId, message.messageId) ?: run {
                        state.update { it.copy(editingBusy = false, editingError = "Invalid message sequence.") }
                        return@launch
                    }
                    val reqId = store.roomConnectionPool?.managedSocket(message.channelId)?.sendRevision(
                        target = seq,
                        action = "edit",
                        operationId = operationId,
                        version = message.version,
                        parts = partsToSend,
                    )
                    if (reqId == null) {
                        state.update { it.copy(editingBusy = false, editingError = "Connection unavailable.") }
                    } else {
                        reqLock.withLock { pendingRevisions[reqId] = PendingRevisionReq(RevisionKind.EDIT, message.messageId) }
                    }
                }
                AccountCacheRepository.CHANNEL_DM -> {
                    val seq = AccountCacheRepository.extractDmSeq(message.channelId, message.messageId) ?: run {
                        state.update { it.copy(editingBusy = false, editingError = "Invalid message sequence.") }
                        return@launch
                    }
                    val client = store.activeHttpClient ?: return@launch
                    try {
                        val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                        val resp = store.socialAndDmClient.reviseMessage(
                            server = current.activeServer,
                            httpClient = client,
                            accessToken = token,
                            conversationId = message.channelId,
                            targetSeq = seq,
                            action = "edit",
                            operationId = operationId,
                            version = message.version,
                            parts = partsToSend,
                        )
                        resp.conversation?.let { conv ->
                            store.socialDm.cacheDmConversationAsync(current.activeSlot, conv, resp.revision)
                            store.socialDm.upsertDmInState(conv)
                        }
                        resp.message?.let { updated ->
                            store.socialDm.applyDmRevisionMessagesAsync(current.activeSlot, message.channelId, listOf(updated))
                        }
                        cancelEditingMessage()
                    } catch (e: Exception) {
                        val code = (e as? moe.asahinahotaru.twilight.light.protocol.dm.SocialDmApiException)?.code
                        state.update {
                            it.copy(
                                editingBusy = false,
                                editingError = MessageRevisionPolicy.friendlyErrorMessage(code ?: e.message),
                            )
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Recall
    // -------------------------------------------------------------------------

    fun requestRecallMessage(message: CachedMessageModel) {
        val current = state.value
        val actorId = resolveActorId(current)
        val writable = isChannelWritable(current, message.channelKind)
        val now = Clock.System.now().toEpochMilliseconds()
        if (!MessageRevisionPolicy.canRecall(message, actorId, now, roomWritable = writable)) {
            state.update { it.copy(statusBanner = MessageRevisionPolicy.friendlyErrorMessage("operation_expired")) }
            return
        }
        state.update { it.copy(recallConfirmMessage = message, recallBusy = false) }
    }

    fun dismissRecallDialog() {
        state.update { it.copy(recallConfirmMessage = null, recallBusy = false) }
    }

    fun confirmRecallMessage() {
        val current = state.value
        val message = current.recallConfirmMessage ?: return
        if (current.recallBusy) return
        val scope = store.accountScope ?: return
        val operationId = ChatRoomProtocol.generateClientMessageId()
        state.update { it.copy(recallBusy = true) }

        scope.launch {
            when (message.channelKind) {
                AccountCacheRepository.CHANNEL_ROOM -> {
                    val reqId = store.roomConnectionPool?.publicSocket(message.channelId)?.sendRevision(
                        target = message.createdAtMs,
                        action = "recall",
                        operationId = operationId,
                        version = message.version,
                    )
                    if (reqId == null) {
                        state.update { it.copy(recallBusy = false, recallConfirmMessage = null, statusBanner = "Connection unavailable.") }
                    } else {
                        reqLock.withLock { pendingRevisions[reqId] = PendingRevisionReq(RevisionKind.RECALL, message.messageId) }
                    }
                }
                AccountCacheRepository.CHANNEL_MANAGED_ROOM -> {
                    val seq = AccountCacheRepository.extractManagedSeq(message.channelId, message.messageId) ?: run {
                        state.update { it.copy(recallBusy = false, recallConfirmMessage = null) }
                        return@launch
                    }
                    val reqId = store.roomConnectionPool?.managedSocket(message.channelId)?.sendRevision(
                        target = seq,
                        action = "recall",
                        operationId = operationId,
                        version = message.version,
                    )
                    if (reqId == null) {
                        state.update { it.copy(recallBusy = false, recallConfirmMessage = null, statusBanner = "Connection unavailable.") }
                    } else {
                        reqLock.withLock { pendingRevisions[reqId] = PendingRevisionReq(RevisionKind.RECALL, message.messageId) }
                    }
                }
                AccountCacheRepository.CHANNEL_DM -> {
                    val seq = AccountCacheRepository.extractDmSeq(message.channelId, message.messageId) ?: run {
                        state.update { it.copy(recallBusy = false, recallConfirmMessage = null) }
                        return@launch
                    }
                    val client = store.activeHttpClient ?: return@launch
                    try {
                        val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                        val resp = store.socialAndDmClient.reviseMessage(
                            server = current.activeServer,
                            httpClient = client,
                            accessToken = token,
                            conversationId = message.channelId,
                            targetSeq = seq,
                            action = "recall",
                            operationId = operationId,
                            version = message.version,
                        )
                        resp.conversation?.let { conv ->
                            store.socialDm.cacheDmConversationAsync(current.activeSlot, conv, resp.revision)
                            store.socialDm.upsertDmInState(conv)
                        }
                        resp.message?.let { updated ->
                            store.socialDm.applyDmRevisionMessagesAsync(current.activeSlot, message.channelId, listOf(updated))
                        }
                        state.update { it.copy(recallBusy = false, recallConfirmMessage = null) }
                    } catch (e: Exception) {
                        val code = (e as? moe.asahinahotaru.twilight.light.protocol.dm.SocialDmApiException)?.code
                        state.update {
                            it.copy(
                                recallBusy = false,
                                recallConfirmMessage = null,
                                statusBanner = MessageRevisionPolicy.friendlyErrorMessage(code ?: e.message),
                            )
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Revision History
    // -------------------------------------------------------------------------

    fun openRevisionHistory(message: CachedMessageModel) {
        if (message.recalled || message.version <= 0) return
        val current = state.value
        val scope = store.accountScope ?: return
        state.update {
            it.copy(
                revisionHistoryTarget = message,
                revisionHistoryVersions = emptyList(),
                revisionHistoryLoading = true,
                revisionHistoryError = null,
            )
        }
        scope.launch {
            when (message.channelKind) {
                AccountCacheRepository.CHANNEL_ROOM -> {
                    val reqId = store.roomConnectionPool?.publicSocket(message.channelId)?.sendRevision(
                        target = message.createdAtMs,
                        action = "versions",
                    )
                    if (reqId == null) {
                        state.update { it.copy(revisionHistoryLoading = false, revisionHistoryError = "Connection unavailable.") }
                    } else {
                        reqLock.withLock { pendingRevisions[reqId] = PendingRevisionReq(RevisionKind.VERSIONS, message.messageId) }
                    }
                }
                AccountCacheRepository.CHANNEL_MANAGED_ROOM -> {
                    val seq = AccountCacheRepository.extractManagedSeq(message.channelId, message.messageId) ?: run {
                        state.update { it.copy(revisionHistoryLoading = false, revisionHistoryError = "History unavailable.") }
                        return@launch
                    }
                    val reqId = store.roomConnectionPool?.managedSocket(message.channelId)?.sendRevision(
                        target = seq,
                        action = "versions",
                    )
                    if (reqId == null) {
                        state.update { it.copy(revisionHistoryLoading = false, revisionHistoryError = "Connection unavailable.") }
                    } else {
                        reqLock.withLock { pendingRevisions[reqId] = PendingRevisionReq(RevisionKind.VERSIONS, message.messageId) }
                    }
                }
                AccountCacheRepository.CHANNEL_DM -> {
                    val seq = AccountCacheRepository.extractDmSeq(message.channelId, message.messageId) ?: run {
                        state.update { it.copy(revisionHistoryLoading = false, revisionHistoryError = "History unavailable.") }
                        return@launch
                    }
                    val client = store.activeHttpClient ?: return@launch
                    try {
                        val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                        val resp = store.socialAndDmClient.reviseMessage(
                            server = current.activeServer,
                            httpClient = client,
                            accessToken = token,
                            conversationId = message.channelId,
                            targetSeq = seq,
                            action = "versions",
                        )
                        state.update {
                            it.copy(
                                revisionHistoryLoading = false,
                                revisionHistoryVersions = resp.versions.orEmpty(),
                                revisionHistoryError = null,
                            )
                        }
                    } catch (e: Exception) {
                        val code = (e as? moe.asahinahotaru.twilight.light.protocol.dm.SocialDmApiException)?.code
                        state.update {
                            it.copy(
                                revisionHistoryLoading = false,
                                revisionHistoryError = MessageRevisionPolicy.friendlyErrorMessage(code ?: e.message),
                            )
                        }
                    }
                }
            }
        }
    }

    fun dismissRevisionHistory() {
        state.update {
            it.copy(
                revisionHistoryTarget = null,
                revisionHistoryVersions = emptyList(),
                revisionHistoryLoading = false,
                revisionHistoryError = null,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Emoji Reactions
    // -------------------------------------------------------------------------

    fun openReactionPicker(message: CachedMessageModel) {
        if (!canReactTo(message, state.value)) return
        state.update { it.copy(reactionPickerTarget = message) }
    }

    fun dismissReactionPicker() {
        state.update { it.copy(reactionPickerTarget = null) }
    }

    fun openReactionDetails(message: CachedMessageModel, initialEmoji: String? = null) {
        if (message.reactions.isEmpty() || message.recalled || message.unverified) return
        state.update {
            it.copy(
                reactionDetailsTarget = message,
                reactionDetailsInitialEmoji = initialEmoji,
            )
        }
    }

    fun dismissReactionDetails() {
        state.update { it.copy(reactionDetailsTarget = null, reactionDetailsInitialEmoji = null) }
    }

    fun toggleReaction(message: CachedMessageModel, rawEmoji: String) {
        val current = state.value
        if (!current.isAuthenticated) {
            state.update { it.copy(statusBanner = ReactionProtocol.friendlyErrorMessage("login_required")) }
            return
        }
        if (!canReactTo(message, current)) return

        val selfId = current.activeSlot.accountKey
        val selfName = current.activeDisplayName
        val canonical = current.emojiCatalog.resolve(rawEmoji)?.shortcode ?: rawEmoji.trim()
        if (canonical.isEmpty()) return

        val latestMsg = current.messages.firstOrNull { it.messageId == message.messageId } ?: message
        val previous = latestMsg.reactions
        val optimistic = ReactionProtocol.buildOptimisticToggle(
            previous = previous,
            emoji = canonical,
            selfId = selfId,
            selfName = selfName,
        )

        if (optimistic.added) {
            metaRepository.recordRecentReactionEmoji(canonical)
            val updatedRecent = metaRepository.getRecentReactionEmojis()
            state.update { it.copy(recentReactionEmojis = updatedRecent) }
        }

        applyReactionStateInMemory(message.messageId, optimistic.reactions)
        state.update { it.copy(reactionPickerTarget = null) }

        val scope = store.accountScope ?: return
        scope.launch {
            val reqId = when (message.channelKind) {
                AccountCacheRepository.CHANNEL_ROOM -> {
                    store.roomConnectionPool?.publicSocket(message.channelId)?.sendReaction(
                        target = message.createdAtMs,
                        emoji = canonical,
                    )
                }
                AccountCacheRepository.CHANNEL_MANAGED_ROOM -> {
                    val seq = AccountCacheRepository.extractManagedSeq(message.channelId, message.messageId)
                    if (seq != null) {
                        store.roomConnectionPool?.managedSocket(message.channelId)?.sendReaction(
                            target = seq,
                            emoji = canonical,
                        )
                    } else {
                        null
                    }
                }
                else -> null
            }
            if (reqId == null) {
                applyReactionStateInMemory(message.messageId, previous)
                state.update { it.copy(statusBanner = "Connection unavailable.") }
            } else {
                reqLock.withLock {
                    pendingReactions[reqId] = PendingReactionReq(message.messageId, previous)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Original Image Download
    // -------------------------------------------------------------------------

    fun saveOriginalImage(imageUrl: String) {
        if (state.value.imageSaveBusy) return
        val client = store.activeHttpClient ?: return
        val scope = store.accountScope ?: store.rootScope
        val originalUrl = resolveOriginalImageUrl(imageUrl)
        state.update { it.copy(imageSaveBusy = true) }
        scope.launch {
            try {
                val resp = client.get(originalUrl)
                if (!resp.status.isSuccess()) {
                    throw IllegalStateException("HTTP ${resp.status.value}")
                }
                val bytes = resp.readRawBytes()
                val contentType = resp.headers[HttpHeaders.ContentType]?.substringBefore(';')?.trim()?.lowercase()
                val disposition = resp.headers[HttpHeaders.ContentDisposition].orEmpty()
                val fileName = resolveDownloadFileName(originalUrl, disposition, contentType)
                val savedPath = saveExportedBytesFile(
                    suggestedFileName = fileName,
                    mimeType = contentType ?: "application/octet-stream",
                    bytes = bytes,
                )
                state.update {
                    it.copy(
                        imageSaveBusy = false,
                        statusBanner = if (savedPath != null) "Saved original image: $fileName" else null,
                    )
                }
            } catch (e: Exception) {
                TwilightLogBuffer.warn("ImageSave", "Original image download failed: ${e.message}", e)
                state.update {
                    it.copy(
                        imageSaveBusy = false,
                        statusBanner = "Failed to save original image: ${e.message ?: "error"}",
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Inbound WebSocket Event Handlers
    // -------------------------------------------------------------------------

    internal suspend fun onPublicRoomChanges(
        slot: AccountSlotId,
        roomId: String,
        event: ChatRoomServerEvent.RoomChanges,
    ) {
        if (event.floor != null && event.floor > 0L) {
            val prevCursor = cacheRepository.getChannelSyncCursorAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId)
            if (prevCursor != null && prevCursor.verifiedAtMs > 0L && event.floor > prevCursor.changeFloorTs) {
                cacheRepository.markMessagesUnverifiedAtOrBeforeAsync(
                    slot,
                    AccountCacheRepository.CHANNEL_ROOM,
                    roomId,
                    event.floor,
                )
            }
            cacheRepository.saveChannelSyncCursorAsync(
                slot,
                ChannelSyncCursorModel(
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    changeCursor = prevCursor?.changeCursor ?: 0L,
                    reactionCursor = prevCursor?.reactionCursor ?: 0L,
                    changeFloorTs = maxOf(prevCursor?.changeFloorTs ?: 0L, event.floor),
                    verifiedAtMs = event.verifiedAt ?: Clock.System.now().toEpochMilliseconds(),
                ),
            )
        } else if (event.verifiedAt != null) {
            val prevCursor = cacheRepository.getChannelSyncCursorAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId)
            cacheRepository.saveChannelSyncCursorAsync(
                slot,
                (prevCursor ?: ChannelSyncCursorModel(AccountCacheRepository.CHANNEL_ROOM, roomId))
                    .copy(verifiedAtMs = event.verifiedAt),
            )
        }

        if (event.changes.isEmpty()) return
        val revisions = event.changes.map { it.toRevisionModel(roomId) }
        val updated = cacheRepository.applyMessageRevisionsAsync(slot, revisions)
        applyRevisionsInUi(
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = roomId,
            updated = if (updated.isNotEmpty()) updated else revisions,
        )
    }

    internal suspend fun onPublicRevisionResult(
        slot: AccountSlotId,
        roomId: String,
        event: ChatRoomServerEvent.RevisionResult,
    ) {
        val pending = reqLock.withLock { pendingRevisions.remove(event.requestId) }
        if (event.code != null) {
            val msg = MessageRevisionPolicy.friendlyErrorMessage(event.code)
            when (pending?.kind) {
                RevisionKind.EDIT -> state.update { it.copy(editingBusy = false, editingError = msg) }
                RevisionKind.RECALL -> state.update { it.copy(recallBusy = false, recallConfirmMessage = null, statusBanner = msg) }
                RevisionKind.VERSIONS -> state.update { it.copy(revisionHistoryLoading = false, revisionHistoryError = msg) }
                null -> state.update { it.copy(statusBanner = msg) }
            }
            return
        }

        val changedModels = buildList {
            for (c in event.changes) add(c.toRevisionModel(roomId))
            event.current?.let { cur ->
                if (none { it.createdAtMs == cur.timestamp }) add(cur.toRevisionModel(roomId))
            }
        }
        if (changedModels.isNotEmpty()) {
            val persisted = cacheRepository.applyMessageRevisionsAsync(slot, changedModels)
            applyRevisionsInUi(
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = roomId,
                updated = if (persisted.isNotEmpty()) persisted else changedModels,
            )
        }

        when (pending?.kind) {
            RevisionKind.EDIT -> cancelEditingMessage()
            RevisionKind.RECALL -> state.update { it.copy(recallBusy = false, recallConfirmMessage = null) }
            RevisionKind.VERSIONS -> {
                state.update {
                    it.copy(
                        revisionHistoryLoading = false,
                        revisionHistoryVersions = event.versions.orEmpty(),
                        revisionHistoryError = null,
                    )
                }
            }
            null -> Unit
        }
    }

    internal suspend fun onPublicReactionBroadcast(
        slot: AccountSlotId,
        roomId: String,
        target: Long,
        reactions: List<MessageReactionGroup>,
    ) {
        val messageId = AccountCacheRepository.roomMessageId(roomId, target)
        cacheRepository.updateMessageReactionsAsync(slot, messageId, reactions)
        applyReactionStateInMemory(messageId, reactions)
    }

    internal suspend fun onPublicReactionResult(
        slot: AccountSlotId,
        roomId: String,
        event: ChatRoomServerEvent.ReactionResult,
    ) {
        val pending = reqLock.withLock { pendingReactions.remove(event.requestId) }
        if (event.code != null) {
            if (pending != null) {
                applyReactionStateInMemory(pending.messageId, pending.previous)
            }
            state.update { it.copy(statusBanner = ReactionProtocol.friendlyErrorMessage(event.code)) }
            return
        }
        val target = event.target ?: return
        val reactions = event.reactions ?: return
        val messageId = AccountCacheRepository.roomMessageId(roomId, target)
        cacheRepository.updateMessageReactionsAsync(slot, messageId, reactions)
        applyReactionStateInMemory(messageId, reactions)
    }

    internal suspend fun onPublicReactionsSnapshot(
        slot: AccountSlotId,
        roomId: String,
        oldest: Long,
        reactionsByTs: Map<Long, List<MessageReactionGroup>>,
    ) {
        cacheRepository.applyPublicReactionsSnapshotAsync(slot, roomId, oldest, reactionsByTs)
        state.update { current ->
            if (current.workspaceSection != WorkspaceSection.PUBLIC_ROOMS || current.activeRoomId != roomId) {
                return@update current
            }
            var changed = false
            val nextMsgs = current.messages.map { m ->
                if (oldest > 0L && m.createdAtMs >= oldest && !m.recalled && !m.unverified) {
                    val nextGroups = reactionsByTs[m.createdAtMs].orEmpty()
                    if (nextGroups != m.reactions) {
                        changed = true
                        m.copy(reactions = nextGroups)
                    } else {
                        m
                    }
                } else {
                    m
                }
            }
            if (changed) current.copy(messages = nextMsgs) else current
        }
    }

    internal suspend fun onManagedChangesAndReactions(
        slot: AccountSlotId,
        roomId: String,
        changes: List<ManagedRoomMessage>,
        changeCursor: Long,
        reactionUpdates: List<ReactionUpdateItem>,
        reactionCursor: Long,
    ) {
        if (changes.isNotEmpty()) {
            val converted = changes.map { it.toCachedRevisionModel(roomId) }
            val persisted = cacheRepository.applyMessageRevisionsAsync(slot, converted)
            applyRevisionsInUi(
                channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                channelId = roomId,
                updated = if (persisted.isNotEmpty()) persisted else converted,
            )
        }
        if (reactionUpdates.isNotEmpty()) {
            for (item in reactionUpdates) {
                val msgId = AccountCacheRepository.managedMessageId(roomId, item.target)
                cacheRepository.updateMessageReactionsAsync(slot, msgId, item.reactions)
                applyReactionStateInMemory(msgId, item.reactions)
            }
        }
        if (changeCursor > 0L || reactionCursor > 0L) {
            val prev = cacheRepository.getChannelSyncCursorAsync(slot, AccountCacheRepository.CHANNEL_MANAGED_ROOM, roomId)
            val next = (prev ?: ChannelSyncCursorModel(AccountCacheRepository.CHANNEL_MANAGED_ROOM, roomId)).copy(
                changeCursor = maxOf(prev?.changeCursor ?: 0L, changeCursor),
                reactionCursor = maxOf(prev?.reactionCursor ?: 0L, reactionCursor),
            )
            if (next != prev) {
                cacheRepository.saveChannelSyncCursorAsync(slot, next)
            }
        }
    }

    internal suspend fun onManagedMessageChanged(
        slot: AccountSlotId,
        roomId: String,
        msg: ManagedRoomMessage,
    ) {
        val converted = msg.toCachedRevisionModel(roomId)
        val persisted = cacheRepository.applyMessageRevisionsAsync(slot, listOf(converted))
        applyRevisionsInUi(
            channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
            channelId = roomId,
            updated = if (persisted.isNotEmpty()) persisted else listOf(converted),
        )
    }

    internal suspend fun onManagedRevisionResult(
        slot: AccountSlotId,
        roomId: String,
        event: ManagedRoomEvent.RevisionResult,
    ) {
        val pending = event.requestId?.let { rid -> reqLock.withLock { pendingRevisions.remove(rid) } }
        if (event.code != null) {
            val msg = MessageRevisionPolicy.friendlyErrorMessage(event.code)
            when (pending?.kind) {
                RevisionKind.EDIT -> state.update { it.copy(editingBusy = false, editingError = msg) }
                RevisionKind.RECALL -> state.update { it.copy(recallBusy = false, recallConfirmMessage = null, statusBanner = msg) }
                RevisionKind.VERSIONS -> state.update { it.copy(revisionHistoryLoading = false, revisionHistoryError = msg) }
                null -> state.update { it.copy(statusBanner = msg) }
            }
            return
        }
        event.current?.let { cur -> onManagedMessageChanged(slot, roomId, cur) }
        when (pending?.kind) {
            RevisionKind.EDIT -> cancelEditingMessage()
            RevisionKind.RECALL -> state.update { it.copy(recallBusy = false, recallConfirmMessage = null) }
            RevisionKind.VERSIONS -> {
                state.update {
                    it.copy(
                        revisionHistoryLoading = false,
                        revisionHistoryVersions = event.versions.orEmpty(),
                        revisionHistoryError = null,
                    )
                }
            }
            null -> Unit
        }
    }

    internal suspend fun onManagedReactionUpdated(
        slot: AccountSlotId,
        roomId: String,
        target: Long,
        reactions: List<MessageReactionGroup>,
        reactionCursor: Long,
    ) {
        val messageId = AccountCacheRepository.managedMessageId(roomId, target)
        cacheRepository.updateMessageReactionsAsync(slot, messageId, reactions)
        applyReactionStateInMemory(messageId, reactions)
        if (reactionCursor > 0L) {
            val prev = cacheRepository.getChannelSyncCursorAsync(slot, AccountCacheRepository.CHANNEL_MANAGED_ROOM, roomId)
            val next = (prev ?: ChannelSyncCursorModel(AccountCacheRepository.CHANNEL_MANAGED_ROOM, roomId)).copy(
                reactionCursor = maxOf(prev?.reactionCursor ?: 0L, reactionCursor),
            )
            if (next != prev) cacheRepository.saveChannelSyncCursorAsync(slot, next)
        }
    }

    internal suspend fun onManagedReactionResult(
        slot: AccountSlotId,
        roomId: String,
        event: ManagedRoomEvent.ReactionResult,
    ) {
        val pending = event.requestId?.let { rid -> reqLock.withLock { pendingReactions.remove(rid) } }
        if (event.code != null) {
            if (pending != null) applyReactionStateInMemory(pending.messageId, pending.previous)
            state.update { it.copy(statusBanner = ReactionProtocol.friendlyErrorMessage(event.code)) }
            return
        }
        val target = event.target ?: return
        val reactions = event.reactions ?: return
        onManagedReactionUpdated(slot, roomId, target, reactions, event.reactionCursor)
    }

    internal fun onManagedRequestError(requestId: String?, code: String): Boolean {
        if (requestId.isNullOrBlank()) return false
        val pendingRev = reqLock.withLock { pendingRevisions.remove(requestId) }
        if (pendingRev != null) {
            val msg = MessageRevisionPolicy.friendlyErrorMessage(code)
            when (pendingRev.kind) {
                RevisionKind.EDIT -> state.update { it.copy(editingBusy = false, editingError = msg) }
                RevisionKind.RECALL -> state.update { it.copy(recallBusy = false, recallConfirmMessage = null, statusBanner = msg) }
                RevisionKind.VERSIONS -> state.update { it.copy(revisionHistoryLoading = false, revisionHistoryError = msg) }
            }
            return true
        }
        val pendingReact = reqLock.withLock { pendingReactions.remove(requestId) }
        if (pendingReact != null) {
            applyReactionStateInMemory(pendingReact.messageId, pendingReact.previous)
            state.update { it.copy(statusBanner = ReactionProtocol.friendlyErrorMessage(code)) }
            return true
        }
        return false
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    internal fun applyRevisionsInUi(
        channelKind: String,
        channelId: String,
        updated: List<CachedMessageModel>,
    ) {
        if (updated.isEmpty()) return
        val byId = updated.associateBy { it.messageId }
        val recalledIds = updated.filter { it.recalled }.map { it.messageId }.toSet()

        state.update { current ->
            val nextInbox = if (recalledIds.isNotEmpty() || updated.isNotEmpty()) {
                current.inboxAlerts.mapNotNull { alert ->
                    val rev = byId[alert.messageId] ?: return@mapNotNull alert
                    if (rev.recalled) null else alert.copy(preview = MessageAlertClassifier.plainPreview(rev.content))
                }
            } else {
                current.inboxAlerts
            }
            val nextReplyTarget = current.replyTarget?.let { rt ->
                val rev = byId[rt.messageId]
                when {
                    rev == null -> rt
                    rev.recalled -> null
                    else -> rev
                }
            }
            val nextActiveToast = current.activeAlertToast?.takeUnless { it.messageId in recalledIds }

            val activeTuple = store.activeChannelTuple(current)
            val isViewingChannel = activeTuple != null &&
                activeTuple.first == channelKind &&
                activeTuple.second == channelId

            val nextMessages = if (isViewingChannel) {
                current.messages.map { m ->
                    val rev = byId[m.messageId] ?: return@map m
                    if (MessageRevisionPolicy.isNewer(m, rev)) {
                        val nextRecalled = rev.recalled
                        val nextUnverified = rev.unverified && !nextRecalled
                        m.copy(
                            content = if (nextRecalled) "" else rev.content.ifEmpty { m.content },
                            version = maxOf(m.version, rev.version),
                            editedAtMs = if (nextRecalled) null else (rev.editedAtMs ?: m.editedAtMs),
                            recalled = nextRecalled,
                            unverified = nextUnverified,
                            forwardedAs = rev.forwardedAs ?: m.forwardedAs,
                            reactions = if (nextRecalled || nextUnverified) emptyList() else m.reactions,
                        )
                    } else {
                        m
                    }
                }
            } else {
                current.messages
            }

            val nextEditingId = if (current.editingMessageId in recalledIds) null else current.editingMessageId
            val nextDetails = current.reactionDetailsTarget?.let { dt ->
                if (dt.messageId in recalledIds) null else nextMessages.firstOrNull { it.messageId == dt.messageId } ?: dt
            }
            val nextPicker = current.reactionPickerTarget?.takeUnless { it.messageId in recalledIds }

            current.copy(
                messages = nextMessages,
                inboxAlerts = nextInbox,
                activeAlertToast = nextActiveToast,
                replyTarget = nextReplyTarget,
                editingMessageId = nextEditingId,
                reactionDetailsTarget = nextDetails,
                reactionPickerTarget = nextPicker,
            )
        }
    }

    private fun applyReactionStateInMemory(
        messageId: String,
        reactions: List<MessageReactionGroup>,
    ) {
        state.update { current ->
            var touched = false
            val nextMessages = current.messages.map { m ->
                if (m.messageId == messageId) {
                    touched = true
                    m.copy(reactions = reactions)
                } else {
                    m
                }
            }
            val nextDetails = current.reactionDetailsTarget?.let { dt ->
                if (dt.messageId == messageId) {
                    if (reactions.isEmpty()) null else dt.copy(reactions = reactions)
                } else {
                    dt
                }
            }
            if (touched || nextDetails != current.reactionDetailsTarget) {
                current.copy(messages = nextMessages, reactionDetailsTarget = nextDetails)
            } else {
                current
            }
        }
    }

    private fun PublicMessageChange.toRevisionModel(roomId: String): CachedMessageModel = CachedMessageModel(
        messageId = AccountCacheRepository.roomMessageId(roomId, timestamp),
        channelKind = AccountCacheRepository.CHANNEL_ROOM,
        channelId = roomId,
        clientMessageId = null,
        senderId = user?.id?.ifBlank { null },
        senderName = senderName ?: user?.displayName.orEmpty(),
        senderAvatarUrl = user?.avatarUrl,
        content = if (recalled) "" else message.orEmpty(),
        createdAtMs = timestamp,
        deliveryState = DeliveryState.SENT,
        version = version,
        editedAtMs = editedAt,
        recalled = recalled,
        unverified = unverified,
        questionId = questionId,
        questionAt = questionAt,
        forwardedAs = forwardedAs,
        reactions = if (recalled || unverified) emptyList() else reactions,
    )

    private fun ManagedRoomMessage.toCachedRevisionModel(roomId: String): CachedMessageModel = CachedMessageModel(
        messageId = AccountCacheRepository.managedMessageId(roomId, seq),
        channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
        channelId = roomId,
        clientMessageId = clientMessageId,
        senderId = senderId.ifBlank { null },
        senderName = senderName,
        senderAvatarUrl = senderAvatarUrl,
        content = if (recalled) "" else store.composerAlerts.formatSeqReplyContent(replyTo, text),
        createdAtMs = timestamp,
        deliveryState = DeliveryState.SENT,
        version = version,
        editedAtMs = editedAt,
        recalled = recalled,
        replyVersion = replyVersion,
        replyVersions = replyVersions,
        reactions = if (recalled) emptyList() else reactions,
    )

    private fun editableSourceFor(message: CachedMessageModel): String {
        // Managed Room & DM replies are stored locally with a synthetic `<$SEKAI:Reply:ref=seq:N> ` prefix;
        // the server's `payload.text` does NOT contain that synthetic prefix.
        return if (message.channelKind == AccountCacheRepository.CHANNEL_MANAGED_ROOM ||
            message.channelKind == AccountCacheRepository.CHANNEL_DM
        ) {
            message.content.replace(Regex("^<\\\$SEKAI:Reply:ref=seq:\\d+>\\s*"), "")
        } else {
            message.content
        }
    }

    private fun resolveActorId(current: TwilightUiState): String? =
        if (current.isAuthenticated) current.activeSlot.accountKey else current.currentUser?.id

    private fun isChannelWritable(current: TwilightUiState, channelKind: String): Boolean = when (channelKind) {
        AccountCacheRepository.CHANNEL_ROOM -> true
        AccountCacheRepository.CHANNEL_MANAGED_ROOM -> current.activeManagedRoom?.status != "archived"
        AccountCacheRepository.CHANNEL_DM -> current.activeDmConversation?.let { dm ->
            dm.state == "accepted" && !dm.refuseIncoming
        } == true
        else -> false
    }

    fun canReactTo(message: CachedMessageModel, current: TwilightUiState): Boolean {
        if (!current.isAuthenticated) return false
        if (message.channelKind != AccountCacheRepository.CHANNEL_ROOM &&
            message.channelKind != AccountCacheRepository.CHANNEL_MANAGED_ROOM
        ) return false
        if (message.deliveryState != DeliveryState.SENT || message.recalled || message.unverified) return false
        if (message.channelKind == AccountCacheRepository.CHANNEL_MANAGED_ROOM &&
            current.activeManagedRoom?.status == "archived"
        ) return false
        return true
    }

    private fun channelKeyFor(channelKind: String, channelId: String): String = when (channelKind) {
        AccountCacheRepository.CHANNEL_ROOM -> RoomConnectionPool.publicKey(channelId)
        AccountCacheRepository.CHANNEL_MANAGED_ROOM -> RoomConnectionPool.managedKey(channelId)
        else -> "dm:$channelId"
    }

    private fun resolveOriginalImageUrl(imageUrl: String): String =
        moe.asahinahotaru.twilight.light.renderer.parser.SekaiResourceResolver.resolveOriginalImageUrl(imageUrl)

    private fun resolveDownloadFileName(
        url: String,
        disposition: String,
        contentType: String?,
    ): String {
        val utf8Match = Regex("""filename\*=UTF-8''([^;]+)""", RegexOption.IGNORE_CASE).find(disposition)
        val plainMatch = Regex("""filename="([^"]+)"|filename=([^;]+)""", RegexOption.IGNORE_CASE).find(disposition)
        val fromHeader = when {
            utf8Match != null -> EncodingUtils.percentDecode(utf8Match.groupValues[1].trim())
            plainMatch != null -> (plainMatch.groupValues[1].ifBlank { plainMatch.groupValues[2] }).trim()
            else -> null
        }
        val baseName = fromHeader?.takeIf { it.isNotBlank() }
            ?: url.substringBefore('?').substringAfterLast('/').takeIf { it.isNotBlank() }
            ?: "image"
        val ext = when (contentType) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/heic" -> "heic"
            "image/heif" -> "heif"
            "image/avif" -> "avif"
            "image/svg+xml" -> "svg"
            "image/bmp" -> "bmp"
            "image/tiff" -> "tif"
            else -> null
        }
        return if (ext != null && !baseName.endsWith(".$ext", ignoreCase = true) && fromHeader == null) {
            "${baseName.replace(Regex("""\.(?:jpe?g|png|webp|gif|heic|heif|avif|svg|bmp|tiff?)$""", RegexOption.IGNORE_CASE), "")}.$ext"
        } else {
            baseName
        }
    }
}
