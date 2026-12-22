/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.connection

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.auth.guest.GuestSession
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomSocketClient
import moe.asahinahotaru.twilight.light.protocol.chatroom.PublicRoomEventEnvelope
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomEventEnvelope
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSocketClient
import moe.asahinahotaru.twilight.light.storage.createPlatformDbLock
import moe.asahinahotaru.twilight.light.storage.withLock

data class PoolWatchPolicy(
    val pinnedChannels: Set<String> = emptySet(),
    val maxBackgroundPublicRooms: Int = RoomConnectionPool.DEFAULT_MAX_BACKGROUND_PUBLIC_ROOMS,
    val autoWatchManagedRooms: Boolean = true,
) {
    val normalizedMaxBackgroundPublicRooms: Int
        get() = maxBackgroundPublicRooms.coerceIn(
            RoomConnectionPool.MIN_BACKGROUND_PUBLIC_ROOMS,
            RoomConnectionPool.MAX_BACKGROUND_PUBLIC_ROOMS,
        )
}

/**
 * Coordinates multiple concurrent Public Room ([ChatRoomSocketClient]) and Managed Room
 * ([ManagedRoomSocketClient]) WebSocket sessions under a hybrid pinned + LRU watch policy.
 *
 * - Switching rooms keeps the previous room connected in the background (within LRU budget).
 * - Returning to an already-pooled room is instant (zero WebSocket handshake).
 * - Public room background connects and 4-minute lease renewals flow through [pacer] to honor
 *   Nightcord's per-IP leaky bucket (burst 4, refill 1 / 5s).
 * - Managed rooms stagger background connects at ~400ms.
 * - Sends Nightcord `push:attention` frames whenever foreground state or active channel changes.
 */
