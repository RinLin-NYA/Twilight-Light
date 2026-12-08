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

import kotlinx.coroutines.flow.StateFlow

data class AudioPlaybackState(
    val activeUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null,
)

interface PlatformAudioPlayerEngine {
    val state: StateFlow<AudioPlaybackState>
    fun togglePlayPause(url: String)
    fun seekTo(positionMs: Long)
    fun stop()
}

expect fun getPlatformAudioPlayer(): PlatformAudioPlayerEngine

object PlatformAudioPlayer {
    private val engine: PlatformAudioPlayerEngine by lazy { getPlatformAudioPlayer() }
    val state: StateFlow<AudioPlaybackState> get() = engine.state
    fun togglePlayPause(url: String) = engine.togglePlayPause(url)
    fun seekTo(positionMs: Long) = engine.seekTo(positionMs)
    fun stop() = engine.stop()
}
