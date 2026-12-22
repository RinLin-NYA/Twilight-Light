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

import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomPresenceState
import moe.asahinahotaru.twilight.light.protocol.connection.RoomConnectionPool
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomInfo
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedRoomModel
import kotlin.time.Clock

/**
 * Handles off-main-thread workspace switching, public room selection, random private room creation,
 * and local-first older history pagination with channel-switch generation guards.
 */
internal class TwilightStoreNavigation(
    private val store: TwilightAppStore,
) {
    private val state get() = store._state
    private val cacheRepository get() = store.cacheRepository

    fun selectWorkspaceSection(section: WorkspaceSection) {
        val current = state.value
        if (current.workspaceSection == section) return
        store.revisionsReactions.clearTransientState()
        store.saveCurrentDraftAsync()

        when (section) {
            WorkspaceSection.PUBLIC_ROOMS -> {
                val gen = store.nextChannelSwitchGeneration()
                val roomId = current.activeRoomId
                val pubKey = RoomConnectionPool.publicKey(roomId)
                val slot = current.activeSlot
                val rememberReadingPos = current.chatDisplayPreferences.rememberReadingPosition
                val restoredPresence = store.getRoomPresence(pubKey)
                val restoredConn = store.roomConnectionPool?.stateFor(pubKey) ?: RoomConnectionState.CONNECTING
                store.clearRoomUnread(pubKey, roomId)
                state.update {
                    it.copy(
                        workspaceSection = section,
                        messages = emptyList(),
                        draftText = "",
                        replyTarget = null,
                        visibilityConsent = null,
                        hasMoreHistory = it.isAuthenticated,
                        savedReadingAnchor = null,
                        presence = restoredPresence,
                        connectionState = restoredConn,
                    )
                }
                val scope = store.accountScope
                if (scope != null) {
                    scope.launch {
                        val cached = cacheRepository.getRecentMessagesAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId)
                        val hasLocalOlder = cached.minOfOrNull { it.createdAtMs }?.let { oldest ->
                            cacheRepository.hasMessagesBeforeAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId, oldest)
                        } == true
                        val draft = cacheRepository.getDraftAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId)
                        val anchor = if (rememberReadingPos) {
                            cacheRepository.getReadingAnchorAsync(slot, AccountCacheRepository.CHANNEL_ROOM, roomId)
                        } else {
                            null
                        }
                        if (gen != store.currentChannelSwitchGeneration()) return@launch
                        state.update {
                            if (gen != store.currentChannelSwitchGeneration()) return@update it
                            it.copy(
                                messages = cached,
                                draftText = draft,
                                hasMoreHistory = hasLocalOlder || it.isAuthenticated,
                                savedReadingAnchor = anchor,
                            )
                        }
                        if (gen != store.currentChannelSwitchGeneration()) return@launch
                        store.sessionEvents.connectActivePublicRoom(roomId)
                    }
                } else {
                    store.sessionEvents.connectActivePublicRoom(roomId)
                }
            }
            WorkspaceSection.MANAGED_ROOMS -> {
                store.nextChannelSwitchGeneration()
                store.voiceController.leaveAsync()
                val existingId = state.value.activeManagedRoomId
                val restoredConn = existingId?.let {
                    store.roomConnectionPool?.stateFor(RoomConnectionPool.managedKey(it))
                } ?: RoomConnectionState.DISCONNECTED
                state.update {
                    it.copy(
                        workspaceSection = section,
                        messages = emptyList(),
                        draftText = "",
                        replyTarget = null,
                        presence = existingId?.let { store.getRoomPresence(RoomConnectionPool.managedKey(it)) } ?: RoomPresenceState(),
                        hasMoreHistory = false,
                        connectionState = restoredConn,
                    )
                }
                store.refreshManagedRooms()
                if (existingId != null && state.value.isAuthenticated) {
                    store.selectManagedRoom(existingId)
                } else {
                    store.roomConnectionPool?.setActiveNonRoomChannel(null)
                }
            }
            WorkspaceSection.DIRECT_MESSAGES -> {
                store.nextChannelSwitchGeneration()
                store.voiceController.leaveAsync()
                val existingDm = state.value.activeDmId
                store.roomConnectionPool?.setActiveNonRoomChannel(existingDm?.let { "dm:$it" })
                state.update {
                    it.copy(
                        workspaceSection = section,
                        messages = emptyList(),
                        draftText = "",
                        replyTarget = null,
                        visibilityConsent = null,
                        presence = RoomPresenceState(),
                        hasMoreHistory = false,
                        connectionState = if (it.isAuthenticated) RoomConnectionState.CONNECTED else RoomConnectionState.DISCONNECTED,
                    )
                }
                store.refreshSocialAndDms()
                if (existingDm != null && state.value.isAuthenticated) {
                    store.selectDmConversation(existingDm)
                }
            }
        }
    }

    fun selectRoom(roomId: String) {
        val normalized = roomId.trim()
        if (normalized.isEmpty()) return
        val currentState = state.value
        if (currentState.workspaceSection == WorkspaceSection.PUBLIC_ROOMS &&
            normalized == currentState.activeRoomId &&
            currentState.connectionState != RoomConnectionState.DISCONNECTED
        ) {
            store.clearRoomUnread(RoomConnectionPool.publicKey(normalized), normalized)
            return
        }

        val gen = store.nextChannelSwitchGeneration()
        store.revisionsReactions.clearTransientState()
        store.saveCurrentDraftAsync()
        val pubKey = RoomConnectionPool.publicKey(normalized)
        store.clearRoomUnread(pubKey, normalized)
        TwilightLogBuffer.debug("Navigation", "Switching to public room '$normalized' (gen=$gen)")

        val isNewCustomRoom = currentState.rooms.none { it.id == normalized }
        val updatedRooms = if (isNewCustomRoom) {
            currentState.rooms + OfficialRoomInfo(id = normalized, name = normalized, kind = "custom")
        } else {
            currentState.rooms
        }

        val restoredPresence = store.getRoomPresence(pubKey)
        val restoredConn = store.roomConnectionPool?.stateFor(pubKey) ?: RoomConnectionState.CONNECTING

        store.recordChannelNavigation(WorkspaceSection.PUBLIC_ROOMS, normalized)
        state.update {
            it.copy(
                workspaceSection = WorkspaceSection.PUBLIC_ROOMS,
                rooms = updatedRooms,
                activeRoomId = normalized,
                messages = emptyList(),
                presence = restoredPresence,
                connectionState = restoredConn,
                hasMoreHistory = it.isAuthenticated,
                loadingOlderHistory = false,
                savedReadingAnchor = null,
                draftText = "",
                replyTarget = null,
                visibilityConsent = null,
                statusBanner = null,
                showJoinRoomDialog = false,
            )
        }

        val scope = store.accountScope
        val slot = currentState.activeSlot
        val rememberReadingPos = currentState.chatDisplayPreferences.rememberReadingPosition
        if (scope == null) {
            store.sessionEvents.connectActivePublicRoom(normalized)
            return
        }
        scope.launch {
            if (isNewCustomRoom) {
                cacheRepository.upsertRoomAsync(
                    slot,
                    CachedRoomModel(
                        roomId = normalized,
                        roomKind = "LEGACY",
                        displayName = normalized,
                        description = "",
                        lastActivityAtMs = Clock.System.now().toEpochMilliseconds(),
                    ),
                )
            }
            val cachedMessages = cacheRepository.getRecentMessagesAsync(
                slotId = slot,
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = normalized,
            )
            val hasLocalOlder = cachedMessages.minOfOrNull { it.createdAtMs }?.let { oldest ->
                cacheRepository.hasMessagesBeforeAsync(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = normalized,
                    beforeTimestampMs = oldest,
                )
            } == true
            val nextDraft = cacheRepository.getDraftAsync(
                slotId = slot,
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = normalized,
            )
            val readingAnchor = if (rememberReadingPos) {
                cacheRepository.getReadingAnchorAsync(slot, AccountCacheRepository.CHANNEL_ROOM, normalized)
            } else {
                null
            }
            if (gen != store.currentChannelSwitchGeneration()) return@launch
            state.update {
                if (gen != store.currentChannelSwitchGeneration()) return@update it
                it.copy(
                    messages = cachedMessages,
                    hasMoreHistory = hasLocalOlder || it.isAuthenticated,
                    savedReadingAnchor = readingAnchor,
                    draftText = nextDraft,
                )
            }
            if (gen != store.currentChannelSwitchGeneration()) return@launch
            store.sessionEvents.connectActivePublicRoom(normalized)
        }
    }

    fun loadOlderHistory() {
        val current = state.value
        if (current.loadingOlderHistory || !current.hasMoreHistory) return
        val scope = store.accountScope ?: return
        val slot = current.activeSlot
        val gen = store.currentChannelSwitchGeneration()
        state.update { it.copy(loadingOlderHistory = true) }

        scope.launch {
            when (current.workspaceSection) {
                WorkspaceSection.PUBLIC_ROOMS -> loadOlderPublicHistory(current, slot, gen)
                WorkspaceSection.MANAGED_ROOMS -> loadOlderManagedHistory(current, slot, gen)
                WorkspaceSection.DIRECT_MESSAGES -> loadOlderDmHistory(current, slot, gen)
            }
        }
    }

    private suspend fun loadOlderPublicHistory(
        current: TwilightUiState,
        slot: moe.asahinahotaru.twilight.light.auth.model.AccountSlotId,
        gen: Long,
    ) {
        val roomId = current.activeRoomId
        val oldestTs = current.messages.minOfOrNull { it.createdAtMs }
        if (oldestTs == null) {
            if (gen == store.currentChannelSwitchGeneration()) state.update { it.copy(loadingOlderHistory = false) }
            return
        }
        val localOlder = cacheRepository.getMessagesBeforeAsync(
            slotId = slot,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = roomId,
            beforeTimestampMs = oldestTs,
        )
        if (gen != store.currentChannelSwitchGeneration()) return
        if (localOlder.isNotEmpty()) {
            val candidateOldest = (current.messages + localOlder).minOfOrNull { it.createdAtMs }
            val moreLocal = candidateOldest != null && cacheRepository.hasMessagesBeforeAsync(
                slot,
                AccountCacheRepository.CHANNEL_ROOM,
                roomId,
                candidateOldest,
            )
            if (gen != store.currentChannelSwitchGeneration()) return
            state.update { s ->
                if (gen != store.currentChannelSwitchGeneration() ||
                    s.workspaceSection != WorkspaceSection.PUBLIC_ROOMS ||
                    s.activeRoomId != roomId
                ) {
                    return@update s
                }
                val byId = s.messages.associateBy { it.messageId }.toMutableMap()
                for (m in localOlder) if (m.messageId !in byId) byId[m.messageId] = m
                s.copy(
                    messages = byId.values.sortedBy { it.createdAtMs },
                    hasMoreHistory = moreLocal || s.isAuthenticated,
                    loadingOlderHistory = false,
                )
            }
            return
        }
        if (!current.isAuthenticated) {
            state.update { it.copy(hasMoreHistory = false, loadingOlderHistory = false) }
            return
        }
        val sent = store.roomConnectionPool?.publicSocket(roomId)?.requestHistory(before = oldestTs)
        if (sent == null && gen == store.currentChannelSwitchGeneration()) {
            state.update { it.copy(loadingOlderHistory = false) }
        }
    }

    private suspend fun loadOlderManagedHistory(
        current: TwilightUiState,
        slot: moe.asahinahotaru.twilight.light.auth.model.AccountSlotId,
        gen: Long,
    ) {
        val roomId = current.activeManagedRoomId ?: run {
            state.update { it.copy(loadingOlderHistory = false) }
            return
        }
        val oldestTs = current.messages.minOfOrNull { it.createdAtMs }
        if (oldestTs != null) {
            val localOlder = cacheRepository.getMessagesBeforeAsync(
                slotId = slot,
                channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                channelId = roomId,
                beforeTimestampMs = oldestTs,
            )
            if (gen != store.currentChannelSwitchGeneration()) return
            if (localOlder.isNotEmpty()) {
                localOlder.mapNotNull { AccountCacheRepository.extractManagedSeq(roomId, it.messageId) }
                    .minOrNull()
                    ?.let { minSeq -> store.managedOldestSeq = minOf(store.managedOldestSeq, minSeq) }
                val candidateOldest = (current.messages + localOlder).minOfOrNull { it.createdAtMs }
                val moreLocal = candidateOldest != null && cacheRepository.hasMessagesBeforeAsync(
                    slot,
                    AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    roomId,
                    candidateOldest,
                )
                if (gen != store.currentChannelSwitchGeneration()) return
                state.update { s ->
                    if (gen != store.currentChannelSwitchGeneration() ||
                        s.workspaceSection != WorkspaceSection.MANAGED_ROOMS ||
                        s.activeManagedRoomId != roomId
                    ) {
                        return@update s
                    }
                    val byId = s.messages.associateBy { it.messageId }.toMutableMap()
                    for (m in localOlder) if (m.messageId !in byId) byId[m.messageId] = m
                    s.copy(
                        messages = byId.values.sortedBy { it.createdAtMs },
                        hasMoreHistory = moreLocal || (store.managedOldestSeq > 1L && store.managedOldestSeq != Long.MAX_VALUE),
                        loadingOlderHistory = false,
                    )
                }
                return
            }
        }
        if (store.managedOldestSeq <= 1L || store.managedOldestSeq == Long.MAX_VALUE) {
            state.update { it.copy(hasMoreHistory = false, loadingOlderHistory = false) }
            return
        }
        val ok = store.roomConnectionPool?.managedSocket(roomId)?.requestOlderHistory(store.managedOldestSeq) == true
        if (!ok && gen == store.currentChannelSwitchGeneration()) {
            state.update { it.copy(loadingOlderHistory = false) }
        }
    }

    private suspend fun loadOlderDmHistory(
        current: TwilightUiState,
        slot: moe.asahinahotaru.twilight.light.auth.model.AccountSlotId,
        gen: Long,
    ) {
        val convId = current.activeDmId ?: run {
            state.update { it.copy(loadingOlderHistory = false) }
            return
        }
        val oldestTs = current.messages.minOfOrNull { it.createdAtMs }
        if (oldestTs != null) {
            val localOlder = cacheRepository.getMessagesBeforeAsync(
                slotId = slot,
                channelKind = AccountCacheRepository.CHANNEL_DM,
                channelId = convId,
                beforeTimestampMs = oldestTs,
            )
            if (gen != store.currentChannelSwitchGeneration()) return
            if (localOlder.isNotEmpty()) {
                localOlder.mapNotNull { AccountCacheRepository.extractDmSeq(convId, it.messageId) }
                    .minOrNull()
                    ?.let { minSeq -> store.dmOldestSeq = minOf(store.dmOldestSeq, minSeq) }
                val candidateOldest = (current.messages + localOlder).minOfOrNull { it.createdAtMs }
                val moreLocal = candidateOldest != null && cacheRepository.hasMessagesBeforeAsync(
                    slot,
                    AccountCacheRepository.CHANNEL_DM,
                    convId,
                    candidateOldest,
                )
                if (gen != store.currentChannelSwitchGeneration()) return
                state.update { s ->
                    if (gen != store.currentChannelSwitchGeneration() ||
                        s.workspaceSection != WorkspaceSection.DIRECT_MESSAGES ||
                        s.activeDmId != convId
                    ) {
                        return@update s
                    }
                    val byId = s.messages.associateBy { it.messageId }.toMutableMap()
                    for (m in localOlder) if (m.messageId !in byId) byId[m.messageId] = m
                    s.copy(
                        messages = byId.values.sortedBy { it.createdAtMs },
                        hasMoreHistory = moreLocal || (store.dmOldestSeq > 1L && store.dmOldestSeq != Long.MAX_VALUE),
                        loadingOlderHistory = false,
                    )
                }
                return
            }
        }
        if (store.dmOldestSeq <= 1L || store.dmOldestSeq == Long.MAX_VALUE) {
            state.update { it.copy(hasMoreHistory = false, loadingOlderHistory = false) }
            return
        }
        val client = store.activeHttpClient ?: run {
            state.update { it.copy(loadingOlderHistory = false) }
            return
        }
        try {
            val token = store.sessionEvents.obtainAccessToken(current.activeServer, slot, client, false)
            val page = store.socialAndDmClient.fetchMessages(
                server = current.activeServer,
                httpClient = client,
                accessToken = token,
                conversationId = convId,
                beforeSeq = store.dmOldestSeq,
            )
            store.socialDm.mergeDmMessagesAsync(slot, convId, page.messages, page.more)
        } catch (e: Exception) {
            if (gen == store.currentChannelSwitchGeneration()) {
                state.update { it.copy(statusBanner = e.message) }
            }
        } finally {
            if (gen == store.currentChannelSwitchGeneration()) {
                state.update { it.copy(loadingOlderHistory = false) }
            }
        }
    }

    fun createRandomPrivateRoom() {
        val current = state.value
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            try {
                val roomId = store.officialRoomsClient.createPrivateRoom(current.activeServer, client)
                state.update { it.copy(showJoinRoomDialog = false) }
                selectRoom(roomId)
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message ?: "Failed to create private room") }
            }
        }
    }
}
