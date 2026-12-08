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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine

actual fun getPlatformSoundEffects(): PlatformSoundEffectsEngine = JvmSoundEffectsEngine

private object JvmSoundEffectsEngine : PlatformSoundEffectsEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun playPcm16Mono(pcmSamples: ShortArray, sampleRateHz: Int) {
        scope.launch {
            try {
                val format = AudioFormat(sampleRateHz.toFloat(), 16, 1, true, false)
                val info = DataLine.Info(SourceDataLine::class.java, format)
                if (!AudioSystem.isLineSupported(info)) return@launch
                val line = AudioSystem.getLine(info) as SourceDataLine
                val bytes = ByteArray(pcmSamples.size * 2)
                for (i in pcmSamples.indices) {
                    val sample = pcmSamples[i].toInt()
                    bytes[i * 2] = (sample and 0xFF).toByte()
                    bytes[i * 2 + 1] = ((sample ushr 8) and 0xFF).toByte()
                }
                line.open(format, bytes.size.coerceAtLeast(4096))
                line.start()
                line.write(bytes, 0, bytes.size)
                line.drain()
                line.stop()
                line.close()
            } catch (_: Exception) {
                // Headless / unavailable audio device: ignore gracefully
            }
        }
    }
}