class RoomConnectionPool(
    private val scope: CoroutineScope,
    private val platformInfo: PlatformInfo,
    val pacer: PublicRoomConnectPacer = PublicRoomConnectPacer(),
    initialPolicy: PoolWatchPolicy = PoolWatchPolicy(),
    private val onChannelEvicted: (channelKey: String) -> Unit = {},
    private val managedStaggerDelayMs: Long = DEFAULT_MANAGED_STAGGER_MS,
) {
    private data class PublicEntry(
        val roomId: String,
        val client: ChatRoomSocketClient,
        val stateJob: Job,
        val eventJob: Job,
        val isAuthenticated: Boolean,
        val guestNickname: String?,
    )

    private data class ManagedEntry(
        val roomId: String,
        val client: ManagedRoomSocketClient,
        val stateJob: Job,
        val eventJob: Job,
    )

    private val lock = createPlatformDbLock()
    private var policy: PoolWatchPolicy = initialPolicy
    private val publicEntries = linkedMapOf<String, PublicEntry>()
    private val managedEntries = linkedMapOf<String, ManagedEntry>()
    private val publicLruOrder = ArrayDeque<String>()

    private var activeChannelKey: String? = null
    private var isForeground: Boolean = true
    private var pushDeviceKey: String? = null
    private val lastAttentionByChannel = mutableMapOf<String, Boolean>()
    private var managedWatchSyncJob: Job? = null

    private val _publicEvents = MutableSharedFlow<PublicRoomEventEnvelope>(extraBufferCapacity = 256)
    val publicEvents: SharedFlow<PublicRoomEventEnvelope> = _publicEvents.asSharedFlow()

    private val _managedEvents = MutableSharedFlow<ManagedRoomEventEnvelope>(extraBufferCapacity = 256)
    val managedEvents: SharedFlow<ManagedRoomEventEnvelope> = _managedEvents.asSharedFlow()

    private val _connectionStates = MutableStateFlow<Map<String, RoomConnectionState>>(emptyMap())
    val connectionStates: StateFlow<Map<String, RoomConnectionState>> = _connectionStates.asStateFlow()

    private val _connectedCount = MutableStateFlow(0)
    val connectedCount: StateFlow<Int> = _connectedCount.asStateFlow()

    fun currentPolicy(): PoolWatchPolicy = lock.withLock { policy }

    fun pooledPublicRoomIds(): Set<String> = lock.withLock {
        publicEntries.values.map { it.roomId }.toSet()
    }

    fun pooledManagedRoomIds(): Set<String> = lock.withLock {
        managedEntries.values.map { it.roomId }.toSet()
    }

    fun stateFor(channelKey: String): RoomConnectionState =
        _connectionStates.value[channelKey] ?: RoomConnectionState.DISCONNECTED

    fun publicSocket(roomId: String): ChatRoomSocketClient? = lock.withLock {
        publicEntries[publicKey(roomId)]?.client
    }

    fun managedSocket(roomId: String): ManagedRoomSocketClient? = lock.withLock {
        managedEntries[managedKey(roomId)]?.client
    }

    /**
     * Ensures [roomId] is connected in the pool and marks it as the active foreground public room.
     * If already connected with matching auth/nickname, returns immediately without re-handshaking.
     */
    fun activatePublicRoom(
        roomId: String,
        httpClient: HttpClient,
        serverProfile: ServerProfile,
        isAuthenticated: Boolean,
        guestNickname: String,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
        guestSessionProvider: suspend (forceRefresh: Boolean) -> GuestSession,
        initialAfterProvider: suspend () -> Long?,
        forceReconnect: Boolean = false,
    ): Boolean {
        val key = publicKey(roomId)
        val evictedKeys = mutableListOf<String>()
        var reused = false

        lock.withLock {
            activeChannelKey = key
            touchPublicLruLocked(roomId)
            val existing = publicEntries[key]
            val matchesIdentity = existing != null &&
                existing.isAuthenticated == isAuthenticated &&
                (isAuthenticated || existing.guestNickname == guestNickname)

            if (existing != null && matchesIdentity && !forceReconnect) {
                reused = true
                val curState = existing.client.connectionState.value
                if (curState == RoomConnectionState.DISCONNECTED || curState == RoomConnectionState.ERROR) {
                    existing.client.wakeReconnect()
                }
            } else {
                if (existing != null) {
                    teardownPublicEntryLocked(key, existing)
                }
                val entry = createAndConnectPublicEntry(
                    roomId = roomId,
                    httpClient = httpClient,
                    serverProfile = serverProfile,
                    isAuthenticated = isAuthenticated,
                    guestNickname = guestNickname,
                    accessTokenProvider = accessTokenProvider,
                    guestSessionProvider = guestSessionProvider,
                    initialAfterProvider = initialAfterProvider,
                )
                publicEntries[key] = entry
            }
            evictedKeys += evictExcessPublicRoomsLocked()
            publishStatesLocked()
        }

        evictedKeys.forEach(onChannelEvicted)
        TwilightLogBuffer.debug(
            "ConnPool",
            "Activated public room '$roomId' (reused=$reused, pooledPub=${publicEntries.size}, evicted=${evictedKeys.size})",
        )
        dispatchAttentionSync()
        return reused
    }

    /**
     * Connects a background (non-active) public room if not already pooled (for pinned rooms).
     */
    fun ensureBackgroundPublicRoom(
        roomId: String,
        httpClient: HttpClient,
        serverProfile: ServerProfile,
        isAuthenticated: Boolean,
        guestNickname: String,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
        guestSessionProvider: suspend (forceRefresh: Boolean) -> GuestSession,
        initialAfterProvider: suspend () -> Long?,
    ) {
        val key = publicKey(roomId)
        val evictedKeys = mutableListOf<String>()
        lock.withLock {
            if (key in publicEntries) return
            if (roomId !in publicLruOrder) {
                publicLruOrder.addFirst(roomId)
            }
            val entry = createAndConnectPublicEntry(
                roomId = roomId,
                httpClient = httpClient,
                serverProfile = serverProfile,
                isAuthenticated = isAuthenticated,
                guestNickname = guestNickname,
                accessTokenProvider = accessTokenProvider,
                guestSessionProvider = guestSessionProvider,
                initialAfterProvider = initialAfterProvider,
            )
            publicEntries[key] = entry
            evictedKeys += evictExcessPublicRoomsLocked()
            publishStatesLocked()
        }
        evictedKeys.forEach(onChannelEvicted)
    }

    /**
     * Ensures managed room [roomId] is connected and marks it as the active channel.
     * Reuses existing live socket immediately with zero handshake if already pooled.
     */
    fun activateManagedRoom(
        roomId: String,
        httpClient: HttpClient,
        serverProfile: ServerProfile,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
        initialAfterSeqProvider: suspend () -> Long?,
        initialSyncCursorsProvider: suspend () -> Pair<Long?, Long?> = { null to null },
        forceReconnect: Boolean = false,
    ): Boolean {
        val key = managedKey(roomId)
        var reused = false

        lock.withLock {
            activeChannelKey = key
            val existing = managedEntries[key]
            if (existing != null && !forceReconnect) {
                reused = true
                val curState = existing.client.connectionState.value
                if (curState == RoomConnectionState.DISCONNECTED || curState == RoomConnectionState.ERROR) {
                    existing.client.wakeReconnect()
                }
            } else {
                if (existing != null) {
                    teardownManagedEntryLocked(key, existing)
                }
                managedEntries[key] = createAndConnectManagedEntry(
                    roomId = roomId,
                    httpClient = httpClient,
                    serverProfile = serverProfile,
                    accessTokenProvider = accessTokenProvider,
                    initialAfterSeqProvider = initialAfterSeqProvider,
                    initialSyncCursorsProvider = initialSyncCursorsProvider,
                )
            }
            publishStatesLocked()
        }

        TwilightLogBuffer.debug(
            "ConnPool",
            "Activated managed room '$roomId' (reused=$reused, pooledMgd=${managedEntries.size})",
        )
        dispatchAttentionSync()
        return reused
    }

    /**
     * Marks a non-room channel (such as a DM conversation) as active without disconnecting
     * pooled public/managed rooms; updates `push:attention` to `viewing = false` on room sockets.
     */
    fun setActiveNonRoomChannel(channelKey: String?) {
        val evictedKeys = mutableListOf<String>()
        lock.withLock {
            activeChannelKey = channelKey
            evictedKeys += evictExcessPublicRoomsLocked()
            publishStatesLocked()
        }
        evictedKeys.forEach(onChannelEvicted)
        dispatchAttentionSync()
    }

    /**
     * Staggers background connections for joined managed rooms (when [PoolWatchPolicy.autoWatchManagedRooms]
     * is enabled) and any pinned managed rooms.
     */
    fun syncBackgroundManagedRooms(
        joinedManagedRoomIds: List<String>,
        httpClient: HttpClient,
        serverProfile: ServerProfile,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
        initialAfterSeqProvider: suspend (roomId: String) -> Long?,
        initialSyncCursorsProvider: suspend (roomId: String) -> Pair<Long?, Long?> = { null to null },
    ) {
        val targetRoomIds = lock.withLock {
            val pinnedManaged = policy.pinnedChannels
                .filter { it.startsWith(MANAGED_PREFIX) }
                .map { it.removePrefix(MANAGED_PREFIX) }
            val desired = linkedSetOf<String>()
            if (policy.autoWatchManagedRooms) {
                desired += joinedManagedRoomIds
            }
            desired += pinnedManaged.filter { it in joinedManagedRoomIds }
            desired.toList()
        }

        managedWatchSyncJob?.cancel()
        if (targetRoomIds.isEmpty()) return

        managedWatchSyncJob = scope.launch {
            var connectedNew = 0
            for (roomId in targetRoomIds) {
                val key = managedKey(roomId)
                val alreadyExists = lock.withLock { key in managedEntries }
                if (alreadyExists) continue
                if (connectedNew > 0 && managedStaggerDelayMs > 0L) {
                    delay(managedStaggerDelayMs)
                }
                lock.withLock {
                    if (key !in managedEntries) {
                        managedEntries[key] = createAndConnectManagedEntry(
                            roomId = roomId,
                            httpClient = httpClient,
                            serverProfile = serverProfile,
                            accessTokenProvider = accessTokenProvider,
                            initialAfterSeqProvider = { initialAfterSeqProvider(roomId) },
                            initialSyncCursorsProvider = { initialSyncCursorsProvider(roomId) },
                        )
                        publishStatesLocked()
                    }
                }
                connectedNew += 1
            }
        }
    }

    /**
     * Updates the watch policy (pinned channels, max background public rooms, managed auto-watch)
     * and immediately evicts excess unpinned public rooms if the cap decreased.
     */
    fun updatePolicy(newPolicy: PoolWatchPolicy) {
        val evictedKeys = mutableListOf<String>()
        lock.withLock {
            policy = newPolicy
            evictedKeys += evictExcessPublicRoomsLocked()
            if (!newPolicy.autoWatchManagedRooms) {
                val toRemove = managedEntries.keys.filter { key ->
                    key != activeChannelKey && key !in newPolicy.pinnedChannels
                }
                for (key in toRemove) {
                    val entry = managedEntries.remove(key) ?: continue
                    teardownManagedEntryLocked(key, entry)
                    evictedKeys += key
                }
            }
            publishStatesLocked()
        }
        evictedKeys.forEach(onChannelEvicted)
    }

    fun disconnectManagedRoom(roomId: String) {
        val key = managedKey(roomId)
        val removed = lock.withLock {
            val entry = managedEntries.remove(key) ?: return@withLock false
            teardownManagedEntryLocked(key, entry)
            publishStatesLocked()
            true
        }
        if (removed) {
            onChannelEvicted(key)
        }
    }

    fun wakeAllForReconnect(reason: String) {
        val (pubClients, mgdClients) = lock.withLock {
            publicEntries.values.map { it.client } to managedEntries.values.map { it.client }
        }
        TwilightLogBuffer.info(
            "ConnPool",
            "Waking ${pubClients.size} public + ${mgdClients.size} managed sockets ($reason)",
        )
        pubClients.forEach { it.wakeReconnect() }
        mgdClients.forEach { it.wakeReconnect() }
    }

    fun updateAttention(
        activeChannelKey: String?,
        isForeground: Boolean,
        deviceKey: String,
    ) {
        lock.withLock {
            this.activeChannelKey = activeChannelKey
            this.isForeground = isForeground
            this.pushDeviceKey = deviceKey
        }
        dispatchAttentionSync()
    }

    fun disconnectAll() {
        managedWatchSyncJob?.cancel()
        managedWatchSyncJob = null
        val evictedKeys = mutableListOf<String>()
        lock.withLock {
            for ((key, entry) in publicEntries) {
                teardownPublicEntryLocked(key, entry)
                evictedKeys += key
            }
            publicEntries.clear()
            publicLruOrder.clear()
            for ((key, entry) in managedEntries) {
                teardownManagedEntryLocked(key, entry)
                evictedKeys += key
            }
            managedEntries.clear()
            lastAttentionByChannel.clear()
            activeChannelKey = null
            publishStatesLocked()
        }
        evictedKeys.forEach(onChannelEvicted)
    }

    private fun createAndConnectPublicEntry(
        roomId: String,
        httpClient: HttpClient,
        serverProfile: ServerProfile,
        isAuthenticated: Boolean,
        guestNickname: String,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
        guestSessionProvider: suspend (forceRefresh: Boolean) -> GuestSession,
        initialAfterProvider: suspend () -> Long?,
    ): PublicEntry {
        val key = publicKey(roomId)
        val client = ChatRoomSocketClient(scope, platformInfo)
        val stateJob = scope.launch {
            client.connectionState.collect { st ->
                val shouldSyncAttention = lock.withLock {
                    if (publicEntries[key]?.client !== client) return@withLock false
                    publishStatesLocked()
                    if (st != RoomConnectionState.CONNECTED) {
                        lastAttentionByChannel.remove(key)
                    }
                    st == RoomConnectionState.CONNECTED
                }
                if (shouldSyncAttention) {
                    sendAttentionForChannel(key)
                }
            }
        }
        val eventJob = scope.launch {
            client.events.collect { envelope ->
                _publicEvents.emit(envelope)
            }
        }
        val highPriorityProvider = {
            lock.withLock { activeChannelKey == key }
        }
        if (isAuthenticated) {
            client.connectAuthenticated(
                httpClient = httpClient,
                serverProfile = serverProfile,
                roomId = roomId,
                accessTokenProvider = accessTokenProvider,
                initialAfterProvider = initialAfterProvider,
                pacer = pacer,
                isHighPriorityProvider = highPriorityProvider,
            )
        } else {
            client.connectGuest(
                httpClient = httpClient,
                serverProfile = serverProfile,
                roomId = roomId,
                nickname = guestNickname,
                guestSessionProvider = guestSessionProvider,
                pacer = pacer,
                isHighPriorityProvider = highPriorityProvider,
            )
        }
        return PublicEntry(
            roomId = roomId,
            client = client,
            stateJob = stateJob,
            eventJob = eventJob,
            isAuthenticated = isAuthenticated,
            guestNickname = if (isAuthenticated) null else guestNickname,
        )
    }

    private fun createAndConnectManagedEntry(
        roomId: String,
        httpClient: HttpClient,
        serverProfile: ServerProfile,
        accessTokenProvider: suspend (forceRefresh: Boolean) -> String,
        initialAfterSeqProvider: suspend () -> Long?,
        initialSyncCursorsProvider: suspend () -> Pair<Long?, Long?> = { null to null },
    ): ManagedEntry {
        val key = managedKey(roomId)
        val client = ManagedRoomSocketClient(scope)
        val stateJob = scope.launch {
            client.connectionState.collect { st ->
                val shouldSyncAttention = lock.withLock {
                    if (managedEntries[key]?.client !== client) return@withLock false
                    publishStatesLocked()
                    if (st != RoomConnectionState.CONNECTED) {
                        lastAttentionByChannel.remove(key)
                    }
                    st == RoomConnectionState.CONNECTED
                }
                if (shouldSyncAttention) {
                    sendAttentionForChannel(key)
                }
            }
        }
        val eventJob = scope.launch {
            client.events.collect { envelope ->
                _managedEvents.emit(envelope)
            }
        }
        client.connect(
            httpClient = httpClient,
            server = serverProfile,
            roomId = roomId,
            accessTokenProvider = accessTokenProvider,
            initialAfterSeqProvider = initialAfterSeqProvider,
            initialSyncCursorsProvider = initialSyncCursorsProvider,
        )
        return ManagedEntry(
            roomId = roomId,
            client = client,
            stateJob = stateJob,
            eventJob = eventJob,
        )
    }

    private fun touchPublicLruLocked(roomId: String) {
        publicLruOrder.remove(roomId)
        publicLruOrder.addLast(roomId)
    }

    /**
     * Evicts oldest unpinned non-active public rooms while non-active public rooms exceed
     * [PoolWatchPolicy.normalizedMaxBackgroundPublicRooms]. Active and pinned rooms are never evicted.
     */
    private fun evictExcessPublicRoomsLocked(): List<String> {
        val evicted = mutableListOf<String>()
        val budget = policy.normalizedMaxBackgroundPublicRooms
        val activePubKey = activeChannelKey?.takeIf { it.startsWith(PUBLIC_PREFIX) }

        while (true) {
            val backgroundCount = publicEntries.keys.count { it != activePubKey }
            if (backgroundCount <= budget) break

            val candidateRoomId = publicLruOrder.firstOrNull { roomId ->
                val key = publicKey(roomId)
                key in publicEntries && key != activePubKey && key !in policy.pinnedChannels
            } ?: break

            val key = publicKey(candidateRoomId)
            val entry = publicEntries.remove(key) ?: break
            publicLruOrder.remove(candidateRoomId)
            teardownPublicEntryLocked(key, entry)
            evicted += key
            TwilightLogBuffer.info(
                "ConnPool",
                "LRU evicted background public room '$candidateRoomId' (budget=$budget)",
            )
        }
        return evicted
    }

    private fun teardownPublicEntryLocked(key: String, entry: PublicEntry) {
        entry.stateJob.cancel()
        entry.eventJob.cancel()
        entry.client.disconnect()
        lastAttentionByChannel.remove(key)
    }

    private fun teardownManagedEntryLocked(key: String, entry: ManagedEntry) {
        entry.stateJob.cancel()
        entry.eventJob.cancel()
        entry.client.disconnect()
        lastAttentionByChannel.remove(key)
    }

    private fun publishStatesLocked() {
        val snapshot = linkedMapOf<String, RoomConnectionState>()
        var connected = 0
        for ((key, entry) in publicEntries) {
            val st = entry.client.connectionState.value
            snapshot[key] = st
            if (st == RoomConnectionState.CONNECTED) connected += 1
        }
        for ((key, entry) in managedEntries) {
            val st = entry.client.connectionState.value
            snapshot[key] = st
            if (st == RoomConnectionState.CONNECTED) connected += 1
        }
        _connectionStates.value = snapshot
        _connectedCount.value = connected
    }

    private fun dispatchAttentionSync() {
        val keys = lock.withLock {
            if (pushDeviceKey.isNullOrBlank()) return
            publicEntries.keys.toList() + managedEntries.keys.toList()
        }
        for (key in keys) {
            sendAttentionForChannel(key)
        }
    }

    private fun sendAttentionForChannel(channelKey: String) {
        val task = lock.withLock {
            val devKey = pushDeviceKey ?: return
            val shouldView = isForeground && (activeChannelKey == channelKey)
            val pub = publicEntries[channelKey]
            val mgd = managedEntries[channelKey]
            val isConnected = when {
                pub != null -> pub.client.connectionState.value == RoomConnectionState.CONNECTED
                mgd != null -> mgd.client.connectionState.value == RoomConnectionState.CONNECTED
                else -> false
            }
            if (!isConnected) return
            if (lastAttentionByChannel[channelKey] == shouldView) return
            lastAttentionByChannel[channelKey] = shouldView
            Triple(devKey, shouldView, pub?.client to mgd?.client)
        }
        val (devKey, shouldView, pair) = task
        scope.launch {
            val ok = pair.first?.sendPushAttention(devKey, shouldView)
                ?: pair.second?.sendPushAttention(devKey, shouldView)
                ?: false
            if (!ok) {
                lock.withLock { lastAttentionByChannel.remove(channelKey) }
            }
        }
    }

    companion object {
        const val PUBLIC_PREFIX = "pub:"
        const val MANAGED_PREFIX = "mgd:"
        const val DEFAULT_MAX_BACKGROUND_PUBLIC_ROOMS = 4
        const val MIN_BACKGROUND_PUBLIC_ROOMS = 1
        const val MAX_BACKGROUND_PUBLIC_ROOMS = 8
        const val DEFAULT_MANAGED_STAGGER_MS = 400L

        fun publicKey(roomId: String): String = "$PUBLIC_PREFIX$roomId"
        fun managedKey(roomId: String): String = "$MANAGED_PREFIX$roomId"
    }
}
