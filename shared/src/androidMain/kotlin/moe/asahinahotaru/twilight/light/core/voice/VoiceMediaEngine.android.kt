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

import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import moe.asahinahotaru.twilight.light.core.platform.AndroidPlatformContext
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceApiException
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceIceServer
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceProtocol
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceSessionDescription
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Clock

/**
 * Activity-scoped bridge allowing Android MainActivity to request RECORD_AUDIO permission on demand.
 */
object AndroidAudioPermissionBridge {
    private var launcher: (() -> Unit)? = null
    private var pending: CompletableDeferred<Boolean>? = null

    fun registerLauncher(launch: () -> Unit) {
        launcher = launch
    }

    fun unregisterLauncher() {
        launcher = null
        pending?.complete(false)
        pending = null
    }

    fun onPermissionResult(granted: Boolean) {
        pending?.complete(granted)
        pending = null
    }

    internal suspend fun ensurePermission(): Boolean {
        val ctx = AndroidPlatformContext.requireContext()
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            return true
        }
        val launch = launcher ?: return false
        pending?.cancel()
        val deferred = CompletableDeferred<Boolean>()
        pending = deferred
        launch()
        return deferred.await()
    }
}

private class AndroidVoiceMediaEngine : VoiceMediaEngine {
    override val isSupported: Boolean = true

    private val lock = Any()
    private var initialized = false
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var factory: PeerConnectionFactory? = null

