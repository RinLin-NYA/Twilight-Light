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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.Foundation.NSURL

actual fun getPlatformAudioPlayer(): PlatformAudioPlayerEngine = IosAudioPlayerEngine

private object IosAudioPlayerEngine : PlatformAudioPlayerEngine {
    private val _state = MutableStateFlow(AudioPlaybackState())
    override val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()
    private var avPlayer: AVPlayer? = null

    override fun togglePlayPause(url: String) {
        val current = _state.value
        val existing = avPlayer
        if (current.activeUrl == url && existing != null) {
            if (current.isPlaying) {
                existing.pause()
                _state.update { it.copy(isPlaying = false) }
            } else {
                existing.play()
                _state.update { it.copy(isPlaying = true) }
            }
            return
        }
        stop()
        val nsUrl = NSURL(string = url)
        val created = AVPlayer(uRL = nsUrl)
        avPlayer = created
        created.play()
        _state.value = AudioPlaybackState(activeUrl = url, isPlaying = true)
    }

    override fun seekTo(positionMs: Long) {
        _state.update { it.copy(positionMs = positionMs) }
    }

    override fun stop() {
        avPlayer?.pause()
        avPlayer = null
        _state.value = AudioPlaybackState()
    }
}
