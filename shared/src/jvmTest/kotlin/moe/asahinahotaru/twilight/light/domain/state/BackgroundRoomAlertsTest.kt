/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.domain.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import moe.asahinahotaru.twilight.light.auth.guest.GuestAuthService
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthBrowserResult
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthPlatformLauncher
import moe.asahinahotaru.twilight.light.auth.oauth.SekaiPassOAuthService
import moe.asahinahotaru.twilight.light.auth.storage.SecureSecretStore
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.core.platform.AppLifecycleMonitor
import moe.asahinahotaru.twilight.light.core.platform.BackgroundKeepAliveController
import moe.asahinahotaru.twilight.light.core.platform.NetworkMonitor
import moe.asahinahotaru.twilight.light.core.platform.OsNotificationPayload
import moe.asahinahotaru.twilight.light.core.platform.PickedFile
import moe.asahinahotaru.twilight.light.core.platform.PlatformClipboardMedia
import moe.asahinahotaru.twilight.light.core.platform.PlatformFilePicker
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.core.platform.PlatformKind
import moe.asahinahotaru.twilight.light.core.platform.PlatformNotificationBridge
import moe.asahinahotaru.twilight.light.core.voice.AudioDeviceInfo
import moe.asahinahotaru.twilight.light.core.voice.VoiceMediaEngine
import moe.asahinahotaru.twilight.light.core.voice.VoicePublisherSession
import moe.asahinahotaru.twilight.light.core.voice.VoiceReceiverSession
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertKind
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertPreferences
import moe.asahinahotaru.twilight.light.protocol.dm.SocialAndDmClient
import moe.asahinahotaru.twilight.light.protocol.nako.NakoAiClient
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomsClient
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomsClient
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerCatalogClient
import moe.asahinahotaru.twilight.light.protocol.storage.StorageV2Client
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceIceServer
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceRestClient
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceSessionDescription
import moe.asahinahotaru.twilight.light.storage.DatabaseManager
import moe.asahinahotaru.twilight.light.storage.JvmDatabaseDriverFactory
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.AppMetaRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackgroundRoomAlertsTest {

    private class FakeNotificationBridge : PlatformNotificationBridge {
        val shown = mutableListOf<OsNotificationPayload>()
        val cancelledChannels = mutableListOf<String>()
        override fun showNotification(payload: OsNotificationPayload) {
            shown += payload
        }
        override fun cancelForChannel(channelKey: String) {
            cancelledChannels += channelKey
        }
        override fun cancelAll() = Unit
    }

    private class FakeLifecycleMonitor(initial: Boolean = true) : AppLifecycleMonitor {
        val mutable = MutableStateFlow(initial)
        override val isForeground: StateFlow<Boolean> = mutable
    }

    private class FakeNetworkMonitor : NetworkMonitor {
        override val isOnline: StateFlow<Boolean> = MutableStateFlow(true)
    }

    private class NoopSecretStore : SecureSecretStore {
        private val map = mutableMapOf<String, String>()
        override suspend fun put(key: String, value: String) {
            map[key] = value
        }
        override suspend fun get(key: String): String? = map[key]
        override suspend fun remove(key: String) {
            map.remove(key)
        }
    }

    private class NoopVoiceMediaEngine : VoiceMediaEngine {
        override val isSupported: Boolean = false
        override fun listInputDevices(): List<AudioDeviceInfo> = emptyList()
        override fun listOutputDevices(): List<AudioDeviceInfo> = emptyList()
        override fun selectInputDevice(deviceId: String?): Boolean = false
        override fun selectOutputDevice(deviceId: String?): Boolean = false
        override suspend fun createPublisher(
            iceServers: List<VoiceIceServer>,
            inputDeviceId: String?,
            fullGather: Boolean,
            maxBitrateBps: Int,
        ): VoicePublisherSession = error("Unsupported in test")
        override suspend fun createReceiver(
            iceServers: List<VoiceIceServer>,
            remoteOffer: VoiceSessionDescription,
            midToMemberId: Map<String, String>,
            masterVolume: Float,
            masterMuted: Boolean,
            memberVolumes: Map<String, Float>,
            fullGather: Boolean,
        ): VoiceReceiverSession = error("Unsupported in test")
        override fun dispose() = Unit
    }

    private fun createStoreFixture(
        notifications: FakeNotificationBridge,
        lifecycle: FakeLifecycleMonitor,
    ): Triple<TwilightAppStore, DatabaseManager, java.io.File> {
        val tempDir = Files.createTempDirectory("twilight-bg-alerts-test").toFile()
        val dbManager = DatabaseManager(JvmDatabaseDriverFactory(tempDir))
        val metaRepo = AppMetaRepository(dbManager)
        val cacheRepo = AccountCacheRepository(dbManager)
        val secretStore = NoopSecretStore()
        val store = TwilightAppStore(
            platformInfo = PlatformInfo(PlatformKind.DESKTOP, "Test", false, "Test/1.0"),
            metaRepository = metaRepo,
            cacheRepository = cacheRepo,
            guestAuthService = GuestAuthService(secretStore),
            oauthService = SekaiPassOAuthService(secretStore, object : OAuthPlatformLauncher {
                override suspend fun authenticate(authorizeUrlBuilder: (String) -> String): OAuthBrowserResult =
                    OAuthBrowserResult.Cancelled
            }),
            officialRoomsClient = OfficialRoomsClient(),
            managedRoomsClient = ManagedRoomsClient(),
            socialAndDmClient = SocialAndDmClient(),
            stickerCatalogClient = StickerCatalogClient(),
            storageV2Client = StorageV2Client(),
            nakoAiClient = NakoAiClient(),
            voiceRestClient = VoiceRestClient(),
            voiceMediaEngine = NoopVoiceMediaEngine(),
            filePicker = object : PlatformFilePicker {
                override suspend fun pickFile(): PickedFile? = null
            },
            clipboardMedia = object : PlatformClipboardMedia {
                override fun hasMediaOrFile(): Boolean = false
                override suspend fun readMediaOrFile(): PickedFile? = null
            },
            appLifecycleMonitor = lifecycle,
            networkMonitor = FakeNetworkMonitor(),
            notificationBridge = notifications,
            keepAliveController = object : BackgroundKeepAliveController {
                override val isSupported: Boolean = false
                override fun syncKeepAlive(enabled: Boolean, connectedRoomCount: Int, isSignedInOrConnected: Boolean) = Unit
                override fun openBatteryOptimizationSettings() = Unit
            },
        )
        return Triple(store, dbManager, tempDir)
    }

    @Test
    fun backgroundCatchUpRecordsSilentInboxWhileLiveReplyResolvesSqliteAndRespectsHideContent() = runBlocking {
        val notifications = FakeNotificationBridge()
        val lifecycle = FakeLifecycleMonitor(initial = true)
        val (store, dbManager, tempDir) = createStoreFixture(notifications, lifecycle)
        val slot = AccountSlotId.sekaiPass(OfficialServerPresets.OFFICIAL_ID, "alice")

        try {
            // Active room is "general", background room is "offtopic"
            store._state.value = store._state.value.copy(
                activeSlot = slot,
                workspaceSection = WorkspaceSection.PUBLIC_ROOMS,
                activeRoomId = "general",
                messages = emptyList(),
                alertPreferences = AlertPreferences(
                    soundEnabled = false,
                    hideNotificationContent = true,
                ),
            )

            // Seed Alice's own message in SQLite for background room "offtopic"
            val myOldMsgTs = 1_700_000_001_000L
            store.cacheRepository.upsertMessageAsync(
                slot,
                CachedMessageModel(
                    messageId = AccountCacheRepository.roomMessageId("offtopic", myOldMsgTs),
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = "offtopic",
                    clientMessageId = null,
                    senderId = "sekai:alice",
                    senderName = "Alice",
                    senderAvatarUrl = null,
                    content = "Hello from Alice in offtopic",
                    createdAtMs = myOldMsgTs,
                ),
            )

            // 1. Offline catch-up reply in background room -> recorded SILENTLY in inboxAlerts, NO toast, NO OS notification!
            val catchUpReply = CachedMessageModel(
                messageId = AccountCacheRepository.roomMessageId("offtopic", myOldMsgTs + 5000L),
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = "offtopic",
                clientMessageId = null,
                senderId = "sekai:bob",
                senderName = "Bob",
                senderAvatarUrl = null,
                content = "<\$SEKAI:Reply::$myOldMsgTs> Catch-up reply to Alice",
                createdAtMs = myOldMsgTs + 5000L,
            )
            store.composerAlerts.recordSilentCatchUpAlertAsync(
                slot = slot,
                message = catchUpReply,
                channelKey = "pub:offtopic",
                channelLabel = "#offtopic",
                isDirectMessage = false,
            )

            assertEquals(1, store.state.value.inboxAlerts.size)
            assertEquals(AlertKind.REPLY, store.state.value.inboxAlerts.first().kind)
            assertTrue(store.state.value.inboxAlerts.first().unread)
            assertNull(store.state.value.activeAlertToast, "Catch-up must NOT trigger toast storms")
            assertTrue(notifications.shown.isEmpty(), "Catch-up must NOT fire OS notifications")

            // 2. Live reply in background room -> resolves reply target from SQLite and fires OS notification with hideContent=true!
            val liveReply = CachedMessageModel(
                messageId = AccountCacheRepository.roomMessageId("offtopic", myOldMsgTs + 10_000L),
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = "offtopic",
                clientMessageId = null,
                senderId = "sekai:charlie",
                senderName = "Charlie",
                senderAvatarUrl = null,
                content = "<\$SEKAI:Reply::$myOldMsgTs> Secret live reply body",
                createdAtMs = myOldMsgTs + 10_000L,
            )
            store.composerAlerts.processIncomingMessageAlertAsync(
                slot = slot,
                message = liveReply,
                channelKey = "pub:offtopic",
                channelLabel = "#offtopic",
                isDirectMessage = false,
            )

            assertEquals(1, notifications.shown.size, "Live reply in background room must fire OS notification")
            val payload = notifications.shown.first()
            assertEquals(AlertKind.REPLY, payload.kind)
            assertEquals("pub:offtopic", payload.channelKey)
            assertTrue(payload.hideContent, "OS notification payload must honor hideNotificationContent privacy flag")
            assertEquals("#offtopic", payload.channelLabel)

            // 3. Switching hideNotificationContent to false propagates hideContent=false
            store.updateAlertPreferences { it.copy(hideNotificationContent = false) }
            val liveMention = CachedMessageModel(
                messageId = AccountCacheRepository.roomMessageId("offtopic", myOldMsgTs + 20_000L),
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = "offtopic",
                clientMessageId = null,
                senderId = "sekai:charlie",
                senderName = "Charlie",
                senderAvatarUrl = null,
                content = "Hey <\$SEKAI:Mention:type=user;display=Alice:sekai:alice> check this",
                createdAtMs = myOldMsgTs + 20_000L,
            )
            store.composerAlerts.processIncomingMessageAlertAsync(
                slot = slot,
                message = liveMention,
                channelKey = "pub:offtopic",
                channelLabel = "#offtopic",
                isDirectMessage = false,
            )

            assertEquals(2, notifications.shown.size)
            assertFalse(notifications.shown.last().hideContent)
            assertEquals(AlertKind.MENTION, notifications.shown.last().kind)
        } finally {
            store.close()
            dbManager.closeAll()
            tempDir.deleteRecursively()
        }
    }
}