    private fun ensureFactory(): PeerConnectionFactory = synchronized(lock) {
        factory?.let { return it }
        try {
            val ctx = AndroidPlatformContext.requireContext()
            if (!initialized) {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(ctx)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions(),
                )
                initialized = true
            }
            val adm = JavaAudioDeviceModule.builder(ctx)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()
            val created = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .createPeerConnectionFactory()
            audioDeviceModule = adm
            factory = created
            created
        } catch (t: Throwable) {
            throw VoiceApiException(
                code = "audio_device_unavailable",
                message = t.message ?: "Failed to initialize Android WebRTC audio engine",
            )
        }
    }

    override suspend fun ensureMicrophonePermission(): Boolean =
        AndroidAudioPermissionBridge.ensurePermission()

    override fun listInputDevices(): List<AudioDeviceInfo> = emptyList()
    override fun listOutputDevices(): List<AudioDeviceInfo> = emptyList()
    override fun selectInputDevice(deviceId: String?): Boolean = false
    override fun selectOutputDevice(deviceId: String?): Boolean = false

    override suspend fun createPublisher(
        iceServers: List<VoiceIceServer>,
        inputDeviceId: String?,
        fullGather: Boolean,
        maxBitrateBps: Int,
    ): VoicePublisherSession = withContext(Dispatchers.IO) {
        val pcFactory = ensureFactory()
        val stateFlow = MutableStateFlow(PeerConnectionStatus.NEW)
        val gatherStateFlow = MutableStateFlow(PeerConnection.IceGatheringState.NEW)
        val lastCandidateAtMs = MutableStateFlow(0L)

        val observer = object : SimpleAndroidPcObserver() {
            override fun onIceCandidate(candidate: IceCandidate?) {
                lastCandidateAtMs.value = Clock.System.now().toEpochMilliseconds()
            }

            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {
                if (newState != null) gatherStateFlow.value = newState
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                if (newState != null) stateFlow.value = newState.toStatus()
            }
        }

        val pc = pcFactory.createPeerConnection(buildAndroidRtcConfig(iceServers), observer)
            ?: throw VoiceApiException("voice_unavailable")
        var audioSource: AudioSource? = null
        var audioTrack: AudioTrack? = null
        try {
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            }
            audioSource = pcFactory.createAudioSource(constraints)
            audioTrack = pcFactory.createAudioTrack("twilight-mic", audioSource)

            val init = RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_ONLY)
            val transceiver = pc.addTransceiver(audioTrack, init)
            ignoreErrors {
                val sender = transceiver?.sender
                val params = sender?.parameters
                params?.encodings?.firstOrNull()?.maxBitrateBps = maxBitrateBps
                if (params != null) sender.parameters = params
            }

            val offer = pc.createOfferAsync()
            pc.setLocalDescriptionAsync(offer)

            val gathered = waitForAndroidIceGathering(
                pc = pc,
                gatherState = gatherStateFlow,
                lastCandidateAtMs = lastCandidateAtMs,
                fullGather = fullGather,
            )
            val resolvedMid = transceiver?.mid?.takeIf(String::isNotBlank)
                ?: VoiceProtocol.extractFirstAudioMid(gathered.description.sdp)
                ?: "0"

            AndroidVoicePublisherSession(
                pc = pc,
                audioSource = audioSource,
                audioTrack = audioTrack,
                mid = resolvedMid,
                gatheredOffer = gathered,
                _connectionState = stateFlow,
            )
        } catch (t: Throwable) {
            ignoreErrors { audioTrack?.setEnabled(false) }
            ignoreErrors { audioTrack?.dispose() }
            ignoreErrors { audioSource?.dispose() }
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
        val gatherStateFlow = MutableStateFlow(PeerConnection.IceGatheringState.NEW)
        val lastCandidateAtMs = MutableStateFlow(0L)
        val memberTracks = ConcurrentHashMap<String, AudioTrack>()
        val volumesByMember = ConcurrentHashMap<String, Float>().apply { putAll(memberVolumes) }
        val currentMasterVolume = masterVolume.coerceIn(0f, 2f)
        val currentMasterMuted = masterMuted

        val observer = object : SimpleAndroidPcObserver() {
            override fun onIceCandidate(candidate: IceCandidate?) {
                lastCandidateAtMs.value = Clock.System.now().toEpochMilliseconds()
            }

            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {
                if (newState != null) gatherStateFlow.value = newState
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                if (newState != null) stateFlow.value = newState.toStatus()
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val mid = transceiver?.mid ?: return
                val memberId = midToMemberId[mid] ?: return
                val track = transceiver.receiver?.track() as? AudioTrack ?: return
                memberTracks[memberId] = track
                val memberVol = (volumesByMember[memberId] ?: 1f).coerceIn(0f, 1.5f)
                val effective = if (currentMasterMuted) 0.0 else (memberVol * currentMasterVolume).toDouble().coerceIn(0.0, 2.0)
                ignoreErrors { track.setVolume(effective) }
            }
        }

        val pc = pcFactory.createPeerConnection(buildAndroidRtcConfig(iceServers), observer)
            ?: throw VoiceApiException("voice_unavailable")
        try {
            ignoreErrors { pc.setAudioPlayout(!currentMasterMuted) }
            pc.setRemoteDescriptionAsync(remoteOffer.toAndroidNative())
            val answer = pc.createAnswerAsync()
            pc.setLocalDescriptionAsync(answer)

            val gathered = waitForAndroidIceGathering(
                pc = pc,
                gatherState = gatherStateFlow,
                lastCandidateAtMs = lastCandidateAtMs,
                fullGather = fullGather,
            )

            AndroidVoiceReceiverSession(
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
        ignoreErrors { audioDeviceModule?.release() }
        audioDeviceModule = null
    }
}

private open class SimpleAndroidPcObserver : PeerConnection.Observer {
    override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit
    override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) = Unit
    override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
    override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit
    override fun onIceCandidate(candidate: IceCandidate?) = Unit
    override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
    override fun onAddStream(stream: MediaStream?) = Unit
    override fun onRemoveStream(stream: MediaStream?) = Unit
    override fun onDataChannel(dataChannel: DataChannel?) = Unit
    override fun onRenegotiationNeeded() = Unit
    override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) = Unit
}

