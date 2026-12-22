/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.domain.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomServerEvent
import moe.asahinahotaru.twilight.light.protocol.dm.DmMessagesResponse
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomMessage
import moe.asahinahotaru.twilight.light.storage.createPlatformDbLock
import moe.asahinahotaru.twilight.light.storage.withLock

data class ForwardCatchUpOutcome(
    val continuingForward: Boolean,
    val nextCursor: Long?,
    val pagesFetched: Int,
    val truncated: Boolean = false,
)

private data class ForwardTrackState(
    var lastCursor: Long = 0L,
    var pagesFetched: Int = 0,
    var totalMessages: Int = 0,
)

/**
 * Coordinates seamless, multi-page forward history catch-up across Public Rooms,
 * Managed Rooms, and Direct Messages with per-channel cancellation and strict cursor
 * progress guards.
 */
class HistorySyncCoordinator(
    private val publicThrottleMs: Long = DEFAULT_PUBLIC_THROTTLE_MS,
    private val managedThrottleMs: Long = DEFAULT_MANAGED_THROTTLE_MS,
    private val dmThrottleMs: Long = DEFAULT_DM_THROTTLE_MS,
) {
    private val lock = createPlatformDbLock()
    private val activeJobs = mutableMapOf<String, Job>()
    private val publicTracks = mutableMapOf<String, ForwardTrackState>()
    private val managedTracks = mutableMapOf<String, ForwardTrackState>()

    fun resetPublicRoom(roomId: String, initialCursor: Long = 0L) {
        val key = publicKey(roomId)
        lock.withLock {
            activeJobs.remove(key)?.cancel()
            publicTracks[roomId] = ForwardTrackState(lastCursor = initialCursor)
        }
        TwilightLogBuffer.debug("HistorySync", "Reset public room '$roomId' catch-up cursor=$initialCursor")
    }

    fun resetManagedRoom(roomId: String, initialAfterSeq: Long = 0L) {
        val key = managedKey(roomId)
        lock.withLock {
            activeJobs.remove(key)?.cancel()
            managedTracks[roomId] = ForwardTrackState(lastCursor = initialAfterSeq)
        }
        TwilightLogBuffer.debug("HistorySync", "Reset managed room '$roomId' catch-up cursor=$initialAfterSeq")
    }

    /**
     * Handles a public room [ChatRoomServerEvent.HistoryPage]. When [event.direction] == `"after"`,
     * continues paginating forward with a 120ms throttle (respecting Nightcord's 100ms server throttle)
     * until [event.hasMore] is false, the cursor stops advancing, or [MAX_PUBLIC_CATCHUP_PAGES] is reached.
     *
     * Never issues a backward `before` request when [event.truncated] is true.
     */
    fun onPublicHistoryPage(
        scope: CoroutineScope,
        roomId: String,
        event: ChatRoomServerEvent.HistoryPage,
        requestNextAfter: suspend (afterTs: Long) -> String?,
    ): ForwardCatchUpOutcome {
        if (event.errorCode != null) {
            TwilightLogBuffer.warn("HistorySync", "Public room '$roomId' history error: ${event.errorCode}")
            return ForwardCatchUpOutcome(continuingForward = false, nextCursor = null, pagesFetched = 0)
        }
        if (event.direction != "after") {
            return ForwardCatchUpOutcome(
                continuingForward = false,
                nextCursor = null,
                pagesFetched = 0,
                truncated = event.truncated,
            )
        }

        if (event.truncated) {
            TwilightLogBuffer.warn(
                "HistorySync",
                "Public room '$roomId' server history was pruned past local cache " +
                    "(oldest=${event.oldestTimestamp}, latest=${event.latestTimestamp}); continuing forward catch-up",
            )
        }

        val pageMaxTs = event.messages.maxOfOrNull { it.timestamp } ?: 0L
        val key = publicKey(roomId)

        val decision = lock.withLock {
            val track = publicTracks.getOrPut(roomId) { ForwardTrackState() }
            if (track.pagesFetched == 0) {
                TwilightLogBuffer.info(
                    "HistorySync",
                    "Public room '$roomId' forward catch-up started (initialPage=${event.messages.size}, more=${event.hasMore}, truncated=${event.truncated})",
                )
            }
            track.pagesFetched += 1
            track.totalMessages += event.messages.size
            val prevCursor = track.lastCursor
            val canAdvance = event.hasMore &&
                pageMaxTs > prevCursor &&
                track.pagesFetched < MAX_PUBLIC_CATCHUP_PAGES
            if (pageMaxTs > track.lastCursor) {
                track.lastCursor = pageMaxTs
            }
            Triple(canAdvance, track.pagesFetched, track.totalMessages)
        }

        val (canAdvance, pagesFetched, totalMessages) = decision
        if (!canAdvance) {
            if (event.hasMore && pagesFetched >= MAX_PUBLIC_CATCHUP_PAGES) {
                TwilightLogBuffer.warn(
                    "HistorySync",
                    "Public room '$roomId' reached safety cap ($MAX_PUBLIC_CATCHUP_PAGES pages, $totalMessages msgs)",
                )
            } else {
                TwilightLogBuffer.info(
                    "HistorySync",
                    "Public room '$roomId' forward catch-up complete ($pagesFetched pages, $totalMessages msgs)",
                )
            }
            return ForwardCatchUpOutcome(
                continuingForward = false,
                nextCursor = null,
                pagesFetched = pagesFetched,
                truncated = event.truncated,
            )
        }

        val nextJob = scope.launch {
            try {
                if (publicThrottleMs > 0L) delay(publicThrottleMs)
                val reqId = requestNextAfter(pageMaxTs)
                if (reqId == null) {
                    TwilightLogBuffer.warn(
                        "HistorySync",
                        "Public room '$roomId' failed to send next forward history page (after=$pageMaxTs)",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TwilightLogBuffer.error(
                    "HistorySync",
                    "Public room '$roomId' forward catch-up request error: ${e.message}",
                    e,
                )
            }
        }
        lock.withLock {
            activeJobs.put(key, nextJob)?.cancel()
        }
        return ForwardCatchUpOutcome(
            continuingForward = true,
            nextCursor = pageMaxTs,
            pagesFetched = pagesFetched,
            truncated = event.truncated,
        )
    }

    /**
     * Handles a managed room `ready` or `history` page. When [isForwardSync] is true and [hasMore]
     * is true, continues requesting `afterSeq = pageMaxSeq` with a 120ms delay until fully caught up.
     */
    fun onManagedRoomHistoryPage(
        scope: CoroutineScope,
        roomId: String,
        messages: List<ManagedRoomMessage>,
        hasMore: Boolean,
        isForwardSync: Boolean,
        requestNextAfterSeq: suspend (afterSeq: Long) -> Boolean,
    ): ForwardCatchUpOutcome {
        if (!isForwardSync) {
            return ForwardCatchUpOutcome(continuingForward = false, nextCursor = null, pagesFetched = 0)
        }

        val pageMaxSeq = messages.maxOfOrNull { it.seq } ?: 0L
        val key = managedKey(roomId)

        val decision = lock.withLock {
            val track = managedTracks.getOrPut(roomId) { ForwardTrackState() }
            if (track.pagesFetched == 0) {
                TwilightLogBuffer.info(
                    "HistorySync",
                    "Managed room '$roomId' forward catch-up started (page=${messages.size}, more=$hasMore)",
                )
            }
            track.pagesFetched += 1
            track.totalMessages += messages.size
            val prevCursor = track.lastCursor
            val canAdvance = hasMore &&
                pageMaxSeq > prevCursor &&
                track.pagesFetched < MAX_UNLIMITED_CATCHUP_PAGES
            if (pageMaxSeq > track.lastCursor) {
                track.lastCursor = pageMaxSeq
            }
            Triple(canAdvance, track.pagesFetched, track.totalMessages)
        }

        val (canAdvance, pagesFetched, totalMessages) = decision
        if (!canAdvance) {
            TwilightLogBuffer.info(
                "HistorySync",
                "Managed room '$roomId' forward catch-up complete ($pagesFetched pages, $totalMessages msgs)",
            )
            return ForwardCatchUpOutcome(
                continuingForward = false,
                nextCursor = null,
                pagesFetched = pagesFetched,
            )
        }

        val nextJob = scope.launch {
            try {
                if (managedThrottleMs > 0L) delay(managedThrottleMs)
                val sent = requestNextAfterSeq(pageMaxSeq)
                if (!sent) {
                    TwilightLogBuffer.warn(
                        "HistorySync",
                        "Managed room '$roomId' failed to request next forward page (afterSeq=$pageMaxSeq)",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TwilightLogBuffer.error(
                    "HistorySync",
                    "Managed room '$roomId' forward catch-up request error: ${e.message}",
                    e,
                )
            }
        }
        lock.withLock {
            activeJobs.put(key, nextJob)?.cancel()
        }
        return ForwardCatchUpOutcome(
            continuingForward = true,
            nextCursor = pageMaxSeq,
            pagesFetched = pagesFetched,
        )
    }

    /**
     * Continues paginating Managed Room revision (`changesAfter`) and reaction (`reactionsAfter`)
     * cursors with a 120ms throttle whenever `moreChanges` or `moreReactions` is true.
     */
    fun onManagedRoomCursorSync(
        scope: CoroutineScope,
        roomId: String,
        changeCursor: Long,
        moreChanges: Boolean,
        reactionCursor: Long,
        moreReactions: Boolean,
        requestNextCursors: suspend (changesAfter: Long?, reactionsAfter: Long?) -> Boolean,
    ) {
        if (!moreChanges && !moreReactions) return
        val key = "${managedKey(roomId)}:cursors"
        val nextJob = scope.launch {
            try {
                if (managedThrottleMs > 0L) delay(managedThrottleMs)
                val sent = requestNextCursors(
                    if (moreChanges) changeCursor else null,
                    if (moreReactions) reactionCursor else null,
                )
                if (!sent) {
                    TwilightLogBuffer.warn("HistorySync", "Managed room '$roomId' failed to send cursor sync request")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TwilightLogBuffer.warn("HistorySync", "Managed room '$roomId' cursor sync error: ${e.message}")
            }
        }
        lock.withLock {
            activeJobs.put(key, nextJob)?.cancel()
        }
    }

    /**
     * Runs a cancellable forward catch-up loop for a DM conversation until `more == false`
     * (and `moreChanges == false` when syncing revisions) or cursors stop advancing.
     */
    fun syncDmForward(
        scope: CoroutineScope,
        conversationId: String,
        initialAfterSeq: Long?,
        fetchPage: suspend (afterSeq: Long?) -> DmMessagesResponse,
        onPageLoaded: suspend (resp: DmMessagesResponse, isForward: Boolean) -> Unit,
        onCompleted: suspend (highestSeq: Long) -> Unit = {},
        onError: suspend (Exception) -> Unit = {},
    ): Job = syncDmForwardWithChanges(
        scope = scope,
        conversationId = conversationId,
        initialAfterSeq = initialAfterSeq,
        initialChangesAfter = null,
        fetchPage = { afterSeq, _ -> fetchPage(afterSeq) },
        onPageLoaded = onPageLoaded,
        onCompleted = { highestSeq, _ -> onCompleted(highestSeq) },
        onError = onError,
    )

    fun syncDmForwardWithChanges(
        scope: CoroutineScope,
        conversationId: String,
        initialAfterSeq: Long?,
        initialChangesAfter: Long?,
        fetchPage: suspend (afterSeq: Long?, changesAfter: Long?) -> DmMessagesResponse,
        onPageLoaded: suspend (resp: DmMessagesResponse, isForward: Boolean) -> Unit,
        onCompleted: suspend (highestSeq: Long, finalChangeCursor: Long) -> Unit = { _, _ -> },
        onError: suspend (Exception) -> Unit = {},
    ): Job {
        val key = dmKey(conversationId)
        val job = scope.launch {
            try {
                val startSeq = initialAfterSeq ?: 0L
                var changeCursor: Long = initialChangesAfter ?: 0L
                var requestChanges = initialChangesAfter != null

                if (startSeq <= 0L) {
                    TwilightLogBuffer.debug("HistorySync", "DM '$conversationId' initial latest-window fetch")
                    val resp = fetchPage(null, if (requestChanges) changeCursor else null)
                    if (resp.changeCursor > changeCursor) changeCursor = resp.changeCursor
                    onPageLoaded(resp, false)
                    var highestSeq = maxOf(
                        resp.messages.maxOfOrNull { it.seq } ?: 0L,
                        resp.conversation?.lastSeq ?: 0L,
                    )
                    var changePages = 0
                    var moreChanges = resp.moreChanges
                    while (moreChanges && changePages < MAX_UNLIMITED_CATCHUP_PAGES) {
                        if (dmThrottleMs > 0L) delay(dmThrottleMs)
                        val cResp = fetchPage(highestSeq.coerceAtLeast(1L), changeCursor)
                        changePages += 1
                        val prevC = changeCursor
                        if (cResp.changeCursor > changeCursor) changeCursor = cResp.changeCursor
                        onPageLoaded(cResp, true)
                        moreChanges = cResp.moreChanges && changeCursor > prevC
                    }
                    onCompleted(highestSeq, changeCursor)
                    return@launch
                }

                TwilightLogBuffer.info("HistorySync", "DM '$conversationId' forward catch-up started (afterSeq=$startSeq, changesAfter=$initialChangesAfter)")
                var cursor: Long = startSeq
                var highestSeq: Long = startSeq
                var pages = 0
                var totalMessages = 0
                while (pages < MAX_UNLIMITED_CATCHUP_PAGES) {
                    val prevChangeCursor = changeCursor
                    val resp = fetchPage(cursor, if (requestChanges) changeCursor else null)
                    pages += 1
                    totalMessages += resp.messages.size
                    val pageMaxSeq = resp.messages.maxOfOrNull { it.seq } ?: 0L
                    if (pageMaxSeq > highestSeq) highestSeq = pageMaxSeq
                    val convLastSeq = resp.conversation?.lastSeq ?: 0L
                    if (convLastSeq > highestSeq) highestSeq = convLastSeq
                    if (resp.changeCursor > changeCursor) changeCursor = resp.changeCursor

                    onPageLoaded(resp, true)

                    val advancedMessages = resp.more && pageMaxSeq > cursor
                    val advancedChanges = resp.moreChanges && changeCursor > prevChangeCursor
                    if (advancedMessages) cursor = pageMaxSeq
                    requestChanges = advancedChanges

                    if (!advancedMessages && !advancedChanges) {
                        break
                    }
                    if (dmThrottleMs > 0L) delay(dmThrottleMs)
                }
                TwilightLogBuffer.info(
                    "HistorySync",
                    "DM '$conversationId' forward catch-up complete ($pages pages, $totalMessages msgs, highestSeq=$highestSeq, changeCursor=$changeCursor)",
                )
                onCompleted(highestSeq, changeCursor)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TwilightLogBuffer.error("HistorySync", "DM '$conversationId' forward catch-up failed: ${e.message}", e)
                onError(e)
            }
        }
        lock.withLock {
            activeJobs.put(key, job)?.cancel()
        }
        return job
    }

    fun cancelPublicRoom(roomId: String) = cancelChannel(publicKey(roomId))

    fun cancelManagedRoom(roomId: String) = cancelChannel(managedKey(roomId))

    fun cancelDm(conversationId: String) = cancelChannel(dmKey(conversationId))

    fun cancelChannel(channelKey: String) {
        lock.withLock {
            activeJobs.remove(channelKey)?.cancel()
        }
    }

    fun cancelAll() {
        lock.withLock {
            activeJobs.values.forEach { it.cancel() }
            activeJobs.clear()
            publicTracks.clear()
            managedTracks.clear()
        }
    }

    companion object {
        const val DEFAULT_PUBLIC_THROTTLE_MS = 120L
        const val DEFAULT_MANAGED_THROTTLE_MS = 120L
        const val DEFAULT_DM_THROTTLE_MS = 100L
        const val MAX_PUBLIC_CATCHUP_PAGES = 15
        const val MAX_UNLIMITED_CATCHUP_PAGES = 10_000

        private fun publicKey(roomId: String) = "pub:$roomId"
        private fun managedKey(roomId: String) = "mgd:$roomId"
        private fun dmKey(conversationId: String) = "dm:$conversationId"
    }
}
