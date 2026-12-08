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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.auth.guest.GuestAuthService
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.model.AccountType
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.network.HttpClientFactory
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomServerEvent
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomSocketClient
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomPresenceState
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomInfo
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomsClient
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerCatalogClient
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerEntry
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.AccountSlotRecord
import moe.asahinahotaru.twilight.light.storage.repository.AppMetaRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.CachedRoomModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import kotlin.time.Clock

data class TwilightUiState(
    val servers: List<ServerProfile> = listOf(OfficialServerPresets.NIGHTCORD),
    val activeServer: ServerProfile = OfficialServerPresets.NIGHTCORD,
    val activeSlot: AccountSlotId = AccountSlotId.guest(OfficialServerPresets.OFFICIAL_ID),
    val themePreset: ThemePreset = ThemePreset.TWILIGHT_DARK,
    val guestNickname: String = "",
    val rooms: List<OfficialRoomInfo> = OfficialRoomsClient.DEFAULT_OFFICIAL_ROOMS,
    val activeRoomId: String = OfficialRoomsClient.DEFAULT_OFFICIAL_ROOMS.first().id,
    val connectionState: RoomConnectionState = RoomConnectionState.DISCONNECTED,
    val currentUser: ChatUserProfile? = null,
    val messages: List<CachedMessageModel> = emptyList(),
    val presence: RoomPresenceState = RoomPresenceState(),
    val stickers: List<StickerEntry> = emptyList(),
    val stickersLoading: Boolean = false,
    val draftText: String = "",
    val replyTarget: CachedMessageModel? = null,
    val statusBanner: String? = null,
    val showMembersPane: Boolean = true,
    val showStickerPicker: Boolean = false,
    val showAddServerDialog: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val showJoinRoomDialog: Boolean = false,
) {
    val activeRoom: OfficialRoomInfo
        get() = rooms.firstOrNull { it.id == activeRoomId }
            ?: OfficialRoomInfo(id = activeRoomId, name = activeRoomId, kind = "custom")

    val onlineMembers: List<ChatUserProfile>
        get() = presence.onlineMembers

    val offlineMembers: List<ChatUserProfile>
        get() = presence.offlineMembers
}

/**
 * Coordinates multi-server switching, per-account isolated SQLDelight caching,
 * guest session lifecycle, ChatRoom WebSocket events, and sticker catalog loading.
 */
