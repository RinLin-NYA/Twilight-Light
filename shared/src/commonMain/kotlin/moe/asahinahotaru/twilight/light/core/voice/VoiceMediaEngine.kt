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

import kotlinx.coroutines.flow.StateFlow
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceIceServer
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceSessionDescription

data class AudioDeviceInfo(
    val id: String,
    val label: String,
)

enum class PeerConnectionStatus {
    NEW,
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
    FAILED,
    CLOSED,
}

data class GatheredDescription(
    val description: VoiceSessionDescription,
    val gatheredEarly: Boolean,
)

data class AudioFlowStats(
    val packetsCount: Long = 0L,
    val localAudioLevel: Double = 0.0,
    val inboundAudioLevelsByMid: Map<String, Double> = emptyMap(),
)

interface VoicePeerSession {
    val connectionState: StateFlow<PeerConnectionStatus>
    fun updateIceServers(iceServers: List<VoiceIceServer>)
    suspend fun getAudioStats(outbound: Boolean): AudioFlowStats
    fun close()
}

interface VoicePublisherSession : VoicePeerSession {
    val mid: String
    val gatheredOffer: GatheredDescription
    suspend fun setRemoteAnswer(answer: VoiceSessionDescription)
    fun setMicrophoneEnabled(enabled: Boolean)
}

interface VoiceReceiverSession : VoicePeerSession {
    val gatheredAnswer: GatheredDescription
    fun setMemberVolume(memberId: String, volume: Float)
    fun setMasterOutputVolume(volume: Float, muted: Boolean)
}

/**
 * Platform-abstracted native WebRTC audio engine (audio-only Opus 48kHz).
 */
interface VoiceMediaEngine {
    val isSupported: Boolean

    /** Ensures OS-level microphone permission before opening capture hardware. */
    suspend fun ensureMicrophonePermission(): Boolean = true

    fun listInputDevices(): List<AudioDeviceInfo>
    fun listOutputDevices(): List<AudioDeviceInfo>
    fun selectInputDevice(deviceId: String?): Boolean
    fun selectOutputDevice(deviceId: String?): Boolean

    suspend fun createPublisher(
        iceServers: List<VoiceIceServer>,
        inputDeviceId: String?,
        fullGather: Boolean = false,
        maxBitrateBps: Int = 40_000,
    ): VoicePublisherSession

    suspend fun createReceiver(
        iceServers: List<VoiceIceServer>,
        remoteOffer: VoiceSessionDescription,
        midToMemberId: Map<String, String>,
        masterVolume: Float,
        masterMuted: Boolean,
        memberVolumes: Map<String, Float>,
        fullGather: Boolean = false,
    ): VoiceReceiverSession

    fun dispose()
}

expect fun createPlatformVoiceMediaEngine(): VoiceMediaEngine
