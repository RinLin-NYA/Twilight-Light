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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.auth.guest.GuestAuthService
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.model.AccountType
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthException
import moe.asahinahotaru.twilight.light.auth.oauth.SekaiPassOAuthService
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.export.ChatHistoryExporter
import moe.asahinahotaru.twilight.light.core.export.ExportFormat
import moe.asahinahotaru.twilight.light.core.export.saveExportedTextFile
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.media.PlatformSoundEffects
import moe.asahinahotaru.twilight.light.core.media.SoundCue
import moe.asahinahotaru.twilight.light.core.network.HttpClientFactory
import moe.asahinahotaru.twilight.light.core.network.NetworkProxyConfig
import moe.asahinahotaru.twilight.light.core.platform.PickedFile
import moe.asahinahotaru.twilight.light.core.platform.PlatformClipboardMedia
import moe.asahinahotaru.twilight.light.core.platform.PlatformFilePicker
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.core.text.CjkAutoSpacer
import moe.asahinahotaru.twilight.light.core.voice.VoiceMediaEngine
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertKind
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertLevel
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.ChatDisplayPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.FollowedMemberEntry
import moe.asahinahotaru.twilight.light.protocol.alerts.InboxAlertItem
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertClassifier
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomServerEvent
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomSocketClient
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionProtocol
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomPresenceState
import moe.asahinahotaru.twilight.light.protocol.dm.DmConversation
import moe.asahinahotaru.twilight.light.protocol.dm.DmMessage
import moe.asahinahotaru.twilight.light.protocol.dm.SocialAndDmClient
import moe.asahinahotaru.twilight.light.protocol.dm.SocialPerson
import moe.asahinahotaru.twilight.light.protocol.dm.UserInboxEvent
import moe.asahinahotaru.twilight.light.protocol.dm.UserInboxSocketClient
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogClient
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogIndex
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiEntry
import moe.asahinahotaru.twilight.light.protocol.nako.NakoAiClient
import moe.asahinahotaru.twilight.light.protocol.nako.NakoHistoryItem
import moe.asahinahotaru.twilight.light.protocol.nako.NakoPersona
import moe.asahinahotaru.twilight.light.protocol.nako.NakoProtocol
import moe.asahinahotaru.twilight.light.protocol.nako.NakoTrigger
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleValidationResult
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayCommand
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomEvent
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomInvite
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomMemberRecord
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomMessage
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSocketClient
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSummary
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomsClient
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomInfo
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomsClient
import moe.asahinahotaru.twilight.light.protocol.rooms.ServerConnectivityResult
import moe.asahinahotaru.twilight.light.protocol.rooms.VisibilityConsentRequirement
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerCatalogClient
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerEntry
import moe.asahinahotaru.twilight.light.protocol.storage.StorageV2Client
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceRestClient
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceSessionController
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceUiState
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.AccountSlotRecord
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.storage.repository.AppMetaRepository
import moe.asahinahotaru.twilight.light.storage.repository.CachedDmConversationModel
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.CachedRoomModel
import moe.asahinahotaru.twilight.light.storage.repository.DeliveryState
import moe.asahinahotaru.twilight.light.storage.repository.ReadingAnchorModel
import moe.asahinahotaru.twilight.light.storage.repository.VoiceAudioPreferences
import moe.asahinahotaru.twilight.light.ui.theme.DEFAULT_CUSTOM_SEED_ARGB
import moe.asahinahotaru.twilight.light.ui.theme.MemberListStyle
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import moe.asahinahotaru.twilight.light.ui.theme.ThemeMode
import moe.asahinahotaru.twilight.light.ui.theme.ThemePaletteStyle
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import kotlin.time.Clock
import kotlin.time.Instant

enum class WorkspaceSection {
    PUBLIC_ROOMS,
    MANAGED_ROOMS,
    DIRECT_MESSAGES,
}

enum class SettingsTab {
    MY_ACCOUNT,
    APPEARANCE_DISPLAY,
    CHAT_INPUT,
    NOTIFICATIONS_PRESENCE,
    VOICE_AUDIO,
    NETWORK_CONNECTION,
    STORAGE_DATA,
    ADVANCED,
    ABOUT,
}

data class ChannelNavEntry(
    val section: WorkspaceSection,
    val channelId: String,
)

class ChannelNavigationHistory(
    private val maxSize: Int = 50,
) {
    private val entries = mutableListOf<ChannelNavEntry>()
    private var cursor: Int = -1

    val canGoBack: Boolean get() = cursor > 0
    val canGoForward: Boolean get() = cursor in 0 until entries.lastIndex

    fun record(entry: ChannelNavEntry) {
        if (cursor in entries.indices && entries[cursor] == entry) return
        while (entries.size - 1 > cursor) {
            entries.removeAt(entries.lastIndex)
        }
        entries += entry
        if (entries.size > maxSize) {
            entries.removeAt(0)
        }
        cursor = entries.lastIndex
    }

    fun back(): ChannelNavEntry? {
        if (!canGoBack) return null
        cursor -= 1
        return entries[cursor]
    }

    fun forward(): ChannelNavEntry? {
        if (!canGoForward) return null
        cursor += 1
        return entries[cursor]
    }

    fun clear() {
        entries.clear()
        cursor = -1
    }
}

data class NakoStreamingState(
    val persona: NakoPersona,
    val targetChannelKind: String,
    val targetChannelId: String,
    val content: String = "",
    val reasoning: String = "",
)

data class ProfileCardState(
    val profile: ChatUserProfile,
    val relationshipState: String = "none",
    val requestId: String? = null,
    val loading: Boolean = false,
)

data class TwilightUiState(
    val servers: List<ServerProfile> = listOf(OfficialServerPresets.NIGHTCORD),
    val activeServer: ServerProfile = OfficialServerPresets.NIGHTCORD,
    val activeSlot: AccountSlotId = AccountSlotId.guest(OfficialServerPresets.OFFICIAL_ID),
    val accountsForServer: List<AccountSlotRecord> = emptyList(),
    val authBusy: Boolean = false,
    val workspaceSection: WorkspaceSection = WorkspaceSection.PUBLIC_ROOMS,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePreset: ThemePreset = ThemePreset.TWILIGHT_DARK,
    val themePaletteStyle: ThemePaletteStyle = ThemePaletteStyle.TONAL_SPOT,
    val customSeedColorArgb: Long = DEFAULT_CUSTOM_SEED_ARGB,
    val amoledPureBlack: Boolean = false,
    val fontScale: Float = 1.0f,
    val reduceMotion: Boolean = false,
    val memberListStyle: MemberListStyle = MemberListStyle.EXPRESSIVE_CARDS,
    val messageDensity: MessageDensity = MessageDensity.COZY,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val uiScaleOverride: Float? = null,
    val guestNickname: String = "",
    val rooms: List<OfficialRoomInfo> = OfficialRoomsClient.DEFAULT_OFFICIAL_ROOMS,
    val activeRoomId: String = OfficialRoomsClient.DEFAULT_OFFICIAL_ROOMS.first().id,
    val myManagedRooms: List<ManagedRoomSummary> = emptyList(),
    val lobbyManagedRooms: List<ManagedRoomSummary> = emptyList(),
    val activeManagedRoomId: String? = null,
    val activeManagedRoomRole: String? = null,
    val roomVisibility: String = "online",
    val visibilityConsent: VisibilityConsentRequirement? = null,
    val showManagedRoomSettingsDialog: Boolean = false,
    val managedRoomAdminBusy: Boolean = false,
    val managedRoomInvites: List<ManagedRoomInvite> = emptyList(),
    val managedRoomCreatedInviteUrl: String? = null,
    val managedRoomMembersList: List<ManagedRoomMemberRecord> = emptyList(),
    val showJoinByInviteDialog: Boolean = false,
    val invitePreviewRoom: ManagedRoomSummary? = null,
    val invitePreviewError: String? = null,
    val invitePreviewBusy: Boolean = false,
    val activeProfileCard: ProfileCardState? = null,
    val dmConversations: List<DmConversation> = emptyList(),
    val activeDmId: String? = null,
    val friends: List<SocialPerson> = emptyList(),
    val socialSearchQuery: String = "",
    val socialSearchResults: List<SocialPerson> = emptyList(),
    val nakoStreaming: NakoStreamingState? = null,
    val roleplayCustomRoles: List<String> = emptyList(),
    val roleplayActiveRole: String? = null,
    val connectionState: RoomConnectionState = RoomConnectionState.DISCONNECTED,
    val currentUser: ChatUserProfile? = null,
    val messages: List<CachedMessageModel> = emptyList(),
    val hasMoreHistory: Boolean = false,
    val loadingOlderHistory: Boolean = false,
    val presence: RoomPresenceState = RoomPresenceState(),
    val stickers: List<StickerEntry> = emptyList(),
    val stickersLoading: Boolean = false,
    val emojiCatalog: EmojiCatalogIndex = EmojiCatalogIndex.FALLBACK,
    val showMessageSearchDialog: Boolean = false,
    val jumpToMessageId: String? = null,
    val savedReadingAnchor: ReadingAnchorModel? = null,
    val alertPreferences: AlertPreferences = AlertPreferences(),
    val chatDisplayPreferences: ChatDisplayPreferences = ChatDisplayPreferences(),
    val voiceAudioPreferences: VoiceAudioPreferences = VoiceAudioPreferences(),
    val channelCacheLimit: Int = 2000,
    val networkProxyConfig: NetworkProxyConfig = NetworkProxyConfig(),
    val developerMode: Boolean = false,
    val desktopCustomTitleBar: Boolean = false,
    val desktopMinimizeToTray: Boolean = false,
    val canNavigateBack: Boolean = false,
    val canNavigateForward: Boolean = false,
    val exportBusy: Boolean = false,
    val inboxAlerts: List<InboxAlertItem> = emptyList(),
    val activeAlertToast: InboxAlertItem? = null,
    val showInboxDialog: Boolean = false,
    val isTimelineAtBottom: Boolean = true,
    val cachedMessageCount: Long = 0L,
    val draftText: String = "",
    val replyTarget: CachedMessageModel? = null,
    val uploadProgress: Float? = null,
    val previewImageUrl: String? = null,
    val statusBanner: String? = null,
    val showMembersPane: Boolean = true,
    val showStickerPicker: Boolean = false,
    val showServerDialog: Boolean = false,
    val editingServerProfile: ServerProfile? = null,
    val serverTestBusy: Boolean = false,
    val serverTestResult: ServerConnectivityResult? = null,
    val showSettingsDialog: Boolean = false,
    val settingsTab: SettingsTab = SettingsTab.MY_ACCOUNT,
    val settingsMobileInDetail: Boolean = false,
    val showJoinRoomDialog: Boolean = false,
    val joinRoomInitialTab: Int = 0,
    val showAccountSwitcherDialog: Boolean = false,
    val showCreateManagedRoomDialog: Boolean = false,
    val showQuickSwitcher: Boolean = false,
    val showRoleplayDialog: Boolean = false,
    val showVoiceSettingsDialog: Boolean = false,
    val voice: VoiceUiState = VoiceUiState(),
) {
    val isAuthenticated: Boolean
        get() = activeSlot.accountKey != AccountSlotId.GUEST_KEY

    val activeAccountRecord: AccountSlotRecord?
        get() = accountsForServer.firstOrNull { it.slotId == activeSlot }

    val activeDisplayName: String
        get() = currentUser?.displayName?.ifBlank { null }
            ?: activeAccountRecord?.displayName?.ifBlank { null }
            ?: guestNickname

    val activeRoom: OfficialRoomInfo
        get() = rooms.firstOrNull { it.id == activeRoomId }
            ?: OfficialRoomInfo(id = activeRoomId, name = activeRoomId, kind = "custom")

    val activeManagedRoom: ManagedRoomSummary?
        get() = myManagedRooms.firstOrNull { it.id == activeManagedRoomId }
            ?: lobbyManagedRooms.firstOrNull { it.id == activeManagedRoomId }

    val activeDmConversation: DmConversation?
        get() = dmConversations.firstOrNull { it.id == activeDmId }

    val onlineMembers: List<ChatUserProfile>
        get() = presence.onlineMembers

    val offlineMembers: List<ChatUserProfile>
        get() = presence.offlineMembers

    val isInRoleplayRoom: Boolean
        get() = workspaceSection == WorkspaceSection.PUBLIC_ROOMS && RoleplayProtocol.isRoleplayRoom(activeRoomId)

    val allRoleplayRoles: List<String>
        get() = RoleplayProtocol.DEFAULT_ROLES + roleplayCustomRoles

    val effectiveRoleplayPrefixLength: Int
        get() = if (isInRoleplayRoom) RoleplayProtocol.prefixFor(activeRoomId, roleplayActiveRole).length else 0
}

/**
 * Coordinates multi-server switching, multi-account hot switching with per-slot isolated SQLite
 * databases, SEKAI Pass OAuth 2.1, public ChatRooms, Managed Rooms, Direct Messages & Friends,
 * sticker catalog, and Storage v2 file uploads.
 */
