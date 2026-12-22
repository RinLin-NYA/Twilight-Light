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

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.auth.guest.GuestAuthService
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.model.AccountType
import moe.asahinahotaru.twilight.light.auth.oauth.SekaiPassOAuthService
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.export.ExportFormat
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.logging.installPlatformCrashHandler
import moe.asahinahotaru.twilight.light.core.media.PlatformSoundEffects
import moe.asahinahotaru.twilight.light.core.media.SoundCue
import moe.asahinahotaru.twilight.light.core.network.NetworkProxyConfig
import moe.asahinahotaru.twilight.light.core.platform.AppLifecycleMonitor
import moe.asahinahotaru.twilight.light.core.platform.BackgroundKeepAliveController
import moe.asahinahotaru.twilight.light.core.platform.NetworkMonitor
import moe.asahinahotaru.twilight.light.core.platform.NotificationNavigationBus
import moe.asahinahotaru.twilight.light.core.platform.PickedFile
import moe.asahinahotaru.twilight.light.core.platform.PlatformClipboardMedia
import moe.asahinahotaru.twilight.light.core.platform.PlatformFilePicker
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.core.platform.PlatformNotificationBridge
import moe.asahinahotaru.twilight.light.core.platform.createAppLifecycleMonitor
import moe.asahinahotaru.twilight.light.core.platform.createBackgroundKeepAliveController
import moe.asahinahotaru.twilight.light.core.platform.createNetworkMonitor
import moe.asahinahotaru.twilight.light.core.platform.createPlatformNotificationBridge
import moe.asahinahotaru.twilight.light.core.voice.VoiceMediaEngine
import moe.asahinahotaru.twilight.light.domain.sync.HistorySyncCoordinator
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertLevel
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.ChatDisplayPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.InboxAlertItem
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomPresenceState
import moe.asahinahotaru.twilight.light.protocol.connection.RoomConnectionPool
import moe.asahinahotaru.twilight.light.protocol.dm.SocialAndDmClient
import moe.asahinahotaru.twilight.light.protocol.dm.UserInboxSocketClient
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogClient
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiEntry
import moe.asahinahotaru.twilight.light.protocol.nako.NakoAiClient
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomsClient
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomsClient
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerCatalogClient
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerEntry
import moe.asahinahotaru.twilight.light.protocol.storage.StorageV2Client
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceRestClient
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceSessionController
import moe.asahinahotaru.twilight.light.storage.createPlatformDbLock
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.AccountSlotRecord
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.storage.repository.AppMetaRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.VoiceAudioPreferences
import moe.asahinahotaru.twilight.light.storage.withLock
import moe.asahinahotaru.twilight.light.ui.theme.MemberListStyle
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import moe.asahinahotaru.twilight.light.ui.theme.ThemeMode
import moe.asahinahotaru.twilight.light.ui.theme.ThemePaletteStyle
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import kotlin.time.Clock

/**
 * Coordinates multi-server switching, multi-account hot switching with per-slot isolated SQLite
 * databases, SEKAI Pass OAuth 2.1, public ChatRooms, Managed Rooms, Direct Messages & Friends,
 * sticker catalog, and Storage v2 file uploads.
 */
