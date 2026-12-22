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

import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.network.NetworkProxyConfig
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.ChatDisplayPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.InboxAlertItem
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.LockedToken
import moe.asahinahotaru.twilight.light.protocol.chatroom.MessageVersionEntry
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomPresenceState
import moe.asahinahotaru.twilight.light.protocol.connection.RoomConnectionPool
import moe.asahinahotaru.twilight.light.protocol.dm.DmConversation
import moe.asahinahotaru.twilight.light.protocol.dm.SocialPerson
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogIndex
import moe.asahinahotaru.twilight.light.protocol.nako.NakoPersona
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomInvite
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomMemberRecord
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomSummary
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomInfo
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomsClient
import moe.asahinahotaru.twilight.light.protocol.rooms.ServerConnectivityResult
import moe.asahinahotaru.twilight.light.protocol.rooms.VisibilityConsentRequirement
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerEntry
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceUiState
import moe.asahinahotaru.twilight.light.storage.repository.AccountSlotRecord
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.storage.repository.ReadingAnchorModel
import moe.asahinahotaru.twilight.light.storage.repository.VoiceAudioPreferences
import moe.asahinahotaru.twilight.light.ui.theme.DEFAULT_CUSTOM_SEED_ARGB
import moe.asahinahotaru.twilight.light.ui.theme.MemberListStyle
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import moe.asahinahotaru.twilight.light.ui.theme.ThemeMode
import moe.asahinahotaru.twilight.light.ui.theme.ThemePaletteStyle
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset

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
    val roomConnectionStates: Map<String, RoomConnectionState> = emptyMap(),
    val connectedRoomsCount: Int = 0,
    val roomUnreadCounts: Map<String, Int> = emptyMap(),
    val pinnedWatchChannels: Set<String> = emptySet(),
    val backgroundKeepAliveEnabled: Boolean = true,
    val maxBackgroundPublicRooms: Int = RoomConnectionPool.DEFAULT_MAX_BACKGROUND_PUBLIC_ROOMS,
    val autoWatchManagedRooms: Boolean = true,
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
    val debugLoggingEnabled: Boolean = false,
    val logExportBusy: Boolean = false,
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
    val activeUploadPlaceholder: String? = null,
    val previewImageUrl: String? = null,
    val imageSaveBusy: Boolean = false,
    val statusBanner: String? = null,
    val editingMessageId: String? = null,
    val editingChannelKey: String? = null,
    val editingOriginalText: String = "",
    val editingParts: List<String> = emptyList(),
    val editingLocks: List<LockedToken> = emptyList(),
    val editingPrefix: String = "",
    val editingIsPlain: Boolean = false,
    val editingError: String? = null,
    val editingBusy: Boolean = false,
    val revisionHistoryTarget: CachedMessageModel? = null,
    val revisionHistoryVersions: List<MessageVersionEntry> = emptyList(),
    val revisionHistoryLoading: Boolean = false,
    val revisionHistoryError: String? = null,
    val recallConfirmMessage: CachedMessageModel? = null,
    val recallBusy: Boolean = false,
    val recentReactionEmojis: List<String> = emptyList(),
    val reactionPickerTarget: CachedMessageModel? = null,
    val reactionDetailsTarget: CachedMessageModel? = null,
    val reactionDetailsInitialEmoji: String? = null,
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
