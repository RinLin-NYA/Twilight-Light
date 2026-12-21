/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.voice

import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.voice.AudioDeviceInfo
import moe.asahinahotaru.twilight.light.core.voice.PeerConnectionStatus
import moe.asahinahotaru.twilight.light.core.voice.VoiceMediaEngine
import moe.asahinahotaru.twilight.light.core.voice.VoicePeerSession
import moe.asahinahotaru.twilight.light.core.voice.VoicePublisherSession
import moe.asahinahotaru.twilight.light.core.voice.VoiceReceiverSession
import kotlin.math.pow
import kotlin.time.Clock

data class VoiceUiState(
    val roomId: String? = null,
    val platformSupported: Boolean = true,
    val available: Boolean = false,
    val capacity: Int = 8,
    val loginRequired: Boolean = true,
    val joined: Boolean = false,
    val busy: Boolean = false,
    val microphone: Boolean = false,
    val micBusy: Boolean = false,
    val outputVolume: Float = 1.0f,
    val outputMuted: Boolean = false,
    val joinedAtMs: Long? = null,
    val selfMemberId: String? = null,
    val members: List<VoiceMemberSnapshot> = emptyList(),
    val speakingMemberIds: Set<String> = emptySet(),
    val memberVolumes: Map<String, Float> = emptyMap(),
    val inputDevices: List<AudioDeviceInfo> = emptyList(),
    val outputDevices: List<AudioDeviceInfo> = emptyList(),
    val selectedInputDeviceId: String? = null,
    val selectedOutputDeviceId: String? = null,
    val usage: VoiceUsageInfo? = null,
    val recoveryNeeded: Boolean = false,
    val noticeCode: String? = null,
)

private data class ActiveMembership(
    val generation: Int,
    val server: ServerProfile,
    val httpClient: HttpClient,
    val roomId: String,
    val userId: String,
    val capabilityToken: String,
    val memberId: String,
    var authUntil: Long,
    var expiresAt: Long,
    val heartbeatEveryMs: Long,
    val sendTicketRequest: suspend (String) -> Boolean,
)

private data class ActivePublisher(
    val generation: Int,
    val operationId: String,
    val session: VoicePublisherSession,
    val watchJob: Job,
)

/**
 * Clean-room Nightcord Voice session controller managing ticket auth, REST lifecycle,
 * heartbeat, ICE refresh, SFU receiver reconciliation, publisher mic lifecycle, and speaking activity.
 */