class TwilightAppStore(
    internal val platformInfo: PlatformInfo,
    internal val metaRepository: AppMetaRepository,
    internal val cacheRepository: AccountCacheRepository,
    internal val guestAuthService: GuestAuthService,
    internal val oauthService: SekaiPassOAuthService,
    internal val officialRoomsClient: OfficialRoomsClient,
    internal val managedRoomsClient: ManagedRoomsClient,
    internal val socialAndDmClient: SocialAndDmClient,
    internal val stickerCatalogClient: StickerCatalogClient,
    internal val emojiCatalogClient: EmojiCatalogClient = EmojiCatalogClient(),
    internal val storageV2Client: StorageV2Client,
    internal val nakoAiClient: NakoAiClient,
    private val voiceRestClient: VoiceRestClient,
    private val voiceMediaEngine: VoiceMediaEngine,
    internal val filePicker: PlatformFilePicker,
    internal val clipboardMedia: PlatformClipboardMedia,
    internal val historySyncCoordinator: HistorySyncCoordinator = HistorySyncCoordinator(),
    internal val appLifecycleMonitor: AppLifecycleMonitor = createAppLifecycleMonitor(),
    internal val networkMonitor: NetworkMonitor = createNetworkMonitor(),
    internal val notificationBridge: PlatformNotificationBridge = createPlatformNotificationBridge(),
    internal val keepAliveController: BackgroundKeepAliveController = createBackgroundKeepAliveController(),
) {
    internal val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        TwilightLogBuffer.error(
            "Coroutine",
            "Unhandled coroutine exception: ${throwable.message ?: throwable::class.simpleName}",
            throwable,
        )
    }

    internal val rootScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + coroutineExceptionHandler)
    internal val voiceController = VoiceSessionController(
        scope = rootScope,
        restClient = voiceRestClient,
        mediaEngine = voiceMediaEngine,
    )

    internal val _state = MutableStateFlow(TwilightUiState(voice = voiceController.state.value))
    val state: StateFlow<TwilightUiState> = _state.asStateFlow()

    internal val preferences = TwilightStorePreferences(this)
    internal val navigation = TwilightStoreNavigation(this)
    internal val managedRooms = TwilightStoreManagedRooms(this)
    internal val socialDm = TwilightStoreSocialDm(this)
    internal val composerAlerts = TwilightStoreComposerAlerts(this)
    internal val nakoRoleplay = TwilightStoreNakoRoleplay(this)
    internal val sessionEvents = TwilightStoreSessionEvents(this)
    internal val revisionsReactions = TwilightStoreRevisionsReactions(this)

    internal var accountScope: CoroutineScope? = null
    internal var activeHttpClient: HttpClient? = null
    internal var roomConnectionPool: RoomConnectionPool? = null
    internal var inboxSocket: UserInboxSocketClient? = null
    internal val roomPresenceByChannel = mutableMapOf<String, RoomPresenceState>()
    internal val presenceMapLock = createPlatformDbLock()
    internal var pushDeviceKey: String = ""
    internal var nakoStreamJob: Job? = null
    internal val collectorJobs = mutableListOf<Job>()
    internal var managedOldestSeq: Long = Long.MAX_VALUE
    internal var dmOldestSeq: Long = Long.MAX_VALUE
    internal var dmLatestSeq: Long = 0L
    internal val channelNavHistory = ChannelNavigationHistory()
    private var navigatingHistory = false
    private var started = false

    val isBackgroundKeepAliveSupported: Boolean
        get() = keepAliveController.isSupported

    private val generationLock = createPlatformDbLock()
    private var channelSwitchGenerationValue: Long = 0L

    internal fun nextChannelSwitchGeneration(): Long = generationLock.withLock {
        channelSwitchGenerationValue += 1L
        channelSwitchGenerationValue
    }

    internal fun currentChannelSwitchGeneration(): Long = generationLock.withLock {
        channelSwitchGenerationValue
    }

    init {
        rootScope.launch {
            var prevJoined = false
            var prevMemberCount = 0
            voiceController.state.collect { voiceState ->
                val prefs = _state.value.alertPreferences
                val now = Clock.System.now().toEpochMilliseconds()
                if (prefs.soundEnabled && prefs.voiceSoundsEnabled && !prefs.isDndActive(now)) {
                    when {
                        !prevJoined && voiceState.joined -> PlatformSoundEffects.play(SoundCue.VOICE_JOIN, prefs.soundVolume)
                        prevJoined && !voiceState.joined -> PlatformSoundEffects.play(SoundCue.VOICE_LEAVE, prefs.soundVolume)
                        prevJoined && voiceState.joined && voiceState.members.size > prevMemberCount -> {
                            PlatformSoundEffects.play(SoundCue.VOICE_JOIN, prefs.soundVolume * 0.7f)
                        }
                        prevJoined && voiceState.joined && voiceState.members.size < prevMemberCount -> {
                            PlatformSoundEffects.play(SoundCue.VOICE_LEAVE, prefs.soundVolume * 0.7f)
                        }
                    }
                }
                prevJoined = voiceState.joined
                prevMemberCount = voiceState.members.size
                _state.update { it.copy(voice = voiceState) }
            }
        }
        rootScope.launch {
            var prevForeground = appLifecycleMonitor.isForeground.value
            appLifecycleMonitor.isForeground.collect { foreground ->
                if (!prevForeground && foreground) {
                    roomConnectionPool?.wakeAllForReconnect("app_foreground")
                    inboxSocket?.wakeReconnect()
                    val activeKey = activeChannelKey(_state.value)
                    if (activeKey != null) {
                        notificationBridge.cancelForChannel(activeKey)
                    }
                }
                prevForeground = foreground
                syncPushAttention()
            }
        }
        rootScope.launch {
            var prevOnline = networkMonitor.isOnline.value
            networkMonitor.isOnline.collect { online ->
                if (!prevOnline && online) {
                    roomConnectionPool?.wakeAllForReconnect("network_online")
                    inboxSocket?.wakeReconnect()
                }
                prevOnline = online
            }
        }
        rootScope.launch {
            NotificationNavigationBus.targets.collect { target ->
                when (target.channelKind) {
                    AccountCacheRepository.CHANNEL_ROOM -> selectRoom(target.channelId)
                    AccountCacheRepository.CHANNEL_MANAGED_ROOM -> {
                        if (_state.value.workspaceSection != WorkspaceSection.MANAGED_ROOMS) {
                            selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS)
                        }
                        selectManagedRoom(target.channelId)
                    }
                    AccountCacheRepository.CHANNEL_DM -> {
                        if (_state.value.workspaceSection != WorkspaceSection.DIRECT_MESSAGES) {
                            selectWorkspaceSection(WorkspaceSection.DIRECT_MESSAGES)
                        }
                        selectDmConversation(target.channelId)
                    }
                }
                if (target.messageId.isNotBlank()) {
                    requestJumpToMessage(target.messageId)
                }
            }
        }
    }

    fun start() {
        if (started) return
        started = true
        installPlatformCrashHandler()

        val now = Clock.System.now().toEpochMilliseconds()
        val servers = metaRepository.ensureDefaultServerSeeded(now)
        val savedServerId = metaRepository.getActiveServerId()
        val activeServer = servers.firstOrNull { it.id == savedServerId } ?: servers.first()
        val themeMode = metaRepository.getThemeMode()
        val theme = metaRepository.getThemePreset()
        val paletteStyle = metaRepository.getThemePaletteStyle()
        val customSeedArgb = metaRepository.getCustomSeedColorArgb()
        val amoledPureBlack = metaRepository.getAmoledPureBlack()
        val fontScale = metaRepository.getFontScale()
        val reduceMotion = metaRepository.getReduceMotion()
        val memberListStyle = metaRepository.getMemberListStyle()
        val messageDensity = metaRepository.getMessageDensity()
        val appLanguage = metaRepository.getAppLanguage()
        val uiScale = metaRepository.getUiScaleOverride()
        val alertPrefs = metaRepository.getAlertPreferences()
        val chatDisplayPrefs = metaRepository.getChatDisplayPreferences()
        val voiceAudioPrefs = metaRepository.getVoiceAudioPreferences()
        val channelCacheLimit = metaRepository.getChannelCacheLimit()
        val proxyConfig = metaRepository.getNetworkProxyConfig()
        val developerMode = metaRepository.getDeveloperMode()
        val debugLoggingEnabled = metaRepository.getDebugLoggingEnabled()
        val desktopCustomTitleBar = metaRepository.getDesktopCustomTitleBar()
        val desktopMinimizeToTray = metaRepository.getDesktopMinimizeToTray()
        val backgroundKeepAliveEnabled = metaRepository.getBackgroundKeepAliveEnabled()
        val maxBackgroundPublicRooms = metaRepository.getMaxBackgroundPublicRooms()
        val autoWatchManagedRooms = metaRepository.getAutoWatchManagedRooms()
        val recentReactionEmojis = metaRepository.getRecentReactionEmojis()
        pushDeviceKey = metaRepository.getOrCreatePushDeviceKey()

        TwilightLogBuffer.setDebugEnabled(debugLoggingEnabled)
        TwilightLogBuffer.info("App", "Starting Twilight Light on ${platformInfo.displayName} (debug=$debugLoggingEnabled)")
        voiceController.setOutputVolume(voiceAudioPrefs.defaultOutputVolume)
        voiceController.selectInputDevice(voiceAudioPrefs.preferredInputDeviceId)
        voiceController.selectOutputDevice(voiceAudioPrefs.preferredOutputDeviceId)

        _state.update {
            it.copy(
                servers = servers,
                activeServer = activeServer,
                themeMode = themeMode,
                themePreset = theme,
                themePaletteStyle = paletteStyle,
                customSeedColorArgb = customSeedArgb,
                amoledPureBlack = amoledPureBlack,
                fontScale = fontScale,
                reduceMotion = reduceMotion,
                memberListStyle = memberListStyle,
                messageDensity = messageDensity,
                appLanguage = appLanguage,
                uiScaleOverride = uiScale,
                alertPreferences = alertPrefs,
                chatDisplayPreferences = chatDisplayPrefs,
                voiceAudioPreferences = voiceAudioPrefs,
                channelCacheLimit = channelCacheLimit,
                networkProxyConfig = proxyConfig,
                developerMode = developerMode,
                debugLoggingEnabled = debugLoggingEnabled,
                desktopCustomTitleBar = desktopCustomTitleBar,
                desktopMinimizeToTray = desktopMinimizeToTray,
                backgroundKeepAliveEnabled = backgroundKeepAliveEnabled,
                maxBackgroundPublicRooms = maxBackgroundPublicRooms,
                autoWatchManagedRooms = autoWatchManagedRooms,
                recentReactionEmojis = recentReactionEmojis,
            )
        }
        val savedAccountKey = metaRepository.getActiveAccountKey(activeServer.id)
        sessionEvents.activateAccountSession(activeServer, AccountSlotId(activeServer.id, savedAccountKey))
        syncKeepAliveService()
    }

    // -------------------------------------------------------------------------
    // SEKAI Pass OAuth & Multi-Account Hot Switching
    // -------------------------------------------------------------------------

    fun signInWithSekaiPass() {
        val server = _state.value.activeServer
        val client = activeHttpClient ?: return
        if (_state.value.authBusy) return

        _state.update { it.copy(authBusy = true, statusBanner = null) }
        rootScope.launch {
            try {
                val result = oauthService.signIn(server, client)
                val now = Clock.System.now().toEpochMilliseconds()
                metaRepository.upsertAccountSlot(
                    AccountSlotRecord(
                        slotId = result.slotId,
                        accountType = AccountType.SEKAI_PASS,
                        displayName = result.userInfo.resolvedDisplayName,
                        avatarUrl = result.userInfo.resolvedAvatarUrl,
                        lastUsedAtMs = now,
                    ),
                )
                metaRepository.setActiveAccountKey(server.id, result.slotId.accountKey)
                _state.update {
                    it.copy(
                        authBusy = false,
                        showAccountSwitcherDialog = false,
                        statusBanner = null,
                    )
                }
                sessionEvents.activateAccountSession(server, result.slotId)
            } catch (e: Exception) {
                TwilightLogBuffer.error("OAuth", "SEKAI Pass sign-in failed: ${e.message}", e)
                _state.update {
                    it.copy(
                        authBusy = false,
                        statusBanner = e.message ?: "SEKAI Pass sign-in failed",
                    )
                }
            }
        }
    }

    fun switchAccount(slotId: AccountSlotId) {
        val server = _state.value.activeServer
        if (slotId.serverId != server.id) return
        _state.update { it.copy(showAccountSwitcherDialog = false) }
        if (slotId == _state.value.activeSlot && accountScope != null) return
        metaRepository.setActiveAccountKey(server.id, slotId.accountKey)
        sessionEvents.activateAccountSession(server, slotId)
    }

    fun signOutAccount(slotId: AccountSlotId) {
        if (slotId.accountKey == AccountSlotId.GUEST_KEY) return
        val server = _state.value.activeServer
        val client = activeHttpClient ?: return
        rootScope.launch {
            try {
                oauthService.revokeAndSignOut(server, slotId, client)
            } catch (_: Exception) {
                // Local slot removal proceeds even if remote revoke fails
            }
            metaRepository.deleteAccountSlot(slotId)
            val remaining = metaRepository.getAccountsForServer(server.id)
            _state.update { it.copy(accountsForServer = remaining) }
            if (_state.value.activeSlot == slotId) {
                val guest = AccountSlotId.guest(server.id)
                metaRepository.setActiveAccountKey(server.id, guest.accountKey)
                sessionEvents.activateAccountSession(server, guest)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Workspace Navigation & Public Rooms (Off-Main-Thread with Generation Guard)
    // -------------------------------------------------------------------------

    internal fun recordChannelNavigation(section: WorkspaceSection, channelId: String) {
        if (navigatingHistory || channelId.isBlank()) return
        channelNavHistory.record(ChannelNavEntry(section, channelId))
        _state.update {
            it.copy(
                canNavigateBack = channelNavHistory.canGoBack,
                canNavigateForward = channelNavHistory.canGoForward,
            )
        }
    }

    fun navigateChannelBack() {
        val target = channelNavHistory.back() ?: return
        navigateToChannelEntry(target)
    }

    fun navigateChannelForward() {
        val target = channelNavHistory.forward() ?: return
        navigateToChannelEntry(target)
    }

    private fun navigateToChannelEntry(target: ChannelNavEntry) {
        navigatingHistory = true
        try {
            when (target.section) {
                WorkspaceSection.PUBLIC_ROOMS -> selectRoom(target.channelId)
                WorkspaceSection.MANAGED_ROOMS -> selectManagedRoom(target.channelId)
                WorkspaceSection.DIRECT_MESSAGES -> selectDmConversation(target.channelId)
            }
        } finally {
            navigatingHistory = false
            _state.update {
                it.copy(
                    canNavigateBack = channelNavHistory.canGoBack,
                    canNavigateForward = channelNavHistory.canGoForward,
                )
            }
        }
    }

    fun selectWorkspaceSection(section: WorkspaceSection) = navigation.selectWorkspaceSection(section)
    fun selectRoom(roomId: String) = navigation.selectRoom(roomId)
    fun loadOlderHistory() = navigation.loadOlderHistory()
    fun createRandomPrivateRoom() = navigation.createRandomPrivateRoom()

    internal fun activeChannelTuple(state: TwilightUiState): Pair<String, String>? = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> AccountCacheRepository.CHANNEL_ROOM to state.activeRoomId
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoomId?.let { AccountCacheRepository.CHANNEL_MANAGED_ROOM to it }
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmId?.let { AccountCacheRepository.CHANNEL_DM to it }
    }

    internal fun activeChannelKey(state: TwilightUiState): String? = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> RoomConnectionPool.publicKey(state.activeRoomId)
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoomId?.let { RoomConnectionPool.managedKey(it) }
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmId?.let { "dm:$it" }
    }

    internal fun syncPushAttention() {
        val pool = roomConnectionPool ?: return
        val devKey = pushDeviceKey
        if (devKey.isBlank()) return
        val activeKey = activeChannelKey(_state.value)
        pool.updateAttention(
            activeChannelKey = activeKey,
            isForeground = appLifecycleMonitor.isForeground.value,
            deviceKey = devKey,
        )
    }

    internal fun syncKeepAliveService() {
        val s = _state.value
        val activeSession = accountScope != null
        keepAliveController.syncKeepAlive(
            enabled = s.backgroundKeepAliveEnabled,
            connectedRoomCount = s.connectedRoomsCount,
            isSignedInOrConnected = activeSession,
        )
    }

    internal fun getRoomPresence(channelKey: String): RoomPresenceState = presenceMapLock.withLock {
        roomPresenceByChannel[channelKey] ?: RoomPresenceState()
    }

    internal fun updateRoomPresence(
        channelKey: String,
        transform: (RoomPresenceState) -> RoomPresenceState,
    ): RoomPresenceState = presenceMapLock.withLock {
        val next = transform(roomPresenceByChannel[channelKey] ?: RoomPresenceState())
        roomPresenceByChannel[channelKey] = next
        next
    }

    internal fun clearRoomUnread(channelKey: String, roomId: String) {
        val prev = _state.value.roomUnreadCounts[channelKey] ?: 0
        notificationBridge.cancelForChannel(channelKey)
        if (prev <= 0) return
        val slot = _state.value.activeSlot
        _state.update { s ->
            if ((s.roomUnreadCounts[channelKey] ?: 0) == 0) s
            else s.copy(roomUnreadCounts = s.roomUnreadCounts - channelKey)
        }
        val scope = accountScope ?: rootScope
        scope.launch {
            cacheRepository.updateRoomUnreadCountAsync(slot, roomId, 0)
        }
    }

    internal fun incrementRoomUnread(channelKey: String, roomId: String, delta: Int) {
        if (delta <= 0) return
        val slot = _state.value.activeSlot
        var nextCount = 0
        _state.update { s ->
            val updated = (s.roomUnreadCounts[channelKey] ?: 0) + delta
            nextCount = updated
            s.copy(roomUnreadCounts = s.roomUnreadCounts + (channelKey to updated))
        }
        val scope = accountScope ?: rootScope
        scope.launch {
            cacheRepository.updateRoomUnreadCountAsync(slot, roomId, nextCount)
        }
    }

    internal fun saveCurrentDraftAsync() {
        val current = _state.value
        val (kind, channelId) = activeChannelTuple(current) ?: return
        val now = Clock.System.now().toEpochMilliseconds()
        val slot = current.activeSlot
        val draft = current.draftText
        val scope = accountScope ?: rootScope
        scope.launch {
            cacheRepository.saveDraftAsync(slot, kind, channelId, draft, now)
        }
    }

    // -------------------------------------------------------------------------
    // Public API Delegates (100% backwards-compatible facade)
    // -------------------------------------------------------------------------

    // Preferences, Servers, Storage & Export
    fun selectServer(serverId: String) = preferences.selectServer(serverId)
    fun openAddServerDialog() = preferences.openAddServerDialog()
    fun openEditServerDialog(server: ServerProfile) = preferences.openEditServerDialog(server)
    fun dismissServerDialog() = preferences.dismissServerDialog()
    fun testServerConnectivity(chatBaseUrl: String) = preferences.testServerConnectivity(chatBaseUrl)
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
    ) = preferences.saveServerProfile(
        existingId, name, chatBaseUrl, origin, authIssuer, oauthClientId,
        storageBaseUrl, mediaBaseUrl, stickerBaseUrl, nakoBaseUrl,
    )
    fun deleteServer(serverId: String) = preferences.deleteServer(serverId)
    fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    fun setThemePreset(preset: ThemePreset) = preferences.setThemePreset(preset)
    fun setThemePaletteStyle(style: ThemePaletteStyle) = preferences.setThemePaletteStyle(style)
    fun setCustomSeedColorArgb(argb: Long) = preferences.setCustomSeedColorArgb(argb)
    fun setAmoledPureBlack(enabled: Boolean) = preferences.setAmoledPureBlack(enabled)
    fun setFontScale(scale: Float) = preferences.setFontScale(scale)
    fun setReduceMotion(enabled: Boolean) = preferences.setReduceMotion(enabled)
    fun setMemberListStyle(style: MemberListStyle) = preferences.setMemberListStyle(style)
    fun setMessageDensity(density: MessageDensity) = preferences.setMessageDensity(density)
    fun openSettings(tab: SettingsTab? = null) = preferences.openSettings(tab)
    fun selectSettingsTab(tab: SettingsTab) = preferences.selectSettingsTab(tab)
    fun exitSettingsMobileDetail() = preferences.exitSettingsMobileDetail()
    fun updateChatDisplayPreferences(transform: (ChatDisplayPreferences) -> ChatDisplayPreferences) =
        preferences.updateChatDisplayPreferences(transform)
    fun updateVoiceAudioPreferences(transform: (VoiceAudioPreferences) -> VoiceAudioPreferences) =
        preferences.updateVoiceAudioPreferences(transform)
    fun setChannelCacheLimit(limit: Int) = preferences.setChannelCacheLimit(limit)
    fun saveNetworkProxyConfig(config: NetworkProxyConfig, reconnectNow: Boolean = true) =
        preferences.saveNetworkProxyConfig(config, reconnectNow)
    fun setDeveloperMode(enabled: Boolean) = preferences.setDeveloperMode(enabled)
    fun setDebugLoggingEnabled(enabled: Boolean) = preferences.setDebugLoggingEnabled(enabled)
    fun setDesktopCustomTitleBar(enabled: Boolean) = preferences.setDesktopCustomTitleBar(enabled)
    fun setDesktopMinimizeToTray(enabled: Boolean) = preferences.setDesktopMinimizeToTray(enabled)
    fun setBackgroundKeepAliveEnabled(enabled: Boolean) = preferences.setBackgroundKeepAliveEnabled(enabled)
    fun openBatteryOptimizationSettings() = preferences.openBatteryOptimizationSettings()
    fun setMaxBackgroundPublicRooms(limit: Int) = preferences.setMaxBackgroundPublicRooms(limit)
    fun setAutoWatchManagedRooms(enabled: Boolean) = preferences.setAutoWatchManagedRooms(enabled)
    fun togglePinWatchChannel(channelKey: String) = preferences.togglePinWatchChannel(channelKey)
    fun exportCurrentChannelHistory(format: ExportFormat) = preferences.exportCurrentChannelHistory(format)
    fun exportRuntimeLogs() = preferences.exportRuntimeLogs()
    fun resetDefaultPreferences() = preferences.resetDefaultPreferences()
    fun refreshStorageStats() = preferences.refreshStorageStats()
    fun clearCurrentChannelCache() = preferences.clearCurrentChannelCache()
    fun clearAllLocalCache() = preferences.clearAllLocalCache()
    fun setAppLanguage(language: AppLanguage) = preferences.setAppLanguage(language)
    fun setUiScaleOverride(scale: Float?) = preferences.setUiScaleOverride(scale)
    fun updateGuestNickname(nickname: String) = preferences.updateGuestNickname(nickname)

    // Managed Rooms
    fun refreshManagedRooms() = managedRooms.refreshManagedRooms()
    fun selectManagedRoom(roomId: String) = managedRooms.selectManagedRoom(roomId)
    fun createManagedRoom(
        name: String,
        description: String,
        discoverability: String,
        joinPolicy: String,
        visibilityPolicy: String,
    ) = managedRooms.createManagedRoom(name, description, discoverability, joinPolicy, visibilityPolicy)
    fun joinManagedRoom(roomId: String) = managedRooms.joinManagedRoom(roomId)
    fun leaveManagedRoom(roomId: String) = managedRooms.leaveManagedRoom(roomId)
    fun confirmManagedVisibility(visibility: String) = managedRooms.confirmManagedVisibility(visibility)
    fun setRoomVisibility(visibility: String) = managedRooms.setRoomVisibility(visibility)
    fun setShowManagedRoomSettingsDialog(show: Boolean) = managedRooms.setShowManagedRoomSettingsDialog(show)
    fun refreshManagedRoomAdminData() = managedRooms.refreshManagedRoomAdminData()
    fun updateManagedRoomSettings(
        name: String,
        description: String,
        discoverability: String,
        joinPolicy: String,
        visibilityPolicy: String,
    ) = managedRooms.updateManagedRoomSettings(name, description, discoverability, joinPolicy, visibilityPolicy)
    fun createManagedRoomInvite(expiresInSec: Long = 86400L, maxUses: Int = 1) =
        managedRooms.createManagedRoomInvite(expiresInSec, maxUses)
    fun revokeManagedRoomInvite(inviteId: String) = managedRooms.revokeManagedRoomInvite(inviteId)
    fun moderateManagedRoomMember(accountId: String, action: String) =
        managedRooms.moderateManagedRoomMember(accountId, action)
    fun transferManagedRoomOwnership(targetAccountId: String) =
        managedRooms.transferManagedRoomOwnership(targetAccountId)
    fun archiveActiveManagedRoom() = managedRooms.archiveActiveManagedRoom()
    fun setShowJoinByInviteDialog(show: Boolean) = managedRooms.setShowJoinByInviteDialog(show)
    fun openJoinRoomDialog(initialTab: Int = 0) = managedRooms.openJoinRoomDialog(initialTab)
    fun previewManagedRoomInvite(rawInput: String) = managedRooms.previewManagedRoomInvite(rawInput)
    fun acceptManagedRoomInvite(rawInput: String) = managedRooms.acceptManagedRoomInvite(rawInput)

    // Social & Direct Messages
    fun refreshSocialAndDms() = socialDm.refreshSocialAndDms()
    fun updateSocialSearchQuery(query: String) = socialDm.updateSocialSearchQuery(query)
    fun searchPeople() = socialDm.searchPeople()
    fun openProfileCard(fallback: ChatUserProfile) = socialDm.openProfileCard(fallback)
    fun dismissProfileCard() = socialDm.dismissProfileCard()
    fun performFriendAction(peerId: String, action: String, requestId: String? = null) =
        socialDm.performFriendAction(peerId, action, requestId)
    fun openDmWithPeer(peerId: String, sourceType: String? = null, sourceRoom: String? = null) =
        socialDm.openDmWithPeer(peerId, sourceType, sourceRoom)
    fun selectDmConversation(conversationId: String) = socialDm.selectDmConversation(conversationId)
    fun respondToDmRequest(conversationId: String, accept: Boolean) = socialDm.respondToDmRequest(conversationId, accept)
    fun setDmRefuseIncoming(conversationId: String, refuse: Boolean) = socialDm.setDmRefuseIncoming(conversationId, refuse)
    fun setDmHidden(conversationId: String, hidden: Boolean) = socialDm.setDmHidden(conversationId, hidden)
    fun retryFailedMessage(message: CachedMessageModel) = socialDm.retryFailedMessage(message)

    // Composer, Uploads, Alerts & Inbox
    fun updateDraft(text: String) = composerAlerts.updateDraft(text)
    fun setReplyTarget(message: CachedMessageModel?) = composerAlerts.setReplyTarget(message)
    fun insertStickerIntoDraft(sticker: StickerEntry) = composerAlerts.insertStickerIntoDraft(sticker)
    fun insertEmojiIntoDraft(emoji: EmojiEntry) = composerAlerts.insertEmojiIntoDraft(emoji)
    fun setShowMessageSearchDialog(show: Boolean) = composerAlerts.setShowMessageSearchDialog(show)
    fun requestJumpToMessage(messageId: String) = composerAlerts.requestJumpToMessage(messageId)
    fun clearJumpToMessage() = composerAlerts.clearJumpToMessage()
    fun saveCurrentReadingAnchor(anchorMessageId: String, anchorCreatedAtMs: Long) =
        composerAlerts.saveCurrentReadingAnchor(anchorMessageId, anchorCreatedAtMs)
    fun dismissReadingAnchorBanner() = composerAlerts.dismissReadingAnchorBanner()
    fun updateAlertPreferences(transform: (AlertPreferences) -> AlertPreferences) =
        composerAlerts.updateAlertPreferences(transform)
    fun setRoomAlertLevel(channelKey: String, level: AlertLevel?) = composerAlerts.setRoomAlertLevel(channelKey, level)
    fun setDndDuration(durationMs: Long) = composerAlerts.setDndDuration(durationMs)
    fun setDndUntilTomorrow() = composerAlerts.setDndUntilTomorrow()
    fun setDndPermanent() = composerAlerts.setDndPermanent()
    fun previewAlertSound(cue: SoundCue = SoundCue.MENTION) = composerAlerts.previewAlertSound(cue)
    fun testAlertSound() = composerAlerts.testAlertSound()
    fun toggleFollowMember(userId: String, displayName: String) = composerAlerts.toggleFollowMember(userId, displayName)
    fun unfollowMember(userId: String) = composerAlerts.unfollowMember(userId)
    fun setTimelineAtBottom(atBottom: Boolean) = composerAlerts.setTimelineAtBottom(atBottom)
    fun resetAllRoomAlertOverrides() = composerAlerts.resetAllRoomAlertOverrides()
    fun setShowInboxDialog(show: Boolean) = composerAlerts.setShowInboxDialog(show)
    fun markAllInboxRead() = composerAlerts.markAllInboxRead()
    fun clearInboxAlerts() = composerAlerts.clearInboxAlerts()
    fun dismissAlertToast() = composerAlerts.dismissAlertToast()
    fun openInboxAlert(item: InboxAlertItem) = composerAlerts.openInboxAlert(item)
    fun insertMentionIntoDraft(candidate: MentionCandidate) = composerAlerts.insertMentionIntoDraft(candidate)
    fun hasClipboardMedia(): Boolean = composerAlerts.hasClipboardMedia()
    fun pasteClipboardMedia() = composerAlerts.pasteClipboardMedia()
    fun pickAndUploadFile() = composerAlerts.pickAndUploadFile()
    fun uploadExternalFile(file: PickedFile) = composerAlerts.uploadExternalFile(file)
    fun sendCurrentDraft() = composerAlerts.sendCurrentDraft()

    // Nako AI & Roleplay
    fun clearCurrentNakoContext() = nakoRoleplay.clearCurrentNakoContext()
    fun cancelNakoStreaming() = nakoRoleplay.cancelNakoStreaming()
    fun selectRoleplayRole(roleName: String?) = nakoRoleplay.selectRoleplayRole(roleName)
    fun addRoleplayCustomRole(rawName: String): String? = nakoRoleplay.addRoleplayCustomRole(rawName)
    fun removeRoleplayCustomRole(roleName: String) = nakoRoleplay.removeRoleplayCustomRole(roleName)

    // Dialog & Overlay Toggles
    fun toggleMembersPane() = _state.update { it.copy(showMembersPane = !it.showMembersPane) }
    fun toggleStickerPicker() = _state.update { it.copy(showStickerPicker = !it.showStickerPicker) }
    fun setShowStickerPicker(show: Boolean) = _state.update { it.copy(showStickerPicker = show) }
    fun setShowAddServerDialog(show: Boolean) {
        if (show) openAddServerDialog() else dismissServerDialog()
    }
    fun setShowSettingsDialog(show: Boolean) = _state.update {
        it.copy(
            showSettingsDialog = show,
            settingsMobileInDetail = if (show) it.settingsMobileInDetail else false,
        )
    }
    fun setShowJoinRoomDialog(show: Boolean) {
        _state.update {
            it.copy(
                showJoinRoomDialog = show,
                showJoinByInviteDialog = false,
                invitePreviewRoom = if (show) it.invitePreviewRoom else null,
                invitePreviewError = if (show) it.invitePreviewError else null,
                invitePreviewBusy = false,
            )
        }
    }
    fun setShowAccountSwitcherDialog(show: Boolean) = _state.update { it.copy(showAccountSwitcherDialog = show) }
    fun setShowCreateManagedRoomDialog(show: Boolean) = _state.update { it.copy(showCreateManagedRoomDialog = show) }
    fun setShowQuickSwitcher(show: Boolean) = _state.update { it.copy(showQuickSwitcher = show) }
    fun toggleQuickSwitcher() = _state.update { it.copy(showQuickSwitcher = !it.showQuickSwitcher) }
    fun setShowRoleplayDialog(show: Boolean) = _state.update { it.copy(showRoleplayDialog = show) }
    fun setShowVoiceSettingsDialog(show: Boolean) {
        if (show) voiceController.refreshAudioDevices()
        _state.update { it.copy(showVoiceSettingsDialog = show) }
    }
    fun setPreviewImageUrl(url: String?) = _state.update { it.copy(previewImageUrl = url) }
    fun saveOriginalImage(imageUrl: String) = revisionsReactions.saveOriginalImage(imageUrl)
    fun dismissBanner() = _state.update { it.copy(statusBanner = null) }

    // Message Revisions (Edit, Recall, History) & Emoji Reactions
    fun startEditingMessage(message: CachedMessageModel) = revisionsReactions.startEditingMessage(message)
    fun updateEditingPart(index: Int, value: String) = revisionsReactions.updateEditingPart(index, value)
    fun cancelEditingMessage() = revisionsReactions.cancelEditingMessage()
    fun submitEditingMessage() = revisionsReactions.submitEditingMessage()
    fun requestRecallMessage(message: CachedMessageModel) = revisionsReactions.requestRecallMessage(message)
    fun dismissRecallDialog() = revisionsReactions.dismissRecallDialog()
    fun confirmRecallMessage() = revisionsReactions.confirmRecallMessage()
    fun openRevisionHistory(message: CachedMessageModel) = revisionsReactions.openRevisionHistory(message)
    fun dismissRevisionHistory() = revisionsReactions.dismissRevisionHistory()
    fun toggleReaction(message: CachedMessageModel, emoji: String) = revisionsReactions.toggleReaction(message, emoji)
    fun openReactionPicker(message: CachedMessageModel) = revisionsReactions.openReactionPicker(message)
    fun dismissReactionPicker() = revisionsReactions.dismissReactionPicker()
    fun openReactionDetails(message: CachedMessageModel, initialEmoji: String? = null) =
        revisionsReactions.openReactionDetails(message, initialEmoji)
    fun dismissReactionDetails() = revisionsReactions.dismissReactionDetails()

    // Voice Chat Controls
    fun joinVoice() {
        val current = _state.value
        if (current.workspaceSection != WorkspaceSection.PUBLIC_ROOMS) return
        val client = activeHttpClient ?: return
        val ws = roomConnectionPool?.publicSocket(current.activeRoomId) ?: return
        val userId = current.currentUser?.id
            ?: current.activeSlot.accountKey.takeIf { current.isAuthenticated }
            ?: ""
        voiceController.join(
            httpClient = client,
            server = current.activeServer,
            roomId = current.activeRoomId,
            userId = userId,
            isAuthenticated = current.currentUser?.authenticated == true || current.isAuthenticated,
            sendTicketRequest = { requestId -> ws.requestVoiceTicket(requestId) },
        )
    }
    fun leaveVoice() = voiceController.leaveAsync()
    fun toggleVoiceMicrophone() = voiceController.toggleMicrophone()
    fun setVoiceOutputVolume(volume: Float) {
        voiceController.setOutputVolume(volume)
        updateVoiceAudioPreferences { it.copy(defaultOutputVolume = volume.coerceIn(0f, 2f)) }
    }
    fun toggleVoiceOutputMute() = voiceController.toggleOutputMute()
    fun setVoiceMemberVolume(memberId: String, volume: Float) = voiceController.setMemberVolume(memberId, volume)
    fun selectVoiceInputDevice(deviceId: String?) {
        voiceController.selectInputDevice(deviceId)
        updateVoiceAudioPreferences { it.copy(preferredInputDeviceId = deviceId) }
    }
    fun selectVoiceOutputDevice(deviceId: String?) {
        voiceController.selectOutputDevice(deviceId)
        updateVoiceAudioPreferences { it.copy(preferredOutputDeviceId = deviceId) }
    }
    fun refreshVoiceDevices() = voiceController.refreshAudioDevices()
    fun recoverVoiceReceiver() = voiceController.recoverReceiver()
    fun dismissVoiceNotice() = voiceController.dismissNotice()

    fun close() {
        TwilightLogBuffer.info("App", "Closing TwilightAppStore")
        TwilightLogBuffer.flushSync()
        keepAliveController.syncKeepAlive(enabled = false, connectedRoomCount = 0, isSignedInOrConnected = false)
        notificationBridge.cancelAll()
        voiceController.close()
        sessionEvents.teardownAccountSession()
        rootScope.cancel()
    }
}