private class AndroidVoicePublisherSession(
    private val pc: PeerConnection,
    private val audioSource: AudioSource,
    private val audioTrack: AudioTrack,
    override val mid: String,
    override val gatheredOffer: GatheredDescription,
    private val _connectionState: MutableStateFlow<PeerConnectionStatus>,
) : VoicePublisherSession {
    private val closed = AtomicBoolean(false)
    override val connectionState: StateFlow<PeerConnectionStatus> = _connectionState.asStateFlow()

    override suspend fun setRemoteAnswer(answer: VoiceSessionDescription) = withContext(Dispatchers.IO) {
        if (closed.get()) throw VoiceApiException("connection_closed")
        pc.setRemoteDescriptionAsync(answer.toAndroidNative())
    }

    override fun setMicrophoneEnabled(enabled: Boolean) {
        if (closed.get()) return
        ignoreErrors { audioTrack.setEnabled(enabled) }
    }

    override fun updateIceServers(iceServers: List<VoiceIceServer>) {
        if (closed.get()) return
        ignoreErrors { pc.setConfiguration(buildAndroidRtcConfig(iceServers)) }
    }

    override suspend fun getAudioStats(outbound: Boolean): AudioFlowStats =
        if (closed.get()) AudioFlowStats() else collectAndroidAudioStats(pc, outbound)

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        _connectionState.value = PeerConnectionStatus.CLOSED
        ignoreErrors { audioTrack.setEnabled(false) }
        ignoreErrors { pc.close() }
        ignoreErrors { audioTrack.dispose() }
        ignoreErrors { audioSource.dispose() }
    }
}

private class AndroidVoiceReceiverSession(
    private val pc: PeerConnection,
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
        ignoreErrors { pc.setConfiguration(buildAndroidRtcConfig(iceServers)) }
    }

    override suspend fun getAudioStats(outbound: Boolean): AudioFlowStats =
        if (closed.get()) AudioFlowStats() else collectAndroidAudioStats(pc, outbound)

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        _connectionState.value = PeerConnectionStatus.CLOSED
        memberTracks.clear()
        ignoreErrors { pc.close() }
    }
}

private fun buildAndroidRtcConfig(iceServers: List<VoiceIceServer>): PeerConnection.RTCConfiguration {
    val servers = iceServers.map { server ->
        val builder = PeerConnection.IceServer.builder(server.urls)
        if (!server.username.isNullOrBlank()) builder.setUsername(server.username)
        if (!server.credential.isNullOrBlank()) builder.setPassword(server.credential)
        builder.createIceServer()
    }
    return PeerConnection.RTCConfiguration(servers).apply {
        sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
    }
}

private fun VoiceSessionDescription.toAndroidNative(): SessionDescription {
    val typeEnum = when (type.lowercase()) {
        "offer" -> SessionDescription.Type.OFFER
        "answer" -> SessionDescription.Type.ANSWER
        "pranswer" -> SessionDescription.Type.PRANSWER
        "rollback" -> SessionDescription.Type.ROLLBACK
        else -> SessionDescription.Type.OFFER
    }
    return SessionDescription(typeEnum, sdp)
}

private fun SessionDescription.toModel(): VoiceSessionDescription = VoiceSessionDescription(
    type = type.canonicalForm(),
    sdp = description,
)

private fun PeerConnection.PeerConnectionState.toStatus(): PeerConnectionStatus = when (this) {
    PeerConnection.PeerConnectionState.NEW -> PeerConnectionStatus.NEW
    PeerConnection.PeerConnectionState.CONNECTING -> PeerConnectionStatus.CONNECTING
    PeerConnection.PeerConnectionState.CONNECTED -> PeerConnectionStatus.CONNECTED
    PeerConnection.PeerConnectionState.DISCONNECTED -> PeerConnectionStatus.DISCONNECTED
    PeerConnection.PeerConnectionState.FAILED -> PeerConnectionStatus.FAILED
    PeerConnection.PeerConnectionState.CLOSED -> PeerConnectionStatus.CLOSED
}

private suspend fun PeerConnection.createOfferAsync(): SessionDescription {
    val deferred = CompletableDeferred<SessionDescription>()
    createOffer(
        object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription) { deferred.complete(desc) }
            override fun onSetSuccess() = Unit
            override fun onCreateFailure(err: String?) { deferred.completeExceptionally(VoiceApiException("sdp_error", message = err ?: "createOffer failed")) }
            override fun onSetFailure(err: String?) = Unit
        },
        MediaConstraints(),
    )
    return deferred.await()
}

private suspend fun PeerConnection.createAnswerAsync(): SessionDescription {
    val deferred = CompletableDeferred<SessionDescription>()
    createAnswer(
        object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription) { deferred.complete(desc) }
            override fun onSetSuccess() = Unit
            override fun onCreateFailure(err: String?) { deferred.completeExceptionally(VoiceApiException("sdp_error", message = err ?: "createAnswer failed")) }
            override fun onSetFailure(err: String?) = Unit
        },
        MediaConstraints(),
    )
    return deferred.await()
}

