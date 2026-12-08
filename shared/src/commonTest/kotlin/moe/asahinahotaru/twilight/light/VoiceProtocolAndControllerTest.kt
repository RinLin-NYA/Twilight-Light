/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.core.voice.AudioDeviceInfo
import moe.asahinahotaru.twilight.light.core.voice.AudioFlowStats
import moe.asahinahotaru.twilight.light.core.voice.GatheredDescription
import moe.asahinahotaru.twilight.light.core.voice.PeerConnectionStatus
import moe.asahinahotaru.twilight.light.core.voice.VoiceMediaEngine
import moe.asahinahotaru.twilight.light.core.voice.VoicePublisherSession
import moe.asahinahotaru.twilight.light.core.voice.VoiceReceiverSession
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomServerEvent
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceIceServer
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceMemberSnapshot
import moe.asahinahotaru.twilight.light.protocol.voice.VoicePresenceSnapshot
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceProtocol
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceRestClient
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceSessionController
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceSessionDescription
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class VoiceProtocolAndControllerTest {

    @Test
    fun voiceProtocolTokensSdpValidationAndDtxPatching() {
        val token = VoiceProtocol.generateCapabilityToken()
        assertTrue(Regex("^[a-f0-9]{64}$").matches(token))

        val id = VoiceProtocol.generateIdentifier()
        assertTrue(Regex("^[a-zA-Z0-9_-]{16,80}$").matches(id))

        val validOffer = listOf(
            "v=0",
            "o=- 1 2 IN IP4 127.0.0.1",
            "s=-",
            "t=0 0",
            "m=audio 9 UDP/TLS/RTP/SAVPF 111",
            "a=mid:0",
            "a=sendonly",
            "a=rtpmap:111 opus/48000/2",
            "a=fmtp:111 minptime=10;useinbandfec=1",
            "a=candidate:1 1 udp 2122260223 192.168.1.2 50000 typ host",
            "a=candidate:2 1 udp 1686052607 1.2.3.4 50001 typ srflx",
            "a=candidate:3 1 udp 41885439 5.6.7.8 50002 typ relay",
        ).joinToString("\r\n")

        assertTrue(VoiceProtocol.validatePublishOfferSdp(validOffer))
        assertEquals("0", VoiceProtocol.extractFirstAudioMid(validOffer))

        val candidates = VoiceProtocol.inspectGatheredCandidates(validOffer)
        assertEquals(3, candidates.total)
        assertTrue(candidates.hasOptimalPair)

        // Reject video or sendrecv
        assertFalse(VoiceProtocol.validatePublishOfferSdp(validOffer.replace("a=sendonly", "a=sendrecv")))
        assertFalse(VoiceProtocol.validatePublishOfferSdp("$validOffer\r\nm=video 9 UDP/TLS/RTP/SAVPF 96"))

        // Opus DTX patching replaces existing fmtp and adds when absent
        val patched = VoiceProtocol.ensureOpusDtx(validOffer)
        assertTrue(patched.contains("a=fmtp:111 minptime=10;useinbandfec=1;usedtx=1"))

        val answerWithoutFmtp = "v=0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=rtpmap:111 opus/48000/2"
        val patchedNoFmtp = VoiceProtocol.ensureOpusDtx(answerWithoutFmtp)
        assertTrue(patchedNoFmtp.contains("a=fmtp:111 usedtx=1"))
    }

    @Test
    fun chatRoomProtocolParsesVoiceTicketAndStateFrames() {
        val ticketEvent = ChatRoomProtocol.parseServerFrame(
            """{"type":"voice:ticket","requestId":"vt_1234567890123456","ticket":"${"a".repeat(64)}"}""",
        )
        val parsedTicket = assertIs<ChatRoomServerEvent.VoiceTicketResult>(ticketEvent)
        assertEquals("vt_1234567890123456", parsedTicket.requestId)
        assertEquals("a".repeat(64), parsedTicket.ticket)

        val stateEvent = ChatRoomProtocol.parseServerFrame(
            """
            {
              "type": "voice:state",
              "snapshot": {
                "revision": 7,
                "members": [
                  {
                    "memberId": "mem-1",
                    "user": {"id": "sekai:u1", "displayName": "Kanade", "authenticated": true},
                    "publishing": true,
                    "publicationVersion": "pub-v1",
                    "microphone": true
                  }
                ],
                "departures": []
              }
            }
            """.trimIndent(),
        )
        val parsedState = assertIs<ChatRoomServerEvent.VoiceStateChanged>(stateEvent)
        assertEquals(7L, parsedState.snapshot.revision)
        assertEquals(1, parsedState.snapshot.members.size)
        assertEquals("Kanade", parsedState.snapshot.members[0].user.displayName)
        assertTrue(parsedState.snapshot.members[0].publishing)
    }

    @Test
    fun voiceSessionControllerEndToEndJoinPublishReceiveAndLeave() = runTest {
        val seenActions = mutableListOf<String>()
        val validOfferSdp = "v=0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=mid:0\r\na=sendonly\r\na=rtpmap:111 opus/48000/2\r\na=candidate:1 1 udp 1 1.1.1.1 9 typ relay"
        val sfuAnswerSdp = "v=0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=recvonly\r\na=rtpmap:111 opus/48000/2"
        val sfuRecvOfferSdp = "v=0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=mid:0\r\na=sendonly\r\na=rtpmap:111 opus/48000/2"

        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            val action = path.substringAfter("/voice/")
            seenActions.add("${request.method.value}:$action")
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (action) {
                "config" -> respond(
                    content = """{"enabled":true,"capacity":8,"loginRequired":true}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "join" -> respond(
                    content = """
                        {
                          "memberId":"mem-self",
                          "authUntil":4102444800000,
                          "expiresAt":4102444800000,
                          "heartbeatEveryMs":60000,
                          "usage":{"sampledAt":1,"daily":{"usedMinutes":10,"reservedMinutes":1,"limitMinutes":240,"resetsAt":4102444800000}},
                          "snapshot":{"revision":1,"members":[{"memberId":"mem-self","user":{"id":"sekai:me","displayName":"RinLin","authenticated":true},"publishing":false,"microphone":false}],"departures":[]}
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "ice" -> respond(
                    content = """{"iceServers":[{"urls":["stun:stun.cloudflare.com:3478"]}],"iceExpiresAt":4102444800000}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "publisher/start" -> respond(
                    content = """
                        {
                          "iceServers":[{"urls":["stun:stun.cloudflare.com:3478"]}],
                          "iceExpiresAt":4102444800000,
                          "operationId":"op-pub-1",
                          "generation":1,
                          "sessionDescription":{"type":"answer","sdp":${kotlinx.serialization.json.JsonPrimitive(sfuAnswerSdp)}},
                          "tracks":[{"mid":"0","memberId":"mem-self"}]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "publisher/ready" -> respond(
                    content = """{"ready":true,"snapshot":{"revision":2,"members":[{"memberId":"mem-self","user":{"id":"sekai:me","displayName":"RinLin","authenticated":true},"publishing":true,"publicationVersion":"pub-1","microphone":true}],"departures":[]}}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "publisher/stop" -> respond(
                    content = """{"stopped":true}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "subscriptions" -> respond(
                    content = """
                        {
                          "iceServers":[{"urls":["stun:stun.cloudflare.com:3478"]}],
                          "iceExpiresAt":4102444800000,
                          "operationId":"op-sub-1",
                          "generation":1,
                          "sessionDescription":{"type":"offer","sdp":${kotlinx.serialization.json.JsonPrimitive(sfuRecvOfferSdp)}},
                          "tracks":[{"mid":"0","memberId":"mem-peer"}]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "renegotiate" -> respond(
                    content = """{"ready":true}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                "leave" -> respond(
                    content = """{"cleanupState":"complete"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                else -> respond("""{"code":"unknown_operation"}""", HttpStatusCode.NotFound, jsonHeaders)
            }
        }

        val fakeMedia = FakeVoiceMediaEngine(validOfferSdp)
        val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val httpClient = HttpClient(mockEngine)
        val controller = VoiceSessionController(
            scope = controllerScope,
            restClient = VoiceRestClient(),
            mediaEngine = fakeMedia,
        )
        val server = OfficialServerPresets.NIGHTCORD

        try {
            controller.discover(httpClient, server, "nightcord-default")
            waitUntil { controller.state.value.available }
            assertTrue(controller.state.value.available)

            controller.join(
                httpClient = httpClient,
                server = server,
                roomId = "nightcord-default",
                userId = "sekai:me",
                isAuthenticated = true,
                sendTicketRequest = { reqId ->
                    controllerScope.launch {
                        controller.onTicketResult(reqId, "b".repeat(64), null)
                    }
                    true
                },
            )
            waitUntil { controller.state.value.joined }
            assertEquals("mem-self", controller.state.value.selfMemberId)
            assertFalse(controller.state.value.microphone)

            // Unmute microphone -> publishes with Opus DTX patched answer
            controller.toggleMicrophone()
            waitUntil { controller.state.value.microphone }
            assertNotNull(fakeMedia.lastPublisherRemoteAnswer)
            assertTrue(fakeMedia.lastPublisherRemoteAnswer!!.sdp.contains("usedtx=1"))

            // Remote peer starts publishing -> receiver reconciles & subscribes
            controller.onVoicePresenceSnapshot(
                VoicePresenceSnapshot(
                    revision = 3L,
                    members = listOf(
                        VoiceMemberSnapshot(
                            memberId = "mem-self",
                            user = ChatUserProfile(id = "sekai:me", displayName = "RinLin", authenticated = true),
                            publishing = true,
                            publicationVersion = "pub-1",
                            microphone = true,
                        ),
                        VoiceMemberSnapshot(
                            memberId = "mem-peer",
                            user = ChatUserProfile(id = "sekai:peer", displayName = "Mafuyu", authenticated = true),
                            publishing = true,
                            publicationVersion = "pub-peer-1",
                            microphone = true,
                        ),
                    ),
                ),
            )
            waitUntil { seenActions.contains("POST:renegotiate") }
            controller.setMemberVolume("mem-peer", 0.7f)
            controller.toggleOutputMute()
            assertEquals(0.7f, fakeMedia.lastReceiver?.lastMemberVolume)
            assertEquals(true, fakeMedia.lastReceiver?.lastMasterMuted)

            // Mute -> stops publisher cleanly
            controller.toggleMicrophone()
            waitUntil { !controller.state.value.microphone && seenActions.contains("POST:publisher/stop") }

            // Leave -> sends POST /leave
            controller.leave()
            assertFalse(controller.state.value.joined)
            assertTrue(seenActions.contains("POST:leave"))
        } finally {
            controller.close()
            httpClient.close()
            controllerScope.cancel()
        }
    }

    private suspend fun waitUntil(timeoutMs: Long = 5_000L, predicate: () -> Boolean) {
        val steps = (timeoutMs / 25L).toInt()
        repeat(steps) {
            if (predicate()) return
            withContext(Dispatchers.Default) { delay(25L) }
        }
        assertTrue(predicate(), "Timed out waiting for expected voice controller state")
    }
}

private class FakeVoiceMediaEngine(
    private val offerSdp: String,
) : VoiceMediaEngine {
    override val isSupported: Boolean = true
    var lastPublisherRemoteAnswer: VoiceSessionDescription? = null
    var lastReceiver: FakeReceiverSession? = null

    override fun listInputDevices(): List<AudioDeviceInfo> = listOf(AudioDeviceInfo("mic-1", "Test Mic"))
    override fun listOutputDevices(): List<AudioDeviceInfo> = listOf(AudioDeviceInfo("spk-1", "Test Speaker"))
    override fun selectInputDevice(deviceId: String?): Boolean = true
    override fun selectOutputDevice(deviceId: String?): Boolean = true

    override suspend fun createPublisher(
        iceServers: List<VoiceIceServer>,
        inputDeviceId: String?,
        fullGather: Boolean,
        maxBitrateBps: Int,
    ): VoicePublisherSession = object : VoicePublisherSession {
        private val _state = MutableStateFlow(PeerConnectionStatus.CONNECTED)
        override val connectionState: StateFlow<PeerConnectionStatus> = _state.asStateFlow()
        override val mid: String = "0"
        override val gatheredOffer: GatheredDescription = GatheredDescription(
            description = VoiceSessionDescription("offer", offerSdp),
            gatheredEarly = false,
        )
        override suspend fun setRemoteAnswer(answer: VoiceSessionDescription) {
            lastPublisherRemoteAnswer = answer
        }
        override fun setMicrophoneEnabled(enabled: Boolean) = Unit
        override fun updateIceServers(iceServers: List<VoiceIceServer>) = Unit
        override suspend fun getAudioStats(outbound: Boolean): AudioFlowStats = AudioFlowStats(packetsCount = 12L, localAudioLevel = 0.05)
        override fun close() { _state.value = PeerConnectionStatus.CLOSED }
    }

    override suspend fun createReceiver(
        iceServers: List<VoiceIceServer>,
        remoteOffer: VoiceSessionDescription,
        midToMemberId: Map<String, String>,
        masterVolume: Float,
        masterMuted: Boolean,
        memberVolumes: Map<String, Float>,
        fullGather: Boolean,
    ): VoiceReceiverSession = FakeReceiverSession().also { lastReceiver = it }

    override fun dispose() = Unit
}

private class FakeReceiverSession : VoiceReceiverSession {
    private val _state = MutableStateFlow(PeerConnectionStatus.CONNECTED)
    override val connectionState: StateFlow<PeerConnectionStatus> = _state.asStateFlow()
    override val gatheredAnswer: GatheredDescription = GatheredDescription(
        description = VoiceSessionDescription("answer", "v=0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=recvonly"),
        gatheredEarly = false,
    )
    var lastMemberVolume: Float? = null
    var lastMasterMuted: Boolean? = null

    override fun setMemberVolume(memberId: String, volume: Float) {
        lastMemberVolume = volume
    }

    override fun setMasterOutputVolume(volume: Float, muted: Boolean) {
        lastMasterMuted = muted
    }

    override fun updateIceServers(iceServers: List<VoiceIceServer>) = Unit
    override suspend fun getAudioStats(outbound: Boolean): AudioFlowStats = AudioFlowStats(
        packetsCount = 24L,
        inboundAudioLevelsByMid = mapOf("0" to 0.08),
    )
    override fun close() { _state.value = PeerConnectionStatus.CLOSED }
}
