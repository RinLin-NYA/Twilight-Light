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
import android.media.MediaPlayer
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

actual fun getPlatformAudioPlayer(): PlatformAudioPlayerEngine = AndroidAudioPlayerEngine

private object AndroidAudioPlayerEngine : PlatformAudioPlayerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(AudioPlaybackState())
    override val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private var player: MediaPlayer? = null
    private var tickerJob: Job? = null

    override fun togglePlayPause(url: String) {
        val current = _state.value
        val active = player
        if (current.activeUrl == url && active != null && !current.isBuffering) {
            if (current.isPlaying) {
                active.pause()
                tickerJob?.cancel()
                _state.update { it.copy(isPlaying = false, positionMs = active.currentPosition.toLong()) }
            } else {
                active.start()
                startTicker(active)
                _state.update { it.copy(isPlaying = true, error = null) }
            }
            return
        }

        stop()
        _state.value = AudioPlaybackState(activeUrl = url, isBuffering = true)
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(url)
                setOnPreparedListener { ready ->
                    ready.start()
                    _state.value = AudioPlaybackState(
                        activeUrl = url,
                        isPlaying = true,
                        isBuffering = false,
                        positionMs = 0L,
                        durationMs = ready.duration.toLong().coerceAtLeast(0L),
                    )
                    startTicker(ready)
                }
                setOnCompletionListener {
                    tickerJob?.cancel()
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                }
                setOnErrorListener { _, what, extra ->
                    tickerJob?.cancel()
                    _state.value = AudioPlaybackState(
                        activeUrl = url,
                        isPlaying = false,
                        isBuffering = false,
                        error = "Audio playback error ($what/$extra)",
                    )
                    true
                }
                prepareAsync()
            }
            player = mp
        } catch (e: Exception) {
            _state.value = AudioPlaybackState(
                activeUrl = url,
                isPlaying = false,
                isBuffering = false,
                error = e.message ?: "Audio playback failed",
            )
        }
    }

    override fun seekTo(positionMs: Long) {
        val active = player ?: return
        val clamped = positionMs.coerceIn(0L, active.duration.toLong().coerceAtLeast(0L)).toInt()
        active.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped.toLong()) }
    }

    override fun stop() {
        tickerJob?.cancel()
        tickerJob = null
        val active = player
        player = null
        if (active != null) {
            try {
                active.stop()
            } catch (_: Exception) {
                // Ignore stop state errors
            }
            try {
                active.release()
            } catch (_: Exception) {
                // Ignore release errors
            }
        }
        _state.value = AudioPlaybackState()
    }

    private fun startTicker(mp: MediaPlayer) {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && player === mp && mp.isPlaying) {
                _state.update {
                    it.copy(
                        positionMs = mp.currentPosition.toLong().coerceAtLeast(0L),
                        durationMs = mp.duration.toLong().coerceAtLeast(it.durationMs),
                    )
                }
                delay(250L)
            }
        }
    }
}
