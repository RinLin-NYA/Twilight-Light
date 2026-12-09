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

import kotlin.concurrent.Volatile
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.time.Clock

enum class SoundCue {
    MESSAGE,
    MENTION,
    REPLY,
    EVERYONE,
    PRESENCE_ONLINE,
    PRESENCE_OFFLINE,
    VOICE_JOIN,
    VOICE_LEAVE,
    ROOM_ENTER,
}

interface PlatformSoundEffectsEngine {
    fun playPcm16Mono(pcmSamples: ShortArray, sampleRateHz: Int)
}

expect fun getPlatformSoundEffects(): PlatformSoundEffectsEngine

/**
 * Clean-room harmonic PCM cue synthesizer (16-bit 44.1 kHz mono) with smooth attack/decay envelopes
 * and rate-limiting so alerts sound pleasant without external audio asset dependencies.
 */
object SoundPcmSynthesizer {
    const val SAMPLE_RATE = 44_100

    fun synthesize(cue: SoundCue, volume: Float): ShortArray {
        val gain = volume.coerceIn(0f, 1f) * 0.32f
        if (gain <= 0.001f) return ShortArray(0)
        return when (cue) {
            SoundCue.MESSAGE -> renderTones(listOf(Tone(523.25, 0.0, 0.075)), gain)
            SoundCue.MENTION -> renderTones(
                listOf(
                    Tone(659.25, 0.0, 0.095),
                    Tone(880.0, 0.075, 0.145),
                ),
                gain,
            )
            SoundCue.REPLY -> renderTones(
                listOf(
                    Tone(587.33, 0.0, 0.085),
                    Tone(783.99, 0.065, 0.13),
                ),
                gain,
            )
            SoundCue.EVERYONE -> renderTones(
                listOf(
                    Tone(523.25, 0.0, 0.08),
                    Tone(659.25, 0.06, 0.08),
                    Tone(880.0, 0.12, 0.15),
                ),
                gain,
            )
            SoundCue.PRESENCE_ONLINE -> renderTones(
                listOf(
                    Tone(493.88, 0.0, 0.07),
                    Tone(659.25, 0.055, 0.11),
                ),
                gain * 0.85f,
            )
            SoundCue.PRESENCE_OFFLINE -> renderTones(
                listOf(
                    Tone(587.33, 0.0, 0.075),
                    Tone(440.0, 0.06, 0.11),
                ),
                gain * 0.8f,
            )
            SoundCue.VOICE_JOIN -> renderTones(
                listOf(
                    Tone(523.25, 0.0, 0.09),
                    Tone(659.25, 0.065, 0.11),
                    Tone(783.99, 0.13, 0.16),
                ),
                gain,
            )
            SoundCue.VOICE_LEAVE -> renderTones(
                listOf(
                    Tone(659.25, 0.0, 0.09),
                    Tone(440.0, 0.075, 0.15),
                ),
                gain,
            )
            SoundCue.ROOM_ENTER -> renderTones(
                listOf(
                    Tone(440.0, 0.0, 0.14),
                    Tone(659.25, 0.03, 0.16),
                ),
                gain * 0.85f,
            )
        }
    }

    private data class Tone(val freqHz: Double, val startSec: Double, val durationSec: Double)

    private fun renderTones(tones: List<Tone>, gain: Float): ShortArray {
        val totalSec = tones.maxOfOrNull { it.startSec + it.durationSec } ?: 0.1
        val totalSamples = (totalSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0
            for (tone in tones) {
                val local = t - tone.startSec
                if (local >= 0.0 && local <= tone.durationSec) {
                    val attack = (local / 0.008).coerceIn(0.0, 1.0)
                    val decay = exp(-local * 18.0 / tone.durationSec.coerceAtLeast(0.05) * 0.35)
                    val env = attack * decay
                    val wave = sin(2.0 * PI * tone.freqHz * local) +
                        0.22 * sin(4.0 * PI * tone.freqHz * local)
                    mix += wave * env
                }
            }
            val scaled = (mix * gain * 32767.0).toInt().coerceIn(-32767, 32767)
            out[i] = scaled.toShort()
        }
        return out
    }
}

object PlatformSoundEffects {
    private val engine: PlatformSoundEffectsEngine by lazy { getPlatformSoundEffects() }

    @Volatile
    private var lastMessageCueMs: Long = 0L

    @Volatile
    private var lastPriorityCueMs: Long = 0L

    fun play(cue: SoundCue, volume: Float = 0.7f, bypassThrottle: Boolean = false) {
        val clamped = volume.coerceIn(0f, 1f)
        if (clamped <= 0.01f) return
        val now = Clock.System.now().toEpochMilliseconds()
        if (!bypassThrottle) {
            if (cue == SoundCue.MESSAGE) {
                if (now - lastMessageCueMs < 1_000L) return
                lastMessageCueMs = now
            } else {
                if (now - lastPriorityCueMs < 350L) return
                lastPriorityCueMs = now
            }
        }
        val pcm = SoundPcmSynthesizer.synthesize(cue, clamped)
        if (pcm.isNotEmpty()) {
            engine.playPcm16Mono(pcm, SoundPcmSynthesizer.SAMPLE_RATE)
        }
    }
}
