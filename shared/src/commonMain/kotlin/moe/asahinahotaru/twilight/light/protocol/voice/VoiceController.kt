/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.voice

import kotlinx.coroutines.flow.StateFlow

enum class VoiceConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
}

/**
 * Reserved abstraction for M4 Cloudflare Realtime SFU audio-only WebRTC voice rooms.
 */
interface VoiceController {
    val connectionState: StateFlow<VoiceConnectionState>
    val isMuted: StateFlow<Boolean>

    suspend fun joinRoom(roomId: String, ticket: String)
    suspend fun leaveRoom()
    suspend fun setMuted(muted: Boolean)
}
