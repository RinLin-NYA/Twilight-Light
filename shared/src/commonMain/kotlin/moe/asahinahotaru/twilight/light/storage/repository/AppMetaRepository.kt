/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.storage.repository

import kotlinx.serialization.Serializable
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.model.AccountType
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.crypto.Sha256
import moe.asahinahotaru.twilight.light.core.network.NetworkProxyConfig
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertPreferences
import moe.asahinahotaru.twilight.light.protocol.alerts.ChatDisplayPreferences
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatRoomProtocol
import moe.asahinahotaru.twilight.light.protocol.connection.RoomConnectionPool
import moe.asahinahotaru.twilight.light.storage.DatabaseManager
import moe.asahinahotaru.twilight.light.storage.meta.Server_profile
import moe.asahinahotaru.twilight.light.ui.theme.DEFAULT_CUSTOM_SEED_ARGB
import moe.asahinahotaru.twilight.light.ui.theme.MemberListStyle
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import moe.asahinahotaru.twilight.light.ui.theme.ThemeMode
import moe.asahinahotaru.twilight.light.ui.theme.ThemePaletteStyle
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import kotlin.random.Random
import kotlin.time.Clock

enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    ZH_CN("zh-CN"),
}

@Serializable
data class DesktopWindowBounds(
    val widthDp: Int = 1200,
    val heightDp: Int = 800,
    val xDp: Int? = null,
    val yDp: Int? = null,
    val maximized: Boolean = false,
)

@Serializable
data class VoiceAudioPreferences(
    val defaultOutputVolume: Float = 1.0f,
    val preferredInputDeviceId: String? = null,
    val preferredOutputDeviceId: String? = null,
    val echoCancellation: Boolean = true,
    val noiseSuppression: Boolean = true,
    val autoGainControl: Boolean = true,
    val embeddedAudioVolume: Float = 0.8f,
)

data class AccountSlotRecord(
    val slotId: AccountSlotId,
    val accountType: AccountType,
    val displayName: String,
    val avatarUrl: String?,
    val lastUsedAtMs: Long,
)

/**
 * Persists server profiles, account slots, and global app settings in app_meta.db.
 */
