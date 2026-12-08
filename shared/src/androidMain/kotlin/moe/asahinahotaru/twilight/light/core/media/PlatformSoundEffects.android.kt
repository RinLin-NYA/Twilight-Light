/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

actual fun getPlatformSoundEffects(): PlatformSoundEffectsEngine = AndroidSoundEffectsEngine

private object AndroidSoundEffectsEngine : PlatformSoundEffectsEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun playPcm16Mono(pcmSamples: ShortArray, sampleRateHz: Int) {
        scope.launch {
            var track: AudioTrack? = null
            try {
                val byteLen = pcmSamples.size * 2
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRateHz,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(byteLen)
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRateHz)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcmSamples, 0, pcmSamples.size)
                track.play()
                val durationMs = (pcmSamples.size * 1000L / sampleRateHz).coerceAtLeast(50L) + 60L
                Thread.sleep(durationMs)
            } catch (_: Exception) {
                // Ignore audio hardware failures
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                    // Ignore release errors
                }
            }
        }
    }
}