class TwilightAppStore(
    private val platformInfo: PlatformInfo,
    private val metaRepository: AppMetaRepository,
    private val cacheRepository: AccountCacheRepository,
    private val guestAuthService: GuestAuthService,
    private val oauthService: SekaiPassOAuthService,
    private val officialRoomsClient: OfficialRoomsClient,
    private val managedRoomsClient: ManagedRoomsClient,
    private val socialAndDmClient: SocialAndDmClient,
    private val stickerCatalogClient: StickerCatalogClient,
    private val emojiCatalogClient: EmojiCatalogClient = EmojiCatalogClient(),
    private val storageV2Client: StorageV2Client,
    private val nakoAiClient: NakoAiClient,
    private val voiceRestClient: VoiceRestClient,
    private val voiceMediaEngine: VoiceMediaEngine,
    private val filePicker: PlatformFilePicker,
    private val clipboardMedia: PlatformClipboardMedia,
) {
    private val rootScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val voiceController = VoiceSessionController(
        scope = rootScope,
        restClient = voiceRestClient,
        mediaEngine = voiceMediaEngine,
    )

    private val _state = MutableStateFlow(TwilightUiState(voice = voiceController.state.value))
    val state: StateFlow<TwilightUiState> = _state.asStateFlow()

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
    }

    private var accountScope: CoroutineScope? = null
    private var activeHttpClient: HttpClient? = null
    private val presenceDebounceJobs = mutableMapOf<String, Job>()
    private var publicSocket: ChatRoomSocketClient? = null
    private var managedSocket: ManagedRoomSocketClient? = null
    private var inboxSocket: UserInboxSocketClient? = null
    private var nakoStreamJob: Job? = null
    private val collectorJobs = mutableListOf<Job>()
    private var managedOldestSeq: Long = Long.MAX_VALUE
    private var dmOldestSeq: Long = Long.MAX_VALUE
    private var dmLatestSeq: Long = 0L
    private val channelNavHistory = ChannelNavigationHistory()
    private var navigatingHistory = false
    private var started = false

    fun start() {
        if (started) return
        started = true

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
        val desktopCustomTitleBar = metaRepository.getDesktopCustomTitleBar()
        val desktopMinimizeToTray = metaRepository.getDesktopMinimizeToTray()

        TwilightLogBuffer.info("App", "Starting Twilight Light on ${platformInfo.displayName}")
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
                desktopCustomTitleBar = desktopCustomTitleBar,
                desktopMinimizeToTray = desktopMinimizeToTray,
            )
        }
        val savedAccountKey = metaRepository.getActiveAccountKey(activeServer.id)
        activateAccountSession(activeServer, AccountSlotId(activeServer.id, savedAccountKey))
    }

    fun selectServer(serverId: String) {
        val target = _state.value.servers.firstOrNull { it.id == serverId } ?: return
        if (target.id == _state.value.activeServer.id && accountScope != null) {
            if (_state.value.workspaceSection == WorkspaceSection.DIRECT_MESSAGES) {
                selectWorkspaceSection(WorkspaceSection.PUBLIC_ROOMS)
            }
            return
        }
        metaRepository.setActiveServerId(target.id)
        val savedAccountKey = metaRepository.getActiveAccountKey(target.id)
        activateAccountSession(target, AccountSlotId(target.id, savedAccountKey))
    }

    fun openAddServerDialog() {
        _state.update {
            it.copy(
                showServerDialog = true,
                editingServerProfile = null,
                serverTestBusy = false,
                serverTestResult = null,
            )
        }
    }

    fun openEditServerDialog(server: ServerProfile) {
        _state.update {
            it.copy(
                showServerDialog = true,
                editingServerProfile = server,
                serverTestBusy = false,
                serverTestResult = null,
            )
        }
    }

    fun dismissServerDialog() {
        _state.update {
            it.copy(
                showServerDialog = false,
                editingServerProfile = null,
                serverTestBusy = false,
                serverTestResult = null,
            )
        }
    }

    fun testServerConnectivity(chatBaseUrl: String) {
        val client = activeHttpClient ?: return
        rootScope.launch {
            _state.update { it.copy(serverTestBusy = true, serverTestResult = null) }
            val result = officialRoomsClient.testConnectivity(chatBaseUrl, client)
            _state.update { it.copy(serverTestBusy = false, serverTestResult = result) }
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
                sortOrder = _state.value.servers.size,
                createdAtMs = now,
            )
        }
        metaRepository.upsertServer(profile)
        val servers = metaRepository.getAllServers()
        val wasEditingActive = existing != null && _state.value.activeServer.id == profile.id
        _state.update { current ->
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
            activateAccountSession(profile, _state.value.activeSlot)
        }
    }

    fun deleteServer(serverId: String) {
        if (serverId == OfficialServerPresets.OFFICIAL_ID) return
        metaRepository.deleteServer(serverId)
        val servers = metaRepository.ensureDefaultServerSeeded()
        _state.update {
            it.copy(
                servers = servers,
                showServerDialog = false,
                editingServerProfile = null,
                showSettingsDialog = false,
            )
        }
        if (_state.value.activeServer.id == serverId) {
            selectServer(servers.first().id)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        metaRepository.setThemeMode(mode)
        _state.update { it.copy(themeMode = mode) }
    }

    fun setThemePreset(preset: ThemePreset) {
        val normalized = when (preset) {
            ThemePreset.LIGHT, ThemePreset.PURE_BLACK -> ThemePreset.TWILIGHT_DARK
            else -> preset
        }
        metaRepository.setThemePreset(normalized)
        _state.update { it.copy(themePreset = normalized) }
    }

    fun setThemePaletteStyle(style: ThemePaletteStyle) {
        metaRepository.setThemePaletteStyle(style)
        _state.update { it.copy(themePaletteStyle = style) }
    }

    fun setCustomSeedColorArgb(argb: Long) {
        metaRepository.setCustomSeedColorArgb(argb)
        _state.update { it.copy(customSeedColorArgb = argb) }
    }

    fun setAmoledPureBlack(enabled: Boolean) {
        metaRepository.setAmoledPureBlack(enabled)
        _state.update { it.copy(amoledPureBlack = enabled) }
    }

    fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.40f)
        metaRepository.setFontScale(clamped)
        _state.update { it.copy(fontScale = clamped) }
    }

    fun setReduceMotion(enabled: Boolean) {
        metaRepository.setReduceMotion(enabled)
        _state.update { it.copy(reduceMotion = enabled) }
    }

    fun setMemberListStyle(style: MemberListStyle) {
        metaRepository.setMemberListStyle(style)
        _state.update { it.copy(memberListStyle = style) }
    }

    fun setMessageDensity(density: MessageDensity) {
        metaRepository.setMessageDensity(density)
        _state.update { it.copy(messageDensity = density) }
    }

    fun openSettings(tab: SettingsTab? = null) {
        val targetTab = tab ?: SettingsTab.MY_ACCOUNT
        refreshStorageStats()
        if (targetTab == SettingsTab.VOICE_AUDIO) {
            voiceController.refreshAudioDevices()
        }
        _state.update {
            it.copy(
                showSettingsDialog = true,
                settingsTab = targetTab,
                settingsMobileInDetail = tab != null,
            )
        }
    }

    fun selectSettingsTab(tab: SettingsTab) {
        if (tab == SettingsTab.VOICE_AUDIO) {
            voiceController.refreshAudioDevices()
        } else if (tab == SettingsTab.STORAGE_DATA) {
            refreshStorageStats()
        }
        _state.update { it.copy(settingsTab = tab, settingsMobileInDetail = true) }
    }

    fun exitSettingsMobileDetail() {
        _state.update { it.copy(settingsMobileInDetail = false) }
    }

    fun updateChatDisplayPreferences(transform: (ChatDisplayPreferences) -> ChatDisplayPreferences) {
        val next = transform(_state.value.chatDisplayPreferences)
        metaRepository.setChatDisplayPreferences(next)
        _state.update { it.copy(chatDisplayPreferences = next) }
    }

    fun updateVoiceAudioPreferences(transform: (VoiceAudioPreferences) -> VoiceAudioPreferences) {
        val next = transform(_state.value.voiceAudioPreferences)
        metaRepository.setVoiceAudioPreferences(next)
        _state.update { it.copy(voiceAudioPreferences = next) }
    }

    fun setChannelCacheLimit(limit: Int) {
        metaRepository.setChannelCacheLimit(limit)
        _state.update { it.copy(channelCacheLimit = metaRepository.getChannelCacheLimit()) }
    }

    fun saveNetworkProxyConfig(config: NetworkProxyConfig, reconnectNow: Boolean = true) {
        val sanitized = config.copy(
            host = config.host.trim(),
            port = config.port.coerceIn(1, 65535),
        )
        metaRepository.setNetworkProxyConfig(sanitized)
        _state.update { it.copy(networkProxyConfig = sanitized) }
        TwilightLogBuffer.info(
            "Network",
            if (sanitized.enabled && sanitized.isValid()) {
                "Updated proxy to ${sanitized.type.name}://${sanitized.host}:${sanitized.port}"
            } else {
                "Disabled custom network proxy"
            },
        )
        if (reconnectNow) {
            val current = _state.value
            activateAccountSession(current.activeServer, current.activeSlot)
        }
    }

    fun setDeveloperMode(enabled: Boolean) {
        metaRepository.setDeveloperMode(enabled)
        _state.update { it.copy(developerMode = enabled) }
    }

    fun setDesktopCustomTitleBar(enabled: Boolean) {
        metaRepository.setDesktopCustomTitleBar(enabled)
        _state.update { it.copy(desktopCustomTitleBar = enabled) }
    }

    fun setDesktopMinimizeToTray(enabled: Boolean) {
        metaRepository.setDesktopMinimizeToTray(enabled)
        _state.update { it.copy(desktopMinimizeToTray = enabled) }
    }

    fun exportCurrentChannelHistory(format: ExportFormat) {
        val current = _state.value
        if (current.exportBusy) return
        val tuple = activeChannelTuple(current) ?: return
        val channelTitle = when (current.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> current.activeRoom.name
            WorkspaceSection.MANAGED_ROOMS -> current.activeManagedRoom?.name ?: tuple.second
            WorkspaceSection.DIRECT_MESSAGES -> current.activeDmConversation?.peer?.displayName?.ifBlank { tuple.second }
                ?: tuple.second
        }
        _state.update { it.copy(exportBusy = true) }
        rootScope.launch {
            try {
                val allMessages = cacheRepository.getAllMessagesByChannelAsc(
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
                    _state.update {
                        it.copy(
                            exportBusy = false,
                            statusBanner = "Exported ${allMessages.size} messages to $savedPath",
                        )
                    }
                } else {
                    _state.update { it.copy(exportBusy = false) }
                }
            } catch (e: Exception) {
                TwilightLogBuffer.error("Export", "Failed to export history: ${e.message}")
                _state.update {
                    it.copy(
                        exportBusy = false,
                        statusBanner = e.message ?: "Failed to export chat history",
                    )
                }
            }
        }
    }

    private fun recordChannelNavigation(section: WorkspaceSection, channelId: String) {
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

    fun resetDefaultPreferences() {
        metaRepository.resetUserPreferencesToDefaults()
        val defaultVoice = VoiceAudioPreferences()
        voiceController.setOutputVolume(defaultVoice.defaultOutputVolume)
        voiceController.selectInputDevice(null)
        voiceController.selectOutputDevice(null)
        _state.update {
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
            )
        }
    }

    fun refreshStorageStats() {
        val slot = _state.value.activeSlot
        val count = runCatching { cacheRepository.countAllMessages(slot) }.getOrDefault(0L)
        _state.update { it.copy(cachedMessageCount = count) }
    }

    fun clearCurrentChannelCache() {
        val current = _state.value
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
        cacheRepository.clearChannelMessages(current.activeSlot, kind, id)
        val remaining = runCatching { cacheRepository.countAllMessages(current.activeSlot) }.getOrDefault(0L)
        _state.update {
            it.copy(
                messages = emptyList(),
                cachedMessageCount = remaining,
                statusBanner = "Cleared local cache for current channel",
            )
        }
    }

    fun clearAllLocalCache() {
        val slot = _state.value.activeSlot
        cacheRepository.clearAllMessages(slot)
        _state.update {
            it.copy(
                messages = emptyList(),
                cachedMessageCount = 0L,
                statusBanner = "Cleared all locally cached messages for this account",
            )
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        metaRepository.setAppLanguage(language)
        _state.update { it.copy(appLanguage = language) }
    }

    fun setUiScaleOverride(scale: Float?) {
        metaRepository.setUiScaleOverride(scale)
        _state.update { it.copy(uiScaleOverride = metaRepository.getUiScaleOverride()) }
    }

    fun updateGuestNickname(nickname: String) {
        val server = _state.value.activeServer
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
        _state.update {
            it.copy(
                guestNickname = saved,
                accountsForServer = metaRepository.getAccountsForServer(server.id),
            )
        }
        if (!_state.value.isAuthenticated && _state.value.workspaceSection == WorkspaceSection.PUBLIC_ROOMS) {
            connectActivePublicRoom(_state.value.activeRoomId)
        }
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
                activateAccountSession(server, result.slotId)
            } catch (e: Exception) {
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
        activateAccountSession(server, slotId)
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
                activateAccountSession(server, guest)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Workspace Navigation (Public Rooms / Managed Rooms / Direct Messages)
    // -------------------------------------------------------------------------

    fun selectWorkspaceSection(section: WorkspaceSection) {
        val current = _state.value
        if (current.workspaceSection == section) return
        saveCurrentDraft()

        when (section) {
            WorkspaceSection.PUBLIC_ROOMS -> {
                managedSocket?.disconnect()
                val cached = cacheRepository.getRecentMessages(
                    current.activeSlot,
                    AccountCacheRepository.CHANNEL_ROOM,
                    current.activeRoomId,
                )
                val hasLocalOlder = cached.minOfOrNull { it.createdAtMs }?.let { oldest ->
                    cacheRepository.hasMessagesBefore(
                        current.activeSlot,
                        AccountCacheRepository.CHANNEL_ROOM,
                        current.activeRoomId,
                        oldest,
                    )
                } == true
                val draft = cacheRepository.getDraft(
                    current.activeSlot,
                    AccountCacheRepository.CHANNEL_ROOM,
                    current.activeRoomId,
                )
                val readingAnchor = loadSavedAnchor(
                    current.activeSlot,
                    AccountCacheRepository.CHANNEL_ROOM,
                    current.activeRoomId,
                )
                _state.update {
                    it.copy(
                        workspaceSection = section,
                        messages = cached,
                        draftText = draft,
                        replyTarget = null,
                        visibilityConsent = null,
                        hasMoreHistory = hasLocalOlder || it.isAuthenticated,
                        savedReadingAnchor = readingAnchor,
                        presence = RoomPresenceState(),
                    )
                }
                connectActivePublicRoom(current.activeRoomId)
            }
            WorkspaceSection.MANAGED_ROOMS -> {
                voiceController.leaveAsync()
                publicSocket?.disconnect()
                _state.update {
                    it.copy(
                        workspaceSection = section,
                        messages = emptyList(),
                        draftText = "",
                        replyTarget = null,
                        presence = RoomPresenceState(),
                        hasMoreHistory = false,
                        connectionState = RoomConnectionState.DISCONNECTED,
                    )
                }
                refreshManagedRooms()
                val existingId = _state.value.activeManagedRoomId
                if (existingId != null && _state.value.isAuthenticated) {
                    selectManagedRoom(existingId)
                }
            }
            WorkspaceSection.DIRECT_MESSAGES -> {
                voiceController.leaveAsync()
                publicSocket?.disconnect()
                managedSocket?.disconnect()
                _state.update {
                    it.copy(
                        workspaceSection = section,
                        messages = emptyList(),
                        draftText = "",
                        replyTarget = null,
                        visibilityConsent = null,
                        presence = RoomPresenceState(),
                        hasMoreHistory = false,
                        connectionState = if (it.isAuthenticated) RoomConnectionState.CONNECTED else RoomConnectionState.DISCONNECTED,
                    )
                }
                refreshSocialAndDms()
                val existingDm = _state.value.activeDmId
                if (existingDm != null && _state.value.isAuthenticated) {
                    selectDmConversation(existingDm)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Public / Legacy Rooms
    // -------------------------------------------------------------------------

    fun selectRoom(roomId: String) {
        val normalized = roomId.trim()
        if (normalized.isEmpty()) return
        val currentState = _state.value
        if (currentState.workspaceSection == WorkspaceSection.PUBLIC_ROOMS &&
            normalized == currentState.activeRoomId &&
            currentState.connectionState != RoomConnectionState.DISCONNECTED
        ) {
            return
        }

        saveCurrentDraft()
        managedSocket?.disconnect()

        val updatedRooms = if (currentState.rooms.any { it.id == normalized }) {
            currentState.rooms
        } else {
            val customRoom = OfficialRoomInfo(id = normalized, name = normalized, kind = "custom")
            cacheRepository.upsertRoom(
                currentState.activeSlot,
                CachedRoomModel(
                    roomId = customRoom.id,
                    roomKind = "LEGACY",
                    displayName = customRoom.name,
                    description = "",
                    lastActivityAtMs = Clock.System.now().toEpochMilliseconds(),
                ),
            )
            currentState.rooms + customRoom
        }

        val cachedMessages = cacheRepository.getRecentMessages(
            slotId = currentState.activeSlot,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = normalized,
        )
        val hasLocalOlder = cachedMessages.minOfOrNull { it.createdAtMs }?.let { oldest ->
            cacheRepository.hasMessagesBefore(
                slotId = currentState.activeSlot,
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = normalized,
                beforeTimestampMs = oldest,
            )
        } == true
        val nextDraft = cacheRepository.getDraft(
            slotId = currentState.activeSlot,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = normalized,
        )

        val readingAnchor = loadSavedAnchor(
            currentState.activeSlot,
            AccountCacheRepository.CHANNEL_ROOM,
            normalized,
        )
        recordChannelNavigation(WorkspaceSection.PUBLIC_ROOMS, normalized)
        _state.update {
            it.copy(
                workspaceSection = WorkspaceSection.PUBLIC_ROOMS,
                rooms = updatedRooms,
                activeRoomId = normalized,
                messages = cachedMessages,
                presence = RoomPresenceState(),
                hasMoreHistory = hasLocalOlder || it.isAuthenticated,
                loadingOlderHistory = false,
                savedReadingAnchor = readingAnchor,
                draftText = nextDraft,
                replyTarget = null,
                visibilityConsent = null,
                statusBanner = null,
                showJoinRoomDialog = false,
            )
        }
        connectActivePublicRoom(normalized)
    }

    fun loadOlderHistory() {
        val current = _state.value
        if (current.loadingOlderHistory || !current.hasMoreHistory) return
        val scope = accountScope ?: return
        val slot = current.activeSlot

        when (current.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> {
                val roomId = current.activeRoomId
                val oldestTs = current.messages.minOfOrNull { it.createdAtMs } ?: return
                // Serve older pages from local SQLite cache first before hitting the server
                val localOlder = cacheRepository.getMessagesBefore(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    beforeTimestampMs = oldestTs,
                )
                if (localOlder.isNotEmpty()) {
                    _state.update { state ->
                        if (state.workspaceSection != WorkspaceSection.PUBLIC_ROOMS || state.activeRoomId != roomId) {
                            return@update state
                        }
                        val byId = state.messages.associateBy { it.messageId }.toMutableMap()
                        for (m in localOlder) if (m.messageId !in byId) byId[m.messageId] = m
                        val merged = byId.values.sortedBy { it.createdAtMs }
                        val newOldest = merged.minOfOrNull { it.createdAtMs }
                        val moreLocal = newOldest != null && cacheRepository.hasMessagesBefore(
                            slot,
                            AccountCacheRepository.CHANNEL_ROOM,
                            roomId,
                            newOldest,
                        )
                        state.copy(
                            messages = merged,
                            hasMoreHistory = moreLocal || state.isAuthenticated,
                            loadingOlderHistory = false,
                        )
                    }
                    return
                }
                if (!current.isAuthenticated) {
                    _state.update { it.copy(hasMoreHistory = false) }
                    return
                }
                _state.update { it.copy(loadingOlderHistory = true) }
                scope.launch {
                    val sent = publicSocket?.requestHistory(before = oldestTs)
                    if (sent == null) {
                        _state.update { it.copy(loadingOlderHistory = false) }
                    }
                }
            }
            WorkspaceSection.MANAGED_ROOMS -> {
                val roomId = current.activeManagedRoomId ?: return
                val oldestTs = current.messages.minOfOrNull { it.createdAtMs }
                if (oldestTs != null) {
                    val localOlder = cacheRepository.getMessagesBefore(
                        slotId = slot,
                        channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                        channelId = roomId,
                        beforeTimestampMs = oldestTs,
                    )
                    if (localOlder.isNotEmpty()) {
                        localOlder.mapNotNull { AccountCacheRepository.extractManagedSeq(roomId, it.messageId) }
                            .minOrNull()
                            ?.let { minSeq -> managedOldestSeq = minOf(managedOldestSeq, minSeq) }
                        _state.update { state ->
                            if (state.workspaceSection != WorkspaceSection.MANAGED_ROOMS || state.activeManagedRoomId != roomId) {
                                return@update state
                            }
                            val byId = state.messages.associateBy { it.messageId }.toMutableMap()
                            for (m in localOlder) if (m.messageId !in byId) byId[m.messageId] = m
                            val merged = byId.values.sortedBy { it.createdAtMs }
                            val newOldest = merged.minOfOrNull { it.createdAtMs }
                            val moreLocal = newOldest != null && cacheRepository.hasMessagesBefore(
                                slot,
                                AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                                roomId,
                                newOldest,
                            )
                            state.copy(
                                messages = merged,
                                hasMoreHistory = moreLocal || (managedOldestSeq > 1L && managedOldestSeq != Long.MAX_VALUE),
                                loadingOlderHistory = false,
                            )
                        }
                        return
                    }
                }
                if (managedOldestSeq <= 1L || managedOldestSeq == Long.MAX_VALUE) {
                    _state.update { it.copy(hasMoreHistory = false) }
                    return
                }
                _state.update { it.copy(loadingOlderHistory = true) }
                scope.launch {
                    val ok = managedSocket?.requestOlderHistory(managedOldestSeq) == true
                    if (!ok) _state.update { it.copy(loadingOlderHistory = false) }
                }
            }
            WorkspaceSection.DIRECT_MESSAGES -> {
                val convId = current.activeDmId ?: return
                val oldestTs = current.messages.minOfOrNull { it.createdAtMs }
                if (oldestTs != null) {
                    val localOlder = cacheRepository.getMessagesBefore(
                        slotId = slot,
                        channelKind = AccountCacheRepository.CHANNEL_DM,
                        channelId = convId,
                        beforeTimestampMs = oldestTs,
                    )
                    if (localOlder.isNotEmpty()) {
                        localOlder.mapNotNull { AccountCacheRepository.extractDmSeq(convId, it.messageId) }
                            .minOrNull()
                            ?.let { minSeq -> dmOldestSeq = minOf(dmOldestSeq, minSeq) }
                        _state.update { state ->
                            if (state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES || state.activeDmId != convId) {
                                return@update state
                            }
                            val byId = state.messages.associateBy { it.messageId }.toMutableMap()
                            for (m in localOlder) if (m.messageId !in byId) byId[m.messageId] = m
                            val merged = byId.values.sortedBy { it.createdAtMs }
                            val newOldest = merged.minOfOrNull { it.createdAtMs }
                            val moreLocal = newOldest != null && cacheRepository.hasMessagesBefore(
                                slot,
                                AccountCacheRepository.CHANNEL_DM,
                                convId,
                                newOldest,
                            )
                            state.copy(
                                messages = merged,
                                hasMoreHistory = moreLocal || (dmOldestSeq > 1L && dmOldestSeq != Long.MAX_VALUE),
                                loadingOlderHistory = false,
                            )
                        }
                        return
                    }
                }
                if (dmOldestSeq <= 1L || dmOldestSeq == Long.MAX_VALUE) {
                    _state.update { it.copy(hasMoreHistory = false) }
                    return
                }
                val client = activeHttpClient ?: return
                _state.update { it.copy(loadingOlderHistory = true) }
                scope.launch {
                    try {
                        val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                        val page = socialAndDmClient.fetchMessages(
                            server = current.activeServer,
                            httpClient = client,
                            accessToken = token,
                            conversationId = convId,
                            beforeSeq = dmOldestSeq,
                        )
                        mergeDmMessages(current.activeSlot, convId, page.messages, page.more)
                    } catch (e: Exception) {
                        _state.update { it.copy(statusBanner = e.message) }
                    } finally {
                        _state.update { it.copy(loadingOlderHistory = false) }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Managed Rooms
    // -------------------------------------------------------------------------

    fun refreshManagedRooms() {
        val current = _state.value
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return

        scope.launch {
            try {
                val lobby = managedRoomsClient.fetchPublicLobby(current.activeServer, client)
                _state.update { it.copy(lobbyManagedRooms = lobby.rooms) }
            } catch (_: Exception) {
                // Discovery may be disabled on some instances
            }
            if (current.isAuthenticated) {
                try {
                    val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                    val mine = managedRoomsClient.fetchMyRooms(current.activeServer, client, token)
                    _state.update { it.copy(myManagedRooms = mine.rooms) }
                    for (room in mine.rooms) {
                        cacheRepository.upsertRoom(
                            current.activeSlot,
                            CachedRoomModel(
                                roomId = room.id,
                                roomKind = "MANAGED",
                                displayName = room.name,
                                description = room.description,
                                visibilityPolicy = room.visibilityPolicy,
                            ),
                        )
                    }
                } catch (_: Exception) {
                    // Managed rooms may be disabled on some instances
                }
            }
        }
    }

    fun selectManagedRoom(roomId: String) {
        val current = _state.value
        if (!current.isAuthenticated) {
            _state.update { it.copy(statusBanner = "Sign in with SEKAI Pass to join managed rooms") }
            return
        }
        saveCurrentDraft()
        publicSocket?.disconnect()

        val cached = cacheRepository.getRecentMessages(
            current.activeSlot,
            AccountCacheRepository.CHANNEL_MANAGED_ROOM,
            roomId,
        )
        val hasLocalOlder = cached.minOfOrNull { it.createdAtMs }?.let { oldest ->
            cacheRepository.hasMessagesBefore(
                current.activeSlot,
                AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                roomId,
                oldest,
            )
        } == true
        val draft = cacheRepository.getDraft(
            current.activeSlot,
            AccountCacheRepository.CHANNEL_MANAGED_ROOM,
            roomId,
        )
        managedOldestSeq = cached
            .mapNotNull { AccountCacheRepository.extractManagedSeq(roomId, it.messageId) }
            .minOrNull() ?: Long.MAX_VALUE
        val readingAnchor = loadSavedAnchor(
            current.activeSlot,
            AccountCacheRepository.CHANNEL_MANAGED_ROOM,
            roomId,
        )
        recordChannelNavigation(WorkspaceSection.MANAGED_ROOMS, roomId)
        _state.update {
            it.copy(
                workspaceSection = WorkspaceSection.MANAGED_ROOMS,
                activeManagedRoomId = roomId,
                messages = cached,
                draftText = draft,
                replyTarget = null,
                savedReadingAnchor = readingAnchor,
                visibilityConsent = null,
                presence = RoomPresenceState(),
                hasMoreHistory = hasLocalOlder,
                statusBanner = null,
            )
        }
        val client = activeHttpClient ?: return
        val ws = managedSocket ?: return
        ws.connect(
            httpClient = client,
            server = current.activeServer,
            roomId = roomId,
            accessTokenProvider = { force ->
                obtainAccessToken(current.activeServer, current.activeSlot, client, force)
            },
        )
    }

    fun createManagedRoom(
        name: String,
        description: String,
        discoverability: String,
        joinPolicy: String,
        visibilityPolicy: String,
    ) {
        val current = _state.value
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        if (!current.isAuthenticated) return

        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val created = managedRoomsClient.createRoom(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    name = name,
                    description = description,
                    discoverability = discoverability,
                    joinPolicy = joinPolicy,
                    visibilityPolicy = visibilityPolicy,
                )
                _state.update {
                    it.copy(
                        myManagedRooms = (listOf(created) + it.myManagedRooms).distinctBy { r -> r.id },
                        showCreateManagedRoomDialog = false,
                    )
                }
                selectManagedRoom(created.id)
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "Failed to create room") }
            }
        }
    }

    fun joinManagedRoom(roomId: String) {
        val current = _state.value
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        if (!current.isAuthenticated) {
            _state.update { it.copy(statusBanner = "Sign in with SEKAI Pass to join managed rooms") }
            return
        }
        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val joined = managedRoomsClient.joinRoom(current.activeServer, client, token, roomId)
                refreshManagedRooms()
                if (joined != null) {
                    _state.update {
                        it.copy(myManagedRooms = (listOf(joined) + it.myManagedRooms).distinctBy { r -> r.id })
                    }
                }
                selectManagedRoom(roomId)
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "Failed to join room") }
            }
        }
    }

    fun leaveManagedRoom(roomId: String) {
        val current = _state.value
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        if (!current.isAuthenticated) return

        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                managedRoomsClient.leaveRoom(current.activeServer, client, token, roomId)
                if (_state.value.activeManagedRoomId == roomId) {
                    managedSocket?.disconnect()
                    _state.update {
                        it.copy(
                            activeManagedRoomId = null,
                            messages = emptyList(),
                            presence = RoomPresenceState(),
                            visibilityConsent = null,
                        )
                    }
                }
                refreshManagedRooms()
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "Failed to leave room") }
            }
        }
    }

    fun confirmManagedVisibility(visibility: String) {
        val req = _state.value.visibilityConsent ?: return
        val scope = accountScope ?: return
        scope.launch {
            managedSocket?.confirmVisibility(visibility = visibility, confirmPolicy = req.requiredPolicy)
        }
    }

    fun setRoomVisibility(visibility: String) {
        val current = _state.value
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        scope.launch {
            val ok = when (current.workspaceSection) {
                WorkspaceSection.PUBLIC_ROOMS -> publicSocket?.setVisibility(visibility) == true
                WorkspaceSection.MANAGED_ROOMS -> managedSocket?.confirmVisibility(visibility, null) == true
                WorkspaceSection.DIRECT_MESSAGES -> false
            }
            if (ok) {
                _state.update { it.copy(roomVisibility = visibility) }
            }
        }
    }

    fun setShowManagedRoomSettingsDialog(show: Boolean) {
        _state.update {
            it.copy(
                showManagedRoomSettingsDialog = show,
                managedRoomCreatedInviteUrl = if (show) it.managedRoomCreatedInviteUrl else null,
            )
        }
        if (show) refreshManagedRoomAdminData()
    }

    fun refreshManagedRoomAdminData() {
        val current = _state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            _state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val detail = managedRoomsClient.getRoom(current.activeServer, client, token, roomId)
                val isOwner = detail.role == "owner" || detail.room.ownerId == current.activeSlot.accountKey
                val invites = if (isOwner) {
                    runCatching { managedRoomsClient.listInvites(current.activeServer, client, token, roomId) }
                        .getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                val members = runCatching {
                    managedRoomsClient.listMembers(
                        server = current.activeServer,
                        httpClient = client,
                        accessToken = token,
                        roomId = roomId,
                        viewRosterOnly = !isOwner,
                    ).members
                }.getOrDefault(emptyList())
                _state.update { state ->
                    state.copy(
                        activeManagedRoomRole = detail.role ?: state.activeManagedRoomRole,
                        myManagedRooms = listOf(detail.room) + state.myManagedRooms.filterNot { it.id == detail.room.id },
                        managedRoomInvites = invites,
                        managedRoomMembersList = members,
                        managedRoomAdminBusy = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to load room details",
                    )
                }
            }
        }
    }

    fun updateManagedRoomSettings(
        name: String,
        description: String,
        discoverability: String,
        joinPolicy: String,
        visibilityPolicy: String,
    ) {
        val current = _state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            _state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = managedRoomsClient.updateRoom(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    roomId = roomId,
                    name = name,
                    description = description,
                    discoverability = discoverability,
                    joinPolicy = joinPolicy,
                    visibilityPolicy = visibilityPolicy,
                )
                _state.update { state ->
                    state.copy(
                        managedRoomAdminBusy = false,
                        activeManagedRoomRole = updated.role ?: state.activeManagedRoomRole,
                        myManagedRooms = listOf(updated.room) + state.myManagedRooms.filterNot { it.id == updated.room.id },
                        statusBanner = null,
                    )
                }
                refreshManagedRooms()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to update room settings",
                    )
                }
            }
        }
    }

    fun createManagedRoomInvite(expiresInSec: Long = 86400L, maxUses: Int = 1) {
        val current = _state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            _state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val created = managedRoomsClient.createInvite(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    roomId = roomId,
                    expiresInSec = expiresInSec,
                    maxUses = maxUses,
                )
                val inviteUrl = ManagedRoomsClient.buildInviteUrl(current.activeServer, roomId, created.secret)
                val invites = runCatching {
                    managedRoomsClient.listInvites(current.activeServer, client, token, roomId)
                }.getOrDefault(_state.value.managedRoomInvites)
                _state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        managedRoomCreatedInviteUrl = inviteUrl,
                        managedRoomInvites = invites,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to create invite",
                    )
                }
            }
        }
    }

    fun revokeManagedRoomInvite(inviteId: String) {
        val current = _state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            _state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                managedRoomsClient.revokeInvite(current.activeServer, client, token, roomId, inviteId)
                _state.update { state ->
                    state.copy(
                        managedRoomAdminBusy = false,
                        managedRoomInvites = state.managedRoomInvites.filterNot { it.id == inviteId },
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to revoke invite",
                    )
                }
            }
        }
    }

    fun moderateManagedRoomMember(accountId: String, action: String) {
        val current = _state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            _state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                managedRoomsClient.moderateMember(current.activeServer, client, token, roomId, accountId, action)
                refreshManagedRoomAdminData()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Member moderation failed",
                    )
                }
            }
        }
    }

    fun transferManagedRoomOwnership(targetAccountId: String) {
        val current = _state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            _state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = managedRoomsClient.transferOwnership(
                    current.activeServer,
                    client,
                    token,
                    roomId,
                    targetAccountId,
                )
                _state.update { state ->
                    state.copy(
                        managedRoomAdminBusy = false,
                        activeManagedRoomRole = updated.role ?: "member",
                        myManagedRooms = listOf(updated.room) + state.myManagedRooms.filterNot { it.id == updated.room.id },
                        managedRoomInvites = emptyList(),
                        managedRoomCreatedInviteUrl = null,
                    )
                }
                refreshManagedRoomAdminData()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to transfer ownership",
                    )
                }
            }
        }
    }

    fun archiveActiveManagedRoom() {
        val current = _state.value
        val roomId = current.activeManagedRoomId ?: return
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            _state.update { it.copy(managedRoomAdminBusy = true) }
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = managedRoomsClient.archiveRoom(current.activeServer, client, token, roomId)
                _state.update { state ->
                    state.copy(
                        managedRoomAdminBusy = false,
                        showManagedRoomSettingsDialog = false,
                        myManagedRooms = listOf(updated.room) + state.myManagedRooms.filterNot { it.id == updated.room.id },
                        managedRoomInvites = emptyList(),
                    )
                }
                refreshManagedRooms()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        managedRoomAdminBusy = false,
                        statusBanner = e.message ?: "Failed to archive room",
                    )
                }
            }
        }
    }

    fun setShowJoinByInviteDialog(show: Boolean) {
        if (show) {
            openJoinRoomDialog(initialTab = 1)
        } else {
            setShowJoinRoomDialog(false)
        }
    }

    fun openJoinRoomDialog(initialTab: Int = 0) {
        _state.update {
            it.copy(
                showJoinRoomDialog = true,
                joinRoomInitialTab = initialTab.coerceIn(0, 1),
                showJoinByInviteDialog = false,
                invitePreviewRoom = null,
                invitePreviewError = null,
                invitePreviewBusy = false,
            )
        }
    }

    fun previewManagedRoomInvite(rawInput: String) {
        val current = _state.value
        if (!current.isAuthenticated) return
        val parsed = ManagedRoomsClient.parseInviteInput(rawInput)
        if (parsed == null) {
            _state.update { it.copy(invitePreviewRoom = null, invitePreviewError = "Invalid invite link format") }
            return
        }
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            _state.update { it.copy(invitePreviewBusy = true, invitePreviewError = null) }
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val detail = managedRoomsClient.previewInvite(
                    current.activeServer,
                    client,
                    token,
                    parsed.roomId,
                    parsed.secret,
                )
                _state.update {
                    it.copy(
                        invitePreviewBusy = false,
                        invitePreviewRoom = detail.room,
                        invitePreviewError = null,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        invitePreviewBusy = false,
                        invitePreviewRoom = null,
                        invitePreviewError = e.message ?: "Invite unavailable",
                    )
                }
            }
        }
    }

    fun acceptManagedRoomInvite(rawInput: String) {
        val current = _state.value
        if (!current.isAuthenticated) return
        val parsed = ManagedRoomsClient.parseInviteInput(rawInput)
        if (parsed == null) {
            _state.update { it.copy(invitePreviewError = "Invalid invite link format") }
            return
        }
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            _state.update { it.copy(invitePreviewBusy = true, invitePreviewError = null) }
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val joined = managedRoomsClient.acceptInvite(
                    current.activeServer,
                    client,
                    token,
                    parsed.roomId,
                    parsed.secret,
                )
                _state.update { state ->
                    val nextRooms = if (joined != null) {
                        listOf(joined) + state.myManagedRooms.filterNot { it.id == joined.id }
                    } else {
                        state.myManagedRooms
                    }
                    state.copy(
                        invitePreviewBusy = false,
                        showJoinByInviteDialog = false,
                        showJoinRoomDialog = false,
                        invitePreviewRoom = null,
                        myManagedRooms = nextRooms,
                    )
                }
                refreshManagedRooms()
                selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS)
                selectManagedRoom(parsed.roomId)
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        invitePreviewBusy = false,
                        invitePreviewError = e.message ?: "Failed to accept invite",
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Direct Messages & Friends
    // -------------------------------------------------------------------------

    fun refreshSocialAndDms() {
        val current = _state.value
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return

        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                try {
                    socialAndDmClient.registerSocialProfile(current.activeServer, client, token)
                } catch (_: Exception) {
                    // Non-fatal if social registration is rate-limited
                }
                val friendsResp = runCatching {
                    socialAndDmClient.fetchFriends(current.activeServer, client, token)
                }.getOrNull()
                val convResp = runCatching {
                    socialAndDmClient.fetchConversations(current.activeServer, client, token)
                }.getOrNull()

                if (friendsResp != null) {
                    _state.update { it.copy(friends = friendsResp.people) }
                }
                if (convResp != null) {
                    val visible = convResp.conversations.filterNot { it.hidden }
                        .sortedByDescending { it.updatedAt }
                    for (conv in visible) {
                        cacheDmConversation(current.activeSlot, conv, convResp.revision)
                    }
                    _state.update { it.copy(dmConversations = visible) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message) }
            }
        }
    }

    fun updateSocialSearchQuery(query: String) {
        _state.update { it.copy(socialSearchQuery = query) }
    }

    fun searchPeople() {
        val current = _state.value
        val query = current.socialSearchQuery.trim()
        if (!current.isAuthenticated || query.isEmpty()) {
            _state.update { it.copy(socialSearchResults = emptyList()) }
            return
        }
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val results = socialAndDmClient.searchPeople(current.activeServer, client, token, query)
                _state.update { it.copy(socialSearchResults = results) }
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "User search failed") }
            }
        }
    }

    fun openProfileCard(fallback: ChatUserProfile) {
        val current = _state.value
        val existingFriend = current.friends.firstOrNull { it.profile.id == fallback.id && fallback.id.isNotBlank() }
        _state.update {
            it.copy(
                activeProfileCard = ProfileCardState(
                    profile = existingFriend?.profile ?: fallback,
                    relationshipState = existingFriend?.state ?: "none",
                    requestId = existingFriend?.requestId,
                    loading = fallback.id.isNotBlank() && fallback.authenticated,
                ),
            )
        }
        if (fallback.id.isBlank() || !fallback.authenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            try {
                val fetchedProfile = runCatching {
                    socialAndDmClient.fetchPublicProfile(current.activeServer, client, fallback.id)
                }.getOrNull()
                val rel = if (current.isAuthenticated && fallback.id != current.activeSlot.accountKey) {
                    runCatching {
                        val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                        socialAndDmClient.fetchRelationship(current.activeServer, client, token, fallback.id)
                    }.getOrNull()
                } else {
                    null
                }
                _state.update { state ->
                    val card = state.activeProfileCard
                    if (card == null || card.profile.id != fallback.id) return@update state
                    state.copy(
                        activeProfileCard = card.copy(
                            profile = fetchedProfile?.copy(online = card.profile.online || fetchedProfile.online) ?: card.profile,
                            relationshipState = rel?.state ?: card.relationshipState,
                            requestId = rel?.requestId ?: card.requestId,
                            loading = false,
                        ),
                    )
                }
            } catch (_: Exception) {
                _state.update { state ->
                    val card = state.activeProfileCard
                    if (card == null || card.profile.id != fallback.id) state else state.copy(activeProfileCard = card.copy(loading = false))
                }
            }
        }
    }

    fun dismissProfileCard() {
        _state.update { it.copy(activeProfileCard = null) }
    }

    fun performFriendAction(peerId: String, action: String, requestId: String? = null) {
        val current = _state.value
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val rel = socialAndDmClient.friendAction(current.activeServer, client, token, peerId, action, requestId)
                _state.update { state ->
                    val card = state.activeProfileCard
                    if (card != null && card.profile.id == peerId) {
                        state.copy(
                            activeProfileCard = card.copy(
                                relationshipState = rel.state,
                                requestId = rel.requestId,
                            ),
                        )
                    } else {
                        state
                    }
                }
                refreshSocialAndDms()
                if (current.socialSearchQuery.isNotBlank()) searchPeople()
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "Friend action failed") }
            }
        }
    }

    fun openDmWithPeer(peerId: String, sourceType: String? = null, sourceRoom: String? = null) {
        val current = _state.value
        if (!current.isAuthenticated) return
        val isFriend = current.friends.any {
            it.profile.id == peerId && (it.state == "friends" || it.state == "friend")
        }
        val resolvedSourceType = sourceType ?: when {
            isFriend -> "friend"
            current.workspaceSection == WorkspaceSection.MANAGED_ROOMS -> "managed"
            else -> "room"
        }
        val resolvedSourceRoom = sourceRoom ?: when (resolvedSourceType) {
            "managed" -> current.activeManagedRoomId
            "room" -> current.activeRoomId
            else -> null
        }
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val conv = socialAndDmClient.openConversation(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    peerId = peerId,
                    sourceType = resolvedSourceType,
                    sourceRoom = resolvedSourceRoom,
                )
                cacheDmConversation(current.activeSlot, conv, 0L)
                _state.update { state ->
                    val merged = (listOf(conv) + state.dmConversations.filterNot { it.id == conv.id })
                        .sortedByDescending { it.updatedAt }
                    state.copy(dmConversations = merged, activeProfileCard = null)
                }
                selectDmConversation(conv.id)
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "Failed to open DM") }
            }
        }
    }

    fun selectDmConversation(conversationId: String) {
        val current = _state.value
        if (!current.isAuthenticated) return
        saveCurrentDraft()
        publicSocket?.disconnect()
        managedSocket?.disconnect()

        val cached = cacheRepository.getRecentMessages(
            current.activeSlot,
            AccountCacheRepository.CHANNEL_DM,
            conversationId,
        )
        val hasLocalOlder = cached.minOfOrNull { it.createdAtMs }?.let { oldest ->
            cacheRepository.hasMessagesBefore(
                current.activeSlot,
                AccountCacheRepository.CHANNEL_DM,
                conversationId,
                oldest,
            )
        } == true
        val cachedSeqs = cached.mapNotNull { AccountCacheRepository.extractDmSeq(conversationId, it.messageId) }
        val draft = cacheRepository.getDraft(
            current.activeSlot,
            AccountCacheRepository.CHANNEL_DM,
            conversationId,
        )
        dmOldestSeq = cachedSeqs.minOrNull() ?: Long.MAX_VALUE
        dmLatestSeq = cachedSeqs.maxOrNull() ?: 0L

        val readingAnchor = loadSavedAnchor(
            current.activeSlot,
            AccountCacheRepository.CHANNEL_DM,
            conversationId,
        )
        recordChannelNavigation(WorkspaceSection.DIRECT_MESSAGES, conversationId)
        _state.update {
            it.copy(
                workspaceSection = WorkspaceSection.DIRECT_MESSAGES,
                activeDmId = conversationId,
                messages = cached,
                draftText = draft,
                replyTarget = null,
                savedReadingAnchor = readingAnchor,
                visibilityConsent = null,
                presence = RoomPresenceState(),
                hasMoreHistory = hasLocalOlder || (dmOldestSeq > 1L && dmOldestSeq != Long.MAX_VALUE),
                connectionState = RoomConnectionState.CONNECTED,
                statusBanner = null,
            )
        }

        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        val syncAfterSeq = dmLatestSeq.takeIf { it > 0L }
        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val resp = socialAndDmClient.fetchMessages(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    conversationId = conversationId,
                    afterSeq = syncAfterSeq,
                )
                resp.conversation?.let { conv ->
                    cacheDmConversation(current.activeSlot, conv, 0L)
                    upsertDmInState(conv)
                }
                if (syncAfterSeq != null && resp.more) {
                    // Missed more than one page while away: upsert this page and also pull latest window
                    mergeDmMessages(
                        current.activeSlot,
                        conversationId,
                        resp.messages,
                        hasMore = _state.value.hasMoreHistory || true,
                    )
                    val latestPage = socialAndDmClient.fetchMessages(current.activeServer, client, token, conversationId)
                    mergeDmMessages(current.activeSlot, conversationId, latestPage.messages, latestPage.more || hasLocalOlder)
                } else {
                    val effectiveHasMore = if (syncAfterSeq != null) {
                        hasLocalOlder || (dmOldestSeq > 1L && dmOldestSeq != Long.MAX_VALUE)
                    } else {
                        resp.more || hasLocalOlder
                    }
                    mergeDmMessages(current.activeSlot, conversationId, resp.messages, effectiveHasMore)
                }
                val maxSeq = resp.messages.maxOfOrNull { it.seq } ?: resp.conversation?.lastSeq ?: dmLatestSeq
                if (maxSeq > 0L) {
                    try {
                        val updated = socialAndDmClient.markRead(
                            current.activeServer,
                            client,
                            token,
                            conversationId,
                            maxSeq,
                        )
                        upsertDmInState(updated)
                    } catch (_: Exception) {
                        // Best-effort read receipt
                    }
                }
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "Failed to load DM messages") }
            }
        }
    }

    fun respondToDmRequest(conversationId: String, accept: Boolean) {
        val current = _state.value
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = if (accept) {
                    socialAndDmClient.acceptRequest(current.activeServer, client, token, conversationId)
                } else {
                    socialAndDmClient.rejectRequest(current.activeServer, client, token, conversationId)
                }
                cacheDmConversation(current.activeSlot, updated, 0L)
                upsertDmInState(updated)
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message) }
            }
        }
    }

    fun setDmRefuseIncoming(conversationId: String, refuse: Boolean) {
        val current = _state.value
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = socialAndDmClient.setRefuseIncoming(
                    current.activeServer,
                    client,
                    token,
                    conversationId,
                    refuse,
                )
                cacheDmConversation(current.activeSlot, updated, 0L)
                upsertDmInState(updated)
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "Failed to update DM preference") }
            }
        }
    }

    fun setDmHidden(conversationId: String, hidden: Boolean) {
        val current = _state.value
        if (!current.isAuthenticated) return
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val updated = socialAndDmClient.setHidden(
                    current.activeServer,
                    client,
                    token,
                    conversationId,
                    hidden,
                )
                cacheDmConversation(current.activeSlot, updated, 0L)
                upsertDmInState(updated)
                if (hidden && _state.value.activeDmId == conversationId) {
                    _state.update { it.copy(activeDmId = null, messages = emptyList()) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "Failed to update DM visibility") }
            }
        }
    }

    fun retryFailedMessage(message: CachedMessageModel) {
        if (message.deliveryState != DeliveryState.FAILED) return
        val current = _state.value
        val clientMsgId = message.clientMessageId ?: ChatRoomProtocol.generateClientMessageId()
        val stripped = message.content.replace(Regex("^<\\\$SEKAI:Reply:[^>]*>\\s*"), "")
        val pending = message.copy(deliveryState = DeliveryState.PENDING)
        cacheRepository.upsertMessage(current.activeSlot, pending)
        _state.update { state ->
            state.copy(
                messages = state.messages.map { if (it.messageId == message.messageId) pending else it },
                statusBanner = null,
            )
        }
        val scope = accountScope ?: return
        scope.launch {
            when (message.channelKind) {
                AccountCacheRepository.CHANNEL_ROOM -> {
                    val sent = publicSocket?.sendMessage(message.content, clientMsgId) == true
                    if (!sent) markMessageFailed(current.activeSlot, pending)
                }
                AccountCacheRepository.CHANNEL_MANAGED_ROOM -> {
                    val (kind, payload) = resolveManagedOrDmPayload(stripped)
                    val sent = managedSocket?.sendMessage(payload, clientMsgId, null, kind) == true
                    if (!sent) markMessageFailed(current.activeSlot, pending)
                }
                AccountCacheRepository.CHANNEL_DM -> {
                    val client = activeHttpClient ?: run {
                        markMessageFailed(current.activeSlot, pending)
                        return@launch
                    }
                    try {
                        val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                        val (kind, payload) = resolveManagedOrDmPayload(stripped)
                        val resp = socialAndDmClient.sendMessage(
                            server = current.activeServer,
                            httpClient = client,
                            accessToken = token,
                            conversationId = message.channelId,
                            text = payload,
                            clientMessageId = clientMsgId,
                            replyToSeq = null,
                            kind = kind,
                        )
                        resp.conversation?.let { conv ->
                            cacheDmConversation(current.activeSlot, conv, resp.revision)
                            upsertDmInState(conv)
                        }
                        resp.message?.let { sent ->
                            mergeDmMessages(current.activeSlot, message.channelId, listOf(sent), _state.value.hasMoreHistory)
                        }
                    } catch (e: Exception) {
                        markMessageFailed(current.activeSlot, pending)
                        _state.update { it.copy(statusBanner = e.message ?: "Retry failed") }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Composer, Stickers, Uploads & Sending
    // -------------------------------------------------------------------------

    fun updateDraft(text: String) {
        _state.update { it.copy(draftText = text) }
    }

    fun setReplyTarget(message: CachedMessageModel?) {
        _state.update { it.copy(replyTarget = message) }
    }

    fun insertStickerIntoDraft(sticker: StickerEntry) {
        val token = "[${sticker.code}]"
        _state.update { current ->
            val next = if (current.draftText.isBlank()) token else "${current.draftText} $token"
            current.copy(draftText = next, showStickerPicker = false)
        }
    }

    fun insertEmojiIntoDraft(emoji: EmojiEntry) {
        val token = ":${emoji.shortcode}:"
        _state.update { current ->
            val sep = if (current.draftText.isEmpty() || current.draftText.last().isWhitespace()) "" else " "
            current.copy(draftText = "${current.draftText}$sep$token ")
        }
    }

    fun setShowMessageSearchDialog(show: Boolean) {
        _state.update { it.copy(showMessageSearchDialog = show) }
    }

    fun requestJumpToMessage(messageId: String) {
        _state.update { it.copy(jumpToMessageId = messageId) }
    }

    fun clearJumpToMessage() {
        _state.update { it.copy(jumpToMessageId = null) }
    }

    fun saveCurrentReadingAnchor(anchorMessageId: String, anchorCreatedAtMs: Long) {
        val current = _state.value
        if (!current.chatDisplayPreferences.rememberReadingPosition) return
        val (kind, id) = activeChannelTuple(current) ?: return
        val now = Clock.System.now().toEpochMilliseconds()
        cacheRepository.saveReadingAnchor(
            slotId = current.activeSlot,
            channelKind = kind,
            channelId = id,
            anchorMessageId = anchorMessageId,
            anchorCreatedAtMs = anchorCreatedAtMs,
            nowMs = now,
        )
    }

    fun dismissReadingAnchorBanner() {
        _state.update { it.copy(savedReadingAnchor = null) }
    }

    fun clearCurrentNakoContext() {
        val current = _state.value
        val now = Clock.System.now().toEpochMilliseconds()
        val scopeKey = when (current.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> "room:${current.activeRoomId}"
            WorkspaceSection.MANAGED_ROOMS -> "managed:${current.activeManagedRoomId ?: return}"
            WorkspaceSection.DIRECT_MESSAGES -> "dm:${current.activeDmId ?: return}"
        }
        cacheRepository.saveNakoClearTimestamp(current.activeSlot, scopeKey, now)
        _state.update { it.copy(statusBanner = "Cleared Nako AI conversation context for this channel.") }
    }

    private fun loadSavedAnchor(slotId: AccountSlotId, channelKind: String, channelId: String): ReadingAnchorModel? {
        if (!_state.value.chatDisplayPreferences.rememberReadingPosition) return null
        return cacheRepository.getReadingAnchor(slotId, channelKind, channelId)
    }

    private fun activeChannelTuple(state: TwilightUiState): Pair<String, String>? = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> AccountCacheRepository.CHANNEL_ROOM to state.activeRoomId
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoomId?.let { AccountCacheRepository.CHANNEL_MANAGED_ROOM to it }
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmId?.let { AccountCacheRepository.CHANNEL_DM to it }
    }

    fun createRandomPrivateRoom() {
        val current = _state.value
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        scope.launch {
            try {
                val roomId = officialRoomsClient.createPrivateRoom(current.activeServer, client)
                _state.update { it.copy(showJoinRoomDialog = false) }
                selectRoom(roomId)
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "Failed to create private room") }
            }
        }
    }

    fun updateAlertPreferences(transform: (AlertPreferences) -> AlertPreferences) {
        val next = transform(_state.value.alertPreferences)
        metaRepository.setAlertPreferences(next)
        _state.update { it.copy(alertPreferences = next) }
    }

    fun setRoomAlertLevel(channelKey: String, level: AlertLevel?) {
        updateAlertPreferences { prefs ->
            val updated = prefs.roomOverrides.toMutableMap()
            if (level == null) updated.remove(channelKey) else updated[channelKey] = level
            prefs.copy(roomOverrides = updated)
        }
    }

    fun setDndDuration(durationMs: Long) {
        val until = if (durationMs <= 0L) 0L else Clock.System.now().toEpochMilliseconds() + durationMs
        updateAlertPreferences { it.copy(dndUntilMs = until) }
    }

    fun setDndUntilTomorrow() {
        val tz = TimeZone.currentSystemDefault()
        val nowLdt = Instant.fromEpochMilliseconds(Clock.System.now().toEpochMilliseconds()).toLocalDateTime(tz)
        val tomorrowStart = LocalDate(nowLdt.year, nowLdt.month, nowLdt.day)
            .plus(DatePeriod(days = 1))
            .atStartOfDayIn(tz)
            .toEpochMilliseconds()
        updateAlertPreferences { it.copy(dndUntilMs = tomorrowStart) }
    }

    fun setDndPermanent() {
        updateAlertPreferences { it.copy(dndUntilMs = AlertPreferences.DND_PERMANENT_MS) }
    }

    fun previewAlertSound(cue: SoundCue = SoundCue.MENTION) {
        val prefs = _state.value.alertPreferences
        PlatformSoundEffects.play(cue, prefs.soundVolume, bypassThrottle = true)
    }

    fun testAlertSound() = previewAlertSound(SoundCue.MENTION)

    fun toggleFollowMember(userId: String, displayName: String) {
        if (userId.isBlank()) return
        updateAlertPreferences { prefs ->
            val updated = prefs.followedMembers.toMutableMap()
            if (updated.containsKey(userId)) {
                updated.remove(userId)
            } else {
                updated[userId] = FollowedMemberEntry(
                    userId = userId,
                    displayName = displayName.ifBlank { userId },
                    online = true,
                    offline = true,
                )
            }
            prefs.copy(followedMembers = updated)
        }
    }

    fun unfollowMember(userId: String) {
        updateAlertPreferences { prefs ->
            val updated = prefs.followedMembers.toMutableMap()
            updated.remove(userId)
            prefs.copy(followedMembers = updated)
        }
    }

    fun setTimelineAtBottom(atBottom: Boolean) {
        if (_state.value.isTimelineAtBottom != atBottom) {
            _state.update { it.copy(isTimelineAtBottom = atBottom) }
        }
    }

    fun resetAllRoomAlertOverrides() {
        updateAlertPreferences { it.copy(roomOverrides = emptyMap()) }
    }

    private fun cancelPresenceDebounceJobs() {
        presenceDebounceJobs.values.forEach { it.cancel() }
        presenceDebounceJobs.clear()
    }

    private fun schedulePresenceAlert(
        userId: String,
        displayName: String,
        online: Boolean,
        channelKind: String,
        channelId: String,
        channelLabel: String,
    ) {
        if (userId.isBlank()) return
        val current = _state.value
        val selfId = if (current.isAuthenticated) current.activeSlot.accountKey else current.currentUser?.id
        if (userId == selfId) return
        val scope = accountScope ?: return
        presenceDebounceJobs.remove(userId)?.cancel()
        val delayMs = if (online) 2_000L else 15_000L
        presenceDebounceJobs[userId] = scope.launch {
            delay(delayMs)
            presenceDebounceJobs.remove(userId)
            val snapshot = _state.value
            val now = Clock.System.now().toEpochMilliseconds()
            val (showNotice, playSound) = snapshot.alertPreferences.shouldAlertPresence(userId, online, now)
            if (!showNotice && !playSound) return@launch
            if (playSound) {
                PlatformSoundEffects.play(
                    if (online) SoundCue.PRESENCE_ONLINE else SoundCue.PRESENCE_OFFLINE,
                    snapshot.alertPreferences.soundVolume,
                )
            }
            if (showNotice) {
                val label = displayName.ifBlank { snapshot.alertPreferences.followedMembers[userId]?.displayName ?: userId }
                val alert = InboxAlertItem(
                    id = "presence:$userId:$online:$now",
                    kind = if (online) AlertKind.PRESENCE_ONLINE else AlertKind.PRESENCE_OFFLINE,
                    channelKind = channelKind,
                    channelId = channelId,
                    channelLabel = channelLabel,
                    messageId = "",
                    senderName = label,
                    preview = if (online) "Online" else "Offline",
                    timestampMs = now,
                    unread = true,
                )
                _state.update { st ->
                    st.copy(
                        inboxAlerts = (listOf(alert) + st.inboxAlerts).take(60),
                        activeAlertToast = alert,
                    )
                }
            }
        }
    }

    fun setShowInboxDialog(show: Boolean) {
        _state.update { it.copy(showInboxDialog = show) }
    }

    fun markAllInboxRead() {
        _state.update { state ->
            state.copy(inboxAlerts = state.inboxAlerts.map { it.copy(unread = false) })
        }
    }

    fun clearInboxAlerts() {
        _state.update { it.copy(inboxAlerts = emptyList(), activeAlertToast = null) }
    }

    fun dismissAlertToast() {
        _state.update { it.copy(activeAlertToast = null) }
    }

    fun openInboxAlert(item: InboxAlertItem) {
        _state.update { state ->
            state.copy(
                activeAlertToast = null,
                inboxAlerts = state.inboxAlerts.map {
                    if (it.id == item.id) it.copy(unread = false) else it
                },
            )
        }
        when (item.channelKind) {
            AccountCacheRepository.CHANNEL_ROOM -> {
                if (_state.value.workspaceSection != WorkspaceSection.PUBLIC_ROOMS || _state.value.activeRoomId != item.channelId) {
                    selectRoom(item.channelId)
                }
            }
            AccountCacheRepository.CHANNEL_MANAGED_ROOM -> {
                if (_state.value.workspaceSection != WorkspaceSection.MANAGED_ROOMS || _state.value.activeManagedRoomId != item.channelId) {
                    selectWorkspaceSection(WorkspaceSection.MANAGED_ROOMS)
                    selectManagedRoom(item.channelId)
                }
            }
            AccountCacheRepository.CHANNEL_DM -> {
                if (_state.value.workspaceSection != WorkspaceSection.DIRECT_MESSAGES || _state.value.activeDmId != item.channelId) {
                    selectWorkspaceSection(WorkspaceSection.DIRECT_MESSAGES)
                    selectDmConversation(item.channelId)
                }
            }
        }
        if (item.messageId.isNotBlank()) {
            requestJumpToMessage(item.messageId)
        }
    }

    private fun processIncomingMessageAlert(
        message: CachedMessageModel,
        channelKey: String,
        channelLabel: String,
        isDirectMessage: Boolean,
        repeated: Boolean = false,
    ) {
        val current = _state.value
        val currentUserId = if (current.isAuthenticated) current.activeSlot.accountKey else current.currentUser?.id
        val byTs = current.messages.associateBy { it.createdAtMs }
        val bySeq = buildMap<Long, CachedMessageModel> {
            for (m in current.messages) {
                val seq = m.messageId.substringAfterLast('_').toLongOrNull()
                if (seq != null && seq > 0L) put(seq, m)
            }
        }
        val replyIsSelf = MessageAlertClassifier.isReplyingToSelf(
            content = message.content,
            messagesByTs = byTs,
            messagesBySeq = bySeq,
            currentUserId = currentUserId,
            currentDisplayName = current.activeDisplayName,
        )
        val kind = MessageAlertClassifier.classify(
            content = message.content,
            senderId = message.senderId,
            senderName = message.senderName,
            currentUserId = currentUserId,
            currentDisplayName = current.activeDisplayName,
            isDirectMessage = isDirectMessage,
            repeated = repeated,
            replyTargetIsSelf = replyIsSelf,
        ) ?: return

        val now = Clock.System.now().toEpochMilliseconds()
        val prefs = current.alertPreferences
        val activeChannelKey = when (current.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> "pub:${current.activeRoomId}"
            WorkspaceSection.MANAGED_ROOMS -> "mgd:${current.activeManagedRoomId}"
            WorkspaceSection.DIRECT_MESSAGES -> "dm:${current.activeDmId}"
        }
        val isActivelyViewingChannel = activeChannelKey == channelKey &&
            current.isTimelineAtBottom &&
            !current.showSettingsDialog

        val playSound = prefs.shouldPlaySound(kind, channelKey, now, isActivelyViewingChannel)
        val showNotice = prefs.shouldShowNotice(kind, channelKey, now, isActivelyViewingChannel)

        if (playSound) {
            val cue = when (kind) {
                AlertKind.MESSAGE -> SoundCue.MESSAGE
                AlertKind.REPLY -> SoundCue.REPLY
                AlertKind.EVERYONE -> SoundCue.EVERYONE
                else -> SoundCue.MENTION
            }
            PlatformSoundEffects.play(cue, prefs.soundVolume)
        }

        if (kind != AlertKind.MESSAGE || showNotice) {
            val alert = InboxAlertItem(
                id = "${message.messageId}:$now",
                kind = kind,
                channelKind = message.channelKind,
                channelId = message.channelId,
                channelLabel = channelLabel,
                messageId = message.messageId,
                senderName = message.senderName,
                preview = MessageAlertClassifier.plainPreview(message.content),
                timestampMs = message.createdAtMs,
                unread = true,
            )
            _state.update { state ->
                state.copy(
                    inboxAlerts = if (kind != AlertKind.MESSAGE) {
                        (listOf(alert) + state.inboxAlerts).take(60)
                    } else {
                        state.inboxAlerts
                    },
                    activeAlertToast = if (showNotice) alert else state.activeAlertToast,
                )
            }
        }
    }

    fun insertMentionIntoDraft(candidate: MentionCandidate) {
        val token = MentionProtocol.formatCandidate(candidate)
        _state.update { current ->
            val base = current.draftText
            val sep = if (base.isEmpty() || base.last().isWhitespace()) "" else " "
            current.copy(draftText = "$base$sep$token ")
        }
    }

    fun hasClipboardMedia(): Boolean = clipboardMedia.hasMediaOrFile()

    fun pasteClipboardMedia() {
        if (_state.value.uploadProgress != null) return
        val scope = accountScope ?: return
        scope.launch {
            val picked = runCatching { clipboardMedia.readMediaOrFile() }.getOrNull() ?: return@launch
            uploadPickedFile(picked)
        }
    }

    fun pickAndUploadFile() {
        val current = _state.value
        if (current.uploadProgress != null) return
        if (current.workspaceSection != WorkspaceSection.PUBLIC_ROOMS) {
            _state.update { it.copy(statusBanner = "File uploads are only supported in public rooms") }
            return
        }
        val scope = accountScope ?: return
        scope.launch {
            val picked = runCatching { filePicker.pickFile() }.getOrNull() ?: return@launch
            uploadPickedFile(picked)
        }
    }

    fun uploadExternalFile(file: PickedFile) {
        val current = _state.value
        if (current.uploadProgress != null) return
        if (current.workspaceSection != WorkspaceSection.PUBLIC_ROOMS) {
            _state.update { it.copy(statusBanner = "File uploads are only supported in public rooms") }
            return
        }
        val scope = accountScope ?: return
        scope.launch {
            uploadPickedFile(file)
        }
    }

    // -------------------------------------------------------------------------
    // Nako AI (Self-Hosted) & Roleplay ("语C")
    // -------------------------------------------------------------------------

    fun cancelNakoStreaming() {
        nakoStreamJob?.cancel()
        nakoStreamJob = null
        _state.update { it.copy(nakoStreaming = null) }
    }

    fun selectRoleplayRole(roleName: String?) {
        val current = _state.value
        val resolved = roleName?.takeIf { it in current.allRoleplayRoles }
        cacheRepository.saveRoleplayActiveRole(
            current.activeSlot,
            resolved,
            Clock.System.now().toEpochMilliseconds(),
        )
        _state.update { it.copy(roleplayActiveRole = resolved, showRoleplayDialog = false) }
    }

    fun addRoleplayCustomRole(rawName: String): String? {
        val current = _state.value
        if (current.roleplayCustomRoles.size >= RoleplayProtocol.MAX_CUSTOM_ROLES) {
            return "Maximum of ${RoleplayProtocol.MAX_CUSTOM_ROLES} custom roles reached."
        }
        val check = RoleplayProtocol.validateRoleName(rawName, current.allRoleplayRoles)
        if (check is RoleValidationResult.Invalid) {
            return check.message
        }
        val validName = (check as RoleValidationResult.Valid).name
        val updated = current.roleplayCustomRoles + validName
        val now = Clock.System.now().toEpochMilliseconds()
        cacheRepository.saveRoleplayCustomRoles(current.activeSlot, updated, now)
        cacheRepository.saveRoleplayActiveRole(current.activeSlot, validName, now)
        _state.update {
            it.copy(
                roleplayCustomRoles = updated,
                roleplayActiveRole = validName,
                showRoleplayDialog = false,
            )
        }
        return null
    }

    fun removeRoleplayCustomRole(roleName: String) {
        val current = _state.value
        if (roleName !in current.roleplayCustomRoles) return
        val updated = current.roleplayCustomRoles.filterNot { it == roleName }
        val nextActive = if (current.roleplayActiveRole == roleName) null else current.roleplayActiveRole
        val now = Clock.System.now().toEpochMilliseconds()
        cacheRepository.saveRoleplayCustomRoles(current.activeSlot, updated, now)
        cacheRepository.saveRoleplayActiveRole(current.activeSlot, nextActive, now)
        _state.update {
            it.copy(
                roleplayCustomRoles = updated,
                roleplayActiveRole = nextActive,
            )
        }
    }

    private suspend fun uploadPickedFile(picked: PickedFile) {
        val current = _state.value
        val client = activeHttpClient ?: return
        _state.update { it.copy(uploadProgress = 0.01f, statusBanner = null) }
        try {
            val token = if (current.isAuthenticated) {
                runCatching { obtainAccessToken(current.activeServer, current.activeSlot, client, false) }.getOrNull()
            } else {
                null
            }
            val uploaded = storageV2Client.upload(
                server = current.activeServer,
                httpClient = client,
                fileName = picked.name,
                mimeType = picked.mimeType,
                bytes = picked.bytes,
                accessToken = token,
                onProgress = { progress ->
                    _state.update { it.copy(uploadProgress = progress) }
                },
            )
            val tokenText = uploaded.toSekaiToken()
            _state.update { state ->
                val nextDraft = if (state.draftText.isBlank()) tokenText else "${state.draftText} $tokenText"
                state.copy(draftText = nextDraft, uploadProgress = null)
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    uploadProgress = null,
                    statusBanner = e.message ?: "File upload failed",
                )
            }
        }
    }

    fun sendCurrentDraft() {
        val current = _state.value
        val trimmed = current.draftText.trim()
        if (trimmed.isEmpty()) return
        val rawBody = if (current.chatDisplayPreferences.autoSpaceCjk && !trimmed.startsWith("/")) {
            CjkAutoSpacer.format(trimmed)
        } else {
            trimmed
        }

        when (current.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> sendPublicRoomMessage(current, rawBody)
            WorkspaceSection.MANAGED_ROOMS -> sendManagedRoomMessage(current, rawBody)
            WorkspaceSection.DIRECT_MESSAGES -> sendDmMessage(current, rawBody)
        }
    }

    private fun sendPublicRoomMessage(current: TwilightUiState, rawBody: String) {
        val now = Clock.System.now().toEpochMilliseconds()

        // 1. Local /clear command resets Nako AI context cursor for this public room
        if (NakoProtocol.isClearCommand(rawBody)) {
            cacheRepository.saveNakoClearTimestamp(current.activeSlot, "room:${current.activeRoomId}", now)
            cacheRepository.saveDraft(current.activeSlot, AccountCacheRepository.CHANNEL_ROOM, current.activeRoomId, "", now)
            _state.update {
                it.copy(
                    draftText = "",
                    replyTarget = null,
                    statusBanner = "Nako AI context cleared for #${current.activeRoom.name}.",
                )
            }
            return
        }

        // 2. Local /role convenience command in the roleplay room
        if (current.isInRoleplayRoom) {
            val roleCmd = RoleplayProtocol.parseRoleCommand(rawBody)
            if (roleCmd != null) {
                cacheRepository.saveDraft(current.activeSlot, AccountCacheRepository.CHANNEL_ROOM, current.activeRoomId, "", now)
                when (roleCmd) {
                    RoleplayCommand.Clear -> {
                        selectRoleplayRole(null)
                        _state.update { it.copy(draftText = "", statusBanner = null) }
                    }
                    is RoleplayCommand.Select -> {
                        val existing = current.allRoleplayRoles.firstOrNull {
                            it.equals(roleCmd.roleName, ignoreCase = true)
                        }
                        if (existing != null) {
                            selectRoleplayRole(existing)
                            _state.update { it.copy(draftText = "", statusBanner = null) }
                        } else {
                            val err = addRoleplayCustomRole(roleCmd.roleName)
                            _state.update {
                                it.copy(
                                    draftText = if (err == null) "" else it.draftText,
                                    statusBanner = err,
                                )
                            }
                        }
                    }
                }
                return
            }
        }

        // 3. Detect in-room Nako AI trigger ONLY on self-hosted servers with a custom Nako endpoint
        // (Official nako.nightcord.de5.net restricts API calls to first-party SEKAI clients.)
        val canCallNako = !current.activeServer.isOfficial && !current.activeServer.nakoBaseUrl.isNullOrBlank()
        val nakoTrigger = if (canCallNako) NakoProtocol.detectTrigger(rawBody) else null
        if (nakoTrigger != null) {
            if (nakoTrigger.prompt.isBlank()) {
                _state.update {
                    it.copy(statusBanner = "Please enter a prompt for ${nakoTrigger.persona.displayName}.")
                }
                return
            }
            val replyPrefix = current.replyTarget?.let { target ->
                "<\$SEKAI:Reply::${target.createdAtMs}> "
            }.orEmpty()
            val userContent = replyPrefix + rawBody
            if (!ChatRoomProtocol.isValidMessage(userContent)) {
                _state.update { it.copy(statusBanner = "Message exceeds 256 UTF-16 code units") }
                return
            }
            enqueuePublicRoomSend(current, userContent, now)
            triggerRoomNakoReply(current, nakoTrigger)
            return
        }

        // 4. Standard public room message (with optional roleplay identity prefix)
        val replyPrefix = current.replyTarget?.let { target ->
            "<\$SEKAI:Reply::${target.createdAtMs}> "
        }.orEmpty()
        val encodedContent = RoleplayProtocol.encode(
            roomId = current.activeRoomId,
            activeRole = current.roleplayActiveRole,
            message = replyPrefix + rawBody,
        )

        if (!ChatRoomProtocol.isValidMessage(encodedContent)) {
            val prefixLen = current.effectiveRoleplayPrefixLength
            val msg = if (prefixLen > 0) {
                "Roleplay message exceeds ${256 - prefixLen} characters (prefix uses $prefixLen)."
            } else {
                "Message exceeds 256 UTF-16 code units"
            }
            _state.update { it.copy(statusBanner = msg) }
            return
        }

        enqueuePublicRoomSend(current, encodedContent, now)
    }

    private fun enqueuePublicRoomSend(current: TwilightUiState, wireContent: String, now: Long) {
        val clientMessageId = ChatRoomProtocol.generateClientMessageId(now)
        val pendingMsg = CachedMessageModel(
            messageId = AccountCacheRepository.pendingMessageId(clientMessageId),
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = current.activeRoomId,
            clientMessageId = clientMessageId,
            senderId = current.currentUser?.id ?: current.activeSlot.accountKey.takeIf { current.isAuthenticated },
            senderName = current.activeDisplayName,
            senderAvatarUrl = current.currentUser?.avatarUrl ?: current.activeAccountRecord?.avatarUrl,
            content = wireContent,
            createdAtMs = now,
            deliveryState = DeliveryState.PENDING,
        )

        cacheRepository.upsertMessage(current.activeSlot, pendingMsg)
        cacheRepository.saveDraft(current.activeSlot, AccountCacheRepository.CHANNEL_ROOM, current.activeRoomId, "", now)

        _state.update {
            it.copy(
                messages = it.messages + pendingMsg,
                draftText = "",
                replyTarget = null,
                statusBanner = null,
            )
        }

        val activeScope = accountScope ?: return
        activeScope.launch {
            val sent = publicSocket?.sendMessage(wireContent, clientMessageId) == true
            if (!sent) {
                markMessageFailed(current.activeSlot, pendingMsg)
            }
        }
    }

    private fun triggerRoomNakoReply(current: TwilightUiState, trigger: NakoTrigger) {
        if (!current.isAuthenticated) {
            _state.update { it.copy(statusBanner = "Sign in with SEKAI Pass to invoke ${trigger.persona.displayName}.") }
            return
        }
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        val roomId = current.activeRoomId
        val slot = current.activeSlot
        val clearTs = cacheRepository.getNakoClearTimestamp(slot, "room:$roomId")
        val history = current.messages
            .asSequence()
            .filter { it.createdAtMs > clearTs && it.deliveryState == DeliveryState.SENT }
            .toList()
            .takeLast(15)
            .map { msg ->
                val aiDecoded = NakoProtocol.decodeForwardedMessage(msg.content)
                if (aiDecoded != null) {
                    NakoHistoryItem(
                        userId = aiDecoded.persona.displayName,
                        message = aiDecoded.body,
                        isBot = true,
                    )
                } else {
                    val rpDecoded = RoleplayProtocol.decode(roomId, msg.content)
                    NakoHistoryItem(
                        userId = rpDecoded?.roleName ?: msg.senderName,
                        message = rpDecoded?.body ?: msg.content,
                        isBot = false,
                    )
                }
            }

        nakoStreamJob?.cancel()
        _state.update {
            it.copy(
                nakoStreaming = NakoStreamingState(
                    persona = trigger.persona,
                    targetChannelKind = AccountCacheRepository.CHANNEL_ROOM,
                    targetChannelId = roomId,
                ),
            )
        }

        nakoStreamJob = scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, slot, client, false)
                val result = nakoAiClient.streamChat(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    persona = trigger.persona,
                    userId = current.activeDisplayName,
                    prompt = trigger.prompt,
                    history = history,
                    stream = true,
                    onDelta = { contentDelta, reasoningDelta ->
                        _state.update { state ->
                            val existing = state.nakoStreaming ?: return@update state
                            state.copy(
                                nakoStreaming = existing.copy(
                                    content = existing.content + contentDelta,
                                    reasoning = existing.reasoning + reasoningDelta,
                                ),
                            )
                        }
                    },
                )
                val chunks = NakoProtocol.encodeForwardedChunks(trigger.persona, result.fullContent)
                for ((index, chunk) in chunks.withIndex()) {
                    if (index > 0) delay(120L)
                    val cid = ChatRoomProtocol.generateClientMessageId(Clock.System.now().toEpochMilliseconds() + index)
                    publicSocket?.sendMessage(chunk, cid)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(statusBanner = e.message ?: "Nako AI request failed") }
            } finally {
                _state.update { state ->
                    if (state.nakoStreaming?.targetChannelId == roomId &&
                        state.nakoStreaming.targetChannelKind == AccountCacheRepository.CHANNEL_ROOM
                    ) {
                        state.copy(nakoStreaming = null)
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun sendManagedRoomMessage(current: TwilightUiState, rawBody: String) {
        val roomId = current.activeManagedRoomId ?: return
        if (!ChatRoomProtocol.isValidMessage(rawBody)) {
            _state.update { it.copy(statusBanner = "Message exceeds 256 UTF-16 code units") }
            return
        }
        val now = Clock.System.now().toEpochMilliseconds()
        val clientMessageId = ChatRoomProtocol.generateClientMessageId(now)
        val replySeq = current.replyTarget?.messageId?.substringAfterLast('_')?.toLongOrNull()
        val pendingMsg = CachedMessageModel(
            messageId = AccountCacheRepository.pendingMessageId(clientMessageId),
            channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
            channelId = roomId,
            clientMessageId = clientMessageId,
            senderId = current.activeSlot.accountKey,
            senderName = current.activeDisplayName,
            senderAvatarUrl = current.activeAccountRecord?.avatarUrl,
            content = formatSeqReplyContent(replySeq, rawBody),
            createdAtMs = now,
            deliveryState = DeliveryState.PENDING,
        )
        cacheRepository.upsertMessage(current.activeSlot, pendingMsg)
        cacheRepository.saveDraft(current.activeSlot, AccountCacheRepository.CHANNEL_MANAGED_ROOM, roomId, "", now)

        _state.update {
            it.copy(
                messages = it.messages + pendingMsg,
                draftText = "",
                replyTarget = null,
                statusBanner = null,
            )
        }

        val activeScope = accountScope ?: return
        activeScope.launch {
            val (kind, payload) = resolveManagedOrDmPayload(rawBody)
            val sent = managedSocket?.sendMessage(payload, clientMessageId, replySeq, kind) == true
            if (!sent) {
                markMessageFailed(current.activeSlot, pendingMsg)
            }
        }
    }

    private fun resolveManagedOrDmPayload(rawBody: String): Pair<String, String> {
        val trimmed = rawBody.trim()
        if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length > 3) {
            val inner = trimmed.substring(1, trimmed.lastIndex)
            val idx = inner.indexOf('_')
            if (idx > 0 && idx < inner.lastIndex && !inner.contains(' ') && !inner.contains(']')) {
                val cat = inner.substring(0, idx)
                val label = inner.substring(idx + 1)
                if (cat.all { it.isLetterOrDigit() || it == '-' }) {
                    return "sticker" to "$cat/$label"
                }
            }
        }
        return "text" to rawBody
    }

    private fun sendDmMessage(current: TwilightUiState, rawBody: String) {
        val convId = current.activeDmId ?: return
        if (!ChatRoomProtocol.isValidMessage(rawBody)) {
            _state.update { it.copy(statusBanner = "Message exceeds 256 UTF-16 code units") }
            return
        }
        val scope = accountScope ?: return
        val client = activeHttpClient ?: return
        val now = Clock.System.now().toEpochMilliseconds()
        val clientMessageId = ChatRoomProtocol.generateClientMessageId(now)
        val replySeq = current.replyTarget?.messageId?.substringAfterLast('_')?.toLongOrNull()

        val pendingMsg = CachedMessageModel(
            messageId = AccountCacheRepository.pendingMessageId(clientMessageId),
            channelKind = AccountCacheRepository.CHANNEL_DM,
            channelId = convId,
            clientMessageId = clientMessageId,
            senderId = current.activeSlot.accountKey,
            senderName = current.activeDisplayName,
            senderAvatarUrl = current.activeAccountRecord?.avatarUrl,
            content = formatSeqReplyContent(replySeq, rawBody),
            createdAtMs = now,
            deliveryState = DeliveryState.PENDING,
        )
        cacheRepository.upsertMessage(current.activeSlot, pendingMsg)
        cacheRepository.saveDraft(current.activeSlot, AccountCacheRepository.CHANNEL_DM, convId, "", now)

        _state.update {
            it.copy(
                messages = it.messages + pendingMsg,
                draftText = "",
                replyTarget = null,
                statusBanner = null,
            )
        }

        scope.launch {
            try {
                val token = obtainAccessToken(current.activeServer, current.activeSlot, client, false)
                val (kind, payload) = resolveManagedOrDmPayload(rawBody)
                val resp = socialAndDmClient.sendMessage(
                    server = current.activeServer,
                    httpClient = client,
                    accessToken = token,
                    conversationId = convId,
                    text = payload,
                    clientMessageId = clientMessageId,
                    replyToSeq = replySeq,
                    kind = kind,
                )
                resp.conversation?.let { conv ->
                    cacheDmConversation(current.activeSlot, conv, resp.revision)
                    upsertDmInState(conv)
                }
                resp.message?.let { sent ->
                    mergeDmMessages(current.activeSlot, convId, listOf(sent), _state.value.hasMoreHistory)
                }
            } catch (e: Exception) {
                markMessageFailed(current.activeSlot, pendingMsg)
                _state.update { it.copy(statusBanner = e.message ?: "Failed to send direct message") }
            }
        }
    }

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
    fun dismissBanner() = _state.update { it.copy(statusBanner = null) }

    // -------------------------------------------------------------------------
    // Voice Chat Controls (Cloudflare Realtime SFU)
    // -------------------------------------------------------------------------

    fun joinVoice() {
        val current = _state.value
        if (current.workspaceSection != WorkspaceSection.PUBLIC_ROOMS) return
        val client = activeHttpClient ?: return
        val ws = publicSocket ?: return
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

    fun leaveVoice() {
        voiceController.leaveAsync()
    }

    fun toggleVoiceMicrophone() {
        voiceController.toggleMicrophone()
    }

    fun setVoiceOutputVolume(volume: Float) {
        voiceController.setOutputVolume(volume)
        updateVoiceAudioPreferences { it.copy(defaultOutputVolume = volume.coerceIn(0f, 2f)) }
    }

    fun toggleVoiceOutputMute() {
        voiceController.toggleOutputMute()
    }

    fun setVoiceMemberVolume(memberId: String, volume: Float) {
        voiceController.setMemberVolume(memberId, volume)
    }

    fun selectVoiceInputDevice(deviceId: String?) {
        voiceController.selectInputDevice(deviceId)
        updateVoiceAudioPreferences { it.copy(preferredInputDeviceId = deviceId) }
    }

    fun selectVoiceOutputDevice(deviceId: String?) {
        voiceController.selectOutputDevice(deviceId)
        updateVoiceAudioPreferences { it.copy(preferredOutputDeviceId = deviceId) }
    }

    fun refreshVoiceDevices() {
        voiceController.refreshAudioDevices()
    }

    fun recoverVoiceReceiver() {
        voiceController.recoverReceiver()
    }

    fun dismissVoiceNotice() {
        voiceController.dismissNotice()
    }

    fun close() {
        voiceController.close()
        teardownAccountSession()
        rootScope.cancel()
    }

    // -------------------------------------------------------------------------
    // Isolated Account Session Lifecycle (Hot Switch Boundary)
    // -------------------------------------------------------------------------

    private fun activateAccountSession(server: ServerProfile, requestedSlot: AccountSlotId) {
        teardownAccountSession()

        val nickname = metaRepository.getGuestNickname(server.id)
        val now = Clock.System.now().toEpochMilliseconds()
        val guestSlot = AccountSlotId.guest(server.id)

        // Ensure guest slot is always listed for quick switching
        metaRepository.upsertAccountSlot(
            AccountSlotRecord(
                slotId = guestSlot,
                accountType = AccountType.GUEST,
                displayName = nickname,
                avatarUrl = null,
                lastUsedAtMs = now,
            ),
        )

        val accounts = metaRepository.getAccountsForServer(server.id)
        val resolvedSlot = if (accounts.any { it.slotId == requestedSlot }) requestedSlot else guestSlot
        val isAuth = resolvedSlot.accountKey != AccountSlotId.GUEST_KEY

        val cachedRooms = cacheRepository.getRooms(resolvedSlot)
            .filter { it.roomKind != "MANAGED" }
            .map {
                OfficialRoomInfo(
                    id = it.roomId,
                    name = it.displayName,
                    description = it.description,
                    kind = if (it.roomKind == "OFFICIAL") "official" else "custom",
                )
            }.ifEmpty { OfficialRoomsClient.DEFAULT_OFFICIAL_ROOMS }

        val cachedManaged = cacheRepository.getRooms(resolvedSlot)
            .filter { it.roomKind == "MANAGED" }
            .map {
                ManagedRoomSummary(
                    id = it.roomId,
                    name = it.displayName,
                    description = it.description,
                    visibilityPolicy = it.visibilityPolicy ?: "hidden",
                )
            }

        val cachedDms = cacheRepository.getDmConversations(resolvedSlot).map { row ->
            DmConversation(
                id = row.conversationId,
                peer = ChatUserProfile(
                    id = row.peerAccountId,
                    displayName = row.peerDisplayName,
                    authenticated = true,
                    avatarUrl = row.peerAvatarUrl,
                ),
                state = row.state,
                updatedAt = row.lastActivityAtMs,
                unread = row.unreadCount,
            )
        }

        val initialRoomId = cachedRooms.first().id
        val cachedMessages = cacheRepository.getRecentMessages(
            slotId = resolvedSlot,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = initialRoomId,
        )
        val initialHasLocalOlder = cachedMessages.minOfOrNull { it.createdAtMs }?.let { oldest ->
            cacheRepository.hasMessagesBefore(
                slotId = resolvedSlot,
                channelKind = AccountCacheRepository.CHANNEL_ROOM,
                channelId = initialRoomId,
                beforeTimestampMs = oldest,
            )
        } == true
        val initialDraft = cacheRepository.getDraft(
            slotId = resolvedSlot,
            channelKind = AccountCacheRepository.CHANNEL_ROOM,
            channelId = initialRoomId,
        )
        val roleplayCustom = cacheRepository.getRoleplayCustomRoles(resolvedSlot)
        val roleplayActive = cacheRepository.getRoleplayActiveRole(
            resolvedSlot,
            RoleplayProtocol.DEFAULT_ROLES + roleplayCustom,
        )

        val initialReadingAnchor = loadSavedAnchor(
            resolvedSlot,
            AccountCacheRepository.CHANNEL_ROOM,
            initialRoomId,
        )
        _state.update {
            it.copy(
                activeServer = server,
                activeSlot = resolvedSlot,
                accountsForServer = accounts,
                savedReadingAnchor = initialReadingAnchor,
                workspaceSection = WorkspaceSection.PUBLIC_ROOMS,
                guestNickname = nickname,
                rooms = cachedRooms,
                activeRoomId = initialRoomId,
                myManagedRooms = cachedManaged,
                activeManagedRoomId = null,
                visibilityConsent = null,
                dmConversations = cachedDms,
                activeDmId = null,
                friends = emptyList(),
                socialSearchResults = emptyList(),
                nakoStreaming = null,
                roleplayCustomRoles = roleplayCustom,
                roleplayActiveRole = roleplayActive,
                currentUser = null,
                messages = cachedMessages,
                hasMoreHistory = initialHasLocalOlder || isAuth,
                loadingOlderHistory = false,
                presence = RoomPresenceState(),
                stickers = emptyList(),
                stickersLoading = true,
                draftText = initialDraft,
                replyTarget = null,
                uploadProgress = null,
                statusBanner = null,
                connectionState = RoomConnectionState.CONNECTING,
            )
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val client = HttpClientFactory.create(
            serverProfile = server,
            platformInfo = platformInfo,
            proxyConfig = _state.value.networkProxyConfig,
        )
        TwilightLogBuffer.info("Session", "Activating session on ${server.name} (${resolvedSlot.accountKey})")
        channelNavHistory.clear()
        recordChannelNavigation(WorkspaceSection.PUBLIC_ROOMS, initialRoomId)
        val pubWs = ChatRoomSocketClient(scope, platformInfo)
        val mgdWs = ManagedRoomSocketClient(scope)
        val inbWs = UserInboxSocketClient(scope)

        accountScope = scope
        activeHttpClient = client
        publicSocket = pubWs
        managedSocket = mgdWs
        inboxSocket = inbWs

        collectorJobs += scope.launch {
            pubWs.connectionState.collect { connState ->
                if (_state.value.workspaceSection == WorkspaceSection.PUBLIC_ROOMS) {
                    _state.update { it.copy(connectionState = connState) }
                }
            }
        }
        collectorJobs += scope.launch {
            mgdWs.connectionState.collect { connState ->
                if (_state.value.workspaceSection == WorkspaceSection.MANAGED_ROOMS) {
                    _state.update { it.copy(connectionState = connState) }
                }
            }
        }
        collectorJobs += scope.launch {
            pubWs.events.collect { envelope ->
                handlePublicRoomEvent(resolvedSlot, envelope.roomId, envelope.event)
            }
        }
        collectorJobs += scope.launch {
            mgdWs.events.collect { envelope ->
                handleManagedRoomEvent(resolvedSlot, envelope.roomId, envelope.event)
            }
        }
        collectorJobs += scope.launch {
            inbWs.events.collect { event ->
                handleInboxEvent(server, resolvedSlot, client, event)
            }
        }

        // Load official rooms & connect
        scope.launch {
            val config = officialRoomsClient.fetchConfig(server, client)
            val customRooms = _state.value.rooms.filter { it.kind != "official" }
            val merged = config.official + customRooms.filter { c -> config.official.none { it.id == c.id } }
            for (room in config.official) {
                cacheRepository.upsertRoom(
                    resolvedSlot,
                    CachedRoomModel(
                        roomId = room.id,
                        roomKind = "OFFICIAL",
                        displayName = room.name,
                        description = room.description,
                    ),
                )
            }
            val prevRoomId = _state.value.activeRoomId
            val nextRoomId = if (merged.any { it.id == prevRoomId }) {
                prevRoomId
            } else {
                merged.first().id
            }
            if (nextRoomId != prevRoomId) {
                val switchedCached = cacheRepository.getRecentMessages(
                    slotId = resolvedSlot,
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = nextRoomId,
                )
                val switchedHasOlder = switchedCached.minOfOrNull { it.createdAtMs }?.let { oldest ->
                    cacheRepository.hasMessagesBefore(
                        resolvedSlot,
                        AccountCacheRepository.CHANNEL_ROOM,
                        nextRoomId,
                        oldest,
                    )
                } == true
                val switchedDraft = cacheRepository.getDraft(
                    resolvedSlot,
                    AccountCacheRepository.CHANNEL_ROOM,
                    nextRoomId,
                )
                val switchedReadingAnchor = loadSavedAnchor(
                    resolvedSlot,
                    AccountCacheRepository.CHANNEL_ROOM,
                    nextRoomId,
                )
                _state.update {
                    it.copy(
                        rooms = merged,
                        activeRoomId = nextRoomId,
                        messages = switchedCached,
                        draftText = switchedDraft,
                        hasMoreHistory = switchedHasOlder || it.isAuthenticated,
                        savedReadingAnchor = switchedReadingAnchor,
                    )
                }
            } else {
                _state.update { it.copy(rooms = merged, activeRoomId = nextRoomId) }
            }
            connectActivePublicRoom(nextRoomId)
        }

        // Load sticker and Nightcord emoji catalogs in parallel
        scope.launch {
            val stickers = stickerCatalogClient.fetchCatalog(server, client)
            _state.update { it.copy(stickers = stickers, stickersLoading = false) }
        }
        scope.launch {
            val emojis = emojiCatalogClient.fetchCatalog(server, client)
            _state.update { it.copy(emojiCatalog = emojis) }
        }

        // For authenticated SEKAI Pass sessions, connect UserInbox & refresh managed/social lists
        if (isAuth) {
            inbWs.connect(
                httpClient = client,
                server = server,
                accountKey = resolvedSlot.accountKey,
                accessTokenProvider = { force -> obtainAccessToken(server, resolvedSlot, client, force) },
            )
            refreshManagedRooms()
            refreshSocialAndDms()
        }
    }

    private fun connectActivePublicRoom(roomId: String) {
        val current = _state.value
        val client = activeHttpClient ?: return
        val wsClient = publicSocket ?: return
        val server = current.activeServer
        val slot = current.activeSlot

        if (voiceController.state.value.joined && voiceController.state.value.roomId != roomId) {
            voiceController.leaveAsync()
        }
        voiceController.discover(client, server, roomId)

        if (current.isAuthenticated) {
            wsClient.connectAuthenticated(
                httpClient = client,
                serverProfile = server,
                roomId = roomId,
                accessTokenProvider = { force -> obtainAccessToken(server, slot, client, force) },
                initialAfterProvider = {
                    cacheRepository.getLatestSentTimestamp(
                        slotId = slot,
                        channelKind = AccountCacheRepository.CHANNEL_ROOM,
                        channelId = roomId,
                    )
                },
            )
        } else {
            wsClient.connectGuest(
                httpClient = client,
                serverProfile = server,
                roomId = roomId,
                nickname = current.guestNickname,
                guestSessionProvider = { forceRefresh ->
                    guestAuthService.ensureGuestSession(server, client, forceRefresh)
                },
            )
        }
    }

    private suspend fun obtainAccessToken(
        server: ServerProfile,
        slotId: AccountSlotId,
        client: HttpClient,
        forceRefresh: Boolean,
    ): String {
        return try {
            oauthService.getValidAccessToken(server, slotId, client, forceRefresh)
        } catch (e: OAuthException) {
            if (e.reauthRequired) {
                _state.update { it.copy(statusBanner = e.message) }
            }
            throw e
        }
    }

    private fun handlePublicRoomEvent(slot: AccountSlotId, roomId: String, event: ChatRoomServerEvent) {
        val isActiveRoom = _state.value.workspaceSection == WorkspaceSection.PUBLIC_ROOMS &&
            _state.value.activeRoomId == roomId
        when (event) {
            ChatRoomServerEvent.SessionReset -> {
                if (isActiveRoom) {
                    _state.update { it.copy(presence = RoomPresenceState()) }
                }
            }
            is ChatRoomServerEvent.SessionEstablished -> {
                syncAuthenticatedProfileMetadata(slot, event.user)
                if (isActiveRoom) {
                    _state.update {
                        it.copy(
                            currentUser = event.user,
                            roomVisibility = event.visibility.ifBlank { it.roomVisibility },
                            presence = it.presence.onSessionEstablished(event.user, event.visibility),
                        )
                    }
                }
            }
            is ChatRoomServerEvent.Ready -> {
                syncAuthenticatedProfileMetadata(slot, event.user)
                if (isActiveRoom) {
                    _state.update { it.copy(currentUser = event.user, statusBanner = null) }
                }
                if (voiceController.state.value.joined) {
                    voiceController.onChatAuthRefreshed(event.user.id)
                }
                val client = activeHttpClient
                if (client != null && isActiveRoom) {
                    voiceController.discover(client, _state.value.activeServer, roomId)
                }
            }
            is ChatRoomServerEvent.MembersSnapshot -> {
                if (isActiveRoom) {
                    _state.update { it.copy(presence = it.presence.onMembersSnapshot(event.users)) }
                }
            }
            is ChatRoomServerEvent.MemberJoined -> {
                if (!isActiveRoom) return
                _state.update { it.copy(presence = it.presence.onMemberJoined(event.name, event.user)) }
                val uid = event.user?.id?.takeIf { it.isNotBlank() }
                if (uid != null) {
                    schedulePresenceAlert(
                        userId = uid,
                        displayName = event.user.displayName.ifBlank { event.name },
                        online = true,
                        channelKind = AccountCacheRepository.CHANNEL_ROOM,
                        channelId = roomId,
                        channelLabel = "#${_state.value.activeRoom.name}",
                    )
                }
            }
            is ChatRoomServerEvent.MemberLeft -> {
                if (!isActiveRoom) return
                _state.update { it.copy(presence = it.presence.onMemberLeft(event.name, event.user)) }
                val uid = event.user?.id?.takeIf { it.isNotBlank() }
                if (uid != null) {
                    schedulePresenceAlert(
                        userId = uid,
                        displayName = event.user.displayName.ifBlank { event.name },
                        online = false,
                        channelKind = AccountCacheRepository.CHANNEL_ROOM,
                        channelId = roomId,
                        channelLabel = "#${_state.value.activeRoom.name}",
                    )
                }
            }
            is ChatRoomServerEvent.MemberProfileUpdated -> {
                if (isActiveRoom) {
                    _state.update { it.copy(presence = it.presence.onMemberProfileUpdated(event.user)) }
                }
            }
            is ChatRoomServerEvent.HistoryPage -> {
                if (event.errorCode != null) {
                    if (isActiveRoom) _state.update { it.copy(loadingOlderHistory = false) }
                    return
                }
                val converted = event.messages.map { m ->
                    CachedMessageModel(
                        messageId = AccountCacheRepository.roomMessageId(roomId, m.timestamp),
                        channelKind = AccountCacheRepository.CHANNEL_ROOM,
                        channelId = roomId,
                        clientMessageId = null,
                        senderId = m.user.id.ifBlank { null },
                        senderName = m.senderName,
                        senderAvatarUrl = m.user.avatarUrl,
                        content = m.message,
                        createdAtMs = m.timestamp,
                        deliveryState = DeliveryState.SENT,
                    )
                }
                val reconciledPendingIds = cacheRepository.reconcilePendingMessages(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    confirmedMessages = converted,
                )
                cacheRepository.upsertMessages(slot, converted)

                // If incremental `after` sync was truncated due to a large offline gap, bridge the gap once
                if (isActiveRoom && event.direction == "after" && event.truncated && event.oldestTimestamp > 0L) {
                    accountScope?.launch {
                        publicSocket?.requestHistory(before = event.oldestTimestamp)
                    }
                }

                if (!isActiveRoom) return
                _state.update { current ->
                    val existingById = current.messages
                        .filterNot { it.messageId in reconciledPendingIds }
                        .associateBy { it.messageId }
                        .toMutableMap()
                    for (m in converted) existingById[m.messageId] = m
                    val sorted = existingById.values.sortedBy { it.createdAtMs }
                    val oldestTs = sorted.minOfOrNull { it.createdAtMs }
                    val hasLocalOlder = oldestTs != null && cacheRepository.hasMessagesBefore(
                        slot,
                        AccountCacheRepository.CHANNEL_ROOM,
                        roomId,
                        oldestTs,
                    )
                    val nextHasMore = when {
                        event.direction == "before" -> event.hasMore || hasLocalOlder
                        event.initial && event.direction != "after" -> event.hasMore || hasLocalOlder
                        else -> current.hasMoreHistory || hasLocalOlder
                    }
                    current.copy(
                        messages = sorted,
                        hasMoreHistory = nextHasMore,
                        loadingOlderHistory = false,
                    )
                }
            }
            is ChatRoomServerEvent.MessageReceived -> {
                val confirmed = CachedMessageModel(
                    messageId = AccountCacheRepository.roomMessageId(roomId, event.timestamp),
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    clientMessageId = null,
                    senderId = event.user.id.ifBlank { null },
                    senderName = event.senderName,
                    senderAvatarUrl = event.user.avatarUrl,
                    content = event.message,
                    createdAtMs = event.timestamp,
                    deliveryState = DeliveryState.SENT,
                )
                val reconciledPendingIds = cacheRepository.reconcilePendingMessages(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_ROOM,
                    channelId = roomId,
                    confirmedMessages = listOf(confirmed),
                )
                cacheRepository.upsertMessage(slot, confirmed)

                if (isActiveRoom) {
                    _state.update { current ->
                        val cleaned = current.messages.filterNot {
                            it.messageId == confirmed.messageId || it.messageId in reconciledPendingIds
                        }
                        current.copy(messages = (cleaned + confirmed).sortedBy { it.createdAtMs })
                    }
                }
                val roomLabel = "#${_state.value.rooms.firstOrNull { it.id == roomId }?.name ?: roomId}"
                processIncomingMessageAlert(
                    message = confirmed,
                    channelKey = "pub:$roomId",
                    channelLabel = roomLabel,
                    isDirectMessage = false,
                    repeated = event.repeated,
                )
            }
            is ChatRoomServerEvent.ServerError -> {
                val hint = if (event.retryAfterSeconds != null) {
                    "${event.message} (${event.retryAfterSeconds}s)"
                } else {
                    event.message
                }
                _state.update { it.copy(statusBanner = hint) }
            }
            is ChatRoomServerEvent.VoiceTicketResult -> {
                voiceController.onTicketResult(event.requestId, event.ticket, event.code)
            }
            is ChatRoomServerEvent.VoiceStateChanged -> {
                voiceController.onVoicePresenceSnapshot(event.snapshot)
            }
            is ChatRoomServerEvent.VisibilityUpdated -> {
                if (!event.code.isNullOrBlank()) {
                    _state.update { it.copy(statusBanner = event.code) }
                } else if (!event.visibility.isNullOrBlank()) {
                    _state.update { it.copy(roomVisibility = event.visibility) }
                }
            }
            is ChatRoomServerEvent.Ignored -> Unit
        }
    }

    private fun handleManagedRoomEvent(slot: AccountSlotId, roomId: String, event: ManagedRoomEvent) {
        val isActiveRoom = _state.value.workspaceSection == WorkspaceSection.MANAGED_ROOMS &&
            _state.value.activeManagedRoomId == roomId
        when (event) {
            is ManagedRoomEvent.Ready -> {
                val converted = event.messages.map { it.toCachedMessage(roomId) }
                val reconciledPendingIds = cacheRepository.reconcilePendingMessages(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    channelId = roomId,
                    confirmedMessages = converted,
                )
                cacheRepository.upsertMessages(slot, converted)
                val minSeq = event.messages.minOfOrNull { it.seq }
                if (isActiveRoom && minSeq != null) managedOldestSeq = minOf(managedOldestSeq, minSeq)

                if (!isActiveRoom) return
                val presence = buildManagedPresence(event.onlineIds, event.members)
                _state.update { current ->
                    val existingById = current.messages
                        .filterNot { it.messageId in reconciledPendingIds }
                        .associateBy { it.messageId }
                        .toMutableMap()
                    for (m in converted) existingById[m.messageId] = m
                    val sorted = existingById.values.sortedBy { it.createdAtMs }
                    val oldestTs = sorted.minOfOrNull { it.createdAtMs }
                    val hasLocalOlder = oldestTs != null && cacheRepository.hasMessagesBefore(
                        slot,
                        AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                        roomId,
                        oldestTs,
                    )
                    current.copy(
                        currentUser = event.user,
                        activeManagedRoomRole = event.role,
                        roomVisibility = event.visibility.ifBlank { current.roomVisibility },
                        visibilityConsent = null,
                        presence = presence,
                        messages = sorted,
                        hasMoreHistory = event.hasMoreHistory || hasLocalOlder,
                        loadingOlderHistory = false,
                        myManagedRooms = (listOf(event.room) + current.myManagedRooms.filterNot { it.id == event.room.id }),
                    )
                }
            }
            is ManagedRoomEvent.VisibilityRequired -> {
                if (!isActiveRoom) return
                _state.update {
                    it.copy(
                        visibilityConsent = event.requirement,
                        messages = emptyList(),
                        presence = RoomPresenceState(),
                    )
                }
            }
            is ManagedRoomEvent.VisibilityConfirmed -> {
                if (!isActiveRoom) return
                _state.update { it.copy(visibilityConsent = null) }
            }
            is ManagedRoomEvent.MessageReceived -> {
                val msg = event.message.toCachedMessage(roomId)
                val reconciledPendingIds = cacheRepository.reconcilePendingMessages(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    channelId = roomId,
                    confirmedMessages = listOf(msg),
                )
                cacheRepository.upsertMessage(slot, msg)
                if (isActiveRoom && event.message.seq > 0L) managedOldestSeq = minOf(managedOldestSeq, event.message.seq)
                if (isActiveRoom) {
                    _state.update { current ->
                        val cleaned = current.messages.filterNot {
                            it.messageId == msg.messageId || it.messageId in reconciledPendingIds
                        }
                        current.copy(messages = (cleaned + msg).sortedBy { it.createdAtMs })
                    }
                }
                val roomLabel = "#${_state.value.myManagedRooms.firstOrNull { it.id == roomId }?.name ?: roomId}"
                processIncomingMessageAlert(
                    message = msg,
                    channelKey = "mgd:$roomId",
                    channelLabel = roomLabel,
                    isDirectMessage = false,
                )
            }
            is ManagedRoomEvent.HistoryLoaded -> {
                val converted = event.messages.map { it.toCachedMessage(roomId) }
                val reconciledPendingIds = cacheRepository.reconcilePendingMessages(
                    slotId = slot,
                    channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                    channelId = roomId,
                    confirmedMessages = converted,
                )
                cacheRepository.upsertMessages(slot, converted)
                val minSeq = event.messages.minOfOrNull { it.seq }
                if (isActiveRoom && minSeq != null) managedOldestSeq = minOf(managedOldestSeq, minSeq)
                if (!isActiveRoom) return
                _state.update { current ->
                    val existingById = current.messages
                        .filterNot { it.messageId in reconciledPendingIds }
                        .associateBy { it.messageId }
                        .toMutableMap()
                    for (m in converted) existingById[m.messageId] = m
                    val sorted = existingById.values.sortedBy { it.createdAtMs }
                    val oldestTs = sorted.minOfOrNull { it.createdAtMs }
                    val hasLocalOlder = oldestTs != null && cacheRepository.hasMessagesBefore(
                        slot,
                        AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                        roomId,
                        oldestTs,
                    )
                    current.copy(
                        messages = sorted,
                        hasMoreHistory = event.hasMore || hasLocalOlder,
                        loadingOlderHistory = false,
                    )
                }
            }
            is ManagedRoomEvent.PresenceUpdated -> {
                if (!isActiveRoom) return
                val prevOnline = _state.value.presence.onlineMembers.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                val members = event.members ?: (_state.value.presence.onlineMembers + _state.value.presence.offlineMembers)
                val nextPresence = buildManagedPresence(event.onlineIds, members)
                _state.update { it.copy(presence = nextPresence) }
                val roomLabel = "#${_state.value.activeManagedRoom?.name ?: roomId}"
                val memberById = members.associateBy { it.id }
                val nextOnline = event.onlineIds.toSet()
                for (joinedId in nextOnline - prevOnline) {
                    schedulePresenceAlert(
                        userId = joinedId,
                        displayName = memberById[joinedId]?.displayName ?: joinedId,
                        online = true,
                        channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                        channelId = roomId,
                        channelLabel = roomLabel,
                    )
                }
                for (leftId in prevOnline - nextOnline) {
                    schedulePresenceAlert(
                        userId = leftId,
                        displayName = memberById[leftId]?.displayName ?: leftId,
                        online = false,
                        channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
                        channelId = roomId,
                        channelLabel = roomLabel,
                    )
                }
            }
            is ManagedRoomEvent.RoomChanged -> {
                _state.update { current ->
                    current.copy(
                        myManagedRooms = current.myManagedRooms.map { if (it.id == event.room.id) event.room else it },
                    )
                }
            }
            is ManagedRoomEvent.Error -> {
                _state.update { it.copy(statusBanner = "Managed room: ${event.code}", loadingOlderHistory = false) }
            }
        }
    }

    private fun handleInboxEvent(
        server: ServerProfile,
        slot: AccountSlotId,
        client: HttpClient,
        event: UserInboxEvent,
    ) {
        when (event) {
            is UserInboxEvent.Ready -> refreshSocialAndDms()
            is UserInboxEvent.ConversationChanged -> {
                cacheDmConversation(slot, event.conversation, event.revision)
                upsertDmInState(event.conversation)
                val viewingThisDm = _state.value.workspaceSection == WorkspaceSection.DIRECT_MESSAGES &&
                    _state.value.activeDmId == event.id
                if (!event.silent && !viewingThisDm && event.conversation.unread > 0 &&
                    event.conversation.lastSenderId != slot.accountKey && !event.conversation.hidden
                ) {
                    val peerName = event.conversation.peer.displayName.ifBlank { event.conversation.peer.id }
                    val synthetic = CachedMessageModel(
                        messageId = AccountCacheRepository.dmMessageId(event.id, event.conversation.lastSeq),
                        channelKind = AccountCacheRepository.CHANNEL_DM,
                        channelId = event.id,
                        clientMessageId = null,
                        senderId = event.conversation.peer.id,
                        senderName = peerName,
                        senderAvatarUrl = event.conversation.peer.avatarUrl,
                        content = "New direct message (${event.conversation.unread})",
                        createdAtMs = event.conversation.updatedAt.takeIf { it > 0L }
                            ?: Clock.System.now().toEpochMilliseconds(),
                    )
                    processIncomingMessageAlert(
                        message = synthetic,
                        channelKey = "dm:${event.id}",
                        channelLabel = "@$peerName",
                        isDirectMessage = true,
                    )
                }
                if (viewingThisDm) {
                    accountScope?.launch {
                        try {
                            val token = obtainAccessToken(server, slot, client, false)
                            val page = socialAndDmClient.fetchMessages(
                                server = server,
                                httpClient = client,
                                accessToken = token,
                                conversationId = event.id,
                                afterSeq = dmLatestSeq.takeIf { it > 0L },
                            )
                            mergeDmMessages(slot, event.id, page.messages, _state.value.hasMoreHistory)
                            val maxSeq = page.messages.maxOfOrNull { it.seq } ?: event.conversation.lastSeq
                            if (maxSeq > 0L) {
                                val readConv = socialAndDmClient.markRead(server, client, token, event.id, maxSeq)
                                upsertDmInState(readConv)
                            }
                        } catch (_: Exception) {
                            // Next refresh or selection will resync
                        }
                    }
                }
            }
            is UserInboxEvent.Error -> Unit
        }
    }

    private fun mergeDmMessages(
        slot: AccountSlotId,
        conversationId: String,
        incoming: List<DmMessage>,
        hasMore: Boolean,
    ) {
        val current = _state.value
        val conv = current.dmConversations.firstOrNull { it.id == conversationId }
        val converted = incoming.map { msg ->
            val isSelf = msg.senderId == slot.accountKey
            val senderName = if (isSelf) {
                current.activeDisplayName
            } else {
                conv?.peer?.displayName?.ifBlank { msg.senderId.removePrefix("sekai:") }
                    ?: msg.senderId.removePrefix("sekai:")
            }
            val senderAvatar = if (isSelf) current.activeAccountRecord?.avatarUrl else conv?.peer?.avatarUrl
            CachedMessageModel(
                messageId = AccountCacheRepository.dmMessageId(conversationId, msg.seq),
                channelKind = AccountCacheRepository.CHANNEL_DM,
                channelId = conversationId,
                clientMessageId = msg.clientMessageId,
                senderId = msg.senderId,
                senderName = senderName,
                senderAvatarUrl = senderAvatar,
                content = formatSeqReplyContent(msg.replyTo, msg.displayContent),
                createdAtMs = msg.timestamp,
                deliveryState = DeliveryState.SENT,
            )
        }
        val reconciledPendingIds = cacheRepository.reconcilePendingMessages(
            slotId = slot,
            channelKind = AccountCacheRepository.CHANNEL_DM,
            channelId = conversationId,
            confirmedMessages = converted,
        )
        cacheRepository.upsertMessages(slot, converted)
        incoming.minOfOrNull { it.seq }?.let { minSeq -> dmOldestSeq = minOf(dmOldestSeq, minSeq) }
        incoming.maxOfOrNull { it.seq }?.let { maxSeq -> dmLatestSeq = maxOf(dmLatestSeq, maxSeq) }

        _state.update { state ->
            if (state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES || state.activeDmId != conversationId) {
                return@update state
            }
            val clientIds = incoming.mapNotNull { it.clientMessageId }.toSet()
            val cleaned = state.messages.filterNot { m ->
                m.messageId in reconciledPendingIds ||
                    (m.deliveryState == DeliveryState.PENDING && m.clientMessageId in clientIds)
            }
            val byId = cleaned.associateBy { it.messageId }.toMutableMap()
            for (m in converted) byId[m.messageId] = m
            val sorted = byId.values.sortedBy { it.createdAtMs }
            val oldestTs = sorted.minOfOrNull { it.createdAtMs }
            val hasLocalOlder = oldestTs != null && cacheRepository.hasMessagesBefore(
                slot,
                AccountCacheRepository.CHANNEL_DM,
                conversationId,
                oldestTs,
            )
            state.copy(
                messages = sorted,
                hasMoreHistory = hasMore || hasLocalOlder,
            )
        }
    }

    private fun ManagedRoomMessage.toCachedMessage(roomId: String): CachedMessageModel = CachedMessageModel(
        messageId = AccountCacheRepository.managedMessageId(roomId, seq),
        channelKind = AccountCacheRepository.CHANNEL_MANAGED_ROOM,
        channelId = roomId,
        clientMessageId = clientMessageId,
        senderId = senderId.ifBlank { null },
        senderName = senderName,
        senderAvatarUrl = senderAvatarUrl,
        content = formatSeqReplyContent(replyTo, text),
        createdAtMs = timestamp,
        deliveryState = DeliveryState.SENT,
    )

    private fun formatSeqReplyContent(replyToSeq: Long?, body: String): String {
        if (replyToSeq == null || replyToSeq <= 0L) return body
        if (body.startsWith("<\$SEKAI:Reply:")) return body
        return "<\$SEKAI:Reply:ref=seq:$replyToSeq> $body"
    }

    private fun buildManagedPresence(
        onlineIds: Set<String>,
        members: List<ChatUserProfile>,
    ): RoomPresenceState {
        var state = RoomPresenceState().onMembersSnapshot(members)
        for (member in members) {
            if (member.id in onlineIds) {
                state = state.onMemberJoined(member.displayName, member)
            }
        }
        return state
    }

    private fun cacheDmConversation(slot: AccountSlotId, conv: DmConversation, revision: Long) {
        cacheRepository.upsertDmConversation(
            slot,
            CachedDmConversationModel(
                conversationId = conv.id,
                peerAccountId = conv.peer.id,
                peerDisplayName = conv.peer.displayName.ifBlank { conv.peer.id },
                peerAvatarUrl = conv.peer.avatarUrl,
                state = conv.state,
                revision = revision,
                lastMessagePreview = null,
                lastActivityAtMs = conv.updatedAt,
                unreadCount = conv.unread,
            ),
        )
    }

    private fun upsertDmInState(conv: DmConversation) {
        _state.update { state ->
            val filtered = state.dmConversations.filterNot { it.id == conv.id }
            val next = if (conv.hidden) filtered else (listOf(conv) + filtered).sortedByDescending { it.updatedAt }
            state.copy(dmConversations = next)
        }
    }

    private fun markMessageFailed(slot: AccountSlotId, pendingMsg: CachedMessageModel) {
        val failedMsg = pendingMsg.copy(deliveryState = DeliveryState.FAILED)
        cacheRepository.upsertMessage(slot, failedMsg)
        _state.update { state ->
            state.copy(
                messages = state.messages.map { m ->
                    if (m.messageId == pendingMsg.messageId) failedMsg else m
                },
            )
        }
    }

    private fun syncAuthenticatedProfileMetadata(slot: AccountSlotId, user: ChatUserProfile) {
        if (!user.authenticated || slot.accountKey == AccountSlotId.GUEST_KEY) return
        val existing = _state.value.accountsForServer.firstOrNull { it.slotId == slot } ?: return
        val updatedName = user.displayName.ifBlank { existing.displayName }
        val updatedAvatar = user.avatarUrl ?: existing.avatarUrl
        if (updatedName != existing.displayName || updatedAvatar != existing.avatarUrl) {
            metaRepository.upsertAccountSlot(
                existing.copy(
                    displayName = updatedName,
                    avatarUrl = updatedAvatar,
                    lastUsedAtMs = Clock.System.now().toEpochMilliseconds(),
                ),
            )
            _state.update { it.copy(accountsForServer = metaRepository.getAccountsForServer(slot.serverId)) }
        }
    }

    private fun saveCurrentDraft() {
        val current = _state.value
        val now = Clock.System.now().toEpochMilliseconds()
        val (kind, channelId) = when (current.workspaceSection) {
            WorkspaceSection.PUBLIC_ROOMS -> AccountCacheRepository.CHANNEL_ROOM to current.activeRoomId
            WorkspaceSection.MANAGED_ROOMS -> AccountCacheRepository.CHANNEL_MANAGED_ROOM to (current.activeManagedRoomId ?: return)
            WorkspaceSection.DIRECT_MESSAGES -> AccountCacheRepository.CHANNEL_DM to (current.activeDmId ?: return)
        }
        cacheRepository.saveDraft(current.activeSlot, kind, channelId, current.draftText, now)
    }

    private fun teardownAccountSession() {
        voiceController.leaveAsync()
        nakoStreamJob?.cancel()
        nakoStreamJob = null
        collectorJobs.forEach { it.cancel() }
        cancelPresenceDebounceJobs()
        collectorJobs.clear()
        publicSocket?.disconnect()
        managedSocket?.disconnect()
        inboxSocket?.disconnect()
        activeHttpClient?.close()
        accountScope?.cancel()
        publicSocket = null
        managedSocket = null
        inboxSocket = null
        activeHttpClient = null
        accountScope = null
    }
}