class AppMetaRepository(
    private val databaseManager: DatabaseManager,
) {
    private val queries get() = databaseManager.metaDatabase.appMetaQueries

    fun ensureDefaultServerSeeded(nowMs: Long = 0L): List<ServerProfile> {
        val existing = getAllServers()
        if (existing.isEmpty()) {
            upsertServer(OfficialServerPresets.NIGHTCORD.copy(createdAtMs = nowMs))
            return getAllServers()
        }
        val official = existing.firstOrNull { it.id == OfficialServerPresets.OFFICIAL_ID }
        if (official != null && (official.oauthClientId.isNullOrBlank() || official.authIssuer.isNullOrBlank())) {
            upsertServer(
                official.copy(
                    authIssuer = official.authIssuer?.ifBlank { null } ?: OfficialServerPresets.NIGHTCORD.authIssuer,
                    oauthClientId = official.oauthClientId?.ifBlank { null } ?: OfficialServerPresets.OFFICIAL_OAUTH_CLIENT_ID,
                    storageBaseUrl = official.storageBaseUrl?.ifBlank { null } ?: OfficialServerPresets.NIGHTCORD.storageBaseUrl,
                ),
            )
            return getAllServers()
        }
        return existing
    }

    fun getAllServers(): List<ServerProfile> = databaseManager.withDbLock {
        queries.selectAllServers().executeAsList().map { it.toModel() }
    }

    fun getServer(id: String): ServerProfile? = databaseManager.withDbLock {
        queries.selectServerById(id).executeAsOneOrNull()?.toModel()
    }

    fun upsertServer(profile: ServerProfile) = databaseManager.withDbLock {
        queries.upsertServer(
            id = profile.id,
            name = profile.name,
            chat_base_url = profile.chatBaseUrl.trimEnd('/'),
            origin = profile.origin.trimEnd('/'),
            auth_issuer = profile.authIssuer?.trimEnd('/'),
            oauth_client_id = profile.oauthClientId,
            storage_base_url = profile.storageBaseUrl?.trimEnd('/'),
            media_base_url = profile.mediaBaseUrl?.trimEnd('/'),
            nako_base_url = profile.nakoBaseUrl?.trimEnd('/'),
            sticker_base_url = profile.stickerBaseUrl?.trimEnd('/'),
            is_official = if (profile.isOfficial) 1L else 0L,
            sort_order = profile.sortOrder.toLong(),
            created_at_ms = profile.createdAtMs,
        )
    }

    fun deleteServer(id: String) = databaseManager.withDbLock {
        if (id == OfficialServerPresets.OFFICIAL_ID) return@withDbLock
        queries.deleteServerById(id)
    }

    fun upsertAccountSlot(record: AccountSlotRecord) = databaseManager.withDbLock {
        queries.upsertAccountSlot(
            server_id = record.slotId.serverId,
            account_key = record.slotId.accountKey,
            account_type = record.accountType.name,
            display_name = record.displayName,
            avatar_url = record.avatarUrl,
            db_file_name = record.slotId.dbFileName,
            last_used_at_ms = record.lastUsedAtMs,
        )
    }

    fun getAccountsForServer(serverId: String): List<AccountSlotRecord> = databaseManager.withDbLock {
        queries.selectAccountsForServer(serverId).executeAsList().map { row ->
            AccountSlotRecord(
                slotId = AccountSlotId(row.server_id, row.account_key),
                accountType = runCatching { AccountType.valueOf(row.account_type) }.getOrDefault(AccountType.GUEST),
                displayName = row.display_name,
                avatarUrl = row.avatar_url,
                lastUsedAtMs = row.last_used_at_ms,
            )
        }
    }

    fun deleteAccountSlot(slotId: AccountSlotId) = databaseManager.withDbLock {
        queries.deleteAccountSlot(slotId.serverId, slotId.accountKey)
    }

    fun getActiveAccountKey(serverId: String): String =
        getSetting("$KEY_ACTIVE_ACCOUNT_PREFIX$serverId") ?: AccountSlotId.GUEST_KEY

    fun setActiveAccountKey(serverId: String, accountKey: String) {
        setSetting("$KEY_ACTIVE_ACCOUNT_PREFIX$serverId", accountKey)
    }

    fun getActiveServerId(): String =
        getSetting(KEY_ACTIVE_SERVER) ?: OfficialServerPresets.OFFICIAL_ID

    fun setActiveServerId(serverId: String) = setSetting(KEY_ACTIVE_SERVER, serverId)

    fun getThemeMode(): ThemeMode {
        val raw = getSetting(KEY_THEME_MODE)
        if (raw != null) {
            return runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
        }
        // Smart migration for installs created before ThemeMode existed
        return when (getSetting(KEY_THEME_PRESET)) {
            null, ThemePreset.MONET_DYNAMIC.name -> ThemeMode.SYSTEM
            ThemePreset.LIGHT.name -> ThemeMode.LIGHT
            else -> ThemeMode.DARK
        }
    }

    fun setThemeMode(mode: ThemeMode) = setSetting(KEY_THEME_MODE, mode.name)

    fun getThemePreset(): ThemePreset {
        val raw = getSetting(KEY_THEME_PRESET) ?: return ThemePreset.TWILIGHT_DARK
        if (raw == "DISCORD_DARK") return ThemePreset.ASH
        if (raw == ThemePreset.LIGHT.name) return ThemePreset.TWILIGHT_DARK
        if (raw == ThemePreset.PURE_BLACK.name) return ThemePreset.TWILIGHT_DARK
        return runCatching { ThemePreset.valueOf(raw) }.getOrDefault(ThemePreset.TWILIGHT_DARK)
    }

    fun setThemePreset(preset: ThemePreset) = setSetting(KEY_THEME_PRESET, preset.name)

    fun getThemePaletteStyle(): ThemePaletteStyle {
        val raw = getSetting(KEY_THEME_PALETTE_STYLE) ?: return ThemePaletteStyle.TONAL_SPOT
        return runCatching { ThemePaletteStyle.valueOf(raw) }.getOrDefault(ThemePaletteStyle.TONAL_SPOT)
    }

    fun setThemePaletteStyle(style: ThemePaletteStyle) = setSetting(KEY_THEME_PALETTE_STYLE, style.name)

    fun getCustomSeedColorArgb(): Long {
        val raw = getSetting(KEY_CUSTOM_SEED_COLOR) ?: return DEFAULT_CUSTOM_SEED_ARGB
        return raw.toLongOrNull() ?: DEFAULT_CUSTOM_SEED_ARGB
    }

    fun setCustomSeedColorArgb(argb: Long) = setSetting(KEY_CUSTOM_SEED_COLOR, argb.toString())

    fun getAmoledPureBlack(): Boolean {
        val raw = getSetting(KEY_AMOLED_PURE_BLACK)
        if (raw != null) return raw == "true"
        // Migrate legacy PURE_BLACK preset installs transparently
        return getSetting(KEY_THEME_PRESET) == ThemePreset.PURE_BLACK.name
    }

    fun setAmoledPureBlack(enabled: Boolean) = setSetting(KEY_AMOLED_PURE_BLACK, enabled.toString())

    fun getFontScale(): Float =
        getSetting(KEY_FONT_SCALE)?.toFloatOrNull()?.coerceIn(0.85f, 1.40f) ?: 1.0f

    fun setFontScale(scale: Float) =
        setSetting(KEY_FONT_SCALE, scale.coerceIn(0.85f, 1.40f).toString())

    fun getReduceMotion(): Boolean = getSetting(KEY_REDUCE_MOTION) == "true"

    fun setReduceMotion(enabled: Boolean) = setSetting(KEY_REDUCE_MOTION, enabled.toString())

    fun getMemberListStyle(): MemberListStyle {
        val raw = getSetting(KEY_MEMBER_LIST_STYLE) ?: return MemberListStyle.EXPRESSIVE_CARDS
        return runCatching { MemberListStyle.valueOf(raw) }.getOrDefault(MemberListStyle.EXPRESSIVE_CARDS)
    }

    fun setMemberListStyle(style: MemberListStyle) = setSetting(KEY_MEMBER_LIST_STYLE, style.name)

    fun getMessageDensity(): MessageDensity {
        val raw = getSetting(KEY_MESSAGE_DENSITY) ?: return MessageDensity.COZY
        return runCatching { MessageDensity.valueOf(raw) }.getOrDefault(MessageDensity.COZY)
    }

    fun setMessageDensity(density: MessageDensity) = setSetting(KEY_MESSAGE_DENSITY, density.name)

    fun getAppLanguage(): AppLanguage {
        val raw = getSetting(KEY_APP_LANGUAGE) ?: return AppLanguage.SYSTEM
        return runCatching { AppLanguage.valueOf(raw) }.getOrDefault(AppLanguage.SYSTEM)
    }

    fun setAppLanguage(language: AppLanguage) = setSetting(KEY_APP_LANGUAGE, language.name)

    /**
     * Optional UI scale multiplier override (null = Follow System / Auto).
     */
    fun getUiScaleOverride(): Float? =
        getSetting(KEY_UI_SCALE_OVERRIDE)?.toFloatOrNull()?.takeIf { it in 0.75f..2.5f }

    fun setUiScaleOverride(scale: Float?) = databaseManager.withDbLock {
        if (scale == null) {
            queries.deleteSetting(KEY_UI_SCALE_OVERRIDE)
        } else {
            setSetting(KEY_UI_SCALE_OVERRIDE, scale.coerceIn(0.75f, 2.5f).toString())
        }
    }

    fun getDesktopWindowBounds(): DesktopWindowBounds? {
        val raw = getSetting(KEY_DESKTOP_WINDOW_BOUNDS) ?: return null
        return runCatching { TwilightJson.decodeFromString<DesktopWindowBounds>(raw) }.getOrNull()
    }

    fun setDesktopWindowBounds(bounds: DesktopWindowBounds) {
        val sanitized = bounds.copy(
            widthDp = bounds.widthDp.coerceIn(640, 4096),
            heightDp = bounds.heightDp.coerceIn(480, 2560),
        )
        setSetting(KEY_DESKTOP_WINDOW_BOUNDS, TwilightJson.encodeToString(sanitized))
    }

    fun getAlertPreferences(): AlertPreferences {
        val raw = getSetting(KEY_ALERT_PREFERENCES) ?: return AlertPreferences()
        return runCatching {
            TwilightJson.decodeFromString(AlertPreferences.serializer(), raw)
        }.getOrDefault(AlertPreferences())
    }

    fun setAlertPreferences(prefs: AlertPreferences) {
        setSetting(KEY_ALERT_PREFERENCES, TwilightJson.encodeToString(AlertPreferences.serializer(), prefs))
    }

    fun getChatDisplayPreferences(): ChatDisplayPreferences {
        val raw = getSetting(KEY_CHAT_DISPLAY_PREFERENCES) ?: return ChatDisplayPreferences()
        return runCatching {
            TwilightJson.decodeFromString(ChatDisplayPreferences.serializer(), raw)
        }.getOrDefault(ChatDisplayPreferences())
    }

    fun setChatDisplayPreferences(prefs: ChatDisplayPreferences) {
        setSetting(
            KEY_CHAT_DISPLAY_PREFERENCES,
            TwilightJson.encodeToString(ChatDisplayPreferences.serializer(), prefs),
        )
    }

    fun getVoiceAudioPreferences(): VoiceAudioPreferences {
        val raw = getSetting(KEY_VOICE_AUDIO_PREFERENCES) ?: return VoiceAudioPreferences()
        return runCatching {
            TwilightJson.decodeFromString(VoiceAudioPreferences.serializer(), raw)
        }.getOrDefault(VoiceAudioPreferences())
    }

    fun setVoiceAudioPreferences(prefs: VoiceAudioPreferences) {
        setSetting(
            KEY_VOICE_AUDIO_PREFERENCES,
            TwilightJson.encodeToString(VoiceAudioPreferences.serializer(), prefs),
        )
    }

    /** Per-channel local message cache cap (0 = unlimited). */
    fun getChannelCacheLimit(): Int =
        getSetting(KEY_CHANNEL_CACHE_LIMIT)?.toIntOrNull()?.takeIf { it == 0 || it in 100..50_000 } ?: 2000

    fun setChannelCacheLimit(limit: Int) {
        val normalized = if (limit <= 0) 0 else limit.coerceIn(100, 50_000)
        setSetting(KEY_CHANNEL_CACHE_LIMIT, normalized.toString())
    }

    fun getNetworkProxyConfig(): NetworkProxyConfig {
        val raw = getSetting(KEY_NETWORK_PROXY) ?: return NetworkProxyConfig()
        return runCatching {
            TwilightJson.decodeFromString(NetworkProxyConfig.serializer(), raw)
        }.getOrDefault(NetworkProxyConfig())
    }

    fun setNetworkProxyConfig(config: NetworkProxyConfig) {
        setSetting(
            KEY_NETWORK_PROXY,
            TwilightJson.encodeToString(NetworkProxyConfig.serializer(), config),
        )
    }

    fun getDeveloperMode(): Boolean = getSetting(KEY_DEVELOPER_MODE) == "true"

    fun setDeveloperMode(enabled: Boolean) = setSetting(KEY_DEVELOPER_MODE, enabled.toString())

    fun getDebugLoggingEnabled(): Boolean = getSetting(KEY_DEBUG_LOGGING) == "true"

    fun setDebugLoggingEnabled(enabled: Boolean) = setSetting(KEY_DEBUG_LOGGING, enabled.toString())

    fun getDesktopCustomTitleBar(): Boolean = getSetting(KEY_DESKTOP_CUSTOM_TITLE_BAR) == "true"

    fun setDesktopCustomTitleBar(enabled: Boolean) =
        setSetting(KEY_DESKTOP_CUSTOM_TITLE_BAR, enabled.toString())

    fun getDesktopMinimizeToTray(): Boolean = getSetting(KEY_DESKTOP_MINIMIZE_TO_TRAY) == "true"

    fun setDesktopMinimizeToTray(enabled: Boolean) =
        setSetting(KEY_DESKTOP_MINIMIZE_TO_TRAY, enabled.toString())

    fun getBackgroundKeepAliveEnabled(): Boolean =
        getSetting(KEY_BACKGROUND_KEEP_ALIVE)?.let { it == "true" } ?: true

    fun setBackgroundKeepAliveEnabled(enabled: Boolean) =
        setSetting(KEY_BACKGROUND_KEEP_ALIVE, enabled.toString())

    fun getMaxBackgroundPublicRooms(): Int =
        getSetting(KEY_MAX_BACKGROUND_PUBLIC_ROOMS)?.toIntOrNull()?.coerceIn(
            RoomConnectionPool.MIN_BACKGROUND_PUBLIC_ROOMS,
            RoomConnectionPool.MAX_BACKGROUND_PUBLIC_ROOMS,
        ) ?: RoomConnectionPool.DEFAULT_MAX_BACKGROUND_PUBLIC_ROOMS

    fun setMaxBackgroundPublicRooms(limit: Int) {
        val clamped = limit.coerceIn(
            RoomConnectionPool.MIN_BACKGROUND_PUBLIC_ROOMS,
            RoomConnectionPool.MAX_BACKGROUND_PUBLIC_ROOMS,
        )
        setSetting(KEY_MAX_BACKGROUND_PUBLIC_ROOMS, clamped.toString())
    }

    fun getAutoWatchManagedRooms(): Boolean =
        getSetting(KEY_AUTO_WATCH_MANAGED_ROOMS)?.let { it == "true" } ?: true

    fun setAutoWatchManagedRooms(enabled: Boolean) =
        setSetting(KEY_AUTO_WATCH_MANAGED_ROOMS, enabled.toString())

    fun getRecentReactionEmojis(): List<String> {
        val raw = getSetting(KEY_RECENT_REACTIONS) ?: return emptyList()
        return runCatching { TwilightJson.decodeFromString<List<String>>(raw) }
            .getOrDefault(emptyList())
            .filter { it.isNotBlank() }
    }

    fun recordRecentReactionEmoji(shortcode: String) {
        val normalized = shortcode.trim()
        if (normalized.isEmpty()) return
        val next = (listOf(normalized) + getRecentReactionEmojis().filterNot { it.equals(normalized, ignoreCase = true) })
            .take(18)
        setSetting(KEY_RECENT_REACTIONS, TwilightJson.encodeToString(next))
    }

    fun getOrCreatePushDeviceKey(): String {
        val existing = getSetting(KEY_PUSH_DEVICE_KEY)
        if (existing != null && PUSH_DEVICE_KEY_REGEX.matches(existing)) {
            return existing
        }
        val seed = "twilight-push:${Clock.System.now().toEpochMilliseconds()}:${Random.nextLong()}:${Random.nextLong()}"
        val generated = Sha256.hex(seed)
        setSetting(KEY_PUSH_DEVICE_KEY, generated)
        return generated
    }

    fun resetUserPreferencesToDefaults() = databaseManager.withDbLock {
        listOf(
            KEY_THEME_MODE,
            KEY_THEME_PRESET,
            KEY_THEME_PALETTE_STYLE,
            KEY_CUSTOM_SEED_COLOR,
            KEY_AMOLED_PURE_BLACK,
            KEY_FONT_SCALE,
            KEY_REDUCE_MOTION,
            KEY_MEMBER_LIST_STYLE,
            KEY_MESSAGE_DENSITY,
            KEY_APP_LANGUAGE,
            KEY_UI_SCALE_OVERRIDE,
            KEY_ALERT_PREFERENCES,
            KEY_CHAT_DISPLAY_PREFERENCES,
            KEY_VOICE_AUDIO_PREFERENCES,
            KEY_CHANNEL_CACHE_LIMIT,
            KEY_BACKGROUND_KEEP_ALIVE,
            KEY_MAX_BACKGROUND_PUBLIC_ROOMS,
            KEY_AUTO_WATCH_MANAGED_ROOMS,
        ).forEach { queries.deleteSetting(it) }
    }

    fun getGuestNickname(serverId: String): String {
        val existing = getSetting("$KEY_GUEST_NICKNAME_PREFIX$serverId")
            ?: getSetting(KEY_GUEST_NICKNAME_GLOBAL)
        if (!existing.isNullOrBlank() && existing != LEGACY_DEFAULT_GUEST_NICKNAME) {
            return existing
        }
        val generated = ChatRoomProtocol.generateDefaultGuestNickname()
        setSetting("$KEY_GUEST_NICKNAME_PREFIX$serverId", generated)
        setSetting(KEY_GUEST_NICKNAME_GLOBAL, generated)
        return generated
    }

    fun setGuestNickname(serverId: String, nickname: String) {
        val trimmed = nickname.trim().take(32).ifEmpty {
            ChatRoomProtocol.generateDefaultGuestNickname()
        }
        setSetting("$KEY_GUEST_NICKNAME_PREFIX$serverId", trimmed)
        setSetting(KEY_GUEST_NICKNAME_GLOBAL, trimmed)
    }

    fun getSetting(key: String): String? = databaseManager.withDbLock {
        queries.selectSetting(key).executeAsOneOrNull()
    }

    fun setSetting(key: String, value: String) {
        databaseManager.withDbLock {
            queries.upsertSetting(key, value)
        }
    }

    private fun Server_profile.toModel(): ServerProfile = ServerProfile(
        id = id,
        name = name,
        chatBaseUrl = chat_base_url,
        origin = origin,
        authIssuer = auth_issuer,
        oauthClientId = oauth_client_id,
        storageBaseUrl = storage_base_url,
        mediaBaseUrl = media_base_url,
        nakoBaseUrl = nako_base_url,
        stickerBaseUrl = sticker_base_url,
        isOfficial = is_official != 0L,
        sortOrder = sort_order.toInt(),
        createdAtMs = created_at_ms,
    )

    companion object {
        private const val KEY_ACTIVE_SERVER = "active_server_id"
        private const val KEY_ACTIVE_ACCOUNT_PREFIX = "active_account:"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_THEME_PRESET = "theme_preset"
        private const val KEY_THEME_PALETTE_STYLE = "theme_palette_style"
        private const val KEY_CUSTOM_SEED_COLOR = "custom_seed_color"
        private const val KEY_AMOLED_PURE_BLACK = "amoled_pure_black"
        private const val KEY_FONT_SCALE = "font_scale"
        private const val KEY_REDUCE_MOTION = "reduce_motion"
        private const val KEY_MEMBER_LIST_STYLE = "member_list_style"
        private const val KEY_MESSAGE_DENSITY = "message_density"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_UI_SCALE_OVERRIDE = "ui_scale_override"
        private const val KEY_DESKTOP_WINDOW_BOUNDS = "desktop_window_bounds"
        private const val KEY_ALERT_PREFERENCES = "alert_preferences"
        private const val KEY_CHAT_DISPLAY_PREFERENCES = "chat_display_preferences"
        private const val KEY_VOICE_AUDIO_PREFERENCES = "voice_audio_preferences"
        private const val KEY_CHANNEL_CACHE_LIMIT = "channel_cache_limit"
        private const val KEY_NETWORK_PROXY = "network_proxy_config"
        private const val KEY_DEVELOPER_MODE = "developer_mode"
        private const val KEY_DEBUG_LOGGING = "debug_logging_enabled"
        private const val KEY_DESKTOP_CUSTOM_TITLE_BAR = "desktop_custom_title_bar"
        private const val KEY_DESKTOP_MINIMIZE_TO_TRAY = "desktop_minimize_to_tray"
        private const val KEY_BACKGROUND_KEEP_ALIVE = "background_keep_alive_enabled"
        private const val KEY_MAX_BACKGROUND_PUBLIC_ROOMS = "max_background_public_rooms"
        private const val KEY_AUTO_WATCH_MANAGED_ROOMS = "auto_watch_managed_rooms"
        private const val KEY_PUSH_DEVICE_KEY = "push_device_key"
        private const val KEY_RECENT_REACTIONS = "recent_reaction_emojis"
        private val PUSH_DEVICE_KEY_REGEX = Regex("^[a-f0-9]{64}$")
        private const val KEY_GUEST_NICKNAME_GLOBAL = "guest_nickname"
        private const val KEY_GUEST_NICKNAME_PREFIX = "guest_nickname:"
        private const val LEGACY_DEFAULT_GUEST_NICKNAME = "TwilightGuest"
    }
}