private suspend fun PeerConnection.setLocalDescriptionAsync(desc: SessionDescription) {
    val deferred = CompletableDeferred<Unit>()
    setLocalDescription(
        object : SdpObserver {
            override fun onCreateSuccess(d: SessionDescription?) = Unit
            override fun onSetSuccess() { deferred.complete(Unit) }
            override fun onCreateFailure(err: String?) = Unit
            override fun onSetFailure(err: String?) { deferred.completeExceptionally(VoiceApiException("sdp_error", message = err ?: "setLocalDescription failed")) }
        },
        desc,
    )
    deferred.await()
}

private suspend fun PeerConnection.setRemoteDescriptionAsync(desc: SessionDescription) {
    val deferred = CompletableDeferred<Unit>()
    setRemoteDescription(
        object : SdpObserver {
            override fun onCreateSuccess(d: SessionDescription?) = Unit
            override fun onSetSuccess() { deferred.complete(Unit) }
            override fun onCreateFailure(err: String?) = Unit
            override fun onSetFailure(err: String?) { deferred.completeExceptionally(VoiceApiException("sdp_error", message = err ?: "setRemoteDescription failed")) }
        },
        desc,
    )
    deferred.await()
}

private suspend fun waitForAndroidIceGathering(
    pc: PeerConnection,
    gatherState: StateFlow<PeerConnection.IceGatheringState>,
    lastCandidateAtMs: StateFlow<Long>,
    fullGather: Boolean,
    timeoutMs: Long = 8_000L,
): GatheredDescription {
    val startedAt = Clock.System.now().toEpochMilliseconds()
    val deadline = startedAt + timeoutMs

    while (Clock.System.now().toEpochMilliseconds() < deadline) {
        val currentDesc = pc.localDescription
        val summary = currentDesc?.description?.let(VoiceProtocol::inspectGatheredCandidates)
        val elapsed = Clock.System.now().toEpochMilliseconds() - startedAt

        if (gatherState.value == PeerConnection.IceGatheringState.COMPLETE || pc.iceGatheringState() == PeerConnection.IceGatheringState.COMPLETE) {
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
    val finalSummary = finalDesc?.description?.let(VoiceProtocol::inspectGatheredCandidates)
    if (finalDesc != null && finalSummary != null && finalSummary.total > 0) {
        return GatheredDescription(description = finalDesc.toModel(), gatheredEarly = false)
    }
    throw VoiceApiException("ice_timeout")
}

private suspend fun collectAndroidAudioStats(pc: PeerConnection, outbound: Boolean): AudioFlowStats {
    val deferred = CompletableDeferred<AudioFlowStats>()
    try {
        pc.getStats { report ->
            var packets = 0L
            var localLevel = 0.0
            val inboundByMid = linkedMapOf<String, Double>()

            for (stat in report.statsMap.values) {
                val attrs = stat.members
                val kind = attrs["kind"]?.toString()
                if (kind != null && kind != "audio") continue
                when (stat.type) {
                    "outbound-rtp" -> if (outbound) {
                        packets += (attrs["packetsSent"] as? Number)?.toLong() ?: 0L
                    }
                    "inbound-rtp" -> if (!outbound) {
                        packets += (attrs["packetsReceived"] as? Number)?.toLong() ?: 0L
                        val mid = attrs["mid"]?.toString()
                        val level = (attrs["audioLevel"] as? Number)?.toDouble()
                        if (mid != null && level != null) {
                            inboundByMid[mid] = level
                        }
                    }
                    "media-source" -> if (outbound) {
                        val level = (attrs["audioLevel"] as? Number)?.toDouble()
                        if (level != null && level > localLevel) {
                            localLevel = level
                        }
                    }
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

private inline fun ignoreErrors(block: () -> Unit) {
    try {
        block()
    } catch (_: Throwable) {
        // Best-effort native resource operation.
    }
}

actual fun createPlatformVoiceMediaEngine(): VoiceMediaEngine = AndroidVoiceMediaEngine()
