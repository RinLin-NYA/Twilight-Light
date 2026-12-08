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

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import kotlin.random.Random

@Serializable
data class VoiceRoomConfig(
    val enabled: Boolean = false,
    val capacity: Int = 8,
    val loginRequired: Boolean = true,
)

@Serializable
data class VoiceMemberSnapshot(
    val memberId: String,
    val user: ChatUserProfile,
    val publishing: Boolean = false,
    val publicationVersion: String? = null,
    val microphone: Boolean = false,
)

@Serializable
data class VoiceDeparture(
    val memberId: String,
    val code: String,
)

@Serializable
data class VoicePresenceSnapshot(
    val revision: Long = 0L,
    val members: List<VoiceMemberSnapshot> = emptyList(),
    val departures: List<VoiceDeparture> = emptyList(),
)

@Serializable
data class VoiceQuotaMeter(
    val usedMinutes: Double = 0.0,
    val reservedMinutes: Double = 0.0,
    val limitMinutes: Double = 0.0,
    val resetsAt: Long = 0L,
)

@Serializable
data class VoiceUsageInfo(
    val sampledAt: Long = 0L,
    val monthly: VoiceQuotaMeter? = null,
    val daily: VoiceQuotaMeter? = null,
)

@Serializable
data class VoiceIceServer(
    val urls: List<String>,
    val username: String? = null,
    val credential: String? = null,
)

@Serializable
data class VoiceIceConfig(
    val iceServers: List<VoiceIceServer>,
    val iceExpiresAt: Long,
)

@Serializable
data class VoiceSessionDescription(
    val type: String,
    val sdp: String,
)

@Serializable
data class VoiceTrackMapping(
    val mid: String,
    val memberId: String,
)

data class VoiceJoinResponse(
    val memberId: String,
    val authUntil: Long,
    val expiresAt: Long,
    val heartbeatEveryMs: Long,
    val usage: VoiceUsageInfo?,
    val snapshot: VoicePresenceSnapshot,
)

data class VoicePublishStartResponse(
    val iceServers: List<VoiceIceServer>,
    val iceExpiresAt: Long,
    val operationId: String,
    val generation: Int,
    val sessionDescription: VoiceSessionDescription,
    val tracks: List<VoiceTrackMapping>,
)

data class VoiceSubscriptionsResponse(
    val empty: Boolean,
    val iceServers: List<VoiceIceServer> = emptyList(),
    val iceExpiresAt: Long = 0L,
    val operationId: String = "",
    val generation: Int = 0,
    val sessionDescription: VoiceSessionDescription? = null,
    val tracks: List<VoiceTrackMapping> = emptyList(),
)

data class VoiceReadyResponse(
    val ready: Boolean,
    val snapshot: VoicePresenceSnapshot?,
)

data class VoicePublisherStateResponse(
    val microphone: Boolean,
    val sequence: Int,
    val snapshot: VoicePresenceSnapshot?,
)

class VoiceApiException(
    val code: String,
    val httpStatus: Int = 0,
    message: String = code,
) : Exception(message)

/**
 * Pure protocol helpers for Nightcord VoiceRoom & Cloudflare Realtime SFU audio sessions.
 */
object VoiceProtocol {
    private val HEX_CHARS = "0123456789abcdef".toCharArray()
    private val ID_CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-".toCharArray()
    private val OPUS_RTPMAP_REGEX = Regex("""^a=rtpmap:(\d+)\s+opus/48000(?:/\d+)?$""", RegexOption.IGNORE_CASE)
    private val FMTP_REGEX = Regex("""^a=fmtp:(\d+)\s+(.*)$""")
    private val MID_REGEX = Regex("""^a=mid:([a-zA-Z0-9_-]{1,16})$""")
    private val SENDONLY_REGEX = Regex("""^a=sendonly$""")
    private val OPUS_48K_REGEX = Regex("""opus/48000/""", RegexOption.IGNORE_CASE)

    /** Generates a 64-character lowercase hex capability bearer token. */
    fun generateCapabilityToken(random: Random = Random.Default): String =
        CharArray(64) { HEX_CHARS[random.nextInt(HEX_CHARS.size)] }.concatToString()

