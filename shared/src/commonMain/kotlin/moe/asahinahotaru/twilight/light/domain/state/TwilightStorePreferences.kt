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

import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.model.AccountType
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.export.ChatHistoryExporter
import moe.asahinahotaru.twilight.light.core.export.ExportFormat
import moe.asahinahotaru.twilight.light.core.export.saveExportedTextFile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.network.NetworkProxyConfig
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.ChatDisplayPreferences
import moe.asahinahotaru.twilight.light.protocol.connection.PoolWatchPolicy
import moe.asahinahotaru.twilight.light.protocol.connection.RoomConnectionPool
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.AccountSlotRecord
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.storage.repository.VoiceAudioPreferences
import moe.asahinahotaru.twilight.light.ui.theme.DEFAULT_CUSTOM_SEED_ARGB
import moe.asahinahotaru.twilight.light.ui.theme.MemberListStyle
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import moe.asahinahotaru.twilight.light.ui.theme.ThemeMode
import moe.asahinahotaru.twilight.light.ui.theme.ThemePaletteStyle
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import kotlin.time.Clock

/**
 * Handles server profile CRUD, theme/appearance settings, proxy configuration, diagnostics,
 * cache maintenance, history/log exports, and preference resets for [TwilightAppStore].
 */
internal class TwilightStorePreferences(
    private val store: TwilightAppStore,
) {
    private val state get() = store._state
    private val metaRepository get() = store.metaRepository
    private val cacheRepository get() = store.cacheRepository

    fun selectServer(serverId: String) {
        val target = state.value.servers.firstOrNull { it.id == serverId } ?: return
        if (target.id == state.value.activeServer.id && store.accountScope != null) {
            if (state.value.workspaceSection == WorkspaceSection.DIRECT_MESSAGES) {
                store.selectWorkspaceSection(WorkspaceSection.PUBLIC_ROOMS)
            }
            return
        }
        metaRepository.setActiveServerId(target.id)
        val savedAccountKey = metaRepository.getActiveAccountKey(target.id)
        store.sessionEvents.activateAccountSession(target, AccountSlotId(target.id, savedAccountKey))
    }

    fun openAddServerDialog() {
        state.update {
            it.copy(
                showServerDialog = true,
                editingServerProfile = null,
                serverTestBusy = false,
                serverTestResult = null,
            )
        }
    }

    fun openEditServerDialog(server: ServerProfile) {
        state.update {
            it.copy(
                showServerDialog = true,
                editingServerProfile = server,
                serverTestBusy = false,
                serverTestResult = null,
            )
        }
    }

    fun dismissServerDialog() {
        state.update {
            it.copy(
                showServerDialog = false,
                editingServerProfile = null,
                serverTestBusy = false,
                serverTestResult = null,
            )
        }
    }

    fun testServerConnectivity(chatBaseUrl: String) {
        val client = store.activeHttpClient ?: return
        store.rootScope.launch {
            state.update { it.copy(serverTestBusy = true, serverTestResult = null) }
            val result = store.officialRoomsClient.testConnectivity(chatBaseUrl, client)
            state.update { it.copy(serverTestBusy = false, serverTestResult = result) }
        }
    }

    fun saveServerProfile(
        existingId: String?,
        name: String,
        chatBaseUrl: String,
        origin: String,
        authIssuer: String?,
        oauthClientId: String?,
        storageBaseUrl: String?,
        mediaBaseUrl: String?,
        stickerBaseUrl: String?,
        nakoBaseUrl: String?,
    ) {
        val cleanChat = chatBaseUrl.trim().trimEnd('/')
        if (cleanChat.isBlank()) return
        val cleanOrigin = origin.trim().trimEnd('/').ifEmpty { cleanChat }
        val now = Clock.System.now().toEpochMilliseconds()
        val existing = existingId?.let { metaRepository.getServer(it) }
        val profile = if (existing != null) {
            existing.copy(
                name = if (existing.isOfficial) existing.name else name.trim().ifEmpty { existing.name },
                chatBaseUrl = if (existing.isOfficial) existing.chatBaseUrl else cleanChat,
                origin = if (existing.isOfficial) existing.origin else cleanOrigin,
                authIssuer = authIssuer?.trim()?.trimEnd('/')?.ifEmpty { null },
                oauthClientId = oauthClientId?.trim()?.ifEmpty { null },
                storageBaseUrl = storageBaseUrl?.trim()?.trimEnd('/')?.ifEmpty { null },
                mediaBaseUrl = mediaBaseUrl?.trim()?.trimEnd('/')?.ifEmpty { null },
                stickerBaseUrl = stickerBaseUrl?.trim()?.trimEnd('/')?.ifEmpty { null },
                nakoBaseUrl = nakoBaseUrl?.trim()?.trimEnd('/')?.ifEmpty { null },
            )
        } else {
            ServerProfile(
                id = "srv_${now.toString(36)}",
                name = name.trim().ifEmpty { "Custom Nightcord" },
                chatBaseUrl = cleanChat,
                origin = cleanOrigin,
                authIssuer = authIssuer?.trim()?.trimEnd('/')?.ifEmpty { null },
                oauthClientId = oauthClientId?.trim()?.ifEmpty { null },
                storageBaseUrl = storageBaseUrl?.trim()?.trimEnd('/')?.ifEmpty { null },
                mediaBaseUrl = mediaBaseUrl?.trim()?.trimEnd('/')?.ifEmpty { null },
                stickerBaseUrl = stickerBaseUrl?.trim()?.trimEnd('/')?.ifEmpty { null },
                nakoBaseUrl = nakoBaseUrl?.trim()?.trimEnd('/')?.ifEmpty { null },
                isOfficial = false,
                sortOrder = state.value.servers.size,
                createdAtMs = now,
            )
        }
        metaRepository.upsertServer(profile)
        val servers = metaRepository.getAllServers()
        val wasEditingActive = existing != null && state.value.activeServer.id == profile.id
        state.update { current ->
            current.copy(
                servers = servers,
                activeServer = if (wasEditingActive) profile else current.activeServer,
                showServerDialog = false,
                editingServerProfile = null,
                serverTestBusy = false,
                serverTestResult = null,
            )
        }
        if (existing == null) {
            selectServer(profile.id)
        } else if (wasEditingActive && existing.chatBaseUrl != profile.chatBaseUrl) {
            store.sessionEvents.activateAccountSession(profile, state.value.activeSlot)
        }
    }

    fun deleteServer(serverId: String) {
        if (serverId == OfficialServerPresets.OFFICIAL_ID) return
        metaRepository.deleteServer(serverId)
        val servers = metaRepository.ensureDefaultServerSeeded()
        state.update {
            it.copy(
                servers = servers,
                showServerDialog = false,
                editingServerProfile = null,
                showSettingsDialog = false,
            )
        }
        if (state.value.activeServer.id == serverId) {
            selectServer(servers.first().id)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        metaRepository.setThemeMode(mode)
        state.update { it.copy(themeMode = mode) }
    }

    fun setThemePreset(preset: ThemePreset) {
        val normalized = when (preset) {
            ThemePreset.LIGHT, ThemePreset.PURE_BLACK -> ThemePreset.TWILIGHT_DARK
            else -> preset
        }
        metaRepository.setThemePreset(normalized)
        state.update { it.copy(themePreset = normalized) }
    }

    fun setThemePaletteStyle(style: ThemePaletteStyle) {
        metaRepository.setThemePaletteStyle(style)
        state.update { it.copy(themePaletteStyle = style) }
    }

    fun setCustomSeedColorArgb(argb: Long) {
        metaRepository.setCustomSeedColorArgb(argb)
        state.update { it.copy(customSeedColorArgb = argb) }
    }

    fun setAmoledPureBlack(enabled: Boolean) {
        metaRepository.setAmoledPureBlack(enabled)
        state.update { it.copy(amoledPureBlack = enabled) }
    }

    fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.40f)
        metaRepository.setFontScale(clamped)
        state.update { it.copy(fontScale = clamped) }
    }

    fun setReduceMotion(enabled: Boolean) {
        metaRepository.setReduceMotion(enabled)
        state.update { it.copy(reduceMotion = enabled) }
    }

    fun setMemberListStyle(style: MemberListStyle) {
        metaRepository.setMemberListStyle(style)
        state.update { it.copy(memberListStyle = style) }
    }

    fun setMessageDensity(density: MessageDensity) {
        metaRepository.setMessageDensity(density)
        state.update { it.copy(messageDensity = density) }
    }

    fun openSettings(tab: SettingsTab? = null) {
        val targetTab = tab ?: SettingsTab.MY_ACCOUNT
        refreshStorageStats()
        if (targetTab == SettingsTab.VOICE_AUDIO) {
            store.voiceController.refreshAudioDevices()
        }
        state.update {
            it.copy(
                showSettingsDialog = true,
                settingsTab = targetTab,
                settingsMobileInDetail = tab != null,
            )
        }
    }

    fun selectSettingsTab(tab: SettingsTab) {
        if (tab == SettingsTab.VOICE_AUDIO) {
            store.voiceController.refreshAudioDevices()
        } else if (tab == SettingsTab.STORAGE_DATA) {
            refreshStorageStats()
        }
        state.update { it.copy(settingsTab = tab, settingsMobileInDetail = true) }
    }

    fun exitSettingsMobileDetail() {
        state.update { it.copy(settingsMobileInDetail = false) }
    }

    fun updateChatDisplayPreferences(transform: (ChatDisplayPreferences) -> ChatDisplayPreferences) {
        val next = transform(state.value.chatDisplayPreferences)
        metaRepository.setChatDisplayPreferences(next)
        state.update { it.copy(chatDisplayPreferences = next) }
    }

    fun updateVoiceAudioPreferences(transform: (VoiceAudioPreferences) -> VoiceAudioPreferences) {
        val next = transform(state.value.voiceAudioPreferences)
        metaRepository.setVoiceAudioPreferences(next)
        state.update { it.copy(voiceAudioPreferences = next) }
    }

    fun setChannelCacheLimit(limit: Int) {
        metaRepository.setChannelCacheLimit(limit)
        state.update { it.copy(channelCacheLimit = metaRepository.getChannelCacheLimit()) }
    }

    fun saveNetworkProxyConfig(config: NetworkProxyConfig, reconnectNow: Boolean = true) {
        val sanitized = config.copy(
            host = config.host.trim(),
            port = config.port.coerceIn(1, 65535),
        )
        metaRepository.setNetworkProxyConfig(sanitized)
        state.update { it.copy(networkProxyConfig = sanitized) }
        TwilightLogBuffer.info(
            "Network",
            if (sanitized.enabled && sanitized.isValid()) {
                "Updated proxy to ${sanitized.type.name}://${sanitized.host}:${sanitized.port}"
            } else {
                "Disabled custom network proxy"
            },
        )
        if (reconnectNow) {
            val current = state.value
            store.sessionEvents.activateAccountSession(current.activeServer, current.activeSlot)
        }
    }

    fun setDeveloperMode(enabled: Boolean) {
        metaRepository.setDeveloperMode(enabled)
        state.update { it.copy(developerMode = enabled) }
    }

    fun setDebugLoggingEnabled(enabled: Boolean) {
        metaRepository.setDebugLoggingEnabled(enabled)
        TwilightLogBuffer.setDebugEnabled(enabled)
        TwilightLogBuffer.info("Diagnostics", "Verbose DEBUG logging ${if (enabled) "enabled" else "disabled"}")
        state.update { it.copy(debugLoggingEnabled = enabled) }
    }

    fun setDesktopCustomTitleBar(enabled: Boolean) {
        metaRepository.setDesktopCustomTitleBar(enabled)
        state.update { it.copy(desktopCustomTitleBar = enabled) }
    }

    fun setDesktopMinimizeToTray(enabled: Boolean) {
        metaRepository.setDesktopMinimizeToTray(enabled)
        state.update { it.copy(desktopMinimizeToTray = enabled) }
    }

    fun setBackgroundKeepAliveEnabled(enabled: Boolean) {
        metaRepository.setBackgroundKeepAliveEnabled(enabled)
        state.update { it.copy(backgroundKeepAliveEnabled = enabled) }
        store.syncKeepAliveService()
    }

    fun openBatteryOptimizationSettings() {
        store.keepAliveController.openBatteryOptimizationSettings()
    }

    fun setMaxBackgroundPublicRooms(limit: Int) {
        metaRepository.setMaxBackgroundPublicRooms(limit)
        val clamped = metaRepository.getMaxBackgroundPublicRooms()
        state.update { it.copy(maxBackgroundPublicRooms = clamped) }
        applyWatchPolicyToPool()
    }

    fun setAutoWatchManagedRooms(enabled: Boolean) {
        metaRepository.setAutoWatchManagedRooms(enabled)
        state.update { it.copy(autoWatchManagedRooms = enabled) }
        applyWatchPolicyToPool()
        if (enabled && state.value.isAuthenticated) {
            store.sessionEvents.syncBackgroundManagedRooms(state.value.myManagedRooms.map { it.id })
        }
    }

    fun togglePinWatchChannel(channelKey: String) {
        if (!channelKey.startsWith(RoomConnectionPool.PUBLIC_PREFIX) &&
            !channelKey.startsWith(RoomConnectionPool.MANAGED_PREFIX)
        ) {
            return
        }
        val current = state.value
        val nextPinned = if (channelKey in current.pinnedWatchChannels) {
            current.pinnedWatchChannels - channelKey
        } else {
            current.pinnedWatchChannels + channelKey
        }
        state.update { it.copy(pinnedWatchChannels = nextPinned) }
        val slot = current.activeSlot
        val now = Clock.System.now().toEpochMilliseconds()
        (store.accountScope ?: store.rootScope).launch {
            cacheRepository.savePinnedWatchChannelsAsync(slot, nextPinned, now)
        }
        applyWatchPolicyToPool()
        if (channelKey in nextPinned) {
            if (channelKey.startsWith(RoomConnectionPool.PUBLIC_PREFIX)) {
                val roomId = channelKey.removePrefix(RoomConnectionPool.PUBLIC_PREFIX)
                store.sessionEvents.ensureBackgroundPublicRoom(roomId)
            } else if (channelKey.startsWith(RoomConnectionPool.MANAGED_PREFIX) && current.isAuthenticated) {
                store.sessionEvents.syncBackgroundManagedRooms(current.myManagedRooms.map { it.id })
            }
        }
    }

    internal fun applyWatchPolicyToPool() {
        val s = state.value
        store.roomConnectionPool?.updatePolicy(
            PoolWatchPolicy(
                pinnedChannels = s.pinnedWatchChannels,
                maxBackgroundPublicRooms = s.maxBackgroundPublicRooms,
                autoWatchManagedRooms = s.autoWatchManagedRooms,
            ),
        )
    }

    fun exportCurrentChannelHistory(format: ExportFormat) {
        val current = state.value
        if (current.exportBusy) return
        val tuple = store.activeChannelTuple(current) ?: return
        val channelTitle = when (current.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> current.activeRoom.name
            WorkspaceSection.MANAGED_ROOMS -> current.activeManagedRoom?.name ?: tuple.second
            WorkspaceSection.DIRECT_MESSAGES -> current.activeDmConversation?.peer?.displayName?.ifBlank { tuple.second }
                ?: tuple.second
        }
        state.update { it.copy(exportBusy = true) }
        store.rootScope.launch {
            try {
                val allMessages = cacheRepository.getAllMessagesByChannelAscAsync(
                    slotId = current.activeSlot,
                    channelKind = tuple.first,
                    channelId = tuple.second,
                )
                val now = Clock.System.now().toEpochMilliseconds()
                val content = ChatHistoryExporter.export(
                    format = format,
                    serverName = current.activeServer.name,
                    channelTitle = channelTitle,
                    messages = allMessages,
                    exportedAtMs = now,
                )
                val fileName = ChatHistoryExporter.buildSuggestedFileName(channelTitle, format)
                val savedPath = saveExportedTextFile(fileName, format.mimeType, content)
                if (savedPath != null) {
                    TwilightLogBuffer.info("Export", "Exported ${allMessages.size} messages to $savedPath")
                    state.update {
                        it.copy(
                            exportBusy = false,
                            statusBanner = "Exported ${allMessages.size} messages to $savedPath",
                        )
                    }
                } else {
                    state.update { it.copy(exportBusy = false) }
                }
            } catch (e: Exception) {
                TwilightLogBuffer.error("Export", "Failed to export history: ${e.message}", e)
                state.update {
                    it.copy(
                        exportBusy = false,
                        statusBanner = e.message ?: "Failed to export chat history",
                    )
                }
            }
        }
    }

    fun exportRuntimeLogs() {
        if (state.value.logExportBusy) return
        state.update { it.copy(logExportBusy = true) }
        store.rootScope.launch {
            try {
                val now = Clock.System.now().toEpochMilliseconds()
                val content = TwilightLogBuffer.exportAsText(includePersisted = true)
                val fileName = "twilight-light-logs-$now.log"
                val savedPath = saveExportedTextFile(fileName, "text/plain", content)
                if (savedPath != null) {
                    TwilightLogBuffer.info("Export", "Exported runtime logs to $savedPath")
                    state.update {
                        it.copy(
                            logExportBusy = false,
                            statusBanner = "Exported logs to $savedPath",
                        )
                    }
                } else {
                    state.update { it.copy(logExportBusy = false) }
                }
            } catch (e: Exception) {
                TwilightLogBuffer.error("Export", "Failed to export runtime logs: ${e.message}", e)
                state.update {
                    it.copy(
                        logExportBusy = false,
                        statusBanner = e.message ?: "Failed to export runtime logs",
                    )
                }
            }
        }
    }

    fun resetDefaultPreferences() {
        metaRepository.resetUserPreferencesToDefaults()
        val defaultVoice = VoiceAudioPreferences()
        store.voiceController.setOutputVolume(defaultVoice.defaultOutputVolume)
        store.voiceController.selectInputDevice(null)
        store.voiceController.selectOutputDevice(null)
        state.update {
            it.copy(
                themeMode = ThemeMode.SYSTEM,
                themePreset = ThemePreset.TWILIGHT_DARK,
                themePaletteStyle = ThemePaletteStyle.TONAL_SPOT,
                customSeedColorArgb = DEFAULT_CUSTOM_SEED_ARGB,
                amoledPureBlack = false,
                fontScale = 1.0f,
                reduceMotion = false,
                memberListStyle = MemberListStyle.EXPRESSIVE_CARDS,
                messageDensity = MessageDensity.COZY,
                appLanguage = AppLanguage.SYSTEM,
                uiScaleOverride = null,
                alertPreferences = AlertPreferences(),
                chatDisplayPreferences = ChatDisplayPreferences(),
                voiceAudioPreferences = defaultVoice,
                channelCacheLimit = 2000,
                backgroundKeepAliveEnabled = true,
                maxBackgroundPublicRooms = RoomConnectionPool.DEFAULT_MAX_BACKGROUND_PUBLIC_ROOMS,
                autoWatchManagedRooms = true,
            )
        }
        applyWatchPolicyToPool()
        store.syncKeepAliveService()
    }

    fun refreshStorageStats() {
        val slot = state.value.activeSlot
        store.rootScope.launch {
            val count = runCatching { cacheRepository.countAllMessagesAsync(slot) }.getOrDefault(0L)
            state.update { current ->
                if (current.activeSlot == slot) current.copy(cachedMessageCount = count) else current
            }
        }
    }

    fun clearCurrentChannelCache() {
        val current = state.value
        val (kind, id) = when (current.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> AccountCacheRepository.CHANNEL_ROOM to current.activeRoomId
            WorkspaceSection.MANAGED_ROOMS -> {
                val mid = current.activeManagedRoomId ?: return
                AccountCacheRepository.CHANNEL_MANAGED_ROOM to mid
            }
            WorkspaceSection.DIRECT_MESSAGES -> {
                val did = current.activeDmId ?: return
                AccountCacheRepository.CHANNEL_DM to did
            }
        }
        store.rootScope.launch {
            cacheRepository.clearChannelMessagesAsync(current.activeSlot, kind, id)
            val remaining = runCatching { cacheRepository.countAllMessagesAsync(current.activeSlot) }.getOrDefault(0L)
            state.update {
                it.copy(
                    messages = emptyList(),
                    cachedMessageCount = remaining,
                    statusBanner = "Cleared local cache for current channel",
                )
            }
        }
    }

    fun clearAllLocalCache() {
        val slot = state.value.activeSlot
        store.rootScope.launch {
            cacheRepository.clearAllMessagesAsync(slot)
            state.update {
                it.copy(
                    messages = emptyList(),
                    cachedMessageCount = 0L,
                    statusBanner = "Cleared all locally cached messages for this account",
                )
            }
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        metaRepository.setAppLanguage(language)
        state.update { it.copy(appLanguage = language) }
    }

    fun setUiScaleOverride(scale: Float?) {
        metaRepository.setUiScaleOverride(scale)
        state.update { it.copy(uiScaleOverride = metaRepository.getUiScaleOverride()) }
    }

    fun updateGuestNickname(nickname: String) {
        val server = state.value.activeServer
        metaRepository.setGuestNickname(server.id, nickname)
        val saved = metaRepository.getGuestNickname(server.id)
        val guestSlot = AccountSlotId.guest(server.id)
        metaRepository.upsertAccountSlot(
            AccountSlotRecord(
                slotId = guestSlot,
                accountType = AccountType.GUEST,
                displayName = saved,
                avatarUrl = null,
                lastUsedAtMs = Clock.System.now().toEpochMilliseconds(),
            ),
        )
        state.update {
            it.copy(
                guestNickname = saved,
                accountsForServer = metaRepository.getAccountsForServer(server.id),
            )
        }
        if (!state.value.isAuthenticated && state.value.workspaceSection == WorkspaceSection.PUBLIC_ROOMS) {
            store.sessionEvents.connectActivePublicRoom(state.value.activeRoomId, forceReconnect = true)
        }
    }
}
