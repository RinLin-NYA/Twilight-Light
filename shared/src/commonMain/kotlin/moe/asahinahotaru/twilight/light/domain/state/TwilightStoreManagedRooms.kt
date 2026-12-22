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
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomsClient
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedRoomModel

/**
 * Handles Managed Rooms CRUD, discovery, invites, moderation, visibility consent,
 * and off-main-thread room selection for [TwilightAppStore].
 */
internal class TwilightStoreManagedRooms(
    private val store: TwilightAppStore,
) {
    private val state get() = store._state
    private val cacheRepository get() = store.cacheRepository
    private val managedRoomsClient get() = store.managedRoomsClient

    fun refreshManagedRooms() {
        val current = state.value
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return

        scope.launch {
            try {
                val lobby = managedRoomsClient.fetchPublicLobby(current.activeServer, client)
                state.update { it.copy(lobbyManagedRooms = lobby.rooms) }
            } catch (_: Exception) {
                // Discovery may be disabled on some instances
            }
            if (current.isAuthenticated) {
                try {
                    val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                    val mine = managedRoomsClient.fetchMyRooms(current.activeServer, client, token)
                    state.update { it.copy(myManagedRooms = mine.rooms) }
                    for (room in mine.rooms) {
                        cacheRepository.upsertRoomPreservingUnreadAsync(
                            current.activeSlot,
                            CachedRoomModel(
                                roomId = room.id,
                                roomKind = "MANAGED",
                                displayName = room.name,
                                description = room.description,
                                visibilityPolicy = room.visibilityPolicy,
                            ),
                        )
                    }
                    store.sessionEvents.syncBackgroundManagedRooms(mine.rooms.map { it.id })
                } catch (_: Exception) {
                    // Managed rooms may be disabled on some instances
                }
            }
        }
    }

    fun selectManagedRoom(roomId: String) {
        val current = state.value
        if (!current.isAuthenticated) {
            state.update { it.copy(statusBanner = "Sign in with SEKAI Pass to join managed rooms") }
            return
        }
        val gen = store.nextChannelSwitchGeneration()
        store.revisionsReactions.clearTransientState()
        store.saveCurrentDraftAsync()
        val mgdKey = RoomConnectionPool.managedKey(roomId)
        store.clearRoomUnread(mgdKey, roomId)

        TwilightLogBuffer.debug("Navigation", "Switching to managed room '$roomId' (gen=$gen)")
        store.recordChannelNavigation(WorkspaceSection.MANAGED_ROOMS, roomId)
        store.managedOldestSeq = Long.MAX_VALUE
        val restoredPresence = store.getRoomPresence(mgdKey)
        val restoredConn = store.roomConnectionPool?.stateFor(mgdKey) ?: RoomConnectionState.CONNECTING
        state.update {
            it.copy(
                workspaceSection = WorkspaceSection.MANAGED_ROOMS,
                activeManagedRoomId = roomId,
                messages = emptyList(),
                draftText = "",
                replyTarget = null,
                savedReadingAnchor = null,
                visibilityConsent = null,
                presence = restoredPresence,
                connectionState = restoredConn,
                hasMoreHistory = false,
                loadingOlderHistory = false,
                statusBanner = null,
            )
        }

        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        val pool = store.roomConnectionPool ?: return
        val slot = current.activeSlot
        val server = current.activeServer
        val rememberReadingPos = current.chatDisplayPreferences.rememberReadingPosition

        scope.launch {
            val cached = cacheRepository.getRecentMessagesAsync(
                slot,
                AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                roomId,
            )
            val hasLocalOlder = cached.minOfOrNull { it.createdAtMs }?.let { oldest ->
                cacheRepository.hasMessagesBeforeAsync(
                    slot,
                    AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    roomId,
                    oldest,
                )
            } == true
            val draft = cacheRepository.getDraftAsync(
                slot,
                AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                roomId,
            )
            val readingAnchor = if (rememberReadingPos) {
                cacheRepository.getReadingAnchorAsync(
                    slot,
                    AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    roomId,
                )
            } else {
                null
            }
            if (gen != store.currentChannelSwitchGeneration()) return@launch

            val cachedSeqs = cached.mapNotNull { AccountCacheRepository.extractManagedSeq(roomId, it.messageId) }
            store.managedOldestSeq = cachedSeqs.minOrNull() ?: Long.MAX_VALUE
            val cachedLatestSeq = cachedSeqs.maxOrNull() ?: 0L
            if (pool.managedSocket(roomId) == null) {
                store.historySyncCoordinator.resetManagedRoom(roomId, initialAfterSeq = cachedLatestSeq)
            }

            state.update {
                if (gen != store.currentChannelSwitchGeneration()) return@update it
                it.copy(
                    messages = cached,
                    draftText = draft,
                    savedReadingAnchor = readingAnchor,
                    hasMoreHistory = hasLocalOlder || (store.managedOldestSeq > 1L && store.managedOldestSeq != Long.MAX_VALUE),
                )
            }

            if (gen != store.currentChannelSwitchGeneration()) return@launch
            pool.activateManagedRoom(
                roomId = roomId,
                httpClient = client,
                serverProfile = server,
                accessTokenProvider = { force ->
                    store.sessionEvents.obtainAccessToken(server, slot, client, force)
                },
                initialAfterSeqProvider = {
                    cacheRepository.getLatestManagedSeqAsync(slot, roomId)
                },
                initialSyncCursorsProvider = {
                    val cursor = cacheRepository.getChannelSyncCursorAsync(slot, AccountCacheRepository.CHANNEL_MANAGED_ROOM, roomId)
                    cursor?.changeCursor to cursor?.reactionCursor
                },
            )
            store.syncPushAttention()
        }
    }

    fun createManagedRoom(
        name: String,
        description: String,
        discoverability: String,
        joinPolicy: String,
        visibilityPolicy: String,
    ) {
        val current = state.value
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        if (!current.isAuthenticated) return

        scope.launch {
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val created = managedRoomsClient.createRoom(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    name = name,
                    description = description,
                    discoverability = discoverability,
                    joinPolicy = joinPolicy,
                    visibilityPolicy = visibilityPolicy,
                )
                state.update {
                    it.copy(
                        myManagedRooms = (listOf(created) + it.myManagedRooms).distinctBy { r -> r.id },
                        showCreateManagedRoomDialog = false,
                    )
                }
                selectManagedRoom(created.id)
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message ?: "Failed to create room") }
            }
        }
    }

    fun joinManagedRoom(roomId: String) {
        val current = state.value
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        if (!current.isAuthenticated) {
            state.update { it.copy(statusBanner = "Sign in with SEKAI Pass to join managed rooms") }
            return
        }
        scope.launch {
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val joined = managedRoomsClient.joinRoom(current.activeServer, client, token, roomId)
                refreshManagedRooms()
                if (joined != null) {
                    state.update {
                        it.copy(myManagedRooms = (listOf(joined) + it.myManagedRooms).distinctBy { r -> r.id })
                    }
                }
                selectManagedRoom(roomId)
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message ?: "Failed to join room") }
            }
        }
    }

    fun leaveManagedRoom(roomId: String) {
        val current = state.value
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        if (!current.isAuthenticated) return

        scope.launch {
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                managedRoomsClient.leaveRoom(current.activeServer, client, token, roomId)
                store.roomConnectionPool?.disconnectManagedRoom(roomId)
                if (state.value.activeManagedRoomId == roomId) {
                    state.update {
                        it.copy(
                            activeManagedRoomId = null,
                            messages = emptyList(),
                            presence = RoomPresenceState(),
                            visibilityConsent = null,
                        )
                    }
                }
                refreshManagedRooms()
            } catch (e: Exception) {
                state.update { it.copy(statusBanner = e.message ?: "Failed to leave room") }
            }
        }
    }

    fun confirmManagedVisibility(visibility: String) {
        val req = state.value.visibilityConsent ?: return
        val roomId = state.value.activeManagedRoomId ?: return
        val scope = store.accountScope ?: return
        scope.launch {
            store.roomConnectionPool?.managedSocket(roomId)?.confirmVisibility(
                visibility = visibility,
                confirmPolicy = req.requiredPolicy,
            )
        }
    }

    fun setRoomVisibility(visibility: String) {
        val current = state.value
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        scope.launch {
            val ok = when (current.workspaceSection) {
                WorkspaceSection.PUBLIC_ROOMS -> store.roomConnectionPool?.publicSocket(current.activeRoomId)?.setVisibility(visibility) == true
                WorkspaceSection.MANAGED_ROOMS -> current.activeManagedRoomId?.let { rid ->
                    store.roomConnectionPool?.managedSocket(rid)?.confirmVisibility(visibility, null) == true
                } == true
                WorkspaceSection.DIRECT_MESSAGES -> false
            }
            if (ok) {
                state.update { it.copy(roomVisibility = visibility) }
            }
        }
    }

    fun setShowManagedRoomSettingsDialog(show: Boolean) {
        state.update {
            it.copy(
                showManagedRoomSettingsDialog = show,
                managedRoomCreatedInviteUrl = if (show) it.managedRoomCreatedInviteUrl else null,
            )
        }
        if (show) refreshManagedRoomAdminData()
    }

    fun refreshManagedRoomAdminData() {
        val current = state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val detail = managedRoomsClient.getRoom(current.activeServer, client, token, roomId)
                val isOwner = detail.role == "owner" || detail.room.ownerId == current.activeSlot.accountKey
                val invites = if (isOwner) {
                    runCatching { managedRoomsClient.listInvites(current.activeServer, client, token, roomId) }
                        .getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                val members = runCatching {
                    managedRoomsClient.listMembers(
                        server = current.activeServer,
                        httpClient = client,
                        accessToken = token,
                        roomId = roomId,
                        viewRosterOnly = !isOwner,
                    ).members
                }.getOrDefault(emptyList())
                state.update { s ->
                    s.copy(
                        activeManagedRoomRole = detail.role ?: s.activeManagedRoomRole,
                        myManagedRooms = listOf(detail.room) + s.myManagedRooms.filterNot { it.id == detail.room.id },
                        managedRoomInvites = invites,
                        managedRoomMembersList = members,
                        managedRoomAdminBusy = false,
                    )
                }
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to load room details",
                    )
                }
            }
        }
    }

    fun updateManagedRoomSettings(
        name: String,
        description: String,
        discoverability: String,
        joinPolicy: String,
        visibilityPolicy: String,
    ) {
        val current = state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = managedRoomsClient.updateRoom(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    roomId = roomId,
                    name = name,
                    description = description,
                    discoverability = discoverability,
                    joinPolicy = joinPolicy,
                    visibilityPolicy = visibilityPolicy,
                )
                state.update { s ->
                    s.copy(
                        managedRoomAdminBusy = false,
                        activeManagedRoomRole = updated.role ?: s.activeManagedRoomRole,
                        myManagedRooms = listOf(updated.room) + s.myManagedRooms.filterNot { it.id == updated.room.id },
                        statusBanner = null,
                    )
                }
                refreshManagedRooms()
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to update room settings",
                    )
                }
            }
        }
    }

    fun createManagedRoomInvite(expiresInSec: Long = 86400L, maxUses: Int = 1) {
        val current = state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val created = managedRoomsClient.createInvite(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    roomId = roomId,
                    expiresInSec = expiresInSec,
                    maxUses = maxUses,
                )
                val inviteUrl = ManagedRoomsClient.buildInviteUrl(current.activeServer, roomId, created.secret)
                val invites = runCatching {
                    managedRoomsClient.listInvites(current.activeServer, client, token, roomId)
                }.getOrDefault(state.value.managedRoomInvites)
                state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        managedRoomCreatedInviteUrl = inviteUrl,
                        managedRoomInvites = invites,
                    )
                }
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to create invite",
                    )
                }
            }
        }
    }

    fun revokeManagedRoomInvite(inviteId: String) {
        val current = state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                managedRoomsClient.revokeInvite(current.activeServer, client, token, roomId, inviteId)
                state.update { s ->
                    s.copy(
                        managedRoomAdminBusy = false,
                        managedRoomInvites = s.managedRoomInvites.filterNot { it.id == inviteId },
                    )
                }
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to revoke invite",
                    )
                }
            }
        }
    }

    fun moderateManagedRoomMember(accountId: String, action: String) {
        val current = state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                managedRoomsClient.moderateMember(current.activeServer, client, token, roomId, accountId, action)
                refreshManagedRoomAdminData()
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Member moderation failed",
                    )
                }
            }
        }
    }

    fun transferManagedRoomOwnership(targetAccountId: String) {
        val current = state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = managedRoomsClient.transferOwnership(
                    current.activeServer,
                    client,
                    token,
                    roomId,
                    targetAccountId,
                )
                state.update { s ->
                    s.copy(
                        managedRoomAdminBusy = false,
                        activeManagedRoomRole = updated.role ?: "member",
                        myManagedRooms = listOf(updated.room) + s.myManagedRooms.filterNot { it.id == updated.room.id },
                        managedRoomInvites = emptyList(),
                        managedRoomCreatedInviteUrl = null,
                    )
                }
                refreshManagedRoomAdminData()
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to transfer ownership",
                    )
                }
            }
        }
    }

    fun archiveActiveManagedRoom() {
        val current = state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = managedRoomsClient.archiveRoom(current.activeServer, client, token, roomId)
                state.update { s ->
                    s.copy(
                        managedRoomAdminBusy = false,
                        showManagedRoomSettingsDialog = false,
                        myManagedRooms = listOf(updated.room) + s.myManagedRooms.filterNot { it.id == updated.room.id },
                        managedRoomInvites = emptyList(),
                    )
                }
                refreshManagedRooms()
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to archive room",
                    )
                }
            }
        }
    }

    fun setShowJoinByInviteDialog(show: Boolean) {
        if (show) {
            openJoinRoomDialog(initialTab = 1)
        } else {
            store.setShowJoinRoomDialog(false)
        }
    }

    fun openJoinRoomDialog(initialTab: Int = 0) {
        state.update {
            it.copy(
                showJoinRoomDialog = true,
                joinRoomInitialTab = initialTab.coerceIn(0, 1),
                showJoinByInviteDialog = false,
                invitePreviewRoom = null,
                invitePreviewError = null,
                invitePreviewBusy = false,
            )
        }
    }

    fun previewManagedRoomInvite(rawInput: String) {
        val current = state.value
        if (!current.isAuthenticated) return
        val parsed = ManagedRoomsClient.parseInviteInput(rawInput)
        if (parsed == null) {
            state.update { it.copy(invitePreviewRoom = null, invitePreviewError = "Invalid invite link format") }
            return
        }
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            state.update { it.copy(invitePreviewBusy = true, invitePreviewError = null) }
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val detail = managedRoomsClient.previewInvite(
                    current.activeServer,
                    client,
                    token,
                    parsed.roomId,
                    parsed.secret,
                )
                state.update {
                    it.copy(
                        invitePreviewBusy = false,
                        invitePreviewRoom = detail.room,
                        invitePreviewError = null,
                    )
                }
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        invitePreviewBusy = false,
                        invitePreviewRoom = null,
                        invitePreviewError = e.message ?: "Invite unavailable",
                    )
                }
            }
        }
    }

    fun acceptManagedRoomInvite(rawInput: String) {
        val current = state.value
        if (!current.isAuthenticated) return
        val parsed = ManagedRoomsClient.parseInviteInput(rawInput)
        if (parsed == null) {
            state.update { it.copy(invitePreviewError = "Invalid invite link format") }
            return
        }
        val scope = store.accountScope ?: return
        val client = store.activeHttpClient ?: return
        scope.launch {
            state.update { it.copy(invitePreviewBusy = true, invitePreviewError = null) }
            try {
                val token = store.sessionEvents.obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val joined = managedRoomsClient.acceptInvite(
                    current.activeServer,
                    client,
                    token,
                    parsed.roomId,
                    parsed.secret,
                )
                state.update { s ->
                    val nextRooms = if (joined != null) {
                        listOf(joined) + s.myManagedRooms.filterNot { it.id == joined.id }
                    } else {
                        s.myManagedRooms
                    }
                    s.copy(
                        invitePreviewBusy = false,
                        showJoinByInviteDialog = false,
                        showJoinRoomDialog = false,
                        invitePreviewRoom = null,
                        myManagedRooms = nextRooms,
                    )
                }
                refreshManagedRooms()
                store.selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS)
                selectManagedRoom(parsed.roomId)
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        invitePreviewBusy = false,
                        invitePreviewError = e.message ?: "Failed to accept invite",
                    )
                }
            }
        }
    }
}