class VoiceSessionController(
    private val scope: CoroutineScope,
    private val restClient: VoiceRestClient,
    private val mediaEngine: VoiceMediaEngine,
) {
    private val _state = MutableStateFlow(
        VoiceUiState(platformSupported = mediaEngine.isSupported),
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private val pendingTickets = mutableMapOf<String, CompletableDeferred<String>>()
    private val iceMutex = Mutex()
    private val reconcileMutex = Mutex()

    private var membership: ActiveMembership? = null
    private var sessionGeneration = 0
    private var micGeneration = 0
    private var appliedRevision = -1L

    private var cachedIce: VoiceIceConfig? = null
    private var lastOutputVolume = 1.0f

    private var activePublisher: ActivePublisher? = null
    private var activeReceiver: VoiceReceiverSession? = null
    private var receiverMidToMember: Map<String, String> = emptyMap()
    private var receiverSignature: String? = null
    private var receiverFailures = 0
    private var receiverWatchJob: Job? = null
    private var receiverRetryJob: Job? = null

    private var heartbeatJob: Job? = null
    private var iceRefreshJob: Job? = null
    private var activityJob: Job? = null
    private var discoverJob: Job? = null

    fun discover(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
    ) {
        discoverJob?.cancel()
        if (_state.value.roomId != roomId) {
            appliedRevision = -1L
            _state.update {
                it.copy(
                    roomId = roomId,
                    available = false,
                    members = if (it.joined) it.members else emptyList(),
                    noticeCode = null,
                )
            }
        }
        discoverJob = scope.launch {
            val config = try {
                restClient.fetchConfig(httpClient, server, roomId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                VoiceRoomConfig(enabled = false)
            }
            if (_state.value.roomId != roomId) return@launch
            _state.update {
                it.copy(
                    available = config.enabled && mediaEngine.isSupported,
                    capacity = config.capacity,
                    loginRequired = config.loginRequired,
                )
            }
        }
    }

    fun onTicketResult(requestId: String, ticket: String?, code: String?) {
        val deferred = pendingTickets.remove(requestId) ?: return
        if (!ticket.isNullOrBlank()) {
            deferred.complete(ticket)
        } else {
            deferred.completeExceptionally(VoiceApiException(code ?: "voice_unavailable"))
        }
    }

    fun onVoicePresenceSnapshot(snapshot: VoicePresenceSnapshot) {
        if (snapshot.revision < appliedRevision) return
        appliedRevision = snapshot.revision
        val active = membership
        if (active == null) {
            _state.update { it.copy(members = snapshot.members) }
            return
        }
        val stillMember = snapshot.members.any { it.memberId == active.memberId }
        if (!stillMember) {
            val departureCode = snapshot.departures.firstOrNull { it.memberId == active.memberId }?.code
            scope.launch {
                leave(noticeOverride = departureCode ?: "membership_expired")
            }
            return
        }
        _state.update { it.copy(members = snapshot.members) }
        scheduleReconcile()
    }

    fun onChatAuthRefreshed(userId: String) {
        val active = membership ?: return
        if (active.userId != userId) {
            scope.launch { leave() }
            return
        }
        scope.launch {
            try {
                val ticket = requestTicket(active.sendTicketRequest)
                if (membership !== active) return@launch
                val renewed = restClient.renew(
                    httpClient = active.httpClient,
                    server = active.server,
                    roomId = active.roomId,
                    capabilityToken = active.capabilityToken,
                    ticket = ticket,
                )
                if (membership !== active) return@launch
                active.authUntil = renewed.authUntil
                active.expiresAt = renewed.expiresAt
                _state.update { it.copy(usage = renewed.usage) }
                onVoicePresenceSnapshot(renewed.snapshot)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (membership === active) {
                    handleSessionError(e)
                }
            }
        }
    }

    fun join(
        httpClient: HttpClient,
        server: ServerProfile,
        roomId: String,
        userId: String,
        isAuthenticated: Boolean,
        sendTicketRequest: suspend (String) -> Boolean,
    ) {
        val current = _state.value
        if (current.busy || membership != null) return
        if (!mediaEngine.isSupported) {
            _state.update { it.copy(noticeCode = "voice_unsupported_platform") }
            return
        }
        if (current.loginRequired && !isAuthenticated) {
            _state.update { it.copy(noticeCode = "login_required") }
            return
        }
        if (userId.isBlank()) {
            _state.update { it.copy(noticeCode = "chat_unavailable") }
            return
        }

        val generation = ++sessionGeneration
        val capabilityToken = VoiceProtocol.generateCapabilityToken()
        val clientId = VoiceProtocol.generateIdentifier("tlc_")
        val joinRequestId = VoiceProtocol.generateIdentifier("tlj_")
        TwilightLogBuffer.info("Voice", "Joining voice room '$roomId' (gen=$generation)")

        _state.update { it.copy(busy = true, noticeCode = null) }

        scope.launch {
            try {
                val ticket = requestTicket(sendTicketRequest)
                if (generation != sessionGeneration) return@launch

                var joinResp: VoiceJoinResponse? = null
                for (attempt in 0 until 2) {
                    try {
                        joinResp = restClient.join(
                            httpClient = httpClient,
                            server = server,
                            roomId = roomId,
                            capabilityToken = capabilityToken,
                            ticket = ticket,
                            clientId = clientId,
                            joinRequestId = joinRequestId,
                        )
                        break
                    } catch (e: VoiceApiException) {
                        throw e
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (attempt == 1) throw e
                    }
                }
                val joined = joinResp ?: throw VoiceApiException("voice_unavailable")
                if (generation != sessionGeneration) {
                    try { restClient.leave(httpClient, server, roomId, capabilityToken) } catch (_: Exception) {}
                    return@launch
                }

                val active = ActiveMembership(
                    generation = generation,
                    server = server,
                    httpClient = httpClient,
                    roomId = roomId,
                    userId = userId,
                    capabilityToken = capabilityToken,
                    memberId = joined.memberId,
                    authUntil = joined.authUntil,
                    expiresAt = joined.expiresAt,
                    heartbeatEveryMs = joined.heartbeatEveryMs.coerceAtLeast(5_000L),
                    sendTicketRequest = sendTicketRequest,
                )
                membership = active
                appliedRevision = -1L
                receiverSignature = ""
                receiverFailures = 0
                cachedIce = null

                val inputs = mediaEngine.listInputDevices()
                val outputs = mediaEngine.listOutputDevices()

                _state.update {
                    it.copy(
                        roomId = roomId,
                        joined = true,
                        busy = false,
                        microphone = false,
                        micBusy = false,
                        joinedAtMs = Clock.System.now().toEpochMilliseconds(),
                        selfMemberId = joined.memberId,
                        usage = joined.usage,
                        inputDevices = inputs,
                        outputDevices = outputs,
                        recoveryNeeded = false,
                        noticeCode = null,
                    )
                }

                onVoicePresenceSnapshot(joined.snapshot)
                startSessionLoops(active)
                TwilightLogBuffer.info("Voice", "Joined voice room '$roomId' (memberId=${joined.memberId}, members=${joined.snapshot.members.size})")
                // Warm ICE config in background so mic toggle / receiver setup is snappy.
                launch {
                    try { fetchOrReuseIce(active) } catch (_: Exception) {}
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TwilightLogBuffer.error("Voice", "Failed to join voice room '$roomId': ${e.message}", e)
                try { restClient.leave(httpClient, server, roomId, capabilityToken) } catch (_: Exception) {}
                if (generation == sessionGeneration) {
                    _state.update { it.copy(busy = false) }
                    handleSessionError(e)
                }
            }
        }
    }

    fun toggleMicrophone() {
        val active = membership ?: return
        val current = _state.value
        if (current.microphone || current.micBusy) {
            muteMicrophone()
            return
        }
        val myMicGen = ++micGeneration
        _state.update { it.copy(micBusy = true, noticeCode = null) }

        scope.launch {
            try {
                val granted = mediaEngine.ensureMicrophonePermission()
                if (!granted) {
                    if (myMicGen == micGeneration) {
                        _state.update { it.copy(micBusy = false, microphone = false, noticeCode = "mic_permission_denied") }
                    }
                    return@launch
                }
                if (myMicGen != micGeneration || membership !== active) return@launch

                startPublishingFlow(active, myMicGen, fullGather = false)
                if (myMicGen == micGeneration && membership === active) {
                    val inputs = mediaEngine.listInputDevices()
                    _state.update {
                        it.copy(
                            microphone = true,
                            micBusy = false,
                            inputDevices = inputs.ifEmpty { it.inputDevices },
                            noticeCode = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (myMicGen == micGeneration && membership === active) {
                    TwilightLogBuffer.error("Voice", "Microphone publish failed: ${e.message}", e)
                    releasePublisherInternal(notifyServer = true)
                    _state.update { it.copy(microphone = false, micBusy = false) }
                    handleSessionError(e)
                }
            }
        }
    }

    fun muteMicrophone() {
        ++micGeneration
        releasePublisherInternal(notifyServer = true)
        _state.update {
            it.copy(
                microphone = false,
                micBusy = false,
                speakingMemberIds = it.speakingMemberIds - (membership?.memberId ?: ""),
            )
        }
    }

    fun setOutputVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 2f)
        val muted = clamped <= 0.001f
        if (!muted) lastOutputVolume = clamped
        _state.update { it.copy(outputVolume = clamped, outputMuted = muted) }
        activeReceiver?.setMasterOutputVolume(clamped, muted)
    }

    fun toggleOutputMute() {
        val current = _state.value
        val nextMuted = !current.outputMuted
        val nextVolume = if (!nextMuted && current.outputVolume <= 0.001f) lastOutputVolume else current.outputVolume
        _state.update { it.copy(outputMuted = nextMuted, outputVolume = nextVolume) }
        activeReceiver?.setMasterOutputVolume(nextVolume, nextMuted)
    }

    fun setMemberVolume(memberId: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 1.5f)
        _state.update { it.copy(memberVolumes = it.memberVolumes + (memberId to clamped)) }
        activeReceiver?.setMemberVolume(memberId, clamped)
    }

    fun selectInputDevice(deviceId: String?) {
        mediaEngine.selectInputDevice(deviceId)
        _state.update { it.copy(selectedInputDeviceId = deviceId) }
        if (_state.value.microphone && membership != null) {
            muteMicrophone()
            toggleMicrophone()
        }
    }

    fun selectOutputDevice(deviceId: String?) {
        mediaEngine.selectOutputDevice(deviceId)
        _state.update { it.copy(selectedOutputDeviceId = deviceId) }
    }

    fun refreshAudioDevices() {
        _state.update {
            it.copy(
                inputDevices = mediaEngine.listInputDevices(),
                outputDevices = mediaEngine.listOutputDevices(),
            )
        }
    }

    fun recoverReceiver() {
        if (membership == null) return
        receiverFailures = 0
        receiverSignature = null
        _state.update { it.copy(recoveryNeeded = false, noticeCode = null) }
        scheduleReconcile()
    }

    fun dismissNotice() {
        _state.update { it.copy(noticeCode = null) }
    }

    suspend fun leave(noticeOverride: String? = null) {
        val previous = membership
        if (previous != null) {
            TwilightLogBuffer.info("Voice", "Leaving voice room '${previous.roomId}' (notice=$noticeOverride)")
        }
        membership = null
        ++sessionGeneration
        ++micGeneration

        heartbeatJob?.cancel()
        heartbeatJob = null
        iceRefreshJob?.cancel()
        iceRefreshJob = null
        activityJob?.cancel()
        activityJob = null
        receiverRetryJob?.cancel()
        receiverRetryJob = null
        receiverWatchJob?.cancel()
        receiverWatchJob = null

        for (deferred in pendingTickets.values) {
            deferred.cancel()
        }
        pendingTickets.clear()

        releasePublisherInternal(notifyServer = false)
        closeReceiverInternal()
        cachedIce = null
        receiverSignature = null
        receiverFailures = 0

        _state.update {
            it.copy(
                joined = false,
                busy = false,
                microphone = false,
                micBusy = false,
                joinedAtMs = null,
                selfMemberId = null,
                speakingMemberIds = emptySet(),
                usage = null,
                recoveryNeeded = false,
                noticeCode = noticeOverride ?: it.noticeCode,
            )
        }

        if (previous != null) {
            try {
                restClient.leave(
                    httpClient = previous.httpClient,
                    server = previous.server,
                    roomId = previous.roomId,
                    capabilityToken = previous.capabilityToken,
                )
            } catch (_: Exception) {
                // Server-side membership timeout handles abandoned sessions.
            }
        }
    }

    fun leaveAsync() {
        scope.launch { leave() }
    }

    fun close() {
        discoverJob?.cancel()
        leaveAsync()
        mediaEngine.dispose()
    }

    // -------------------------------------------------------------------------
    // Internal Session Loops & SFU Reconciliation
    // -------------------------------------------------------------------------

    private fun startSessionLoops(active: ActiveMembership) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && membership === active) {
                delay(active.heartbeatEveryMs)
                if (membership !== active) break
                try {
                    val resp = restClient.heartbeat(
                        httpClient = active.httpClient,
                        server = active.server,
                        roomId = active.roomId,
                        capabilityToken = active.capabilityToken,
                    )
                    if (membership !== active) break
                    active.authUntil = resp.authUntil
                    active.expiresAt = resp.expiresAt
                    _state.update {
                        it.copy(
                            usage = resp.usage,
                            noticeCode = if (it.noticeCode == "network_recovering") null else it.noticeCode,
                        )
                    }
                    onVoicePresenceSnapshot(resp.snapshot)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (membership !== active) break
                    val code = (e as? VoiceApiException)?.code
                    val now = Clock.System.now().toEpochMilliseconds()
                    val expired = active.expiresAt > 0L && now >= minOf(
                        if (active.authUntil > 0L) active.authUntil else Long.MAX_VALUE,
                        active.expiresAt,
                    )
                    if (code in FATAL_VOICE_CODES || expired) {
                        leave(noticeOverride = code ?: "membership_expired")
                        break
                    } else {
                        _state.update { it.copy(noticeCode = "network_recovering") }
                    }
                }
            }
        }

        iceRefreshJob?.cancel()
        iceRefreshJob = scope.launch {
            while (isActive && membership === active) {
                delay(ICE_REFRESH_INTERVAL_MS)
                if (membership !== active) break
                try {
                    fetchOrReuseIce(active, forceRefresh = true)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (membership === active) handleSessionError(e)
                }
            }
        }

        activityJob?.cancel()
        activityJob = scope.launch {
            while (isActive && membership === active) {
                delay(750L)
                if (membership !== active) break
                sampleSpeakingActivity(active)
            }
        }
    }

    private suspend fun sampleSpeakingActivity(active: ActiveMembership) {
        val speaking = linkedSetOf<String>()
        val pub = activePublisher
        if (pub != null && _state.value.microphone && pub.session.connectionState.value == PeerConnectionStatus.CONNECTED) {
            val stats = runCatching { pub.session.getAudioStats(outbound = true) }.getOrNull()
            if (stats != null && stats.localAudioLevel > SPEAKING_AUDIO_THRESHOLD) {
                speaking.add(active.memberId)
            }
        }
        val recv = activeReceiver
        if (recv != null && recv.connectionState.value == PeerConnectionStatus.CONNECTED) {
            val stats = runCatching { recv.getAudioStats(outbound = false) }.getOrNull()
            if (stats != null) {
                val micEnabledByMember = _state.value.members.associate { it.memberId to it.microphone }
                for ((mid, level) in stats.inboundAudioLevelsByMid) {
                    val memberId = receiverMidToMember[mid] ?: continue
                    if (level > SPEAKING_AUDIO_THRESHOLD && micEnabledByMember[memberId] != false) {
                        speaking.add(memberId)
                    }
                }
            }
        }
        if (membership === active && _state.value.speakingMemberIds != speaking) {
            _state.update { it.copy(speakingMemberIds = speaking) }
        }
    }

    private suspend fun startPublishingFlow(
        active: ActiveMembership,
        myMicGen: Int,
        fullGather: Boolean,
    ) {
        fun stillCurrent(): Boolean = myMicGen == micGeneration && membership === active

        val ice = fetchOrReuseIce(active)
        if (!stillCurrent()) throw VoiceApiException("connection_closed")

        val publisherSession = mediaEngine.createPublisher(
            iceServers = ice.iceServers,
            inputDeviceId = _state.value.selectedInputDeviceId,
            fullGather = fullGather,
        )
        if (!stillCurrent()) {
            publisherSession.close()
            throw VoiceApiException("connection_closed")
        }

        val offer = publisherSession.gatheredOffer.description
        if (!VoiceProtocol.validatePublishOfferSdp(offer.sdp)) {
            publisherSession.close()
            throw VoiceApiException("audio_only")
        }

        var operationId = VoiceProtocol.generateIdentifier("tlp_")
        val startResp = try {
            allocateWithRetry(stillCurrent = ::stillCurrent) {
                val currentOpId = VoiceProtocol.generateIdentifier("tlp_")
                operationId = currentOpId
                restClient.startPublisher(
                    httpClient = active.httpClient,
                    server = active.server,
                    roomId = active.roomId,
                    capabilityToken = active.capabilityToken,
                    offer = offer,
                    mid = publisherSession.mid,
                    mutationId = currentOpId,
                )
            }
        } catch (t: Throwable) {
            publisherSession.close()
            throw t
        }

        if (!stillCurrent()) {
            publisherSession.close()
            stopPublisherBestEffort(active, startResp.operationId)
            throw VoiceApiException("connection_closed")
        }

        val patchedAnswer = startResp.sessionDescription.copy(
            sdp = VoiceProtocol.ensureOpusDtx(startResp.sessionDescription.sdp),
        )
        try {
            publisherSession.setRemoteAnswer(patchedAnswer)
            waitUntilConnected(publisherSession, stillCurrent = ::stillCurrent)
            waitForMediaFlow(publisherSession, outbound = true, stillCurrent = ::stillCurrent)
        } catch (e: VoiceApiException) {
            publisherSession.close()
            stopPublisherBestEffort(active, startResp.operationId)
            if (publisherSession.gatheredOffer.gatheredEarly && !fullGather && e.code in CONNECTION_FAILURE_CODES && stillCurrent()) {
                startPublishingFlow(active, myMicGen, fullGather = true)
                return
            }
            throw e
        } catch (t: Throwable) {
            publisherSession.close()
            stopPublisherBestEffort(active, startResp.operationId)
            throw t
        }

        if (!stillCurrent()) {
            publisherSession.close()
            stopPublisherBestEffort(active, startResp.operationId)
            throw VoiceApiException("connection_closed")
        }

        val readyResp = restClient.readyPublisher(
            httpClient = active.httpClient,
            server = active.server,
            roomId = active.roomId,
            capabilityToken = active.capabilityToken,
            operationId = startResp.operationId,
            generation = startResp.generation,
            mutationId = VoiceProtocol.generateIdentifier("tlr_"),
        )
        if (!stillCurrent()) {
            publisherSession.close()
            stopPublisherBestEffort(active, startResp.operationId)
            throw VoiceApiException("connection_closed")
        }

        val watchJob = scope.launch {
            publisherSession.connectionState.collect { st ->
                if (activePublisher?.session === publisherSession &&
                    (st == PeerConnectionStatus.FAILED || st == PeerConnectionStatus.DISCONNECTED)
                ) {
                    muteMicrophone()
                    _state.update { it.copy(noticeCode = "mic_disconnected") }
                }
            }
        }
        activePublisher = ActivePublisher(
            generation = startResp.generation,
            operationId = startResp.operationId,
            session = publisherSession,
            watchJob = watchJob,
        )
        readyResp.snapshot?.let(::onVoicePresenceSnapshot)
    }

    private fun scheduleReconcile() {
        val active = membership ?: return
        scope.launch {
            reconcileMutex.withLock {
                while (membership === active) {
                    val peers = _state.value.members.filter {
                        it.memberId != active.memberId && it.publishing
                    }
                    val signature = peers
                        .map { "${it.memberId}:${it.publicationVersion.orEmpty()}" }
                        .sorted()
                        .joinToString(",")
                    if (signature == receiverSignature) break

                    closeReceiverInternal()
                    try {
                        val ice = fetchOrReuseIce(active)
                        if (membership !== active) break
                        receivePeers(active, peers, ice, fullGather = false)
                        if (membership !== active) break
                        receiverSignature = signature
                        receiverFailures = 0
                        _state.update { it.copy(recoveryNeeded = false) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (membership === active) {
                            TwilightLogBuffer.warn("Voice", "Receiver reconcile failed for '${active.roomId}': ${e.message}")
                            handleSessionError(e)
                            scheduleReceiverRetry(active)
                        }
                        break
                    }
                }
            }
        }
    }

    private suspend fun receivePeers(
        active: ActiveMembership,
        peers: List<VoiceMemberSnapshot>,
        ice: VoiceIceConfig,
        fullGather: Boolean,
    ) {
        fun stillCurrent(): Boolean = membership === active
        val subResp = allocateWithRetry(stillCurrent = ::stillCurrent) {
            restClient.updateSubscriptions(
                httpClient = active.httpClient,
                server = active.server,
                roomId = active.roomId,
                capabilityToken = active.capabilityToken,
                memberIds = peers.map { it.memberId },
                mutationId = VoiceProtocol.generateIdentifier("tls_"),
            )
        }
        if (!stillCurrent() || subResp.empty) return

        val remoteOffer = subResp.sessionDescription ?: throw VoiceApiException("upstream_unavailable")
        val midMap = subResp.tracks.associate { it.mid to it.memberId }
        val iceServers = subResp.iceServers.ifEmpty { ice.iceServers }

        val receiver = mediaEngine.createReceiver(
            iceServers = iceServers,
            remoteOffer = remoteOffer,
            midToMemberId = midMap,
            masterVolume = _state.value.outputVolume,
            masterMuted = _state.value.outputMuted,
            memberVolumes = _state.value.memberVolumes,
            fullGather = fullGather,
        )
        if (!stillCurrent()) {
            receiver.close()
            return
        }
        activeReceiver = receiver
        receiverMidToMember = midMap

        try {
            restClient.renegotiate(
                httpClient = active.httpClient,
                server = active.server,
                roomId = active.roomId,
                capabilityToken = active.capabilityToken,
                operationId = subResp.operationId,
                generation = subResp.generation,
                answer = receiver.gatheredAnswer.description,
                mutationId = VoiceProtocol.generateIdentifier("tln_"),
            )
            waitUntilConnected(receiver, stillCurrent = { stillCurrent() && activeReceiver === receiver })
            waitForMediaFlow(receiver, outbound = false, stillCurrent = { stillCurrent() && activeReceiver === receiver })
        } catch (e: VoiceApiException) {
            closeReceiverInternal()
            if (receiver.gatheredAnswer.gatheredEarly && !fullGather && e.code in CONNECTION_FAILURE_CODES && stillCurrent()) {
                receivePeers(active, peers, ice, fullGather = true)
                return
            }
            throw e
        } catch (t: Throwable) {
            closeReceiverInternal()
            throw t
        }

        receiverWatchJob?.cancel()
        receiverWatchJob = scope.launch {
            receiver.connectionState.collect { st ->
                if (activeReceiver === receiver && membership === active &&
                    (st == PeerConnectionStatus.FAILED || st == PeerConnectionStatus.DISCONNECTED)
                ) {
                    scheduleReceiverRetry(active)
                }
            }
        }
    }

    private fun scheduleReceiverRetry(active: ActiveMembership) {
        receiverRetryJob?.cancel()
        if (membership !== active) return
        receiverSignature = null
        if (++receiverFailures > 3) {
            _state.update { it.copy(recoveryNeeded = true, noticeCode = "receiver_recovery_needed") }
            return
        }
        val delayMs = (1000.0 * 2.0.pow((receiverFailures - 1).toDouble())).toLong()
        receiverRetryJob = scope.launch {
            delay(delayMs)
            if (membership === active) scheduleReconcile()
        }
    }

    private fun releasePublisherInternal(notifyServer: Boolean) {
        val current = activePublisher ?: return
        activePublisher = null
        current.watchJob.cancel()
        current.session.close()
        val active = membership
        if (notifyServer && active != null) {
            scope.launch {
                stopPublisherBestEffort(active, current.operationId)
            }
        }
    }

    private suspend fun stopPublisherBestEffort(active: ActiveMembership, operationId: String) {
        val mutationId = VoiceProtocol.generateIdentifier("tlx_")
        for (attempt in 0 until 3) {
            try {
                restClient.stopPublisher(
                    httpClient = active.httpClient,
                    server = active.server,
                    roomId = active.roomId,
                    capabilityToken = active.capabilityToken,
                    operationId = operationId,
                    mutationId = mutationId,
                )
                return
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (attempt < 2) delay(600L * (attempt + 1))
            }
        }
    }

    private fun closeReceiverInternal() {
        receiverWatchJob?.cancel()
        receiverWatchJob = null
        activeReceiver?.close()
        activeReceiver = null
        receiverMidToMember = emptyMap()
    }

    private suspend fun fetchOrReuseIce(
        active: ActiveMembership,
        forceRefresh: Boolean = false,
    ): VoiceIceConfig = iceMutex.withLock {
        val now = Clock.System.now().toEpochMilliseconds()
        val existing = cachedIce
        if (!forceRefresh && existing != null && existing.iceExpiresAt > now + ICE_BUFFER_MS) {
            return existing
        }
        val fetched = restClient.fetchIce(
            httpClient = active.httpClient,
            server = active.server,
            roomId = active.roomId,
            capabilityToken = active.capabilityToken,
        )
        if (membership === active) {
            cachedIce = fetched
            activePublisher?.session?.updateIceServers(fetched.iceServers)
            activeReceiver?.updateIceServers(fetched.iceServers)
        }
        fetched
    }

    private suspend fun requestTicket(sendTicketRequest: suspend (String) -> Boolean): String {
        val requestId = VoiceProtocol.generateIdentifier("vt_")
        val deferred = CompletableDeferred<String>()
        pendingTickets[requestId] = deferred
        val sent = try {
            sendTicketRequest(requestId)
        } catch (_: Exception) {
            false
        }
        if (!sent) {
            pendingTickets.remove(requestId)
            throw VoiceApiException("chat_unavailable")
        }
        return try {
            withTimeout(TICKET_TIMEOUT_MS) { deferred.await() }
        } catch (e: VoiceApiException) {
            pendingTickets.remove(requestId)
            throw e
        } catch (e: CancellationException) {
            pendingTickets.remove(requestId)
            throw e
        } catch (_: Exception) {
            pendingTickets.remove(requestId)
            throw VoiceApiException("ticket_timeout")
        }
    }

    private suspend fun <T> allocateWithRetry(
        stillCurrent: () -> Boolean,
        block: suspend () -> T,
    ): T {
        var retry = 0
        while (stillCurrent()) {
            try {
                return block()
            } catch (e: VoiceApiException) {
                val retryable = e.code in RETRYABLE_ALLOCATION_CODES
                if (!retryable || retry >= 5 || !stillCurrent()) throw e
                delay(400L * (retry + 1))
                retry++
            }
        }
        throw VoiceApiException("connection_closed")
    }

    private suspend fun waitUntilConnected(
        session: VoicePeerSession,
        stillCurrent: () -> Boolean,
    ) {
        if (session.connectionState.value == PeerConnectionStatus.CONNECTED) return
        try {
            val terminal = withTimeout(CONNECT_TIMEOUT_MS) {
                session.connectionState.first { state ->
                    !stillCurrent() ||
                        state == PeerConnectionStatus.CONNECTED ||
                        state == PeerConnectionStatus.FAILED ||
                        state == PeerConnectionStatus.CLOSED
                }
            }
            if (!stillCurrent()) throw VoiceApiException("connection_closed")
            if (terminal != PeerConnectionStatus.CONNECTED) {
                throw VoiceApiException("connection_failed")
            }
        } catch (e: VoiceApiException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw VoiceApiException("connection_timeout")
        }
    }

    private suspend fun waitForMediaFlow(
        session: VoicePeerSession,
        outbound: Boolean,
        stillCurrent: () -> Boolean,
    ) {
        val deadline = Clock.System.now().toEpochMilliseconds() + MEDIA_FLOW_TIMEOUT_MS
        while (stillCurrent()) {
            val stats = runCatching { session.getAudioStats(outbound = outbound) }.getOrNull()
            if (!stillCurrent()) throw VoiceApiException("connection_closed")
            if (stats != null && stats.packetsCount > 0L) return
            val st = session.connectionState.value
            if (st == PeerConnectionStatus.FAILED || st == PeerConnectionStatus.CLOSED) {
                throw VoiceApiException("media_timeout")
            }
            if (Clock.System.now().toEpochMilliseconds() >= deadline) {
                throw VoiceApiException("media_timeout")
            }
            delay(150L)
        }
        throw VoiceApiException("connection_closed")
    }

    private fun handleSessionError(error: Throwable) {
        val code = (error as? VoiceApiException)?.code ?: "voice_unavailable"
        if (membership != null && code in QUOTA_FATAL_CODES) {
            scope.launch { leave(noticeOverride = code) }
            return
        }
        _state.update { it.copy(noticeCode = code) }
    }

    companion object {
        private const val TICKET_TIMEOUT_MS = 10_000L
        private const val CONNECT_TIMEOUT_MS = 10_000L
        private const val MEDIA_FLOW_TIMEOUT_MS = 4_000L
        private const val ICE_BUFFER_MS = 600_000L
        private const val ICE_REFRESH_INTERVAL_MS = 3_000_000L
        private const val SPEAKING_AUDIO_THRESHOLD = 0.02

        private val RETRYABLE_ALLOCATION_CODES = setOf("cleanup_pending", "operation_busy", "rate_limited")
        private val CONNECTION_FAILURE_CODES = setOf("connection_timeout", "connection_failed", "media_timeout")
        private val QUOTA_FATAL_CODES = setOf(
            "voice_monthly_limit",
            "voice_daily_limit",
            "voice_quota_expired",
            "voice_quota_unavailable",
        )
        private val FATAL_VOICE_CODES = QUOTA_FATAL_CODES + setOf(
            "membership_expired",
            "voice_disabled",
            "invalid_token",
            "login_required",
        )
    }
}
