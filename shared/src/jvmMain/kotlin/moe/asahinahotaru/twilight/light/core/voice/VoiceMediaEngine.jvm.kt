/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.voice

import dev.onvoid.webrtc.CreateSessionDescriptionObserver
import dev.onvoid.webrtc.PeerConnectionFactory
import dev.onvoid.webrtc.PeerConnectionObserver
import dev.onvoid.webrtc.RTCAnswerOptions
import dev.onvoid.webrtc.RTCConfiguration
import dev.onvoid.webrtc.RTCIceCandidate
import dev.onvoid.webrtc.RTCIceGatheringState
import dev.onvoid.webrtc.RTCIceServer
import dev.onvoid.webrtc.RTCOfferOptions
import dev.onvoid.webrtc.RTCPeerConnection
import dev.onvoid.webrtc.RTCPeerConnectionState
import dev.onvoid.webrtc.RTCRtpTransceiver
import dev.onvoid.webrtc.RTCRtpTransceiverDirection
import dev.onvoid.webrtc.RTCRtpTransceiverInit
import dev.onvoid.webrtc.RTCSdpType
import dev.onvoid.webrtc.RTCSessionDescription
import dev.onvoid.webrtc.RTCStatsType
import dev.onvoid.webrtc.SetSessionDescriptionObserver
import dev.onvoid.webrtc.media.MediaDevices
import dev.onvoid.webrtc.media.MediaType
import dev.onvoid.webrtc.media.audio.AudioDevice
import dev.onvoid.webrtc.media.audio.AudioDeviceModule
import dev.onvoid.webrtc.media.audio.AudioOptions
import dev.onvoid.webrtc.media.audio.AudioTrack
import dev.onvoid.webrtc.media.audio.AudioTrackSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceApiException
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceIceServer
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceProtocol
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceSessionDescription
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Clock

private class JvmVoiceMediaEngine : VoiceMediaEngine {
    override val isSupported: Boolean = true

    private val lock = Any()
    private var audioDeviceModule: AudioDeviceModule? = null
    private var factory: PeerConnectionFactory? = null
    private var selectedInputDeviceId: String? = null
    private var selectedOutputDeviceId: String? = null

    private fun ensureFactory(): PeerConnectionFactory = synchronized(lock) {
        factory?.let { return it }
        try {
            val adm = AudioDeviceModule()
            applySavedAudioDevicesLocked(adm)
            val created = PeerConnectionFactory(adm)
            audioDeviceModule = adm
            factory = created
            created
        } catch (t: Throwable) {
            throw VoiceApiException(
                code = "audio_device_unavailable",
                message = t.message ?: "Failed to initialize desktop WebRTC audio engine",
            )
        }
    }

    private fun applySavedAudioDevicesLocked(adm: AudioDeviceModule) {
        selectedInputDeviceId?.let { id ->
            ignoreErrors {
                val match = MediaDevices.getAudioCaptureDevices().firstOrNull { it.descriptor == id }
                if (match != null) adm.setRecordingDevice(match)
            }
        }
        selectedOutputDeviceId?.let { id ->
            ignoreErrors {
                val match = MediaDevices.getAudioRenderDevices().firstOrNull { it.descriptor == id }
                if (match != null) adm.setPlayoutDevice(match)
            }
        }
    }

    override fun listInputDevices(): List<AudioDeviceInfo> = runCatching {
        MediaDevices.getAudioCaptureDevices().map { dev: AudioDevice ->
            AudioDeviceInfo(id = dev.descriptor, label = dev.name.ifBlank { dev.descriptor })
        }
    }.getOrDefault(emptyList())

    override fun listOutputDevices(): List<AudioDeviceInfo> = runCatching {
        MediaDevices.getAudioRenderDevices().map { dev: AudioDevice ->
            AudioDeviceInfo(id = dev.descriptor, label = dev.name.ifBlank { dev.descriptor })
        }
    }.getOrDefault(emptyList())

