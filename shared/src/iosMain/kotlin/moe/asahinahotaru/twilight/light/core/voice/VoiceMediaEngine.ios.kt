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

import moe.asahinahotaru.twilight.light.protocol.voice.VoiceApiException
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceIceServer
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceSessionDescription

private class IosUnsupportedVoiceMediaEngine : VoiceMediaEngine {
    override val isSupported: Boolean = false
    override fun listInputDevices(): List<AudioDeviceInfo> = emptyList()
    override fun listOutputDevices(): List<AudioDeviceInfo> = emptyList()
    override fun selectInputDevice(deviceId: String?): Boolean = false
    override fun selectOutputDevice(deviceId: String?): Boolean = false

    override suspend fun createPublisher(
        iceServers: List<VoiceIceServer>,
        inputDeviceId: String?,
        fullGather: Boolean,
        maxBitrateBps: Int,
    ): VoicePublisherSession = throw VoiceApiException("voice_unsupported_platform")

    override suspend fun createReceiver(
        iceServers: List<VoiceIceServer>,
        remoteOffer: VoiceSessionDescription,
        midToMemberId: Map<String, String>,
        masterVolume: Float,
        masterMuted: Boolean,
        memberVolumes: Map<String, Float>,
        fullGather: Boolean,
    ): VoiceReceiverSession = throw VoiceApiException("voice_unsupported_platform")

    override fun dispose() = Unit
}

actual fun createPlatformVoiceMediaEngine(): VoiceMediaEngine = IosUnsupportedVoiceMediaEngine()
