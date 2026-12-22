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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.model.AccountType
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthException
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.network.HttpClientFactory
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomServerEvent
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomPresenceState
import moe.asahinahotaru.twilight.light.protocol.connection.PoolWatchPolicy
import moe.asahinahotaru.twilight.light.protocol.connection.RoomConnectionPool
import moe.asahinahotaru.twilight.light.protocol.dm.DmConversation
import moe.asahinahotaru.twilight.light.protocol.dm.UserInboxEvent
import moe.asahinahotaru.twilight.light.protocol.dm.UserInboxSocketClient
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomEvent
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomMessage
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSummary
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomInfo
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomsClient
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.AccountSlotRecord
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.CachedRoomModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.storage.withLock
import kotlin.time.Clock

/**
 * Owns account session lifecycle (activation/teardown), WebSocket event ingestion,
 * and forward history catch-up hooks via [moe.asahinahotaru.twilight.light.domain.sync.HistorySyncCoordinator].
 */
internal class TwilightStoreSessionEvents(
    private val store: TwilightAppStore,
) {
    private val state get() = store._state
    private val metaRepository get() = store.metaRepository
    private val cacheRepository get() = store.cacheRepository

    fun activateAccountSession(server: ServerProfile, requestedSlot: AccountSlotId) {
        teardownAccountSession()
        val gen = store.nextChannelSwitchGeneration()

        val nickname = metaRepository.getGuestNickname(server.id)
        val now = Clock.System.now().toEpochMilliseconds()
        val guestSlot = AccountSlotId.guest(server.id)

        metaRepository.upsertAccountSlot(
            AccountSlotRecord(
                slotId = guestSlot,
                accountType = AccountType.GUEST,
                displayName = nickname,
                avatarUrl = null,
                lastUsedAtMs = now,
            ),
        )

        val accounts = metaRepository.getAccountsForServer(server.id)
        val resolvedSlot = if (accounts.any { it.slotId == requestedSlot }) requestedSlot else guestSlot
        val isAuth = resolvedSlot.accountKey != AccountSlotId.GUEST_KEY

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + store.coroutineExceptionHandler)
        val client = HttpClientFactory.create(
            serverProfile = server,
            platformInfo = store.platformInfo,
            proxyConfig = state.value.networkProxyConfig,
        )
        TwilightLogBuffer.info("Session", "Activating session on '${server.name}' (${resolvedSlot.accountKey})")
        store.channelNavHistory.clear()

        val pool = RoomConnectionPool(
            scope = scope,
            platformInfo = store.platformInfo,
            initialPolicy = PoolWatchPolicy(
                pinnedChannels = emptySet(),
                maxBackgroundPublicRooms = state.value.maxBackgroundPublicRooms,
                autoWatchManagedRooms = state.value.autoWatchManagedRooms,
            ),
            onChannelEvicted = { channelKey ->
                store.historySyncCoordinator.cancelChannel(channelKey)
            },
        )
        val inbWs = UserInboxSocketClient(scope)

        store.accountScope = scope
        store.activeHttpClient = client
        store.roomConnectionPool = pool
        store.inboxSocket = inbWs

        state.update {
            it.copy(
                activeServer = server,
                activeSlot = resolvedSlot,
                accountsForServer = accounts,
                workspaceSection = WorkspaceSection.PUBLIC_ROOMS,
                guestNickname = nickname,
                activeManagedRoomId = null,
                visibilityConsent = null,
                activeDmId = null,
                friends = emptyList(),
                socialSearchResults = emptyList(),
                nakoStreaming = null,
                currentUser = null,
                messages = emptyList(),
                hasMoreHistory = isAuth,
                loadingOlderHistory = false,
                presence = RoomPresenceState(),
                roomConnectionStates = emptyMap(),
                connectedRoomsCount = 0,
                roomUnreadCounts = emptyMap(),
                pinnedWatchChannels = emptySet(),
                stickers = emptyList(),
                stickersLoading = true,
                draftText = "",
                replyTarget = null,
                uploadProgress = null,
                statusBanner = null,
                connectionState = RoomConnectionState.CONNECTING,
            )
        }

        store.collectorJobs += scope.launch {
            pool.connectionStates.collect { connMap ->
                state.update { current ->
                    val activeKey = when (current.workspaceSection) {
                        WorkspaceSection.PUBLIC_ROOMS -> RoomConnectionPool.publicKey(current.activeRoomId)
                        WorkspaceSection.MANAGED_ROOMS -> current.activeManagedRoomId?.let { RoomConnectionPool.managedKey(it) }
                        WorkspaceSection.DIRECT_MESSAGES -> null
                    }
                    val activeConn = when (current.workspaceSection) {
                        WorkspaceSection.DIRECT_MESSAGES -> if (current.isAuthenticated) RoomConnectionState.CONNECTED else RoomConnectionState.DISCONNECTED
                        else -> activeKey?.let { connMap[it] } ?: RoomConnectionState.DISCONNECTED
                    }
                    current.copy(
                        roomConnectionStates = connMap,
                        connectionState = activeConn,
                    )
                }
            }
        }
        store.collectorJobs += scope.launch {
            pool.connectedCount.collect { count ->
                state.update { it.copy(connectedRoomsCount = count) }
                store.syncKeepAliveService()
            }
        }
        store.collectorJobs += scope.launch {
            pool.publicEvents.collect { envelope ->
                handlePublicRoomEvent(resolvedSlot, envelope.roomId, envelope.event)
            }
        }
        store.collectorJobs += scope.launch {
            pool.managedEvents.collect { envelope ->
                handleManagedRoomEvent(resolvedSlot, envelope.roomId, envelope.event)
            }
        }
        store.collectorJobs += scope.launch {
            inbWs.events.collect { event ->
                handleInboxEvent(server, resolvedSlot, client, event)
            }
        }

        // Bootstrap per-account SQLite caches off the main thread, then fetch remote config & connect
        scope.launch {
            val rememberReadingPos = state.value.chatDisplayPreferences.rememberReadingPosition
            val bootstrap = cacheRepository.runDbOp("bootstrapAccountSession") {
                val allRooms = cacheRepository.getRooms(resolvedSlot)
                val cachedPublic = allRooms
                    .filter { it.roomKind != "MANAGED" }
                    .map {
                        OfficialRoomInfo(
                            id = it.roomId,
                            name = it.displayName,
                            description = it.description,
                            kind = if (it.roomKind == "OFFICIAL") "official" else "custom",
                        )
                    }.ifEmpty { OfficialRoomsClient.DEFAULT_OFFICIAL_ROOMS }

                val cachedManaged = allRooms
                    .filter { it.roomKind == "MANAGED" }
                    .map {
                        ManagedRoomSummary(
                            id = it.roomId,
                            name = it.displayName,
                            description = it.description,
                            visibilityPolicy = it.visibilityPolicy ?: "hidden",
                        )
                    }

                val cachedDms = cacheRepository.getDmConversations(resolvedSlot).map { row ->
                    DmConversation(
                        id = row.conversationId,
                        peer = ChatUserProfile(
                            id = row.peerAccountId,
                            displayName = row.peerDisplayName,
                            authenticated = true,
                            avatarUrl = row.peerAvatarUrl,
                        ),
                        state = row.state,
                        updatedAt = row.lastActivityAtMs,
                        unread = row.unreadCount,
                    )
                }

                val initialRoomId = cachedPublic.first().id
                val cachedMessages = cacheRepository.getRecentMessages(
                    slotId = resolvedSlot,
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = initialRoomId,
                )
                val initialHasLocalOlder = cachedMessages.minOfOrNull { it.createdAtMs }?.let { oldest ->
                    cacheRepository.hasMessagesBefore(
                        slotId = resolvedSlot,
                        channelKind = AccountCacheRepository.CHANNEL_ROOM,
                        channelId = initialRoomId,
                        beforeTimestampMs = oldest,
                    )
                } == true
                val initialDraft = cacheRepository.getDraft(
                    slotId = resolvedSlot,
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = initialRoomId,
                )
                val roleplayCustom = cacheRepository.getRoleplayCustomRoles(resolvedSlot)
                val roleplayActive = cacheRepository.getRoleplayActiveRole(
                    resolvedSlot,
                    RoleplayProtocol.DEFAULT_ROLES + roleplayCustom,
                )
                val initialAnchor = if (rememberReadingPos) {
                    cacheRepository.getReadingAnchor(
                        resolvedSlot,
                        AccountCacheRepository.CHANNEL_ROOM,
                        initialRoomId,
                    )
                } else {
                    null
                }
                val persistedUnreads = buildMap {
                    for (r in allRooms) {
                        if (r.unreadCount > 0) {
                            val key = if (r.roomKind == "MANAGED") {
                                RoomConnectionPool.managedKey(r.roomId)
                            } else {
                                RoomConnectionPool.publicKey(r.roomId)
                            }
                            put(key, r.unreadCount)
                        }
                    }
                }
                val pinnedChannels = cacheRepository.getPinnedWatchChannels(resolvedSlot)
                AccountBootstrapSnapshot(
                    cachedPublic = cachedPublic,
                    cachedManaged = cachedManaged,
                    cachedDms = cachedDms,
                    initialRoomId = initialRoomId,
                    cachedMessages = cachedMessages,
                    initialHasLocalOlder = initialHasLocalOlder,
                    initialDraft = initialDraft,
                    roleplayCustom = roleplayCustom,
                    roleplayActive = roleplayActive,
                    initialAnchor = initialAnchor,
                    unreadCounts = persistedUnreads,
                    pinnedWatchChannels = pinnedChannels,
                )
            }

            if (gen != store.currentChannelSwitchGeneration()) return@launch
            store.recordChannelNavigation(WorkspaceSection.PUBLIC_ROOMS, bootstrap.initialRoomId)
            val initialPubKey = RoomConnectionPool.publicKey(bootstrap.initialRoomId)
            state.update {
                if (gen != store.currentChannelSwitchGeneration()) return@update it
                it.copy(
                    rooms = bootstrap.cachedPublic,
                    activeRoomId = bootstrap.initialRoomId,
                    myManagedRooms = bootstrap.cachedManaged,
                    dmConversations = bootstrap.cachedDms,
                    roleplayCustomRoles = bootstrap.roleplayCustom,
                    roleplayActiveRole = bootstrap.roleplayActive,
                    messages = bootstrap.cachedMessages,
                    hasMoreHistory = bootstrap.initialHasLocalOlder || isAuth,
                    draftText = bootstrap.initialDraft,
                    savedReadingAnchor = bootstrap.initialAnchor,
                    roomUnreadCounts = bootstrap.unreadCounts - initialPubKey,
                    pinnedWatchChannels = bootstrap.pinnedWatchChannels,
                )
            }
            if ((bootstrap.unreadCounts[initialPubKey] ?: 0) > 0) {
                cacheRepository.updateRoomUnreadCountAsync(resolvedSlot, bootstrap.initialRoomId, 0)
            }
            store.preferences.applyWatchPolicyToPool()

            // Fetch official rooms config & connect
            val config = store.officialRoomsClient.fetchConfig(server, client)
            val customRooms = state.value.rooms.filter { it.kind != "official" }
            val merged = config.official + customRooms.filter { c -> config.official.none { it.id == c.id } }
            for (room in config.official) {
                cacheRepository.upsertRoomPreservingUnreadAsync(
                    resolvedSlot,
                    CachedRoomModel(
                        roomId = room.id,
                        roomKind = "OFFICIAL",
                        displayName = room.name,
                        description = room.description,
                    ),
                )
            }
            if (gen != store.currentChannelSwitchGeneration()) {
                state.update { it.copy(rooms = merged) }
                return@launch
            }

            val prevRoomId = state.value.activeRoomId
            val nextRoomId = if (merged.any { it.id == prevRoomId }) prevRoomId else merged.first().id
            if (nextRoomId != prevRoomId) {
                val switched = cacheRepository.runDbOp("switchInitialOfficialRoom") {
                    val msgs = cacheRepository.getRecentMessages(resolvedSlot, AccountCacheRepository.CHANNEL_ROOM, nextRoomId)
                    val hasOlder = msgs.minOfOrNull { it.createdAtMs }?.let { oldest ->
                        cacheRepository.hasMessagesBefore(resolvedSlot, AccountCacheRepository.CHANNEL_ROOM, nextRoomId, oldest)
                    } == true
                    val draft = cacheRepository.getDraft(resolvedSlot, AccountCacheRepository.CHANNEL_ROOM, nextRoomId)
                    val anchor = if (rememberReadingPos) {
                        cacheRepository.getReadingAnchor(resolvedSlot, AccountCacheRepository.CHANNEL_ROOM, nextRoomId)
                    } else {
                        null
                    }
                    Quad(msgs, hasOlder, draft, anchor)
                }
                if (gen != store.currentChannelSwitchGeneration()) return@launch
                state.update {
                    it.copy(
                        rooms = merged,
                        activeRoomId = nextRoomId,
                        messages = switched.first,
                        draftText = switched.third,
                        hasMoreHistory = switched.second || it.isAuthenticated,
                        savedReadingAnchor = switched.fourth,
                    )
                }
            } else {
                state.update { it.copy(rooms = merged, activeRoomId = nextRoomId) }
            }
            connectActivePublicRoom(nextRoomId)

            // Connect pinned background public rooms (paced cleanly via PublicRoomConnectPacer)
            for (pinnedKey in bootstrap.pinnedWatchChannels) {
                if (pinnedKey.startsWith(RoomConnectionPool.PUBLIC_PREFIX)) {
                    val pinnedRoomId = pinnedKey.removePrefix(RoomConnectionPool.PUBLIC_PREFIX)
                    if (pinnedRoomId != nextRoomId) {
                        ensureBackgroundPublicRoom(pinnedRoomId)
                    }
                }
            }
            if (isAuth && bootstrap.cachedManaged.isNotEmpty()) {
                syncBackgroundManagedRooms(bootstrap.cachedManaged.map { it.id })
            }
        }

        // Load sticker and Nightcord emoji catalogs in parallel
        scope.launch {
            val stickers = store.stickerCatalogClient.fetchCatalog(server, client)
            state.update { it.copy(stickers = stickers, stickersLoading = false) }
        }
        scope.launch {
            val emojis = store.emojiCatalogClient.fetchCatalog(server, client)
            state.update { it.copy(emojiCatalog = emojis) }
        }

        // For authenticated SEKAI Pass sessions, connect UserInbox & refresh managed/social lists
        if (isAuth) {
            inbWs.connect(
                httpClient = client,
                server = server,
                accountKey = resolvedSlot.accountKey,
                accessTokenProvider = { force -> obtainAccessToken(server, resolvedSlot, client, force) },
            )
            store.managedRooms.refreshManagedRooms()
            store.socialDm.refreshSocialAndDms()
        }
    }

    internal fun connectActivePublicRoom(roomId: String, forceReconnect: Boolean = false) {
        val current = state.value
        val client = store.activeHttpClient ?: return
        val pool = store.roomConnectionPool ?: return
        val server = current.activeServer
        val slot = current.activeSlot

        if (store.voiceController.state.value.joined && store.voiceController.state.value.roomId != roomId) {
            store.voiceController.leaveAsync()
        }
        store.voiceController.discover(client, server, roomId)

        pool.activatePublicRoom(
            roomId = roomId,
            httpClient = client,
            serverProfile = server,
            isAuthenticated = current.isAuthenticated,
            guestNickname = current.guestNickname,
            accessTokenProvider = { force -> obtainAccessToken(server, slot, client, force) },
            guestSessionProvider = { forceRefresh ->
                store.guestAuthService.ensureGuestSession(server, client, forceRefresh)
            },
            initialAfterProvider = {
                val latestTs = if (current.isAuthenticated) {
                    cacheRepository.getLatestSentTimestampAsync(
                        slotId = slot,
                        channelKind = AccountCacheRepository.CHANNEL_ROOM,
                        channelId = roomId,
                    )
                } else {
                    null
                }
                store.historySyncCoordinator.resetPublicRoom(roomId, initialCursor = latestTs ?: 0L)
                latestTs
            },
            forceReconnect = forceReconnect,
        )
        store.syncPushAttention()
    }

    internal fun ensureBackgroundPublicRoom(roomId: String) {
        val current = state.value
        val client = store.activeHttpClient ?: return
        val pool = store.roomConnectionPool ?: return
        val server = current.activeServer
        val slot = current.activeSlot

        pool.ensureBackgroundPublicRoom(
            roomId = roomId,
            httpClient = client,
            serverProfile = server,
            isAuthenticated = current.isAuthenticated,
            guestNickname = current.guestNickname,
            accessTokenProvider = { force -> obtainAccessToken(server, slot, client, force) },
            guestSessionProvider = { forceRefresh ->
                store.guestAuthService.ensureGuestSession(server, client, forceRefresh)
            },
            initialAfterProvider = {
                val latestTs = if (current.isAuthenticated) {
                    cacheRepository.getLatestSentTimestampAsync(
                        slotId = slot,
                        channelKind = AccountCacheRepository.CHANNEL_ROOM,
                        channelId = roomId,
                    )
                } else {
                    null
                }
                store.historySyncCoordinator.resetPublicRoom(roomId, initialCursor = latestTs ?: 0L)
                latestTs
            },
        )
    }

    internal fun syncBackgroundManagedRooms(joinedManagedRoomIds: List<String>) {
        val current = state.value
        if (!current.isAuthenticated) return
        val client = store.activeHttpClient ?: return
        val pool = store.roomConnectionPool ?: return
        val server = current.activeServer
        val slot = current.activeSlot

        pool.syncBackgroundManagedRooms(
            joinedManagedRoomIds = joinedManagedRoomIds,
            httpClient = client,
            serverProfile = server,
            accessTokenProvider = { force -> obtainAccessToken(server, slot, client, force) },
            initialAfterSeqProvider = { roomId ->
                val latest = cacheRepository.getLatestManagedSeqAsync(slot, roomId)
                store.historySyncCoordinator.resetManagedRoom(roomId, initialAfterSeq = latest ?: 0L)
                latest
            },
            initialSyncCursorsProvider = { roomId ->
                val cursor = cacheRepository.getChannelSyncCursorAsync(slot, AccountCacheRepository.CHANNEL_MANAGED_ROOM, roomId)
                cursor?.changeCursor to cursor?.reactionCursor
            },
        )
    }

    internal suspend fun obtainAccessToken(
        server: ServerProfile,
        slotId: AccountSlotId,
        client: HttpClient,
        forceRefresh: Boolean,
    ): String {
        return try {
            store.oauthService.getValidAccessToken(server, slotId, client, forceRefresh)
        } catch (e: OAuthException) {
            if (e.reauthRequired) {
                state.update { it.copy(statusBanner = e.message) }
            }
            throw e
        }
    }

    private suspend fun handlePublicRoomEvent(slot: AccountSlotId, roomId: String, event: ChatRoomServerEvent) {
        val channelKey = RoomConnectionPool.publicKey(roomId)
        val isActiveRoom = state.value.workspaceSection == WorkspaceSection.PUBLIC_ROOMS &&
            state.value.activeRoomId == roomId
        when (event) {
            ChatRoomServerEvent.SessionReset -> {
                store.historySyncCoordinator.cancelPublicRoom(roomId)
                val cleared = store.updateRoomPresence(channelKey) { RoomPresenceState() }
                if (isActiveRoom) {
                    state.update { it.copy(presence = cleared) }
                }
            }
            is ChatRoomServerEvent.SessionEstablished -> {
                syncAuthenticatedProfileMetadata(slot, event.user)
                val updatedPresence = store.updateRoomPresence(channelKey) {
                    it.onSessionEstablished(event.user, event.visibility)
                }
                if (isActiveRoom) {
                    state.update {
                        it.copy(
                            currentUser = event.user,
                            roomVisibility = event.visibility.ifBlank { it.roomVisibility },
                            presence = updatedPresence,
                        )
                    }
                }
            }
            is ChatRoomServerEvent.Ready -> {
                syncAuthenticatedProfileMetadata(slot, event.user)
                if (isActiveRoom) {
                    state.update { it.copy(currentUser = event.user, statusBanner = null) }
                } else if (state.value.currentUser == null) {
                    state.update { it.copy(currentUser = event.user) }
                }
                if (store.voiceController.state.value.joined) {
                    store.voiceController.onChatAuthRefreshed(event.user.id)
                }
                val client = store.activeHttpClient
                if (client != null && isActiveRoom) {
                    store.voiceController.discover(client, state.value.activeServer, roomId)
                }
                store.syncPushAttention()
            }
            is ChatRoomServerEvent.MembersSnapshot -> {
                val updatedPresence = store.updateRoomPresence(channelKey) { it.onMembersSnapshot(event.users) }
                if (isActiveRoom) {
                    state.update { it.copy(presence = updatedPresence) }
                }
            }
            is ChatRoomServerEvent.MemberJoined -> {
                val updatedPresence = store.updateRoomPresence(channelKey) { it.onMemberJoined(event.name, event.user) }
                if (isActiveRoom) {
                    state.update { it.copy(presence = updatedPresence) }
                }
                val uid = event.user?.id?.takeIf { it.isNotBlank() }
                if (uid != null) {
                    val roomLabel = "#${state.value.rooms.firstOrNull { it.id == roomId }?.name ?: roomId}"
                    store.composerAlerts.schedulePresenceAlert(
                        userId = uid,
                        displayName = event.user.displayName.ifBlank { event.name },
                        online = true,
                        channelKind = AccountCacheRepository.CHANNEL_ROOM,
                        channelId = roomId,
                        channelLabel = roomLabel,
                    )
                }
            }
            is ChatRoomServerEvent.MemberLeft -> {
                val updatedPresence = store.updateRoomPresence(channelKey) { it.onMemberLeft(event.name, event.user) }
                if (isActiveRoom) {
                    state.update { it.copy(presence = updatedPresence) }
                }
                val uid = event.user?.id?.takeIf { it.isNotBlank() }
                if (uid != null) {
                    val roomLabel = "#${state.value.rooms.firstOrNull { it.id == roomId }?.name ?: roomId}"
                    store.composerAlerts.schedulePresenceAlert(
                        userId = uid,
                        displayName = event.user.displayName.ifBlank { event.name },
                        online = false,
                        channelKind = AccountCacheRepository.CHANNEL_ROOM,
                        channelId = roomId,
                        channelLabel = roomLabel,
                    )
                }
            }
            is ChatRoomServerEvent.MemberProfileUpdated -> {
                val updatedPresence = store.updateRoomPresence(channelKey) { it.onMemberProfileUpdated(event.user) }
                if (isActiveRoom) {
                    state.update { it.copy(presence = updatedPresence) }
                }
            }
            is ChatRoomServerEvent.HistoryPage -> {
                if (event.errorCode != null) {
                    TwilightLogBuffer.warn("HistorySync", "Public room '$roomId' history page error: ${event.errorCode}")
                    if (isActiveRoom) state.update { it.copy(loadingOlderHistory = false) }
                    return
                }
                val converted = event.messages.map { m ->
                    CachedMessageModel(
                        messageId = AccountCacheRepository.roomMessageId(roomId, m.timestamp),
                        channelKind = AccountCacheRepository.CHANNEL_ROOM,
                        channelId = roomId,
                        clientMessageId = m.clientMessageId,
                        senderId = m.user.id.ifBlank { null },
                        senderName = m.senderName,
                        senderAvatarUrl = m.user.avatarUrl,
                        content = if (m.recalled) "" else m.message,
                        createdAtMs = m.timestamp,
                        deliveryState = DeliveryState.SENT,
                        version = m.version,
                        editedAtMs = m.editedAt,
                        recalled = m.recalled,
                        unverified = m.unverified,
                        replyVersion = m.replyVersion,
                        replyVersions = m.replyVersions,
                        questionId = m.questionId,
                        questionAt = m.questionAt,
                        forwardedAs = m.forwardedAs,
                        reactions = if (m.recalled || m.unverified) emptyList() else m.reactions,
                    )
                }
                val upsertResult = cacheRepository.reconcileAndUpsertMessagesWithResultAsync(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    confirmedMessages = converted,
                )
                val reconciledPendingIds = upsertResult.reconciledPendingIds

                // Seamless unlimited forward catch-up (never triggers backward `before` on `truncated`)
                val scope = store.accountScope
                if (scope != null) {
                    store.historySyncCoordinator.onPublicHistoryPage(
                        scope = scope,
                        roomId = roomId,
                        event = event,
                        requestNextAfter = { nextAfterTs ->
                            store.roomConnectionPool?.publicSocket(roomId)?.requestHistory(after = nextAfterTs)
                        },
                    )
                }

                if (!isActiveRoom) {
                    if (event.direction == "after" || event.initial) {
                        handleBackgroundCatchUpMessages(
                            slot = slot,
                            channelKey = channelKey,
                            roomId = roomId,
                            channelLabel = "#${state.value.rooms.firstOrNull { it.id == roomId }?.name ?: roomId}",
                            messages = converted,
                            newlyInsertedIds = upsertResult.newlyInsertedIds,
                        )
                    }
                    return
                }
                val snapshot = state.value
                val candidateOldestTs = (snapshot.messages + converted).minOfOrNull { it.createdAtMs }
                val hasLocalOlder = candidateOldestTs != null && cacheRepository.hasMessagesBeforeAsync(
                    slot,
                    AccountCacheRepository.CHANNEL_ROOM,
                    roomId,
                    candidateOldestTs,
                )
                state.update { current ->
                    if (current.workspaceSection != WorkspaceSection.PUBLIC_ROOMS || current.activeRoomId != roomId) {
                        return@update current
                    }
                    val existingById = current.messages
                        .filterNot { it.messageId in reconciledPendingIds }
                        .associateBy { it.messageId }
                        .toMutableMap()
                    for (m in converted) existingById[m.messageId] = m
                    val sorted = existingById.values.sortedBy { it.createdAtMs }
                    val nextHasMore = when {
                        event.direction == "before" -> event.hasMore || hasLocalOlder
                        event.initial && event.direction != "after" -> event.hasMore || hasLocalOlder
                        else -> current.hasMoreHistory || hasLocalOlder
                    }
                    current.copy(
                        messages = sorted,
                        hasMoreHistory = nextHasMore,
                        loadingOlderHistory = false,
                    )
                }
            }
            is ChatRoomServerEvent.MessageReceived -> {
                val confirmed = CachedMessageModel(
                    messageId = AccountCacheRepository.roomMessageId(roomId, event.timestamp),
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    clientMessageId = event.clientMessageId,
                    senderId = event.user.id.ifBlank { null },
                    senderName = event.senderName,
                    senderAvatarUrl = event.user.avatarUrl,
                    content = if (event.recalled) "" else event.message,
                    createdAtMs = event.timestamp,
                    deliveryState = DeliveryState.SENT,
                    version = event.version,
                    editedAtMs = event.editedAt,
                    recalled = event.recalled,
                    unverified = event.unverified,
                    replyVersion = event.replyVersion,
                    replyVersions = event.replyVersions,
                    questionId = event.questionId,
                    questionAt = event.questionAt,
                    forwardedAs = event.forwardedAs,
                    reactions = if (event.recalled || event.unverified) emptyList() else event.reactions,
                )
                val upsertResult = cacheRepository.reconcileAndUpsertMessagesWithResultAsync(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    confirmedMessages = listOf(confirmed),
                )
                val reconciledPendingIds = upsertResult.reconciledPendingIds

                if (isActiveRoom) {
                    state.update { current ->
                        if (current.workspaceSection != WorkspaceSection.PUBLIC_ROOMS || current.activeRoomId != roomId) {
                            return@update current
                        }
                        val cleaned = current.messages.filterNot {
                            it.messageId == confirmed.messageId || it.messageId in reconciledPendingIds
                        }
                        current.copy(messages = (cleaned + confirmed).sortedBy { it.createdAtMs })
                    }
                } else if (!event.repeated &&
                    confirmed.messageId in upsertResult.newlyInsertedIds &&
                    !isSelfMessage(confirmed, state.value)
                ) {
                    store.incrementRoomUnread(channelKey, roomId, 1)
                }
                val roomLabel = "#${state.value.rooms.firstOrNull { it.id == roomId }?.name ?: roomId}"
                store.composerAlerts.processIncomingMessageAlertAsync(
                    slot = slot,
                    message = confirmed,
                    channelKey = channelKey,
                    channelLabel = roomLabel,
                    isDirectMessage = false,
                    repeated = event.repeated,
                )
            }
            is ChatRoomServerEvent.ServerError -> {
                if (isActiveRoom) {
                    val hint = if (event.retryAfterSeconds != null) {
                        "${event.message} (${event.retryAfterSeconds}s)"
                    } else {
                        event.message
                    }
                    state.update { it.copy(statusBanner = hint) }
                }
            }
            is ChatRoomServerEvent.VoiceTicketResult -> {
                store.voiceController.onTicketResult(event.requestId, event.ticket, event.code)
            }
            is ChatRoomServerEvent.VoiceStateChanged -> {
                if (isActiveRoom) {
                    store.voiceController.onVoicePresenceSnapshot(event.snapshot)
                }
            }
            is ChatRoomServerEvent.VisibilityUpdated -> {
                if (isActiveRoom) {
                    if (!event.code.isNullOrBlank()) {
                        state.update { it.copy(statusBanner = event.code) }
                    } else if (!event.visibility.isNullOrBlank()) {
                        state.update { it.copy(roomVisibility = event.visibility) }
                    }
                }
            }
            is ChatRoomServerEvent.RoomChanges -> {
                store.revisionsReactions.onPublicRoomChanges(slot, roomId, event)
            }
            is ChatRoomServerEvent.RevisionResult -> {
                store.revisionsReactions.onPublicRevisionResult(slot, roomId, event)
            }
            is ChatRoomServerEvent.ReactionBroadcast -> {
                store.revisionsReactions.onPublicReactionBroadcast(slot, roomId, event.target, event.reactions)
            }
            is ChatRoomServerEvent.ReactionResult -> {
                store.revisionsReactions.onPublicReactionResult(slot, roomId, event)
            }
            is ChatRoomServerEvent.ReactionsSnapshot -> {
                store.revisionsReactions.onPublicReactionsSnapshot(slot, roomId, event.oldest, event.reactions)
            }
            is ChatRoomServerEvent.Ignored -> Unit
        }
    }

    private suspend fun handleManagedRoomEvent(slot: AccountSlotId, roomId: String, event: ManagedRoomEvent) {
        val channelKey = RoomConnectionPool.managedKey(roomId)
        val isActiveRoom = state.value.workspaceSection == WorkspaceSection.MANAGED_ROOMS &&
            state.value.activeManagedRoomId == roomId
        when (event) {
            is ManagedRoomEvent.Ready -> {
                val converted = event.messages.map { it.toCachedMessage(roomId) }
                val upsertResult = cacheRepository.reconcileAndUpsertMessagesWithResultAsync(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    channelId = roomId,
                    confirmedMessages = converted,
                )
                val reconciledPendingIds = upsertResult.reconciledPendingIds
                val minSeq = event.messages.minOfOrNull { it.seq }
                if (isActiveRoom && minSeq != null) store.managedOldestSeq = minOf(store.managedOldestSeq, minSeq)

                val prevPresence = store.getRoomPresence(channelKey)
                val effectiveMembers = if (event.hasMembersSnapshot) {
                    event.members
                } else {
                    prevPresence.onlineMembers + prevPresence.offlineMembers
                }
                val presence = buildManagedPresence(event.onlineIds, effectiveMembers)
                store.updateRoomPresence(channelKey) { presence }

                val isForwardSync = event.syncedAfterSeq != null
                val scope = store.accountScope
                if (scope != null && isForwardSync) {
                    store.historySyncCoordinator.onManagedRoomHistoryPage(
                        scope = scope,
                        roomId = roomId,
                        messages = event.messages,
                        hasMore = event.hasMoreHistory,
                        isForwardSync = true,
                        requestNextAfterSeq = { nextAfterSeq ->
                            store.roomConnectionPool?.managedSocket(roomId)?.requestNewerHistory(nextAfterSeq) == true
                        },
                    )
                }
                store.revisionsReactions.onManagedChangesAndReactions(
                    slot = slot,
                    roomId = roomId,
                    changes = event.changes,
                    changeCursor = event.changeCursor,
                    reactionUpdates = event.reactionUpdates,
                    reactionCursor = event.reactionCursor,
                )
                if (scope != null && (event.moreChanges || event.moreReactions)) {
                    store.historySyncCoordinator.onManagedRoomCursorSync(
                        scope = scope,
                        roomId = roomId,
                        changeCursor = event.changeCursor,
                        moreChanges = event.moreChanges,
                        reactionCursor = event.reactionCursor,
                        moreReactions = event.moreReactions,
                        requestNextCursors = { nextChangeCursor, nextReactionCursor ->
                            store.roomConnectionPool?.managedSocket(roomId)?.requestCursorSync(
                                changesAfter = nextChangeCursor,
                                reactionsAfter = nextReactionCursor,
                            ) == true
                        },
                    )
                }
                store.syncPushAttention()

                if (!isActiveRoom) {
                    handleBackgroundCatchUpMessages(
                        slot = slot,
                        channelKey = channelKey,
                        roomId = roomId,
                        channelLabel = "#${event.room.name.ifBlank { roomId }}",
                        messages = converted,
                        newlyInsertedIds = upsertResult.newlyInsertedIds,
                    )
                    return
                }
                val candidateOldestTs = (state.value.messages + converted).minOfOrNull { it.createdAtMs }
                val hasLocalOlder = candidateOldestTs != null && cacheRepository.hasMessagesBeforeAsync(
                    slot,
                    AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    roomId,
                    candidateOldestTs,
                )
                state.update { current ->
                    if (current.workspaceSection != WorkspaceSection.MANAGED_ROOMS || current.activeManagedRoomId != roomId) {
                        return@update current
                    }
                    val existingById = current.messages
                        .filterNot { it.messageId in reconciledPendingIds }
                        .associateBy { it.messageId }
                        .toMutableMap()
                    for (m in converted) existingById[m.messageId] = m
                    val sorted = existingById.values.sortedBy { it.createdAtMs }
                    val nextHasMore = when {
                        !event.hasHistoryPayload -> current.hasMoreHistory || hasLocalOlder
                        isForwardSync -> hasLocalOlder || (store.managedOldestSeq > 1L && store.managedOldestSeq != Long.MAX_VALUE)
                        else -> event.hasMoreHistory || hasLocalOlder
                    }
                    current.copy(
                        currentUser = event.user,
                        activeManagedRoomRole = event.role,
                        roomVisibility = event.visibility.ifBlank { current.roomVisibility },
                        visibilityConsent = null,
                        presence = presence,
                        messages = sorted,
                        hasMoreHistory = nextHasMore,
                        loadingOlderHistory = false,
                        myManagedRooms = (listOf(event.room) + current.myManagedRooms.filterNot { it.id == event.room.id }),
                    )
                }
            }
            is ManagedRoomEvent.VisibilityRequired -> {
                if (!isActiveRoom) return
                state.update {
                    it.copy(
                        visibilityConsent = event.requirement,
                        messages = emptyList(),
                        presence = RoomPresenceState(),
                    )
                }
            }
            is ManagedRoomEvent.VisibilityConfirmed -> {
                if (!isActiveRoom) return
                state.update { it.copy(visibilityConsent = null) }
            }
            is ManagedRoomEvent.MessageReceived -> {
                val msg = event.message.toCachedMessage(roomId)
                val upsertResult = cacheRepository.reconcileAndUpsertMessagesWithResultAsync(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    channelId = roomId,
                    confirmedMessages = listOf(msg),
                )
                val reconciledPendingIds = upsertResult.reconciledPendingIds
                if (isActiveRoom && event.message.seq > 0L) store.managedOldestSeq = minOf(store.managedOldestSeq, event.message.seq)
                if (isActiveRoom) {
                    state.update { current ->
                        if (current.workspaceSection != WorkspaceSection.MANAGED_ROOMS || current.activeManagedRoomId != roomId) {
                            return@update current
                        }
                        val cleaned = current.messages.filterNot {
                            it.messageId == msg.messageId || it.messageId in reconciledPendingIds
                        }
                        current.copy(messages = (cleaned + msg).sortedBy { it.createdAtMs })
                    }
                } else if (msg.messageId in upsertResult.newlyInsertedIds && !isSelfMessage(msg, state.value)) {
                    store.incrementRoomUnread(channelKey, roomId, 1)
                }
                val roomLabel = "#${state.value.myManagedRooms.firstOrNull { it.id == roomId }?.name ?: roomId}"
                store.composerAlerts.processIncomingMessageAlertAsync(
                    slot = slot,
                    message = msg,
                    channelKey = channelKey,
                    channelLabel = roomLabel,
                    isDirectMessage = false,
                )
            }
            is ManagedRoomEvent.MessageChanged -> {
                store.revisionsReactions.onManagedMessageChanged(slot, roomId, event.message)
            }
            is ManagedRoomEvent.RevisionResult -> {
                store.revisionsReactions.onManagedRevisionResult(slot, roomId, event)
            }
            is ManagedRoomEvent.ReactionUpdated -> {
                store.revisionsReactions.onManagedReactionUpdated(
                    slot,
                    roomId,
                    event.target,
                    event.reactions,
                    event.reactionCursor,
                )
            }
            is ManagedRoomEvent.ReactionResult -> {
                store.revisionsReactions.onManagedReactionResult(slot, roomId, event)
            }
            is ManagedRoomEvent.HistoryLoaded -> {
                val isCursorSyncOnly = event.direction == "sync"
                store.revisionsReactions.onManagedChangesAndReactions(
                    slot = slot,
                    roomId = roomId,
                    changes = event.changes,
                    changeCursor = event.changeCursor,
                    reactionUpdates = event.reactionUpdates,
                    reactionCursor = event.reactionCursor,
                )
                val scope = store.accountScope
                if (scope != null && (event.moreChanges || event.moreReactions)) {
                    store.historySyncCoordinator.onManagedRoomCursorSync(
                        scope = scope,
                        roomId = roomId,
                        changeCursor = event.changeCursor,
                        moreChanges = event.moreChanges,
                        reactionCursor = event.reactionCursor,
                        moreReactions = event.moreReactions,
                        requestNextCursors = { nextChangeCursor, nextReactionCursor ->
                            store.roomConnectionPool?.managedSocket(roomId)?.requestCursorSync(
                                changesAfter = nextChangeCursor,
                                reactionsAfter = nextReactionCursor,
                            ) == true
                        },
                    )
                }
                if (isCursorSyncOnly) return
                val converted = event.messages.map { it.toCachedMessage(roomId) }
                val upsertResult = cacheRepository.reconcileAndUpsertMessagesWithResultAsync(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    channelId = roomId,
                    confirmedMessages = converted,
                )
                val reconciledPendingIds = upsertResult.reconciledPendingIds
                val minSeq = event.messages.minOfOrNull { it.seq }
                if (isActiveRoom && minSeq != null) store.managedOldestSeq = minOf(store.managedOldestSeq, minSeq)

                val isForwardSync = event.direction == "after"
                if (scope != null && isForwardSync) {
                    store.historySyncCoordinator.onManagedRoomHistoryPage(
                        scope = scope,
                        roomId = roomId,
                        messages = event.messages,
                        hasMore = event.hasMore,
                        isForwardSync = true,
                        requestNextAfterSeq = { nextAfterSeq ->
                            store.roomConnectionPool?.managedSocket(roomId)?.requestNewerHistory(nextAfterSeq) == true
                        },
                    )
                }

                if (!isActiveRoom) {
                    if (isForwardSync) {
                        handleBackgroundCatchUpMessages(
                            slot = slot,
                            channelKey = channelKey,
                            roomId = roomId,
                            channelLabel = "#${state.value.myManagedRooms.firstOrNull { it.id == roomId }?.name ?: roomId}",
                            messages = converted,
                            newlyInsertedIds = upsertResult.newlyInsertedIds,
                        )
                    }
                    return
                }
                val candidateOldestTs = (state.value.messages + converted).minOfOrNull { it.createdAtMs }
                val hasLocalOlder = candidateOldestTs != null && cacheRepository.hasMessagesBeforeAsync(
                    slot,
                    AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    roomId,
                    candidateOldestTs,
                )
                state.update { current ->
                    if (current.workspaceSection != WorkspaceSection.MANAGED_ROOMS || current.activeManagedRoomId != roomId) {
                        return@update current
                    }
                    val existingById = current.messages
                        .filterNot { it.messageId in reconciledPendingIds }
                        .associateBy { it.messageId }
                        .toMutableMap()
                    for (m in converted) existingById[m.messageId] = m
                    val sorted = existingById.values.sortedBy { it.createdAtMs }
                    val nextHasMore = if (isForwardSync) {
                        current.hasMoreHistory || hasLocalOlder
                    } else {
                        event.hasMore || hasLocalOlder
                    }
                    current.copy(
                        messages = sorted,
                        hasMoreHistory = nextHasMore,
                        loadingOlderHistory = if (isForwardSync) current.loadingOlderHistory else false,
                    )
                }
            }
            is ManagedRoomEvent.PresenceUpdated -> {
                val prevPresence = store.getRoomPresence(channelKey)
                val prevOnline = prevPresence.onlineMembers.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                val members = event.members ?: (prevPresence.onlineMembers + prevPresence.offlineMembers)
                val nextPresence = buildManagedPresence(event.onlineIds, members)
                store.updateRoomPresence(channelKey) { nextPresence }
                if (isActiveRoom) {
                    state.update { it.copy(presence = nextPresence) }
                }
                val roomLabel = "#${state.value.myManagedRooms.firstOrNull { it.id == roomId }?.name ?: roomId}"
                val memberById = members.associateBy { it.id }
                val nextOnline = event.onlineIds.toSet()
                for (joinedId in nextOnline - prevOnline) {
                    store.composerAlerts.schedulePresenceAlert(
                        userId = joinedId,
                        displayName = memberById[joinedId]?.displayName ?: joinedId,
                        online = true,
                        channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                        channelId = roomId,
                        channelLabel = roomLabel,
                    )
                }
                for (leftId in prevOnline - nextOnline) {
                    store.composerAlerts.schedulePresenceAlert(
                        userId = leftId,
                        displayName = memberById[leftId]?.displayName ?: leftId,
                        online = false,
                        channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                        channelId = roomId,
                        channelLabel = roomLabel,
                    )
                }
            }
            is ManagedRoomEvent.RoomChanged -> {
                state.update { current ->
                    current.copy(
                        myManagedRooms = current.myManagedRooms.map { if (it.id == event.room.id) event.room else it },
                    )
                }
            }
            is ManagedRoomEvent.Error -> {
                val handled = store.revisionsReactions.onManagedRequestError(event.requestId, event.code)
                if (!handled && isActiveRoom) {
                    state.update { it.copy(statusBanner = "Managed room: ${event.code}", loadingOlderHistory = false) }
                }
            }
        }
    }

    private suspend fun handleBackgroundCatchUpMessages(
        slot: AccountSlotId,
        channelKey: String,
        roomId: String,
        channelLabel: String,
        messages: List<CachedMessageModel>,
        newlyInsertedIds: Set<String>,
    ) {
        if (newlyInsertedIds.isEmpty()) return
        val current = state.value
        val newFromOthers = messages.filter { msg ->
            msg.messageId in newlyInsertedIds && !isSelfMessage(msg, current)
        }
        if (newFromOthers.isEmpty()) return
        store.incrementRoomUnread(channelKey, roomId, newFromOthers.size)
        for (msg in newFromOthers) {
            store.composerAlerts.recordSilentCatchUpAlertAsync(
                slot = slot,
                message = msg,
                channelKey = channelKey,
                channelLabel = channelLabel,
                isDirectMessage = false,
            )
        }
    }

    private fun isSelfMessage(message: CachedMessageModel, current: TwilightUiState): Boolean {
        val currentUserId = if (current.isAuthenticated) current.activeSlot.accountKey else current.currentUser?.id
        return (!currentUserId.isNullOrBlank() && message.senderId == currentUserId) ||
            (currentUserId.isNullOrBlank() && current.activeDisplayName.isNotBlank() &&
                message.senderName.equals(current.activeDisplayName, ignoreCase = true))
    }

    private suspend fun handleInboxEvent(
        server: ServerProfile,
        slot: AccountSlotId,
        client: HttpClient,
        event: UserInboxEvent,
    ) {
        when (event) {
            is UserInboxEvent.Ready -> store.socialDm.refreshSocialAndDms()
            is UserInboxEvent.ConversationChanged -> {
                store.socialDm.cacheDmConversationAsync(slot, event.conversation, event.revision)
                store.socialDm.upsertDmInState(event.conversation)
                val viewingThisDm = state.value.workspaceSection == WorkspaceSection.DIRECT_MESSAGES &&
                    state.value.activeDmId == event.id
                if (!event.silent && !viewingThisDm && event.conversation.unread > 0 &&
                    event.conversation.lastSenderId != slot.accountKey && !event.conversation.hidden
                ) {
                    val peerName = event.conversation.peer.displayName.ifBlank { event.conversation.peer.id }
                    val synthetic = CachedMessageModel(
                        messageId = AccountCacheRepository.dmMessageId(event.id, event.conversation.lastSeq),
                        channelKind = AccountCacheRepository.CHANNEL_DM,
                        channelId = event.id,
                        clientMessageId = null,
                        senderId = event.conversation.peer.id,
                        senderName = peerName,
                        senderAvatarUrl = event.conversation.peer.avatarUrl,
                        content = "New direct message (${event.conversation.unread})",
                        createdAtMs = event.conversation.updatedAt.takeIf { it > 0L }
                            ?: Clock.System.now().toEpochMilliseconds(),
                    )
                    store.composerAlerts.processIncomingMessageAlertAsync(
                        slot = slot,
                        message = synthetic,
                        channelKey = "dm:${event.id}",
                        channelLabel = "@$peerName",
                        isDirectMessage = true,
                    )
                }
                if (viewingThisDm) {
                    store.socialDm.syncDmConversationForward(
                        server = server,
                        slot = slot,
                        client = client,
                        conversationId = event.id,
                        initialAfterSeq = store.dmLatestSeq.takeIf { it > 0L },
                        hasLocalOlder = state.value.hasMoreHistory,
                        expectedGeneration = store.currentChannelSwitchGeneration(),
                    )
                }
            }
            is UserInboxEvent.Error -> Unit
        }
    }

    private fun ManagedRoomMessage.toCachedMessage(roomId: String): CachedMessageModel = CachedMessageModel(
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

    private fun buildManagedPresence(
        onlineIds: Set<String>,
        members: List<ChatUserProfile>,
    ): RoomPresenceState {
        var presenceState = RoomPresenceState().onMembersSnapshot(members)
        for (member in members) {
            if (member.id in onlineIds) {
                presenceState = presenceState.onMemberJoined(member.displayName, member)
            }
        }
        return presenceState
    }

    private fun syncAuthenticatedProfileMetadata(slot: AccountSlotId, user: ChatUserProfile) {
        if (!user.authenticated || slot.accountKey == AccountSlotId.GUEST_KEY) return
        val existing = state.value.accountsForServer.firstOrNull { it.slotId == slot } ?: return
        val updatedName = user.displayName.ifBlank { existing.displayName }
        val updatedAvatar = user.avatarUrl ?: existing.avatarUrl
        if (updatedName != existing.displayName || updatedAvatar != existing.avatarUrl) {
            metaRepository.upsertAccountSlot(
                existing.copy(
                    displayName = updatedName,
                    avatarUrl = updatedAvatar,
                    lastUsedAtMs = Clock.System.now().toEpochMilliseconds(),
                ),
            )
            state.update { it.copy(accountsForServer = metaRepository.getAccountsForServer(slot.serverId)) }
        }
    }

    internal fun teardownAccountSession() {
        if (store.accountScope != null) {
            TwilightLogBuffer.info("Session", "Tearing down active account session")
        }
        store.historySyncCoordinator.cancelAll()
        store.revisionsReactions.clearTransientState()
        store.voiceController.leaveAsync()
        store.nakoStreamJob?.cancel()
        store.nakoStreamJob = null
        store.collectorJobs.forEach { it.cancel() }
        store.composerAlerts.cancelPresenceDebounceJobs()
        store.collectorJobs.clear()
        store.roomConnectionPool?.disconnectAll()
        store.inboxSocket?.disconnect()
        store.presenceMapLock.withLock {
            store.roomPresenceByChannel.clear()
        }
        store.activeHttpClient?.close()
        store.accountScope?.cancel()
        store.roomConnectionPool = null
        store.inboxSocket = null
        store.activeHttpClient = null
        store.accountScope = null
        store.syncKeepAliveService()
    }
}

private data class AccountBootstrapSnapshot(
    val cachedPublic: List<OfficialRoomInfo>,
    val cachedManaged: List<ManagedRoomSummary>,
    val cachedDms: List<DmConversation>,
    val initialRoomId: String,
    val cachedMessages: List<CachedMessageModel>,
    val initialHasLocalOlder: Boolean,
    val initialDraft: String,
    val roleplayCustom: List<String>,
    val roleplayActive: String?,
    val initialAnchor: moe.asahinahotaru.twilight.light.storage.repository.ReadingAnchorModel?,
    val unreadCounts: Map<String, Int>,
    val pinnedWatchChannels: Set<String>,
)

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
