/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.connection

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import kotlin.math.abs
import kotlin.time.Clock

/**
 * Classifies transient transport-layer exceptions (such as Android Doze socket aborts,
 * Wi-Fi/cellular handoffs, or TCP resets) so WebSocket clients can quietly enter
 * [moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState.RECONNECTING]
 * without flashing raw English exception text in the UI status banner.
 */
object TransientTransportErrorClassifier {
    private val TRANSIENT_CLASS_NAMES = listOf(
        "SocketException",
        "SocketTimeoutException",
        "ConnectException",
        "UnknownHostException",
        "EOFException",
        "ClosedChannelException",
        "ClosedReceiveChannelException",
        "ClosedSendChannelException",
        "UnresolvedAddressException",
        "HttpRequestTimeoutException",
        "ConnectTimeoutException",
        "ProtocolException",
        "StreamResetException",
    )

    private val TRANSIENT_MESSAGE_SNIPPETS = listOf(
        "software caused connection abort",
        "software caused connection closed",
        "connection reset",
        "broken pipe",
        "connection abort",
        "connection closed",
        "eof",
        "unexpected end of stream",
        "closedchannel",
        "timed out",
        "timeout",
        "failed to connect",
        "unable to resolve host",
        "network is unreachable",
        "no route to host",
        "connection refused",
        "socket closed",
        "stream was reset",
        "cancelled",
    )

    fun isTransient(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 6) {
            val simpleName = current::class.simpleName.orEmpty()
            if (TRANSIENT_CLASS_NAMES.any { simpleName.contains(it, ignoreCase = true) }) {
                return true
            }
            if (isTransientMessage(current.message)) {
                return true
            }
            current = current.cause
            depth += 1
        }
        return false
    }

    fun isTransientMessage(message: String?): Boolean {
        if (message.isNullOrBlank()) return false
        val lower = message.lowercase()
        return TRANSIENT_MESSAGE_SNIPPETS.any { it in lower }
    }
}

/**
 * Shared per-session coordinator that adapts Twilight Light's multi-room public WebSocket
 * connections to Nightcord's per-IP public-room leaky bucket (burst = 4, refill = 1 / 5s).
 *
 * - High-priority requests (initial connect for the currently viewed public room) proceed
 *   immediately unless a recent `rate_limited` cooldown is active.
 * - Background public room connects AND all 4-minute public-room lease renewals are strictly
 *   spaced by at least [minIntervalMs] (default 5,500ms) so multiple rooms never collide.
 */
class PublicRoomConnectPacer(
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
    private val renewalJitterMaxMs: Long = DEFAULT_RENEWAL_JITTER_MAX_MS,
    private val clockMs: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val delayFn: suspend (Long) -> Unit = { delay(it) },
) {
    private val mutex = Mutex()
    private var nextBackgroundSlotMs: Long = 0L
    private var rateLimitedUntilMs: Long = 0L

    /**
     * Suspends until the caller is permitted to send a public-room auth frame.
     */
    suspend fun acquirePermit(
        roomId: String,
        highPriority: Boolean,
        isRenewal: Boolean,
    ) {
        while (true) {
            val decision = mutex.withLock {
                val now = clockMs()
                if (rateLimitedUntilMs > now) {
                    PermitDecision(waitMs = rateLimitedUntilMs - now, reserved = false)
                } else if (highPriority && !isRenewal) {
                    nextBackgroundSlotMs = maxOf(nextBackgroundSlotMs, now + minIntervalMs)
                    PermitDecision(waitMs = 0L, reserved = true)
                } else {
                    val slot = maxOf(now, nextBackgroundSlotMs)
                    nextBackgroundSlotMs = slot + minIntervalMs
                    PermitDecision(waitMs = (slot - now).coerceAtLeast(0L), reserved = true)
                }
            }

            if (decision.waitMs <= 0L) {
                if (decision.reserved) return
                continue
            }

            TwilightLogBuffer.debug(
                "ConnectPacer",
                "Pacing public room '$roomId' (high=$highPriority, renewal=$isRenewal) for ${decision.waitMs}ms",
            )
            delayFn(decision.waitMs)

            if (decision.reserved) {
                val extraCooldown = mutex.withLock {
                    (rateLimitedUntilMs - clockMs()).coerceAtLeast(0L)
                }
                if (extraCooldown <= 0L) return
                delayFn(extraCooldown)
                return
            }
        }
    }

    /**
     * Records a server `rate_limited` response (e.g. close code 1013 / error `rate_limited`),
     * pausing subsequent permits until the cooldown expires.
     */
    suspend fun recordRateLimited(retryAfterSeconds: Int?) {
        val cooldownMs = ((retryAfterSeconds?.toLong() ?: DEFAULT_RATE_LIMIT_RETRY_SEC)
            .coerceIn(1L, MAX_RATE_LIMIT_RETRY_SEC)) * 1_000L
        mutex.withLock {
            val now = clockMs()
            val until = now + cooldownMs
            if (until > rateLimitedUntilMs) {
                rateLimitedUntilMs = until
            }
            if (until > nextBackgroundSlotMs) {
                nextBackgroundSlotMs = until
            }
        }
        TwilightLogBuffer.warn("ConnectPacer", "Public room rate-limited; pausing permits for ${cooldownMs}ms")
    }

    /**
     * Returns a deterministic per-room stagger offset (`0..renewalJitterMaxMs`) subtracted from
     * lease renewal wait times so concurrently connected rooms spread out their 4-minute renewals.
     */
    fun renewalStaggerOffsetMs(roomId: String): Long {
        if (renewalJitterMaxMs <= 0L) return 0L
        val hash = abs(roomId.hashCode().toLong())
        return hash % renewalJitterMaxMs
    }

    private data class PermitDecision(
        val waitMs: Long,
        val reserved: Boolean,
    )

    companion object {
        const val DEFAULT_MIN_INTERVAL_MS = 5_500L
        const val DEFAULT_RENEWAL_JITTER_MAX_MS = 18_000L
        const val DEFAULT_RATE_LIMIT_RETRY_SEC = 6L
        const val MAX_RATE_LIMIT_RETRY_SEC = 60L
    }
}