    /** Generates a server-compliant operation/client identifier (`^[a-zA-Z0-9_-]{16,80}$`). */
    fun generateIdentifier(prefix: String = "tlv_", random: Random = Random.Default): String {
        val sb = StringBuilder(32)
        sb.append(prefix)
        while (sb.length < 32) {
            sb.append(ID_CHARS[random.nextInt(ID_CHARS.size)])
        }
        return sb.toString()
    }

    /**
     * Ensures `usedtx=1` is present in the SFU remote answer's Opus fmtp line(s)
     * so our local publisher encoder enables discontinuous transmission during silence.
     */
    fun ensureOpusDtx(sdp: String): String {
        val lines = sdp.replace("\r\n", "\n").split('\n').toMutableList()
        val opusPayloads = linkedSetOf<String>()
        for (line in lines) {
            val match = OPUS_RTPMAP_REGEX.matchEntire(line.trim())
            if (match != null) {
                opusPayloads.add(match.groupValues[1])
            }
        }
        if (opusPayloads.isEmpty()) return sdp

        val configured = hashSetOf<String>()
        for (i in lines.indices) {
            val match = FMTP_REGEX.matchEntire(lines[i].trim()) ?: continue
            val pt = match.groupValues[1]
            if (pt !in opusPayloads) continue
            val params = match.groupValues[2]
                .split(';')
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("usedtx", ignoreCase = true) }
            lines[i] = "a=fmtp:$pt ${(params + "usedtx=1").joinToString(";")}"
            configured.add(pt)
        }
        for (pt in opusPayloads) {
            if (pt in configured) continue
            val idx = lines.indexOfFirst { it.trim().startsWith("a=rtpmap:$pt ") }
            if (idx >= 0) {
                lines.add(idx + 1, "a=fmtp:$pt usedtx=1")
            }
        }
        return lines.joinToString("\r\n")
    }

    /** Extracts the first `a=mid:<id>` value from an SDP body. */
    fun extractFirstAudioMid(sdp: String): String? {
        for (rawLine in sdp.replace("\r\n", "\n").split('\n')) {
            val match = MID_REGEX.matchEntire(rawLine.trim())
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    /**
     * Validates that a publisher SDP offer satisfies Nightcord's strict audio-only server gate:
     * starts with `v=0`, has exactly one `m=audio` section, `a=sendonly`, and `opus/48000/`.
     */
    fun validatePublishOfferSdp(sdp: String): Boolean {
        if (!sdp.startsWith("v=0") || sdp.length > 32768) return false
        val normalized = sdp.replace("\r\n", "\n")
        val sections = normalized.split("\nm=").drop(1)
        if (sections.size != 1) return false
        val audioSection = sections[0]
        if (!audioSection.startsWith("audio ")) return false
        val lines = audioSection.split('\n').map { it.trim() }
        val hasSendOnly = lines.any { SENDONLY_REGEX.matches(it) }
        val hasOpus48k = OPUS_48K_REGEX.containsMatchIn(audioSection)
        return hasSendOnly && hasOpus48k
    }

    /**
     * Counts ICE candidate lines in an SDP and checks whether at least one relay and srflx
     * candidate are present (matching Nightcord's fast-gather heuristic).
     */
    fun inspectGatheredCandidates(sdp: String): GatheredCandidatesSummary {
        var total = 0
        var hasRelay = false
        var hasSrflx = false
        for (line in sdp.replace("\r\n", "\n").split('\n')) {
            val trimmed = line.trim()
            if (!trimmed.startsWith("a=candidate:")) continue
            total++
            if (trimmed.contains(" typ relay")) hasRelay = true
            if (trimmed.contains(" typ srflx")) hasSrflx = true
        }
        return GatheredCandidatesSummary(total = total, hasRelay = hasRelay, hasSrflx = hasSrflx)
    }

    fun parsePresenceSnapshot(obj: JsonObject?): VoicePresenceSnapshot {
        if (obj == null) return VoicePresenceSnapshot()
        val revision = obj["revision"]?.jsonPrimitive?.longOrNull ?: 0L
        val members = obj["members"]?.jsonArray?.mapNotNull { elem ->
            val m = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
            val memberId = m["memberId"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val userElem = m["user"] ?: return@mapNotNull null
            val user = runCatching { TwilightJson.decodeFromJsonElement<ChatUserProfile>(userElem) }.getOrNull()
                ?: return@mapNotNull null
            VoiceMemberSnapshot(
                memberId = memberId,
                user = user,
                publishing = m["publishing"]?.jsonPrimitive?.booleanOrNull == true,
                publicationVersion = m["publicationVersion"]?.jsonPrimitive?.contentOrNull,
                microphone = m["microphone"]?.jsonPrimitive?.booleanOrNull == true,
            )
        }.orEmpty()
        val departures = obj["departures"]?.jsonArray?.mapNotNull { elem ->
            val d = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
            val memberId = d["memberId"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val code = d["code"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            VoiceDeparture(memberId = memberId, code = code)
        }.orEmpty()
        return VoicePresenceSnapshot(
            revision = revision,
            members = members,
            departures = departures,
        )
    }

    fun parseIceServers(element: JsonElement?): List<VoiceIceServer> {
        val array = element as? JsonArray ?: return emptyList()
        return array.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val urlsElem = obj["urls"] ?: return@mapNotNull null
            val urls = when (urlsElem) {
                is JsonPrimitive -> listOfNotNull(urlsElem.contentOrNull?.takeIf(String::isNotBlank))
                is JsonArray -> urlsElem.mapNotNull { it.jsonPrimitive.contentOrNull?.takeIf(String::isNotBlank) }
                else -> emptyList()
            }
            if (urls.isEmpty()) return@mapNotNull null
            VoiceIceServer(
                urls = urls,
                username = obj["username"]?.jsonPrimitive?.contentOrNull,
                credential = obj["credential"]?.jsonPrimitive?.contentOrNull,
            )
        }
    }

    fun parseUsageInfo(element: JsonElement?): VoiceUsageInfo? {
        val obj = element as? JsonObject ?: return null
        fun parseMeter(meterElem: JsonElement?): VoiceQuotaMeter? {
            val m = meterElem as? JsonObject ?: return null
            return VoiceQuotaMeter(
                usedMinutes = m["usedMinutes"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                reservedMinutes = m["reservedMinutes"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                limitMinutes = m["limitMinutes"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                resetsAt = m["resetsAt"]?.jsonPrimitive?.longOrNull ?: 0L,
            )
        }
        return VoiceUsageInfo(
            sampledAt = obj["sampledAt"]?.jsonPrimitive?.longOrNull ?: 0L,
            monthly = parseMeter(obj["monthly"]),
            daily = parseMeter(obj["daily"]),
        )
    }

    fun parseSessionDescription(element: JsonElement?): VoiceSessionDescription? {
        val obj = element as? JsonObject ?: return null
        val type = obj["type"]?.jsonPrimitive?.contentOrNull ?: return null
        val sdp = obj["sdp"]?.jsonPrimitive?.contentOrNull ?: return null
        return VoiceSessionDescription(type = type, sdp = sdp)
    }

    fun parseTracks(element: JsonElement?): List<VoiceTrackMapping> {
        val arr = element as? JsonArray ?: return emptyList()
        return arr.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val mid = obj["mid"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val memberId = obj["memberId"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            VoiceTrackMapping(mid = mid, memberId = memberId)
        }
    }

    fun parseConfig(obj: JsonObject): VoiceRoomConfig = VoiceRoomConfig(
        enabled = obj["enabled"]?.jsonPrimitive?.booleanOrNull == true,
        capacity = obj["capacity"]?.jsonPrimitive?.intOrNull ?: 8,
        loginRequired = obj["loginRequired"]?.jsonPrimitive?.booleanOrNull != false,
    )
}

data class GatheredCandidatesSummary(
    val total: Int,
    val hasRelay: Boolean,
    val hasSrflx: Boolean,
) {
    val hasOptimalPair: Boolean get() = hasRelay && hasSrflx
}
