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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.net.URI
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.LineEvent

actual fun getPlatformAudioPlayer(): PlatformAudioPlayerEngine = JvmAudioPlayerEngine

private object JvmAudioPlayerEngine : PlatformAudioPlayerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(AudioPlaybackState())
    override val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private var activeClip: Clip? = null
    private var loadJob: Job? = null
    private var tickerJob: Job? = null

    override fun togglePlayPause(url: String) {
        val current = _state.value
        val clip = activeClip
        if (current.activeUrl == url && clip != null && clip.isOpen) {
            if (current.isPlaying) {
                clip.stop()
                tickerJob?.cancel()
                _state.update { it.copy(isPlaying = false, positionMs = clip.microsecondPosition / 1000L) }
            } else {
                if (clip.microsecondPosition >= clip.microsecondLength - 50_000L) {
                    clip.microsecondPosition = 0L
                }
                clip.start()
                startTicker(clip)
                _state.update { it.copy(isPlaying = true, error = null) }
            }
            return
        }

        stop()
        _state.value = AudioPlaybackState(activeUrl = url, isBuffering = true)
        loadJob = scope.launch {
            try {
                val wavFile = fetchAndPrepareWav(url)
                val audioInput = AudioSystem.getAudioInputStream(wavFile)
                val newClip = AudioSystem.getClip()
                newClip.open(audioInput)
                audioInput.close()
                newClip.addLineListener { ev ->
                    if (ev.type == LineEvent.Type.STOP && activeClip === newClip) {
                        val atEnd = newClip.microsecondPosition >= (newClip.microsecondLength - 80_000L).coerceAtLeast(0L)
                        if (atEnd) {
                            tickerJob?.cancel()
                            _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                        }
                    }
                }
                activeClip = newClip
                val durationMs = (newClip.microsecondLength / 1000L).coerceAtLeast(0L)
                newClip.start()
                _state.value = AudioPlaybackState(
                    activeUrl = url,
                    isPlaying = true,
                    isBuffering = false,
                    positionMs = 0L,
                    durationMs = durationMs,
                )
                startTicker(newClip)
            } catch (e: Exception) {
                _state.value = AudioPlaybackState(
                    activeUrl = url,
                    isPlaying = false,
                    isBuffering = false,
                    error = e.message ?: "Unable to play audio",
                )
            }
        }
    }

    override fun seekTo(positionMs: Long) {
        val clip = activeClip ?: return
        if (!clip.isOpen) return
        val targetUs = (positionMs * 1000L).coerceIn(0L, clip.microsecondLength)
        clip.microsecondPosition = targetUs
        _state.update { it.copy(positionMs = targetUs / 1000L) }
    }

    override fun stop() {
        loadJob?.cancel()
        loadJob = null
        tickerJob?.cancel()
        tickerJob = null
        val clip = activeClip
        activeClip = null
        if (clip != null) {
            try {
                clip.stop()
                clip.close()
            } catch (_: Exception) {
                // Ignore audio line close errors
            }
        }
        _state.value = AudioPlaybackState()
    }

    private fun startTicker(clip: Clip) {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && activeClip === clip && clip.isRunning) {
                _state.update {
                    it.copy(
                        positionMs = (clip.microsecondPosition / 1000L).coerceAtLeast(0L),
                        durationMs = (clip.microsecondLength / 1000L).coerceAtLeast(it.durationMs),
                    )
                }
                delay(200L)
            }
        }
    }

    private fun fetchAndPrepareWav(url: String): File {
        val cacheDir = File(System.getProperty("java.io.tmpdir"), "twilight-light-audio").apply { mkdirs() }
        val hash = url.hashCode().toUInt().toString(16)
        val rawFile = File(cacheDir, "raw_$hash.bin")
        val wavFile = File(cacheDir, "pcm_$hash.wav")
        if (wavFile.exists() && wavFile.length() > 44L) return wavFile

        val conn = URI(url).toURL().openConnection()
        conn.connectTimeout = 10_000
        conn.readTimeout = 20_000
        conn.getInputStream().use { input ->
            rawFile.outputStream().use { output -> input.copyTo(output) }
        }

        // First check if Java Sound can open the audio directly (WAV/AIFF/AU)
        val directOk = try {
            AudioSystem.getAudioFileFormat(rawFile)
            true
        } catch (_: Exception) {
            false
        }
        if (directOk) {
            rawFile.copyTo(wavFile, overwrite = true)
            return wavFile
        }

        // Fallback: transcode MP3/OGG/Opus/M4A/FLAC to PCM WAV via system ffmpeg if available
        val proc = ProcessBuilder(
            "ffmpeg",
            "-y",
            "-loglevel",
            "error",
            "-i",
            rawFile.absolutePath,
            "-ar",
            "44100",
            "-ac",
            "2",
            "-f",
            "wav",
            wavFile.absolutePath,
        ).start()
        val exitCode = proc.waitFor()
        if (exitCode != 0 || !wavFile.exists() || wavFile.length() <= 44L) {
            throw IllegalStateException("Unsupported desktop audio format (install ffmpeg or download file)")
        }
        return wavFile
    }
}