class TwilightAppStore(
    private val platformInfo: PlatformInfo,
    private val metaRepository: AppMetaRepository,
    private val cacheRepository: AccountCacheRepository,
    private val guestAuthService: GuestAuthService,
    private val officialRoomsClient: OfficialRoomsClient,
    private val stickerCatalogClient: StickerCatalogClient,
) {
    private val rootScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(TwilightUiState())
    val state: StateFlow<TwilightUiState> = _state.asStateFlow()

    private var serverScope: CoroutineScope? = null
    private var activeHttpClient: HttpClient? = null
    private var socketClient: ChatRoomSocketClient? = null
    private var eventCollectorJob: Job? = null
    private var stateCollectorJob: Job? = null
    private var started = false

    fun start() {
        if (started) return
        started = true

        val now = Clock.System.now().toEpochMilliseconds()
        val servers = metaRepository.ensureDefaultServerSeeded(now)
        val savedServerId = metaRepository.getActiveServerId()
        val activeServer = servers.firstOrNull { it.id == savedServerId } ?: servers.first()
        val theme = metaRepository.getThemePreset()

        _state.update {
            it.copy(
                servers = servers,
                activeServer = activeServer,
                themePreset = theme,
            )
        }
        activateServer(activeServer)
    }

    fun selectServer(serverId: String) {
        val target = _state.value.servers.firstOrNull { it.id == serverId } ?: return
        if (target.id == _state.value.activeServer.id && serverScope != null) return
        metaRepository.setActiveServerId(target.id)
        activateServer(target)
    }

    fun addServer(
        name: String,
        chatBaseUrl: String,
        origin: String,
        stickerBaseUrl: String?,
        mediaBaseUrl: String?,
    ) {
        val cleanName = name.trim().ifEmpty { "Custom Nightcord" }
        val cleanChat = chatBaseUrl.trim().trimEnd('/')
        if (cleanChat.isBlank()) return
        val cleanOrigin = origin.trim().trimEnd('/').ifEmpty { cleanChat }
        val now = Clock.System.now().toEpochMilliseconds()
        val id = "srv_${now.toString(36)}"
        val profile = ServerProfile(
            id = id,
            name = cleanName,
            chatBaseUrl = cleanChat,
            origin = cleanOrigin,
            stickerBaseUrl = stickerBaseUrl?.trim()?.trimEnd('/')?.ifEmpty { null },
            mediaBaseUrl = mediaBaseUrl?.trim()?.trimEnd('/')?.ifEmpty { null },
            isOfficial = false,
            sortOrder = _state.value.servers.size,
            createdAtMs = now,
        )
        metaRepository.upsertServer(profile)
        val servers = metaRepository.getAllServers()
        _state.update { it.copy(servers = servers, showAddServerDialog = false) }
        selectServer(profile.id)
    }

    fun deleteServer(serverId: String) {
        if (serverId == OfficialServerPresets.OFFICIAL_ID) return
        metaRepository.deleteServer(serverId)
        val servers = metaRepository.ensureDefaultServerSeeded()
        _state.update { it.copy(servers = servers, showSettingsDialog = false) }
        if (_state.value.activeServer.id == serverId) {
            selectServer(servers.first().id)
        }
    }

    fun setThemePreset(preset: ThemePreset) {
        metaRepository.setThemePreset(preset)
        _state.update { it.copy(themePreset = preset) }
    }

    fun updateGuestNickname(nickname: String) {
        val server = _state.value.activeServer
        metaRepository.setGuestNickname(server.id, nickname)
        val saved = metaRepository.getGuestNickname(server.id)
        _state.update { it.copy(guestNickname = saved, showSettingsDialog = false) }
        connectRoom(_state.value.activeRoomId)
    }

    fun selectRoom(roomId: String) {
        val normalized = roomId.trim()
        if (normalized.isEmpty()) return
        val currentState = _state.value
        if (normalized == currentState.activeRoomId &&
            currentState.connectionState != RoomConnectionState.DISCONNECTED
        ) {
            return
        }

        // Persist draft for outgoing room
        cacheRepository.saveDraft(
            slotId = currentState.activeSlot,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = currentState.activeRoomId,
            content = currentState.draftText,
            nowMs = Clock.System.now().toEpochMilliseconds(),
        )

        val updatedRooms = if (currentState.rooms.any { it.id == normalized }) {
            currentState.rooms
        } else {
            val customRoom = OfficialRoomInfo(id = normalized, name = normalized, kind = "custom")
            cacheRepository.upsertRoom(
                currentState.activeSlot,
                CachedRoomModel(
                    roomId = customRoom.id,
                    roomKind = "LEGACY",
                    displayName = customRoom.name,
                    description = "",
                    lastActivityAtMs = Clock.System.now().toEpochMilliseconds(),
                ),
            )
            currentState.rooms + customRoom
        }

        val cachedMessages = cacheRepository.getRecentMessages(
            slotId = currentState.activeSlot,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = normalized,
        )
        val nextDraft = cacheRepository.getDraft(
            slotId = currentState.activeSlot,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = normalized,
        )

        _state.update {
            it.copy(
                rooms = updatedRooms,
                activeRoomId = normalized,
                messages = cachedMessages,
                presence = RoomPresenceState(),
                draftText = nextDraft,
                replyTarget = null,
                statusBanner = null,
                showJoinRoomDialog = false,
            )
        }
        connectRoom(normalized)
    }

    fun updateDraft(text: String) {
        _state.update { it.copy(draftText = text) }
    }

    fun setReplyTarget(message: CachedMessageModel?) {
        _state.update { it.copy(replyTarget = message) }
    }

    fun insertStickerIntoDraft(sticker: StickerEntry) {
        // Nightcord web resolves library stamps via [category_label] short syntax.
        val token = "[${sticker.code}]"
        _state.update { current ->
            val next = if (current.draftText.isBlank()) token else "${current.draftText} $token"
            current.copy(draftText = next, showStickerPicker = false)
        }
    }

    fun sendCurrentDraft() {
        val current = _state.value
        val rawBody = current.draftText.trim()
        if (rawBody.isEmpty()) return

        val replyPrefix = current.replyTarget?.let { target ->
            "<\$SEKAI:Reply::${target.createdAtMs}> "
        }.orEmpty()
        val fullContent = replyPrefix + rawBody

        if (!ChatRoomProtocol.isValidMessage(fullContent)) {
            _state.update { it.copy(statusBanner = "Message exceeds 256 UTF-16 code units") }
            return
        }

        val now = Clock.System.now().toEpochMilliseconds()
        val clientMessageId = ChatRoomProtocol.generateClientMessageId(now)
        val pendingMsg = CachedMessageModel(
            messageId = AccountCacheRepository.pendingMessageId(clientMessageId),
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = current.activeRoomId,
            clientMessageId = clientMessageId,
            senderId = current.currentUser?.id,
            senderName = current.currentUser?.displayName?.ifBlank { current.guestNickname }
                ?: current.guestNickname,
            senderAvatarUrl = current.currentUser?.avatarUrl,
            content = fullContent,
            createdAtMs = now,
            deliveryState = DeliveryState.PENDING,
        )

        cacheRepository.upsertMessage(current.activeSlot, pendingMsg)
        cacheRepository.saveDraft(current.activeSlot, AccountCacheRepository.CHANNEL_ROOM, current.activeRoomId, "", now)

        _state.update {
            it.copy(
                messages = it.messages + pendingMsg,
                draftText = "",
                replyTarget = null,
                statusBanner = null,
            )
        }

        val activeScope = serverScope ?: return
        activeScope.launch {
            val sent = socketClient?.sendMessage(fullContent, clientMessageId) == true
            if (!sent) {
                val failedMsg = pendingMsg.copy(deliveryState = DeliveryState.FAILED)
                cacheRepository.upsertMessage(current.activeSlot, failedMsg)
                _state.update { state ->
                    state.copy(
                        messages = state.messages.map { m ->
                            if (m.messageId == pendingMsg.messageId) failedMsg else m
                        },
                    )
                }
            }
        }
    }

    fun toggleMembersPane() = _state.update { it.copy(showMembersPane = !it.showMembersPane) }
    fun toggleStickerPicker() = _state.update { it.copy(showStickerPicker = !it.showStickerPicker) }
    fun setShowAddServerDialog(show: Boolean) = _state.update { it.copy(showAddServerDialog = show) }
    fun setShowSettingsDialog(show: Boolean) = _state.update { it.copy(showSettingsDialog = show) }
    fun setShowJoinRoomDialog(show: Boolean) = _state.update { it.copy(showJoinRoomDialog = show) }
    fun dismissBanner() = _state.update { it.copy(statusBanner = null) }

    fun close() {
        teardownServerScope()
        rootScope.cancel()
    }

    private fun activateServer(server: ServerProfile) {
        teardownServerScope()

        val slot = AccountSlotId.guest(server.id)
        val nickname = metaRepository.getGuestNickname(server.id)
        val now = Clock.System.now().toEpochMilliseconds()

        metaRepository.upsertAccountSlot(
            AccountSlotRecord(
                slotId = slot,
                accountType = AccountType.GUEST,
                displayName = nickname,
                avatarUrl = null,
                lastUsedAtMs = now,
            ),
        )

        val cachedRooms = cacheRepository.getRooms(slot).map {
            OfficialRoomInfo(
                id = it.roomId,
                name = it.displayName,
                description = it.description,
                kind = if (it.roomKind == "OFFICIAL") "official" else "custom",
            )
        }.ifEmpty { OfficialRoomsClient.DEFAULT_OFFICIAL_ROOMS }

        val initialRoomId = cachedRooms.first().id
        val cachedMessages = cacheRepository.getRecentMessages(
            slotId = slot,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = initialRoomId,
        )
        val initialDraft = cacheRepository.getDraft(
            slotId = slot,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = initialRoomId,
        )

        _state.update {
            it.copy(
                activeServer = server,
                activeSlot = slot,
                guestNickname = nickname,
                rooms = cachedRooms,
                activeRoomId = initialRoomId,
                messages = cachedMessages,
                presence = RoomPresenceState(),
                stickers = emptyList(),
                stickersLoading = true,
                draftText = initialDraft,
                replyTarget = null,
                statusBanner = null,
                connectionState = RoomConnectionState.CONNECTING,
            )
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val client = HttpClientFactory.create(server, platformInfo)
        val wsClient = ChatRoomSocketClient(scope, platformInfo)
        serverScope = scope
        activeHttpClient = client
        socketClient = wsClient

        stateCollectorJob = scope.launch {
            wsClient.connectionState.collect { connState ->
                _state.update { it.copy(connectionState = connState) }
            }
        }
        eventCollectorJob = scope.launch {
            wsClient.events.collect { event ->
                handleRoomEvent(slot, event)
            }
        }

        // Load official rooms & connect
        scope.launch {
            val config = officialRoomsClient.fetchConfig(server, client)
            val customRooms = _state.value.rooms.filter { it.kind != "official" }
            val merged = config.official + customRooms.filter { c -> config.official.none { it.id == c.id } }
            for (room in config.official) {
                cacheRepository.upsertRoom(
                    slot,
                    CachedRoomModel(
                        roomId = room.id,
                        roomKind = "OFFICIAL",
                        displayName = room.name,
                        description = room.description,
                    ),
                )
            }
            val nextRoomId = if (merged.any { it.id == _state.value.activeRoomId }) {
                _state.value.activeRoomId
            } else {
                merged.first().id
            }
            _state.update { it.copy(rooms = merged, activeRoomId = nextRoomId) }
            connectRoom(nextRoomId)
        }

        // Load sticker catalog in parallel
        scope.launch {
            val stickers = stickerCatalogClient.fetchCatalog(server, client)
            _state.update { it.copy(stickers = stickers, stickersLoading = false) }
        }
    }

    private fun connectRoom(roomId: String) {
        val server = _state.value.activeServer
        val client = activeHttpClient ?: return
        val wsClient = socketClient ?: return
        val nickname = _state.value.guestNickname

        wsClient.connectGuest(
            httpClient = client,
            serverProfile = server,
            roomId = roomId,
            nickname = nickname,
            guestSessionProvider = { forceRefresh ->
                guestAuthService.ensureGuestSession(server, client, forceRefresh)
            },
        )
    }

    private fun handleRoomEvent(slot: AccountSlotId, event: ChatRoomServerEvent) {
        val roomId = _state.value.activeRoomId
        when (event) {
            ChatRoomServerEvent.SessionReset -> {
                _state.update { it.copy(presence = RoomPresenceState()) }
            }
            is ChatRoomServerEvent.SessionEstablished -> {
                _state.update {
                    it.copy(
                        currentUser = event.user,
                        presence = it.presence.onSessionEstablished(event.user, event.visibility),
                    )
                }
            }
            is ChatRoomServerEvent.Ready -> {
                _state.update { it.copy(currentUser = event.user, statusBanner = null) }
            }
            is ChatRoomServerEvent.MembersSnapshot -> {
                _state.update { it.copy(presence = it.presence.onMembersSnapshot(event.users)) }
            }
            is ChatRoomServerEvent.MemberJoined -> {
                _state.update {
                    it.copy(presence = it.presence.onMemberJoined(event.name, event.user))
                }
            }
            is ChatRoomServerEvent.MemberLeft -> {
                _state.update {
                    it.copy(presence = it.presence.onMemberLeft(event.name, event.user))
                }
            }
            is ChatRoomServerEvent.MemberProfileUpdated -> {
                _state.update {
                    it.copy(presence = it.presence.onMemberProfileUpdated(event.user))
                }
            }
            is ChatRoomServerEvent.MessageReceived -> {
                val confirmed = CachedMessageModel(
                    messageId = AccountCacheRepository.roomMessageId(roomId, event.timestamp),
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    clientMessageId = null,
                    senderId = event.user.id.ifBlank { null },
                    senderName = event.senderName,
                    senderAvatarUrl = event.user.avatarUrl,
                    content = event.message,
                    createdAtMs = event.timestamp,
                    deliveryState = DeliveryState.SENT,
                )
                cacheRepository.upsertMessage(slot, confirmed)

                _state.update { current ->
                    // Reconcile matching optimistic pending message if present.
                    val matchingPending = current.messages.firstOrNull { m ->
                        m.deliveryState == DeliveryState.PENDING &&
                            m.content == confirmed.content &&
                            (m.senderId == confirmed.senderId || m.senderName == confirmed.senderName)
                    }
                    if (matchingPending != null) {
                        cacheRepository.deleteMessage(slot, matchingPending.messageId)
                    }

                    val cleaned = current.messages
                        .filterNot { it.messageId == confirmed.messageId || it.messageId == matchingPending?.messageId }
                    val merged = (cleaned + confirmed).sortedBy { it.createdAtMs }
                    current.copy(messages = merged)
                }
            }
            is ChatRoomServerEvent.ServerError -> {
                val hint = if (event.retryAfterSeconds != null) {
                    "${event.message} (${event.retryAfterSeconds}s)"
                } else {
                    event.message
                }
                _state.update { it.copy(statusBanner = hint) }
            }
            is ChatRoomServerEvent.Ignored -> Unit
        }
    }

    private fun teardownServerScope() {
        eventCollectorJob?.cancel()
        stateCollectorJob?.cancel()
        socketClient?.disconnect()
        activeHttpClient?.close()
        serverScope?.cancel()
        eventCollectorJob = null
        stateCollectorJob = null
        socketClient = null
        activeHttpClient = null
        serverScope = null
    }
}