    override fun selectInputDevice(deviceId: String?): Boolean = synchronized(lock) {
        selectedInputDeviceId = deviceId
        val adm = audioDeviceModule ?: return true
        runCatching {
            val target = if (deviceId == null) {
                MediaDevices.getDefaultAudioCaptureDevice()
            } else {
                MediaDevices.getAudioCaptureDevices().firstOrNull { it.descriptor == deviceId }
            }
            if (target != null) {
                adm.setRecordingDevice(target)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    override fun selectOutputDevice(deviceId: String?): Boolean = synchronized(lock) {
        selectedOutputDeviceId = deviceId
        val adm = audioDeviceModule ?: return true
        runCatching {
            val target = if (deviceId == null) {
                MediaDevices.getDefaultAudioRenderDevice()
            } else {
                MediaDevices.getAudioRenderDevices().firstOrNull { it.descriptor == deviceId }
            }
            if (target != null) {
                adm.setPlayoutDevice(target)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    override suspend fun createPublisher(
        iceServers: List<VoiceIceServer>,
        inputDeviceId: String?,
        fullGather: Boolean,
        maxBitrateBps: Int,
    ): VoicePublisherSession = withContext(Dispatchers.IO) {
        if (inputDeviceId != null) {
            selectInputDevice(inputDeviceId)
        }
        val pcFactory = ensureFactory()
        val stateFlow = MutableStateFlow(PeerConnectionStatus.NEW)
        val gatherStateFlow = MutableStateFlow(RTCIceGatheringState.NEW)
        val lastCandidateAtMs = MutableStateFlow(0L)

        val observer = object : PeerConnectionObserver {
            override fun onIceCandidate(candidate: RTCIceCandidate) {
                lastCandidateAtMs.value = Clock.System.now().toEpochMilliseconds()
            }

            override fun onIceGatheringChange(state: RTCIceGatheringState) {
                gatherStateFlow.value = state
            }

            override fun onConnectionChange(state: RTCPeerConnectionState) {
                stateFlow.value = state.toStatus()
            }
        }

        val pc = pcFactory.createPeerConnection(buildRtcConfiguration(iceServers), observer)
        var audioSource: AudioTrackSource? = null
        var audioTrack: AudioTrack? = null
        var transceiver: RTCRtpTransceiver? = null
        try {
            val audioOptions = AudioOptions().apply {
                echoCancellation = true
                noiseSuppression = true
                autoGainControl = true
                highpassFilter = true
            }
            audioSource = pcFactory.createAudioSource(audioOptions)
            audioTrack = pcFactory.createAudioTrack("twilight-mic", audioSource)

            val init = RTCRtpTransceiverInit().apply {
                direction = RTCRtpTransceiverDirection.SEND_ONLY
            }
            transceiver = pc.addTransceiver(audioTrack, init)

            ignoreErrors {
                val opusCodecs = pcFactory.getRtpSenderCapabilities(MediaType.AUDIO)
                    ?.codecs
                    ?.filter { it.mimeType.equals("audio/opus", ignoreCase = true) }
                if (!opusCodecs.isNullOrEmpty()) {
                    transceiver.setCodecPreferences(opusCodecs)
                }
            }
            ignoreErrors {
                val sender = transceiver.sender
                val params = sender.parameters
                params.encodings?.firstOrNull()?.maxBitrate = maxBitrateBps
                sender.parameters = params
            }

            val offer = pc.createOfferAsync()
            pc.setLocalDescriptionAsync(offer)

            val gathered = waitForIceGathering(
                pc = pc,
                gatherState = gatherStateFlow,
                lastCandidateAtMs = lastCandidateAtMs,
                fullGather = fullGather,
            )
            val resolvedMid = transceiver.mid?.takeIf(String::isNotBlank)
                ?: VoiceProtocol.extractFirstAudioMid(gathered.description.sdp)
                ?: "0"

            JvmVoicePublisherSession(
                pc = pc,
                audioSource = audioSource,
                audioTrack = audioTrack,
                transceiver = transceiver,
                mid = resolvedMid,
                gatheredOffer = gathered,
                _connectionState = stateFlow,
            )
        } catch (t: Throwable) {
            ignoreErrors { audioTrack?.setEnabled(false) }
            ignoreErrors { audioTrack?.dispose() }
            ignoreErrors { audioSource?.dispose() }
            ignoreErrors { transceiver?.dispose() }
            ignoreErrors { pc.close() }
            throw t
        }
    }

    override suspend fun createReceiver(
        iceServers: List<VoiceIceServer>,
        remoteOffer: VoiceSessionDescription,
        midToMemberId: Map<String, String>,
        masterVolume: Float,
        masterMuted: Boolean,
        memberVolumes: Map<String, Float>,
        fullGather: Boolean,
    ): VoiceReceiverSession = withContext(Dispatchers.IO) {
        val pcFactory = ensureFactory()
        val stateFlow = MutableStateFlow(PeerConnectionStatus.NEW)
        val gatherStateFlow = MutableStateFlow(RTCIceGatheringState.NEW)
        val lastCandidateAtMs = MutableStateFlow(0L)
        val memberTracks = ConcurrentHashMap<String, AudioTrack>()
        val volumesByMember = ConcurrentHashMap<String, Float>().apply { putAll(memberVolumes) }
        var currentMasterVolume = masterVolume.coerceIn(0f, 2f)
        var currentMasterMuted = masterMuted

        fun applyTrackVolume(memberId: String, track: AudioTrack) {
            val memberVol = (volumesByMember[memberId] ?: 1f).coerceIn(0f, 1.5f)
            val effective = if (currentMasterMuted) 0.0 else (memberVol * currentMasterVolume).toDouble().coerceIn(0.0, 2.0)
            ignoreErrors { track.setVolume(effective) }
        }

        val observer = object : PeerConnectionObserver {
            override fun onIceCandidate(candidate: RTCIceCandidate) {
                lastCandidateAtMs.value = Clock.System.now().toEpochMilliseconds()
            }

            override fun onIceGatheringChange(state: RTCIceGatheringState) {
                gatherStateFlow.value = state
            }

            override fun onConnectionChange(state: RTCPeerConnectionState) {
                stateFlow.value = state.toStatus()
            }

            override fun onTrack(transceiver: RTCRtpTransceiver) {
                val mid = transceiver.mid ?: return
                val memberId = midToMemberId[mid] ?: return
                val track = transceiver.receiver?.track as? AudioTrack ?: return
                memberTracks[memberId] = track
                applyTrackVolume(memberId, track)
            }
        }

        val pc = pcFactory.createPeerConnection(buildRtcConfiguration(iceServers), observer)
        try {
            ignoreErrors { pc.setAudioPlayout(!currentMasterMuted) }
            pc.setRemoteDescriptionAsync(remoteOffer.toNative())
            val answer = pc.createAnswerAsync()
            pc.setLocalDescriptionAsync(answer)

            val gathered = waitForIceGathering(
                pc = pc,
                gatherState = gatherStateFlow,
                lastCandidateAtMs = lastCandidateAtMs,
                fullGather = fullGather,
            )

            JvmVoiceReceiverSession(
                pc = pc,
                gatheredAnswer = gathered,
                memberTracks = memberTracks,
                volumesByMember = volumesByMember,
                initialMasterVolume = currentMasterVolume,
                initialMasterMuted = currentMasterMuted,
                _connectionState = stateFlow,
            )
        } catch (t: Throwable) {
            ignoreErrors { pc.close() }
            throw t
        }
    }

    override fun dispose() = synchronized(lock) {
        ignoreErrors { factory?.dispose() }
        factory = null
        ignoreErrors { audioDeviceModule?.dispose() }
        audioDeviceModule = null
    }
}

private class JvmVoicePublisherSession(
    private val pc: RTCPeerConnection,
    private val audioSource: AudioTrackSource,
    private val audioTrack: AudioTrack,
    private val transceiver: RTCRtpTransceiver,
    override val mid: String,
    override val gatheredOffer: GatheredDescription,
    private val _connectionState: MutableStateFlow<PeerConnectionStatus>,
) : VoicePublisherSession {
    private val closed = AtomicBoolean(false)
    override val connectionState: StateFlow<PeerConnectionStatus> = _connectionState.asStateFlow()

    override suspend fun setRemoteAnswer(answer: VoiceSessionDescription) = withContext(Dispatchers.IO) {
        if (closed.get()) throw VoiceApiException("connection_closed")
        pc.setRemoteDescriptionAsync(answer.toNative())
    }

    override fun setMicrophoneEnabled(enabled: Boolean) {
        if (closed.get()) return
        ignoreErrors { audioTrack.setEnabled(enabled) }
    }

    override fun updateIceServers(iceServers: List<VoiceIceServer>) {
        if (closed.get()) return
        ignoreErrors { pc.setConfiguration(buildRtcConfiguration(iceServers)) }
    }

    override suspend fun getAudioStats(outbound: Boolean): AudioFlowStats =
        if (closed.get()) AudioFlowStats() else collectJvmAudioStats(pc, outbound)

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        _connectionState.value = PeerConnectionStatus.CLOSED
        ignoreErrors { audioTrack.setEnabled(false) }
        ignoreErrors { pc.close() }
        ignoreErrors { transceiver.dispose() }
        ignoreErrors { audioTrack.dispose() }
        ignoreErrors { audioSource.dispose() }
    }
}

private class JvmVoiceReceiverSession(
    private val pc: RTCPeerConnection,
    override val gatheredAnswer: GatheredDescription,
    private val memberTracks: ConcurrentHashMap<String, AudioTrack>,
    private val volumesByMember: ConcurrentHashMap<String, Float>,
    initialMasterVolume: Float,
    initialMasterMuted: Boolean,
    private val _connectionState: MutableStateFlow<PeerConnectionStatus>,
) : VoiceReceiverSession {
    private val closed = AtomicBoolean(false)
    private var masterVolume: Float = initialMasterVolume.coerceIn(0f, 2f)
    private var masterMuted: Boolean = initialMasterMuted

    override val connectionState: StateFlow<PeerConnectionStatus> = _connectionState.asStateFlow()

    override fun setMemberVolume(memberId: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 1.5f)
        volumesByMember[memberId] = clamped
        val track = memberTracks[memberId] ?: return
        applyVolume(memberId, track)
    }

    override fun setMasterOutputVolume(volume: Float, muted: Boolean) {
        masterVolume = volume.coerceIn(0f, 2f)
        masterMuted = muted
        if (!closed.get()) {
            ignoreErrors { pc.setAudioPlayout(!muted) }
            for ((memberId, track) in memberTracks) {
                applyVolume(memberId, track)
            }
        }
    }

    private fun applyVolume(memberId: String, track: AudioTrack) {
        if (closed.get()) return
        val memberVol = (volumesByMember[memberId] ?: 1f).coerceIn(0f, 1.5f)
        val effective = if (masterMuted) 0.0 else (memberVol * masterVolume).toDouble().coerceIn(0.0, 2.0)
        ignoreErrors { track.setVolume(effective) }
    }

    override fun updateIceServers(iceServers: List<VoiceIceServer>) {
        if (closed.get()) return
        ignoreErrors { pc.setConfiguration(buildRtcConfiguration(iceServers)) }
    }

    override suspend fun getAudioStats(outbound: Boolean): AudioFlowStats =
        if (closed.get()) AudioFlowStats() else collectJvmAudioStats(pc, outbound)

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        _connectionState.value = PeerConnectionStatus.CLOSED
        memberTracks.clear()
        ignoreErrors { pc.close() }
    }
}

private fun buildRtcConfiguration(iceServers: List<VoiceIceServer>): RTCConfiguration =
    RTCConfiguration().apply {
        this.iceServers = iceServers.map { server ->
            RTCIceServer().apply {
                urls = server.urls
                if (!server.username.isNullOrBlank()) username = server.username
                if (!server.credential.isNullOrBlank()) password = server.credential
            }
        }
    }

private fun VoiceSessionDescription.toNative(): RTCSessionDescription {
    val sdpType = when (type.lowercase()) {
        "offer" -> RTCSdpType.OFFER
        "answer" -> RTCSdpType.ANSWER
        "pranswer" -> RTCSdpType.PR_ANSWER
        "rollback" -> RTCSdpType.ROLLBACK
        else -> RTCSdpType.OFFER
    }
    return RTCSessionDescription(sdpType, sdp)
}

private fun RTCSessionDescription.toModel(): VoiceSessionDescription {
    val typeStr = when (sdpType) {
        RTCSdpType.OFFER -> "offer"
        RTCSdpType.ANSWER -> "answer"
        RTCSdpType.PR_ANSWER -> "pranswer"
        RTCSdpType.ROLLBACK -> "rollback"
        null -> "offer"
    }
    return VoiceSessionDescription(type = typeStr, sdp = sdp)
}

private inline fun ignoreErrors(block: () -> Unit) {
    try {
        block()
    } catch (_: Throwable) {
        // Best-effort native resource operation.
    }
}

private fun RTCPeerConnectionState.toStatus(): PeerConnectionStatus = when (this) {
    RTCPeerConnectionState.NEW -> PeerConnectionStatus.NEW
    RTCPeerConnectionState.CONNECTING -> PeerConnectionStatus.CONNECTING
    RTCPeerConnectionState.CONNECTED -> PeerConnectionStatus.CONNECTED
    RTCPeerConnectionState.DISCONNECTED -> PeerConnectionStatus.DISCONNECTED
    RTCPeerConnectionState.FAILED -> PeerConnectionStatus.FAILED
    RTCPeerConnectionState.CLOSED -> PeerConnectionStatus.CLOSED
}

private suspend fun RTCPeerConnection.createOfferAsync(): RTCSessionDescription {
    val deferred = CompletableDeferred<RTCSessionDescription>()
    createOffer(
        RTCOfferOptions(),
        object : CreateSessionDescriptionObserver {
            override fun onSuccess(description: RTCSessionDescription) {
                deferred.complete(description)
            }

            override fun onFailure(error: String) {
                deferred.completeExceptionally(VoiceApiException("sdp_error", message = error))
            }
        },
    )
    return deferred.await()
}

private suspend fun RTCPeerConnection.createAnswerAsync(): RTCSessionDescription {
    val deferred = CompletableDeferred<RTCSessionDescription>()
    createAnswer(
        RTCAnswerOptions(),
        object : CreateSessionDescriptionObserver {
            override fun onSuccess(description: RTCSessionDescription) {
                deferred.complete(description)
            }

            override fun onFailure(error: String) {
                deferred.completeExceptionally(VoiceApiException("sdp_error", message = error))
            }
        },
    )
    return deferred.await()
}

private suspend fun RTCPeerConnection.setLocalDescriptionAsync(desc: RTCSessionDescription) {
    val deferred = CompletableDeferred<Unit>()
    setLocalDescription(
        desc,
        object : SetSessionDescriptionObserver {
            override fun onSuccess() {
                deferred.complete(Unit)
            }

            override fun onFailure(error: String) {
                deferred.completeExceptionally(VoiceApiException("sdp_error", message = error))
            }
        },
    )
    deferred.await()
}

private suspend fun RTCPeerConnection.setRemoteDescriptionAsync(desc: RTCSessionDescription) {
    val deferred = CompletableDeferred<Unit>()
    setRemoteDescription(
        desc,
        object : SetSessionDescriptionObserver {
            override fun onSuccess() {
                deferred.complete(Unit)
            }

            override fun onFailure(error: String) {
                deferred.completeExceptionally(VoiceApiException("sdp_error", message = error))
            }
        },
    )
    deferred.await()
}

private suspend fun waitForIceGathering(
    pc: RTCPeerConnection,
    gatherState: StateFlow<RTCIceGatheringState>,
    lastCandidateAtMs: StateFlow<Long>,
    fullGather: Boolean,
    timeoutMs: Long = 8_000L,
): GatheredDescription {
    val startedAt = Clock.System.now().toEpochMilliseconds()
    val deadline = startedAt + timeoutMs

    while (Clock.System.now().toEpochMilliseconds() < deadline) {
        val currentDesc = pc.localDescription
        val summary = currentDesc?.sdp?.let(VoiceProtocol::inspectGatheredCandidates)
        val elapsed = Clock.System.now().toEpochMilliseconds() - startedAt

        if (gatherState.value == RTCIceGatheringState.COMPLETE || pc.iceGatheringState == RTCIceGatheringState.COMPLETE) {
            if (currentDesc != null && summary != null && summary.total > 0) {
                return GatheredDescription(description = currentDesc.toModel(), gatheredEarly = false)
            }
            throw VoiceApiException("ice_timeout")
        }

        if (!fullGather && elapsed >= 600L && currentDesc != null && summary != null && summary.hasOptimalPair) {
            val quietMs = Clock.System.now().toEpochMilliseconds() - lastCandidateAtMs.value
            if (quietMs >= 200L) {
                return GatheredDescription(description = currentDesc.toModel(), gatheredEarly = true)
            }
        }
        delay(50L)
    }

    val finalDesc = pc.localDescription
    val finalSummary = finalDesc?.sdp?.let(VoiceProtocol::inspectGatheredCandidates)
    if (finalDesc != null && finalSummary != null && finalSummary.total > 0) {
        return GatheredDescription(description = finalDesc.toModel(), gatheredEarly = false)
    }
    throw VoiceApiException("ice_timeout")
}

private suspend fun collectJvmAudioStats(pc: RTCPeerConnection, outbound: Boolean): AudioFlowStats {
    val deferred = CompletableDeferred<AudioFlowStats>()
    try {
        pc.getStats { report ->
            var packets = 0L
            var localLevel = 0.0
            val inboundByMid = linkedMapOf<String, Double>()

            for (stat in report.stats.values) {
                val attrs = stat.attributes
                val kind = attrs["kind"]?.toString()
                if (kind != null && kind != "audio") continue
                when (stat.type) {
                    RTCStatsType.OUTBOUND_RTP -> if (outbound) {
                        val sent = (attrs["packetsSent"] as? Number)?.toLong() ?: 0L
                        packets += sent
                    }
                    RTCStatsType.INBOUND_RTP -> if (!outbound) {
                        val recv = (attrs["packetsReceived"] as? Number)?.toLong() ?: 0L
                        packets += recv
                        val mid = attrs["mid"]?.toString()
                        val level = (attrs["audioLevel"] as? Number)?.toDouble()
                        if (mid != null && level != null) {
                            inboundByMid[mid] = level
                        }
                    }
                    RTCStatsType.MEDIA_SOURCE -> if (outbound) {
                        val level = (attrs["audioLevel"] as? Number)?.toDouble()
                        if (level != null && level > localLevel) {
                            localLevel = level
                        }
                    }
                    else -> Unit
                }
            }
            deferred.complete(
                AudioFlowStats(
                    packetsCount = packets,
                    localAudioLevel = localLevel,
                    inboundAudioLevelsByMid = inboundByMid,
                ),
            )
        }
    } catch (_: Throwable) {
        return AudioFlowStats()
    }
    return deferred.await()
}

actual fun createPlatformVoiceMediaEngine(): VoiceMediaEngine = JvmVoiceMediaEngine()
