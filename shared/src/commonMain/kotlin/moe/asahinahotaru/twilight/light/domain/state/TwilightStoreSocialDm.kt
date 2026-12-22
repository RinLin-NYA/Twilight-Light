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

import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomPresenceState
import moe.asahinahotaru.twilight.light.protocol.dm.DmConversation
import moe.asahinahotaru.twilight.light.protocol.dm.DmMessage
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedDmConversationModel
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.ChannelSyncCursorModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState

/**
 * Handles friends, social profile cards, Direct Message conversations, requests,
 * off-main-thread DM selection, unlimited forward catch-up, and message retries for [TwilightAppStore].
 */
internal class TwilightStoreSocialDm(
    private val store: TwilightAppStore,
) {
    private val state get() = store._state
    private val cacheRepository get() = store.cacheRepository
    private val socialAndDmClient get() = store.socialAndDmClient

    fun refreshSocialAndDms() {
        val current = state.value
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return

        scope.launch {
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                try {
                    socialAndDmClient.registerSocialProfile(current.activeServer, client, token)
                } catch (_: Exception) {
                    // Non-fatal if social registration is rate-limited
                }
                val friendsResp = runCatching {
                    socialAndDmClient.fetchFriends(current.activeServer, client, token)
                }.getOrNull()
                val convResp = runCatching {
                    socialAndDmClient.fetchConversations(current.activeServer, client, token)
                }.getOrNull()

                if (friendsResp != null) {
                    state.update { it.copy(friends = friendsResp.people) }
                }
                if (convResp != null) {
                    val visible = convResp.conversations.filterNot { it.hidden }
                        .sortedByDescending { it.updatedAt }
                    for (conv in visible) {
                        cacheDmConversationAsync(current.activeSlot, conv, convResp.revision)
                    }
                    state.update { it.copy(dmConversations = visible) }
                }
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message) }
            }
        }
    }

    fun updateSocialSearchQuery(query: String) {
        state.update { it.copy(socialSearchQuery = query) }
    }

    fun searchPeople() {
        val current = state.value
        val query = current.socialSearchQuery.trim()
        if (!current.isAuthenticated || query.isEmpty()) {
            state.update { it.copy(socialSearchResults = emptyList()) }
            return
        }
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val results = socialAndDmClient.searchPeople(current.activeServer, client, token, query)
                state.update { it.copy(socialSearchResults = results) }
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message ?: "User search failed") }
            }
        }
    }

    fun openProfileCard(fallback: ChatUserProfile) {
        val current = state.value
        val existingFriend = current.friends.firstOrNull { it.profile.id == fallback.id && fallback.id.isNotBlank() }
        state.update {
            it.copy(
                activeProfileCard = ProfileCardState(
                    profile = existingFriend?.profile ?: fallback,
                    relationshipState = existingFriend?.state ?: "none",
                    requestId = existingFriend?.requestId,
                    loading = fallback.id.isNotBlank() && fallback.authenticated,
                ),
            )
        }
        if (fallback.id.isBlank() || !fallback.authenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            try {
                val fetchedProfile = runCatching {
                    socialAndDmClient.fetchPublicProfile(current.activeServer, client, fallback.id)
                }.getOrNull()
                val rel = if (current.isAuthenticated && fallback.id != current.activeSlot.accountKey) {
                    runCatching {
                        val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                        socialAndDmClient.fetchRelationship(current.activeServer, client, token, fallback.id)
                    }.getOrNull()
                } else {
                    null
                }
                state.update { s ->
                    val card = s.activeProfileCard
                    if (card == null || card.profile.id != fallback.id) return@update s
                    s.copy(
                        activeProfileCard = card.copy(
                            profile = fetchedProfile?.copy(online = card.profile.online || fetchedProfile.online) ?: card.profile,
                            relationshipState = rel?.state ?: card.relationshipState,
                            requestId = rel?.requestId ?: card.requestId,
                            loading = false,
                        ),
                    )
                }
            } catch (_: Exception) {
                state.update { s ->
                    val card = s.activeProfileCard
                    if (card == null || card.profile.id != fallback.id) s else s.copy(activeProfileCard = card.copy(loading = false))
                }
            }
        }
    }

    fun dismissProfileCard() {
        state.update { it.copy(activeProfileCard = null) }
    }

    fun performFriendAction(peerId: String, action: String, requestId: String? = null) {
        val current = state.value
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val rel = socialAndDmClient.friendAction(current.activeServer, client, token, peerId, action, requestId)
                state.update { s ->
                    val card = s.activeProfileCard
                    if (card != null && card.profile.id == peerId) {
                        s.copy(
                            activeProfileCard = card.copy(
                                relationshipState = rel.state,
                                requestId = rel.requestId,
                            ),
                        )
                    } else {
                        s
                    }
                }
                refreshSocialAndDms()
                if (current.socialSearchQuery.isNotBlank()) searchPeople()
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message ?: "Friend action failed") }
            }
        }
    }

    fun openDmWithPeer(peerId: String, sourceType: String? = null, sourceRoom: String? = null) {
        val current = state.value
        if (!current.isAuthenticated) return
        val isFriend = current.friends.any {
            it.profile.id == peerId && (it.state == "friends" || it.state == "friend")
        }
        val resolvedSourceType = sourceType ?: when {
            isFriend -> "friend"
            current.workspaceSection == WorkspaceSection.MANAGED_ROOMS -> "managed"
            else -> "room"
        }
        val resolvedSourceRoom = sourceRoom ?: when (resolvedSourceType) {
            "managed" -> current.activeManagedRoomId
            "room" -> current.activeRoomId
            else -> null
        }
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val conv = socialAndDmClient.openConversation(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    peerId = peerId,
                    sourceType = resolvedSourceType,
                    sourceRoom = resolvedSourceRoom,
                )
                cacheDmConversationAsync(current.activeSlot, conv, 0L)
                state.update { s ->
                    val merged = (listOf(conv) + s.dmConversations.filterNot { it.id == conv.id })
                        .sortedByDescending { it.updatedAt }
                    s.copy(dmConversations = merged, activeProfileCard = null)
                }
                selectDmConversation(conv.id)
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message ?: "Failed to open DM") }
            }
        }
    }

    fun selectDmConversation(conversationId: String) {
        val current = state.value
        if (!current.isAuthenticated) return
        val gen = store.nextChannelSwitchGeneration()
        store.revisionsReactions.clearTransientState()
        store.saveCurrentDraftAsync()
        store.roomConnectionPool?.setActiveNonRoomChannel("dm:$conversationId")
        store.notificationBridge.cancelForChannel("dm:$conversationId")

        TwilightLogBuffer.debug("Navigation", "Switching to DM conversation '$conversationId' (gen=$gen)")
        store.recordChannelNavigation(WorkspaceSection.DIRECT_MESSAGES, conversationId)
        store.dmOldestSeq = Long.MAX_VALUE
        store.dmLatestSeq = 0L

        state.update {
            it.copy(
                workspaceSection = WorkspaceSection.DIRECT_MESSAGES,
                activeDmId = conversationId,
                messages = emptyList(),
                draftText = "",
                replyTarget = null,
                savedReadingAnchor = null,
                visibilityConsent = null,
                presence = RoomPresenceState(),
                hasMoreHistory = false,
                loadingOlderHistory = false,
                connectionState = RoomConnectionState.CONNECTED,
                statusBanner = null,
            )
        }

        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        val slot = current.activeSlot
        val server = current.activeServer
        val rememberReadingPos = current.chatDisplayPreferences.rememberReadingPosition

        scope.launch {
            val cached = cacheRepository.getRecentMessagesAsync(
                slot,
                AccountCacheRepository.CHANNEL_DM,
                conversationId,
            )
            val hasLocalOlder = cached.minOfOrNull { it.createdAtMs }?.let { oldest ->
                cacheRepository.hasMessagesBeforeAsync(
                    slot,
                    AccountCacheRepository.CHANNEL_DM,
                    conversationId,
                    oldest,
                )
            } == true
            val cachedSeqs = cached.mapNotNull { AccountCacheRepository.extractDmSeq(conversationId, it.messageId) }
            val draft = cacheRepository.getDraftAsync(
                slot,
                AccountCacheRepository.CHANNEL_DM,
                conversationId,
            )
            val readingAnchor = if (rememberReadingPos) {
                cacheRepository.getReadingAnchorAsync(
                    slot,
                    AccountCacheRepository.CHANNEL_DM,
                    conversationId,
                )
            } else {
                null
            }
            if (gen != store.currentChannelSwitchGeneration()) return@launch

            store.dmOldestSeq = cachedSeqs.minOrNull() ?: Long.MAX_VALUE
            store.dmLatestSeq = cachedSeqs.maxOrNull() ?: 0L

            state.update {
                if (gen != store.currentChannelSwitchGeneration()) return@update it
                it.copy(
                    messages = cached,
                    draftText = draft,
                    savedReadingAnchor = readingAnchor,
                    hasMoreHistory = hasLocalOlder || (store.dmOldestSeq > 1L && store.dmOldestSeq != Long.MAX_VALUE),
                )
            }

            syncDmConversationForward(
                server = server,
                slot = slot,
                client = client,
                conversationId = conversationId,
                initialAfterSeq = store.dmLatestSeq.takeIf { it > 0L },
                hasLocalOlder = hasLocalOlder,
                expectedGeneration = gen,
            )
        }
    }

    internal fun syncDmConversationForward(
        server: ServerProfile,
        slot: AccountSlotId,
        client: HttpClient,
        conversationId: String,
        initialAfterSeq: Long?,
        hasLocalOlder: Boolean = false,
        expectedGeneration: Long? = null,
    ) {
        val scope = store.accountScope ?: return
        scope.launch {
            val savedCursor = cacheRepository.getChannelSyncCursorAsync(
                slot,
                AccountCacheRepository.CHANNEL_DM,
                conversationId,
            )
            val initialChangesAfter = savedCursor?.changeCursor ?: if (initialAfterSeq != null) 0L else null
            store.historySyncCoordinator.syncDmForwardWithChanges(
                scope = scope,
                conversationId = conversationId,
                initialAfterSeq = initialAfterSeq,
                initialChangesAfter = initialChangesAfter,
                fetchPage = { afterSeq, changesAfter ->
                    val token = store.sessionEvents.obtainAccessToken(server, slot, client, false)
                    socialAndDmClient.fetchMessages(
                        server = server,
                        httpClient = client,
                        accessToken = token,
                        conversationId = conversationId,
                        afterSeq = afterSeq,
                        changesAfter = changesAfter,
                    )
                },
                onPageLoaded = { resp, isForward ->
                    resp.conversation?.let { conv ->
                        cacheDmConversationAsync(slot, conv, 0L)
                        upsertDmInState(conv)
                    }
                    if (resp.changes.isNotEmpty()) {
                        applyDmRevisionMessagesAsync(slot, conversationId, resp.changes)
                    }
                    if (expectedGeneration != null && expectedGeneration != store.currentChannelSwitchGeneration()) {
                        val converted = convertDmMessages(slot, conversationId, resp.messages)
                        cacheRepository.reconcileAndUpsertMessagesAsync(
                            slotId = slot,
                            channelKind = AccountCacheRepository.CHANNEL_DM,
                            channelId = conversationId,
                            confirmedMessages = converted,
                        )
                        return@syncDmForwardWithChanges
                    }
                    val effectiveHasMore = if (isForward) {
                        hasLocalOlder || (store.dmOldestSeq > 1L && store.dmOldestSeq != Long.MAX_VALUE)
                    } else {
                        resp.more || hasLocalOlder
                    }
                    mergeDmMessagesAsync(slot, conversationId, resp.messages, effectiveHasMore)
                },
                onCompleted = { highestSeq, finalChangeCursor ->
                    if (finalChangeCursor > 0L) {
                        cacheRepository.saveChannelSyncCursorAsync(
                            slot,
                            ChannelSyncCursorModel(
                                channelKind = AccountCacheRepository.CHANNEL_DM,
                                channelId = conversationId,
                                changeCursor = finalChangeCursor,
                            ),
                        )
                    }
                    if (expectedGeneration != null && expectedGeneration != store.currentChannelSwitchGeneration()) return@syncDmForwardWithChanges
                    if (highestSeq > 0L) {
                        try {
                            val token = store.sessionEvents.obtainAccessToken(server, slot, client, false)
                            val updated = socialAndDmClient.markRead(server, client, token, conversationId, highestSeq)
                            upsertDmInState(updated)
                        } catch (_: Exception) {
                            // Best-effort read receipt
                        }
                    }
                },
                onError = { e ->
                    if (expectedGeneration == null || expectedGeneration == store.currentChannelSwitchGeneration()) {
                        state.update { it.copy(statusBanner = e.message ?: "Failed to load DM messages") }
                    }
                },
            )
        }
    }

    internal suspend fun applyDmRevisionMessagesAsync(
        slot: AccountSlotId,
        conversationId: String,
        changes: List<DmMessage>,
    ) {
        if (changes.isEmpty()) return
        val converted = convertDmMessages(slot, conversationId, changes)
        val persisted = cacheRepository.applyMessageRevisionsAsync(slot, converted)
        store.revisionsReactions.applyRevisionsInUi(
            channelKind = AccountCacheRepository.CHANNEL_DM,
            channelId = conversationId,
            updated = if (persisted.isNotEmpty()) persisted else converted,
        )
    }

    fun respondToDmRequest(conversationId: String, accept: Boolean) {
        val current = state.value
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = if (accept) {
                    socialAndDmClient.acceptRequest(current.activeServer, client, token, conversationId)
                } else {
                    socialAndDmClient.rejectRequest(current.activeServer, client, token, conversationId)
                }
                cacheDmConversationAsync(current.activeSlot, updated, 0L)
                upsertDmInState(updated)
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message) }
            }
        }
    }

    fun setDmRefuseIncoming(conversationId: String, refuse: Boolean) {
        val current = state.value
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = socialAndDmClient.setRefuseIncoming(
                    current.activeServer,
                    client,
                    token,
                    conversationId,
                    refuse,
                )
                cacheDmConversationAsync(current.activeSlot, updated, 0L)
                upsertDmInState(updated)
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message ?: "Failed to update DM preference") }
            }
        }
    }

    fun setDmHidden(conversationId: String, hidden: Boolean) {
        val current = state.value
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = socialAndDmClient.setHidden(
                    current.activeServer,
                    client,
                    token,
                    conversationId,
                    hidden,
                )
                cacheDmConversationAsync(current.activeSlot, updated, 0L)
                upsertDmInState(updated)
                if (hidden && state.value.activeDmId == conversationId) {
                    state.update { it.copy(activeDmId = null, messages = emptyList()) }
                }
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message ?: "Failed to update DM visibility") }
            }
        }
    }

    fun retryFailedMessage(message: CachedMessageModel) {
        if (message.deliveryState != DeliveryState.FAILED) return
        val current = state.value
        val clientMsgId = message.clientMessageId ?: ChatRoomProtocol.generateClientMessageId()
        val stripped = message.content.replace(Regex("^<\\\$SEKAI:Reply:[^>]*>\\s*"), "")
        val pending = message.copy(deliveryState = DeliveryState.PENDING)
        state.update { s ->
            s.copy(
                messages = s.messages.map { if (it.messageId == message.messageId) pending else it },
                statusBanner = null,
            )
        }
        val scope = store.accountScope ?: return
        scope.launch {
            cacheRepository.upsertMessageAsync(current.activeSlot, pending)
            when (message.channelKind) {
                AccountCacheRepository.CHANNEL_ROOM -> {
                    val sent = store.roomConnectionPool?.publicSocket(message.channelId)?.sendMessage(message.content, clientMsgId) == true
                    if (!sent) store.composerAlerts.markMessageFailedAsync(current.activeSlot, pending)
                }
                AccountCacheRepository.CHANNEL_MANAGED_ROOM -> {
                    val (kind, payload) = store.composerAlerts.resolveManagedOrDmPayload(stripped)
                    val sent = store.roomConnectionPool?.managedSocket(message.channelId)?.sendMessage(payload, clientMsgId, null, kind) == true
                    if (!sent) store.composerAlerts.markMessageFailedAsync(current.activeSlot, pending)
                }
                AccountCacheRepository.CHANNEL_DM -> {
                    val client = store.activeHttpClient ?: run {
                        store.composerAlerts.markMessageFailedAsync(current.activeSlot, pending)
                        return@launch
                    }
                    try {
                        val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                        val (kind, payload) = store.composerAlerts.resolveManagedOrDmPayload(stripped)
                        val resp = socialAndDmClient.sendMessage(
                            server = current.activeServer,
                            httpClient = client,
                            accessToken = token,
                            conversationId = message.channelId,
                            text = payload,
                            clientMessageId = clientMsgId,
                            replyToSeq = null,
                            kind = kind,
                        )
                        resp.conversation?.let { conv ->
                            cacheDmConversationAsync(current.activeSlot, conv, resp.revision)
                            upsertDmInState(conv)
                        }
                        resp.message?.let { sent ->
                            mergeDmMessagesAsync(current.activeSlot, message.channelId, listOf(sent), state.value.hasMoreHistory)
                        }
                    } catch (e: Exception) {
                        TwilightLogBuffer.error("Send", "DM retry failed for '${message.channelId}': ${e.message}", e)
                        store.composerAlerts.markMessageFailedAsync(current.activeSlot, pending)
                        state.update { it.copy(statusBanner = e.message ?: "Retry failed") }
                    }
                }
            }
        }
    }

    internal suspend fun mergeDmMessagesAsync(
        slot: AccountSlotId,
        conversationId: String,
        incoming: List<DmMessage>,
        hasMore: Boolean,
    ) {
        val converted = convertDmMessages(slot, conversationId, incoming)
        val reconciledPendingIds = cacheRepository.reconcileAndUpsertMessagesAsync(
            slotId = slot,
            channelKind = AccountCacheRepository.CHANNEL_DM,
            channelId = conversationId,
            confirmedMessages = converted,
        )
        incoming.minOfOrNull { it.seq }?.let { minSeq -> store.dmOldestSeq = minOf(store.dmOldestSeq, minSeq) }
        incoming.maxOfOrNull { it.seq }?.let { maxSeq -> store.dmLatestSeq = maxOf(store.dmLatestSeq, maxSeq) }

        val currentSnapshot = state.value
        if (currentSnapshot.workspaceSection != WorkspaceSection.DIRECT_MESSAGES ||
            currentSnapshot.activeDmId != conversationId
        ) {
            return
        }
        val clientIds = incoming.mapNotNull { it.clientMessageId }.toSet()
        val candidateOldestTs = (currentSnapshot.messages + converted).minOfOrNull { it.createdAtMs }
        val hasLocalOlder = candidateOldestTs != null && cacheRepository.hasMessagesBeforeAsync(
            slot,
            AccountCacheRepository.CHANNEL_DM,
            conversationId,
            candidateOldestTs,
        )

        state.update { s ->
            if (s.workspaceSection != WorkspaceSection.DIRECT_MESSAGES || s.activeDmId != conversationId) {
                return@update s
            }
            val cleaned = s.messages.filterNot { m ->
                m.messageId in reconciledPendingIds ||
                    (m.deliveryState == DeliveryState.PENDING && m.clientMessageId in clientIds)
            }
            val byId = cleaned.associateBy { it.messageId }.toMutableMap()
            for (m in converted) byId[m.messageId] = m
            val sorted = byId.values.sortedBy { it.createdAtMs }
            s.copy(
                messages = sorted,
                hasMoreHistory = hasMore || hasLocalOlder,
            )
        }
    }

    private fun convertDmMessages(
        slot: AccountSlotId,
        conversationId: String,
        incoming: List<DmMessage>,
    ): List<CachedMessageModel> {
        val current = state.value
        val conv = current.dmConversations.firstOrNull { it.id == conversationId }
        return incoming.map { msg ->
            val isSelf = msg.senderId == slot.accountKey
            val senderName = if (isSelf) {
                current.activeDisplayName
            } else {
                conv?.peer?.displayName?.ifBlank { msg.senderId.removePrefix("sekai:") }
                    ?: msg.senderId.removePrefix("sekai:")
            }
            val senderAvatar = if (isSelf) current.activeAccountRecord?.avatarUrl else conv?.peer?.avatarUrl
            CachedMessageModel(
                messageId = AccountCacheRepository.dmMessageId(conversationId, msg.seq),
                channelKind = AccountCacheRepository.CHANNEL_DM,
                channelId = conversationId,
                clientMessageId = msg.clientMessageId,
                senderId = msg.senderId,
                senderName = senderName,
                senderAvatarUrl = senderAvatar,
                content = if (msg.recalled) "" else store.composerAlerts.formatSeqReplyContent(msg.replyTo, msg.displayContent),
                createdAtMs = msg.timestamp,
                deliveryState = DeliveryState.SENT,
                version = msg.version,
                editedAtMs = msg.editedAt,
                recalled = msg.recalled,
                replyVersion = msg.replyVersion,
            )
        }
    }

    internal suspend fun cacheDmConversationAsync(slot: AccountSlotId, conv: DmConversation, revision: Long) {
        cacheRepository.upsertDmConversationAsync(
            slot,
            CachedDmConversationModel(
                conversationId = conv.id,
                peerAccountId = conv.peer.id,
                peerDisplayName = conv.peer.displayName.ifBlank { conv.peer.id },
                peerAvatarUrl = conv.peer.avatarUrl,
                state = conv.state,
                revision = revision,
                lastMessagePreview = null,
                lastActivityAtMs = conv.updatedAt,
                unreadCount = conv.unread,
            ),
        )
    }

    internal fun upsertDmInState(conv: DmConversation) {
        state.update { s ->
            val filtered = s.dmConversations.filterNot { it.id == conv.id }
            val next = if (conv.hidden) filtered else (listOf(conv) + filtered).sortedByDescending { it.updatedAt }
            s.copy(dmConversations = next)
        }
    }
}
