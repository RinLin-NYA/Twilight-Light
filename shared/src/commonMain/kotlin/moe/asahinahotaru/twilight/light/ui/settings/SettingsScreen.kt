/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.core.media.SoundCue
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertLevel
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertMode
import moe.asahinahotaru.twilight.light.protocol.alerts.PresenceWatchScope
import moe.asahinahotaru.twilight.light.protocol.alerts.SendShortcutMode
import moe.asahinahotaru.twilight.light.protocol.alerts.TimestampFormatMode
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.ui.components.ModalOptionCard
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import moe.asahinahotaru.twilight.light.ui.theme.previewTokensFor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.about_license_summary
import twilight_light.shared.generated.resources.about_section_title
import twilight_light.shared.generated.resources.about_spec_attribution
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.alert_away_only
import twilight_light.shared.generated.resources.alert_away_only_desc
import twilight_light.shared.generated.resources.alert_default_level_section
import twilight_light.shared.generated.resources.alert_dnd_1h
import twilight_light.shared.generated.resources.alert_dnd_8h
import twilight_light.shared.generated.resources.alert_dnd_manual
import twilight_light.shared.generated.resources.alert_dnd_off
import twilight_light.shared.generated.resources.alert_dnd_section
import twilight_light.shared.generated.resources.alert_dnd_status_permanent
import twilight_light.shared.generated.resources.alert_dnd_status_until
import twilight_light.shared.generated.resources.alert_dnd_tomorrow
import twilight_light.shared.generated.resources.alert_floating_notice
import twilight_light.shared.generated.resources.alert_followed_empty
import twilight_light.shared.generated.resources.alert_followed_remove
import twilight_light.shared.generated.resources.alert_level_all
import twilight_light.shared.generated.resources.alert_level_mentions
import twilight_light.shared.generated.resources.alert_level_muted
import twilight_light.shared.generated.resources.alert_message_rules_section
import twilight_light.shared.generated.resources.alert_mode_always
import twilight_light.shared.generated.resources.alert_mode_away
import twilight_light.shared.generated.resources.alert_mode_off
import twilight_light.shared.generated.resources.alert_overrides_empty
import twilight_light.shared.generated.resources.alert_overrides_reset_all
import twilight_light.shared.generated.resources.alert_overrides_section
import twilight_light.shared.generated.resources.alert_presence_offline_desc
import twilight_light.shared.generated.resources.alert_presence_offline_title
import twilight_light.shared.generated.resources.alert_presence_online_desc
import twilight_light.shared.generated.resources.alert_presence_online_title
import twilight_light.shared.generated.resources.alert_presence_scope
import twilight_light.shared.generated.resources.alert_presence_scope_all
import twilight_light.shared.generated.resources.alert_presence_scope_followed
import twilight_light.shared.generated.resources.alert_presence_scope_off
import twilight_light.shared.generated.resources.alert_presence_section
import twilight_light.shared.generated.resources.alert_preview_short
import twilight_light.shared.generated.resources.alert_regular_message_title
import twilight_light.shared.generated.resources.alert_rule_everyone
import twilight_light.shared.generated.resources.alert_rule_mention
import twilight_light.shared.generated.resources.alert_rule_reply
import twilight_light.shared.generated.resources.alert_sound_cue
import twilight_light.shared.generated.resources.alert_sound_enabled
import twilight_light.shared.generated.resources.alert_sound_master_desc
import twilight_light.shared.generated.resources.alert_sound_master_title
import twilight_light.shared.generated.resources.alert_sound_volume
import twilight_light.shared.generated.resources.alert_voice_cues_enabled
import twilight_light.shared.generated.resources.auth_sekai_pass_badge
import twilight_light.shared.generated.resources.auth_sign_in_sekai_pass
import twilight_light.shared.generated.resources.auth_sign_out
import twilight_light.shared.generated.resources.auth_signing_in
import twilight_light.shared.generated.resources.density_compact
import twilight_light.shared.generated.resources.density_cozy
import twilight_light.shared.generated.resources.language_english
import twilight_light.shared.generated.resources.language_system
import twilight_light.shared.generated.resources.language_zh_cn
import twilight_light.shared.generated.resources.nav_settings
import twilight_light.shared.generated.resources.profile_copied_id
import twilight_light.shared.generated.resources.settings_account_card_title
import twilight_light.shared.generated.resources.settings_account_switch
import twilight_light.shared.generated.resources.settings_chat_reading_section
import twilight_light.shared.generated.resources.settings_collapse_code_blocks
import twilight_light.shared.generated.resources.settings_collapse_code_blocks_desc
import twilight_light.shared.generated.resources.settings_density_section
import twilight_light.shared.generated.resources.settings_esc_hint
import twilight_light.shared.generated.resources.settings_fold_long_messages
import twilight_light.shared.generated.resources.settings_fold_long_messages_desc
import twilight_light.shared.generated.resources.settings_guest_nickname
import twilight_light.shared.generated.resources.settings_language_section
import twilight_light.shared.generated.resources.settings_mask_spoilers
import twilight_light.shared.generated.resources.settings_mask_spoilers_desc
import twilight_light.shared.generated.resources.settings_save_apply
import twilight_light.shared.generated.resources.settings_send_ctrl_enter
import twilight_light.shared.generated.resources.settings_send_ctrl_enter_desc
import twilight_light.shared.generated.resources.settings_send_enter
import twilight_light.shared.generated.resources.settings_send_enter_desc
import twilight_light.shared.generated.resources.settings_send_shortcut_section
import twilight_light.shared.generated.resources.settings_tab_appearance_display
import twilight_light.shared.generated.resources.settings_tab_chat_input
import twilight_light.shared.generated.resources.settings_tab_my_account
import twilight_light.shared.generated.resources.settings_tab_notifications_presence
import twilight_light.shared.generated.resources.settings_tab_storage_about
import twilight_light.shared.generated.resources.settings_tab_voice_audio
import twilight_light.shared.generated.resources.settings_timestamp_12h
import twilight_light.shared.generated.resources.settings_timestamp_24h
import twilight_light.shared.generated.resources.settings_timestamp_full
import twilight_light.shared.generated.resources.settings_timestamp_section
import twilight_light.shared.generated.resources.settings_timestamp_smart
import twilight_light.shared.generated.resources.settings_ui_scale_section
import twilight_light.shared.generated.resources.settings_voice_no_devices
import twilight_light.shared.generated.resources.status_guest_mode
import twilight_light.shared.generated.resources.storage_cached_messages_label
import twilight_light.shared.generated.resources.storage_clear_all_cache
import twilight_light.shared.generated.resources.storage_clear_channel_cache
import twilight_light.shared.generated.resources.storage_clear_image_cache
import twilight_light.shared.generated.resources.storage_db_file_label
import twilight_light.shared.generated.resources.storage_local_cache_section
import twilight_light.shared.generated.resources.theme_ash
import twilight_light.shared.generated.resources.theme_light
import twilight_light.shared.generated.resources.theme_monet_dynamic
import twilight_light.shared.generated.resources.theme_onyx
import twilight_light.shared.generated.resources.theme_pure_black
import twilight_light.shared.generated.resources.theme_section_title
import twilight_light.shared.generated.resources.theme_twilight_dark
import twilight_light.shared.generated.resources.ui_scale_auto
import twilight_light.shared.generated.resources.voice_input_device_section
import twilight_light.shared.generated.resources.voice_master_volume
import twilight_light.shared.generated.resources.voice_member_volumes_section
import twilight_light.shared.generated.resources.voice_output_device_section
import twilight_light.shared.generated.resources.voice_output_muted
import twilight_light.shared.generated.resources.voice_output_on
import twilight_light.shared.generated.resources.voice_refresh_devices
import twilight_light.shared.generated.resources.voice_system_default_device
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Discord-style full-screen dual-pane Settings overlay (6 clean categories, Esc to return).
 */
@Composable
fun SettingsScreen(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
    onClose: () -> Unit,
) {
    val colors = LocalTwilightColors.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.frameBg,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 720.dp
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Left category navigation card
                    Surface(
                        modifier = Modifier.width(244.dp).fillMaxHeight(),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.sidebarBg,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.nav_settings).uppercase(),
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                            SettingsNavEntry(
                                icon = TwilightIcons.People,
                                label = stringResource(Res.string.settings_tab_my_account),
                                selected = state.settingsTab == SettingsTab.MY_ACCOUNT,
                                onClick = { store.selectSettingsTab(SettingsTab.MY_ACCOUNT) },
                            )
                            SettingsNavEntry(
                                icon = TwilightIcons.Palette,
                                label = stringResource(Res.string.settings_tab_appearance_display),
                                selected = state.settingsTab == SettingsTab.APPEARANCE_DISPLAY,
                                onClick = { store.selectSettingsTab(SettingsTab.APPEARANCE_DISPLAY) },
                            )
                            SettingsNavEntry(
                                icon = TwilightIcons.ChatBubble,
                                label = stringResource(Res.string.settings_tab_chat_input),
                                selected = state.settingsTab == SettingsTab.CHAT_INPUT,
                                onClick = { store.selectSettingsTab(SettingsTab.CHAT_INPUT) },
                            )
                            SettingsNavEntry(
                                icon = TwilightIcons.Notifications,
                                label = stringResource(Res.string.settings_tab_notifications_presence),
                                selected = state.settingsTab == SettingsTab.NOTIFICATIONS_PRESENCE,
                                onClick = { store.selectSettingsTab(SettingsTab.NOTIFICATIONS_PRESENCE) },
                            )
                            SettingsNavEntry(
                                icon = TwilightIcons.VolumeUp,
                                label = stringResource(Res.string.settings_tab_voice_audio),
                                selected = state.settingsTab == SettingsTab.VOICE_AUDIO,
                                onClick = { store.selectSettingsTab(SettingsTab.VOICE_AUDIO) },
                            )
                            SettingsNavEntry(
                                icon = TwilightIcons.Storage,
                                label = stringResource(Res.string.settings_tab_storage_about),
                                selected = state.settingsTab == SettingsTab.STORAGE_ABOUT,
                                onClick = { store.selectSettingsTab(SettingsTab.STORAGE_ABOUT) },
                            )

                            Spacer(modifier = Modifier.weight(1f))
                            HorizontalDivider(color = colors.divider)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${state.activeServer.name}\n${platformInfo.displayName}",
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    // Right content card
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.chatBg,
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 720.dp)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 28.dp, vertical = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                SettingsTabContent(state = state, store = store, platformInfo = platformInfo)
                            }

                            // Top-right circular ESC close button
                            Column(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, colors.divider, CircleShape)
                                        .background(colors.elevatedBg)
                                        .handCursor()
                                        .clickable(onClick = onClose),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = TwilightIcons.Close,
                                        contentDescription = stringResource(Res.string.action_close),
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(Res.string.settings_esc_hint),
                                    color = colors.textMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            } else {
                // Compact / Mobile single-column settings layout
                Column(modifier = Modifier.fillMaxSize().background(colors.chatBg)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .background(colors.sidebarBg)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(Res.string.nav_settings),
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Icon(
                            imageVector = TwilightIcons.Close,
                            contentDescription = stringResource(Res.string.action_close),
                            tint = colors.textPrimary,
                            modifier = Modifier
                                .size(22.dp)
                                .handCursor()
                                .clickable(onClick = onClose),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.sidebarBg)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (tab in SettingsTab.entries) {
                            val label = when (tab) {
                                SettingsTab.MY_ACCOUNT -> stringResource(Res.string.settings_tab_my_account)
                                SettingsTab.APPEARANCE_DISPLAY -> stringResource(Res.string.settings_tab_appearance_display)
                                SettingsTab.CHAT_INPUT -> stringResource(Res.string.settings_tab_chat_input)
                                SettingsTab.NOTIFICATIONS_PRESENCE -> stringResource(Res.string.settings_tab_notifications_presence)
                                SettingsTab.VOICE_AUDIO -> stringResource(Res.string.settings_tab_voice_audio)
                                SettingsTab.STORAGE_ABOUT -> stringResource(Res.string.settings_tab_storage_about)
                            }
                            FilterChip(
                                selected = state.settingsTab == tab,
                                onClick = { store.selectSettingsTab(tab) },
                                label = { Text(label) },
                            )
                        }
                    }
                    HorizontalDivider(color = colors.divider)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        SettingsTabContent(state = state, store = store, platformInfo = platformInfo)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsNavEntry(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    selected -> colors.selectedBg
                    isHovered -> colors.hoverBg
                    else -> Color.Transparent
                },
            )
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.accent else colors.textSecondary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsTabContent(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
) {
    when (state.settingsTab) {
        SettingsTab.MY_ACCOUNT -> MyAccountTab(state = state, store = store)
        SettingsTab.APPEARANCE_DISPLAY -> AppearanceDisplayTab(state = state, store = store)
        SettingsTab.CHAT_INPUT -> ChatInputTab(state = state, store = store)
        SettingsTab.NOTIFICATIONS_PRESENCE -> NotificationsPresenceTab(state = state, store = store)
        SettingsTab.VOICE_AUDIO -> VoiceAudioTab(state = state, store = store)
        SettingsTab.STORAGE_ABOUT -> StorageAboutTab(state = state, store = store, platformInfo = platformInfo)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyAccountTab(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current
    var copiedId by remember { mutableStateOf(false) }

    Text(
        text = stringResource(Res.string.settings_tab_my_account),
        color = colors.textPrimary,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )

    SettingsSectionCard(title = stringResource(Res.string.settings_account_card_title)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            UserAvatar(
                displayName = state.activeDisplayName,
                avatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                size = 52.dp,
                containerColor = if (state.isAuthenticated) colors.accent else colors.elevatedBg,
                contentColor = if (state.isAuthenticated) colors.onAccent else colors.textPrimary,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = state.activeDisplayName,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            if (state.isAuthenticated) Res.string.auth_sekai_pass_badge else Res.string.status_guest_mode,
                        ),
                        color = if (state.isAuthenticated) colors.accent else colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (state.isAuthenticated) colors.accentMuted else colors.elevatedBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                val username = state.currentUser?.username.orEmpty()
                if (state.isAuthenticated && username.isNotBlank()) {
                    Text(
                        text = "@$username",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                val accountId = state.currentUser?.id?.ifBlank { null }
                    ?: state.activeSlot.accountKey.takeIf { state.isAuthenticated }
                if (!accountId.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.elevatedBg)
                            .handCursor()
                            .clickable {
                                copyTextToPlatformClipboard(accountId)
                                copiedId = true
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = accountId,
                            color = colors.textMuted,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (copiedId) stringResource(Res.string.profile_copied_id) else "⧉",
                            color = if (copiedId) colors.online else colors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = colors.divider)

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = { store.setShowAccountSwitcherDialog(true) }) {
                Text(stringResource(Res.string.settings_account_switch))
            }
            if (!state.isAuthenticated) {
                Button(
                    enabled = !state.authBusy,
                    onClick = store::signInWithSekaiPass,
                ) {
                    Text(
                        stringResource(
                            if (state.authBusy) Res.string.auth_signing_in else Res.string.auth_sign_in_sekai_pass,
                        ),
                    )
                }
            } else {
                OutlinedButton(
                    onClick = { store.signOutAccount(state.activeSlot) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                ) {
                    Text(stringResource(Res.string.auth_sign_out))
                }
            }
        }
    }

    if (!state.isAuthenticated) {
        var nick by remember(state.guestNickname) { mutableStateOf(state.guestNickname) }
        SettingsSectionCard(title = stringResource(Res.string.settings_guest_nickname)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = nick,
                    onValueChange = { if (it.length <= 32) nick = it },
                    label = { Text(stringResource(Res.string.settings_guest_nickname)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    enabled = nick.trim().isNotEmpty() && nick.trim() != state.guestNickname,
                    onClick = { store.updateGuestNickname(nick) },
                ) {
                    Text(stringResource(Res.string.settings_save_apply))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceDisplayTab(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current

    Text(
        text = stringResource(Res.string.settings_tab_appearance_display),
        color = colors.textPrimary,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )

    SettingsSectionCard(title = stringResource(Res.string.theme_section_title)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val presets = listOf(
                ThemePreset.TWILIGHT_DARK to stringResource(Res.string.theme_twilight_dark),
                ThemePreset.ASH to stringResource(Res.string.theme_ash),
                ThemePreset.ONYX to stringResource(Res.string.theme_onyx),
                ThemePreset.PURE_BLACK to stringResource(Res.string.theme_pure_black),
                ThemePreset.LIGHT to stringResource(Res.string.theme_light),
                ThemePreset.MONET_DYNAMIC to stringResource(Res.string.theme_monet_dynamic),
            )
            for ((preset, label) in presets) {
                val preview = previewTokensFor(preset)
                val selected = state.themePreset == preset
                Surface(
                    modifier = Modifier
                        .width(144.dp)
                        .handCursor()
                        .clickable { store.setThemePreset(preset) },
                    shape = RoundedCornerShape(12.dp),
                    color = colors.elevatedBg,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) colors.accent else colors.divider,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(preview.frameBg)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(preview.sidebarBg),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(preview.chatBg),
                            )
                            Box(
                                modifier = Modifier
                                    .width(14.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(preview.accent),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = label,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (selected) {
                                Icon(
                                    imageVector = TwilightIcons.Check,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    SettingsSectionCard(title = stringResource(Res.string.settings_density_section)) {
        SettingsSegmentedRow(
            options = listOf(
                MessageDensity.COZY to stringResource(Res.string.density_cozy),
                MessageDensity.COMPACT to stringResource(Res.string.density_compact),
            ),
            selected = state.messageDensity,
            onSelect = store::setMessageDensity,
        )
    }

    SettingsSectionCard(title = stringResource(Res.string.settings_ui_scale_section)) {
        val scalePresets: List<Pair<Float?, String>> = listOf(
            null to stringResource(Res.string.ui_scale_auto),
            1.0f to "1.0x",
            1.25f to "1.25x",
            1.5f to "1.5x",
            1.75f to "1.75x",
            2.0f to "2.0x",
        )
        val matchedScale = scalePresets.firstOrNull { (v, _) ->
            if (v == null) state.uiScaleOverride == null
            else state.uiScaleOverride != null && abs(state.uiScaleOverride - v) < 0.02f
        }?.first
        SettingsSegmentedRow(
            options = scalePresets,
            selected = matchedScale,
            onSelect = store::setUiScaleOverride,
        )
    }

    SettingsSectionCard(title = stringResource(Res.string.settings_language_section)) {
        SettingsSegmentedRow(
            options = listOf(
                AppLanguage.SYSTEM to stringResource(Res.string.language_system),
                AppLanguage.ENGLISH to stringResource(Res.string.language_english),
                AppLanguage.ZH_CN to stringResource(Res.string.language_zh_cn),
            ),
            selected = state.appLanguage,
            onSelect = store::setAppLanguage,
        )
    }
}

@Composable
private fun ChatInputTab(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current
    val prefs = state.chatDisplayPreferences

    Text(
        text = stringResource(Res.string.settings_tab_chat_input),
        color = colors.textPrimary,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )

    SettingsSectionCard(title = stringResource(Res.string.settings_chat_reading_section)) {
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_fold_long_messages),
            description = stringResource(Res.string.settings_fold_long_messages_desc),
            checked = prefs.foldLongMessages,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(foldLongMessages = enabled) }
            },
        )
        HorizontalDivider(color = colors.divider)
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_collapse_code_blocks),
            description = stringResource(Res.string.settings_collapse_code_blocks_desc),
            checked = prefs.collapseCodeBlocksByDefault,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(collapseCodeBlocksByDefault = enabled) }
            },
        )
        HorizontalDivider(color = colors.divider)
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_mask_spoilers),
            description = stringResource(Res.string.settings_mask_spoilers_desc),
            checked = prefs.maskSpoilersByDefault,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(maskSpoilersByDefault = enabled) }
            },
        )
    }

    SettingsSectionCard(title = stringResource(Res.string.settings_send_shortcut_section)) {
        ModalOptionCard(
            title = stringResource(Res.string.settings_send_enter),
            description = stringResource(Res.string.settings_send_enter_desc),
            selected = prefs.sendShortcut == SendShortcutMode.ENTER_TO_SEND,
            onClick = { store.updateChatDisplayPreferences { it.copy(sendShortcut = SendShortcutMode.ENTER_TO_SEND) } },
        )
        ModalOptionCard(
            title = stringResource(Res.string.settings_send_ctrl_enter),
            description = stringResource(Res.string.settings_send_ctrl_enter_desc),
            selected = prefs.sendShortcut == SendShortcutMode.CTRL_ENTER_TO_SEND,
            onClick = { store.updateChatDisplayPreferences { it.copy(sendShortcut = SendShortcutMode.CTRL_ENTER_TO_SEND) } },
        )
    }

    SettingsSectionCard(title = stringResource(Res.string.settings_timestamp_section)) {
        SettingsSegmentedRow(
            options = listOf(
                TimestampFormatMode.SMART_RELATIVE to stringResource(Res.string.settings_timestamp_smart),
                TimestampFormatMode.HOUR_24 to stringResource(Res.string.settings_timestamp_24h),
                TimestampFormatMode.HOUR_12 to stringResource(Res.string.settings_timestamp_12h),
                TimestampFormatMode.FULL_DATE_TIME to stringResource(Res.string.settings_timestamp_full),
            ),
            selected = prefs.timestampFormat,
            onSelect = { mode -> store.updateChatDisplayPreferences { it.copy(timestampFormat = mode) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationsPresenceTab(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current
    val prefs = state.alertPreferences
    val now = Clock.System.now().toEpochMilliseconds()
    val dndActive = prefs.isDndActive(now)

    Text(
        text = stringResource(Res.string.settings_tab_notifications_presence),
        color = colors.textPrimary,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )

    // 1. Sound & Do Not Disturb master card
    SettingsSectionCard(
        title = stringResource(Res.string.alert_sound_master_title),
        subtitle = stringResource(Res.string.alert_sound_master_desc),
    ) {
        SettingsSwitchRow(
            title = stringResource(Res.string.alert_sound_enabled),
            checked = prefs.soundEnabled,
            onCheckedChange = { enabled -> store.updateAlertPreferences { it.copy(soundEnabled = enabled) } },
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(Res.string.alert_sound_volume, (prefs.soundVolume * 100f).roundToInt()),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelMedium,
            )
            SettingsVolumeSlider(
                value = prefs.soundVolume,
                valueRange = 0f..1f,
                onValueChange = { v -> store.updateAlertPreferences { it.copy(soundVolume = v) } },
            )
        }
        HorizontalDivider(color = colors.divider)
        SettingsSwitchRow(
            title = stringResource(Res.string.alert_away_only),
            description = stringResource(Res.string.alert_away_only_desc),
            checked = prefs.awayOnly,
            onCheckedChange = { enabled -> store.updateAlertPreferences { it.copy(awayOnly = enabled) } },
        )
        SettingsSwitchRow(
            title = stringResource(Res.string.alert_voice_cues_enabled),
            checked = prefs.voiceSoundsEnabled,
            onCheckedChange = { enabled -> store.updateAlertPreferences { it.copy(voiceSoundsEnabled = enabled) } },
        )
        HorizontalDivider(color = colors.divider)

        // DND controls
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.alert_dnd_section),
                    color = if (dndActive) colors.danger else colors.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (dndActive) {
                    val statusLabel = if (prefs.isDndPermanent()) {
                        stringResource(Res.string.alert_dnd_status_permanent)
                    } else {
                        stringResource(Res.string.alert_dnd_status_until, formatDndUntil(prefs.dndUntilMs))
                    }
                    Text(
                        text = statusLabel,
                        color = colors.danger,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DndPresetButton(
                    label = stringResource(Res.string.alert_dnd_off),
                    selected = !dndActive,
                    onClick = { store.setDndDuration(0L) },
                )
                DndPresetButton(
                    label = stringResource(Res.string.alert_dnd_1h),
                    selected = false,
                    onClick = { store.setDndDuration(3_600_000L) },
                )
                DndPresetButton(
                    label = stringResource(Res.string.alert_dnd_8h),
                    selected = false,
                    onClick = { store.setDndDuration(28_800_000L) },
                )
                DndPresetButton(
                    label = stringResource(Res.string.alert_dnd_tomorrow),
                    selected = false,
                    onClick = store::setDndUntilTomorrow,
                )
                DndPresetButton(
                    label = stringResource(Res.string.alert_dnd_manual),
                    selected = dndActive && prefs.isDndPermanent(),
                    onClick = store::setDndPermanent,
                )
            }
        }
    }

    // 2. Fine-grained Message Alert Rules
    SettingsSectionCard(title = stringResource(Res.string.alert_message_rules_section)) {
        val msgModes = listOf(
            MessageAlertMode.OFF to stringResource(Res.string.alert_mode_off),
            MessageAlertMode.AWAY to stringResource(Res.string.alert_mode_away),
            MessageAlertMode.ALWAYS to stringResource(Res.string.alert_mode_always),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.alert_regular_message_title),
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            SettingsPreviewSoundPill(
                label = stringResource(Res.string.alert_preview_short),
                onClick = { store.previewAlertSound(SoundCue.MESSAGE) },
            )
        }
        Text(
            text = stringResource(Res.string.alert_floating_notice),
            color = colors.textMuted,
            style = MaterialTheme.typography.labelSmall,
        )
        SettingsSegmentedRow(
            options = msgModes,
            selected = prefs.messageNoticeMode,
            onSelect = { mode -> store.updateAlertPreferences { it.copy(messageNoticeMode = mode) } },
        )
        Text(
            text = stringResource(Res.string.alert_sound_cue),
            color = colors.textMuted,
            style = MaterialTheme.typography.labelSmall,
        )
        SettingsSegmentedRow(
            options = msgModes,
            selected = prefs.messageSoundMode,
            onSelect = { mode -> store.updateAlertPreferences { it.copy(messageSoundMode = mode) } },
        )

        HorizontalDivider(color = colors.divider)

        AlertRuleRow(
            title = stringResource(Res.string.alert_rule_reply),
            noticeEnabled = prefs.replyNotice,
            soundEnabled = prefs.replySound,
            onToggleNotice = { store.updateAlertPreferences { it.copy(replyNotice = !it.replyNotice) } },
            onToggleSound = { store.updateAlertPreferences { it.copy(replySound = !it.replySound) } },
            onPreview = { store.previewAlertSound(SoundCue.REPLY) },
        )
        HorizontalDivider(color = colors.divider)
        AlertRuleRow(
            title = stringResource(Res.string.alert_rule_mention),
            noticeEnabled = prefs.mentionNotice,
            soundEnabled = prefs.mentionSound,
            onToggleNotice = { store.updateAlertPreferences { it.copy(mentionNotice = !it.mentionNotice) } },
            onToggleSound = { store.updateAlertPreferences { it.copy(mentionSound = !it.mentionSound) } },
            onPreview = { store.previewAlertSound(SoundCue.MENTION) },
        )
        HorizontalDivider(color = colors.divider)
        AlertRuleRow(
            title = stringResource(Res.string.alert_rule_everyone),
            noticeEnabled = prefs.everyoneNotice,
            soundEnabled = prefs.everyoneSound,
            onToggleNotice = { store.updateAlertPreferences { it.copy(everyoneNotice = !it.everyoneNotice) } },
            onToggleSound = { store.updateAlertPreferences { it.copy(everyoneSound = !it.everyoneSound) } },
            onPreview = { store.previewAlertSound(SoundCue.EVERYONE) },
        )
    }

    // 3. Member Presence & Watchlist
    SettingsSectionCard(title = stringResource(Res.string.alert_presence_section)) {
        Text(
            text = stringResource(Res.string.alert_presence_scope),
            color = colors.textSecondary,
            style = MaterialTheme.typography.labelMedium,
        )
        SettingsSegmentedRow(
            options = listOf(
                PresenceWatchScope.OFF to stringResource(Res.string.alert_presence_scope_off),
                PresenceWatchScope.FOLLOWED to stringResource(Res.string.alert_presence_scope_followed),
                PresenceWatchScope.ALL to stringResource(Res.string.alert_presence_scope_all),
            ),
            selected = prefs.presenceScope,
            onSelect = { scope -> store.updateAlertPreferences { it.copy(presenceScope = scope) } },
        )
        HorizontalDivider(color = colors.divider)
        AlertRuleRow(
            title = stringResource(Res.string.alert_presence_online_title),
            subtitle = stringResource(Res.string.alert_presence_online_desc),
            noticeEnabled = prefs.onlineNotice,
            soundEnabled = prefs.onlineSound,
            onToggleNotice = { store.updateAlertPreferences { it.copy(onlineNotice = !it.onlineNotice) } },
            onToggleSound = { store.updateAlertPreferences { it.copy(onlineSound = !it.onlineSound) } },
            onPreview = { store.previewAlertSound(SoundCue.PRESENCE_ONLINE) },
        )
        HorizontalDivider(color = colors.divider)
        AlertRuleRow(
            title = stringResource(Res.string.alert_presence_offline_title),
            subtitle = stringResource(Res.string.alert_presence_offline_desc),
            noticeEnabled = prefs.offlineNotice,
            soundEnabled = prefs.offlineSound,
            onToggleNotice = { store.updateAlertPreferences { it.copy(offlineNotice = !it.offlineNotice) } },
            onToggleSound = { store.updateAlertPreferences { it.copy(offlineSound = !it.offlineSound) } },
            onPreview = { store.previewAlertSound(SoundCue.PRESENCE_OFFLINE) },
        )
        HorizontalDivider(color = colors.divider)
        if (prefs.followedMembers.isEmpty()) {
            Text(
                text = stringResource(Res.string.alert_followed_empty),
                color = colors.textMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            for (entry in prefs.followedMembers.values) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.elevatedBg)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.displayName,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = entry.userId,
                            color = colors.textMuted,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { store.unfollowMember(entry.userId) }) {
                        Text(
                            text = stringResource(Res.string.alert_followed_remove),
                            color = colors.danger,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }

    // 4. Default Level & Overridden Channels Management
    SettingsSectionCard(
        title = stringResource(Res.string.alert_overrides_section),
        trailing = if (prefs.roomOverrides.isNotEmpty()) {
            {
                TextButton(onClick = store::resetAllRoomAlertOverrides) {
                    Text(stringResource(Res.string.alert_overrides_reset_all), color = colors.danger)
                }
            }
        } else {
            null
        },
    ) {
        Text(
            text = stringResource(Res.string.alert_default_level_section),
            color = colors.textSecondary,
            style = MaterialTheme.typography.labelMedium,
        )
        SettingsSegmentedRow(
            options = listOf(
                AlertLevel.ALL to stringResource(Res.string.alert_level_all),
                AlertLevel.MENTIONS_ONLY to stringResource(Res.string.alert_level_mentions),
                AlertLevel.MUTED to stringResource(Res.string.alert_level_muted),
            ),
            selected = prefs.defaultLevel,
            onSelect = { level -> store.updateAlertPreferences { it.copy(defaultLevel = level) } },
        )
        HorizontalDivider(color = colors.divider)
        if (prefs.roomOverrides.isEmpty()) {
            Text(
                text = stringResource(Res.string.alert_overrides_empty),
                color = colors.textMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            for ((channelKey, level) in prefs.roomOverrides) {
                val channelLabel = resolveChannelDisplayName(state, channelKey)
                val levelLabel = when (level) {
                    AlertLevel.ALL -> stringResource(Res.string.alert_level_all)
                    AlertLevel.MENTIONS_ONLY -> stringResource(Res.string.alert_level_mentions)
                    AlertLevel.MUTED -> stringResource(Res.string.alert_level_muted)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.elevatedBg)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = channelLabel,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = levelLabel,
                        color = if (level == AlertLevel.MUTED) colors.danger else colors.accent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        tint = colors.textMuted,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .handCursor()
                            .clickable { store.setRoomAlertLevel(channelKey, null) }
                            .padding(3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceAudioTab(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current
    val voice = state.voice
    val remoteMembers = voice.members.filter { it.memberId != voice.selfMemberId }

    Text(
        text = stringResource(Res.string.settings_tab_voice_audio),
        color = colors.textPrimary,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )

    val pct = if (voice.outputMuted) 0 else (voice.outputVolume * 100f).roundToInt()
    SettingsSectionCard(
        title = stringResource(Res.string.voice_master_volume, pct),
        trailing = {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .handCursor()
                    .clickable(onClick = store::toggleVoiceOutputMute),
                shape = RoundedCornerShape(8.dp),
                color = if (voice.outputMuted) colors.danger.copy(alpha = 0.16f) else colors.elevatedBg,
                border = BorderStroke(
                    1.dp,
                    if (voice.outputMuted) colors.danger.copy(alpha = 0.5f) else colors.divider,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (voice.outputMuted) TwilightIcons.HeadsetOff else TwilightIcons.Headphones,
                        contentDescription = null,
                        tint = if (voice.outputMuted) colors.danger else colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(
                            if (voice.outputMuted) Res.string.voice_output_muted else Res.string.voice_output_on,
                        ),
                        color = if (voice.outputMuted) colors.danger else colors.textPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        },
    ) {
        SettingsVolumeSlider(
            value = if (voice.outputMuted) 0f else voice.outputVolume,
            valueRange = 0f..2f,
            onValueChange = store::setVoiceOutputVolume,
        )
    }

    if (voice.inputDevices.isNotEmpty() || voice.outputDevices.isNotEmpty()) {
        SettingsSectionCard(
            title = stringResource(Res.string.voice_input_device_section),
            trailing = {
                TextButton(onClick = store::refreshVoiceDevices) {
                    Text(stringResource(Res.string.voice_refresh_devices))
                }
            },
        ) {
            SettingsDeviceRow(
                label = stringResource(Res.string.voice_system_default_device),
                selected = voice.selectedInputDeviceId == null,
                onClick = { store.selectVoiceInputDevice(null) },
            )
            for (dev in voice.inputDevices) {
                SettingsDeviceRow(
                    label = dev.label,
                    selected = voice.selectedInputDeviceId == dev.id,
                    onClick = { store.selectVoiceInputDevice(dev.id) },
                )
            }
        }

        if (voice.outputDevices.isNotEmpty()) {
            SettingsSectionCard(title = stringResource(Res.string.voice_output_device_section)) {
                SettingsDeviceRow(
                    label = stringResource(Res.string.voice_system_default_device),
                    selected = voice.selectedOutputDeviceId == null,
                    onClick = { store.selectVoiceOutputDevice(null) },
                )
                for (dev in voice.outputDevices) {
                    SettingsDeviceRow(
                        label = dev.label,
                        selected = voice.selectedOutputDeviceId == dev.id,
                        onClick = { store.selectVoiceOutputDevice(dev.id) },
                    )
                }
            }
        }
    } else {
        SettingsSectionCard(title = stringResource(Res.string.voice_input_device_section)) {
            Text(
                text = stringResource(Res.string.settings_voice_no_devices),
                color = colors.textMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    if (remoteMembers.isNotEmpty()) {
        SettingsSectionCard(title = stringResource(Res.string.voice_member_volumes_section)) {
            for (member in remoteMembers) {
                val vol = voice.memberVolumes[member.memberId] ?: 1f
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = member.user.displayName.ifBlank { member.memberId },
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${(vol * 100f).roundToInt()}%",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    SettingsVolumeSlider(
                        value = vol,
                        valueRange = 0f..1.5f,
                        onValueChange = { store.setVoiceMemberVolume(member.memberId, it) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageAboutTab(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
) {
    val colors = LocalTwilightColors.current
    val platformContext = LocalPlatformContext.current
    var imageCacheCleared by remember { mutableStateOf(false) }

    LaunchedEffect(state.activeSlot) {
        store.refreshStorageStats()
    }

    Text(
        text = stringResource(Res.string.settings_tab_storage_about),
        color = colors.textPrimary,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )

    SettingsSectionCard(title = stringResource(Res.string.storage_local_cache_section)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.storage_db_file_label),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = state.activeSlot.dbFileName,
                color = colors.textPrimary,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.storage_cached_messages_label),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = state.cachedMessageCount.toString(),
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        HorizontalDivider(color = colors.divider)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = store::clearCurrentChannelCache) {
                Text(stringResource(Res.string.storage_clear_channel_cache))
            }
            OutlinedButton(
                onClick = {
                    val loader = SingletonImageLoader.get(platformContext)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                    imageCacheCleared = true
                },
            ) {
                Text(
                    text = if (imageCacheCleared) {
                        "${stringResource(Res.string.storage_clear_image_cache)} ✓"
                    } else {
                        stringResource(Res.string.storage_clear_image_cache)
                    },
                )
            }
            OutlinedButton(
                onClick = store::clearAllLocalCache,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
            ) {
                Text(stringResource(Res.string.storage_clear_all_cache))
            }
        }
    }

    SettingsSectionCard(title = stringResource(Res.string.about_section_title)) {
        Text(
            text = "Twilight Light · ${platformInfo.displayName}",
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(Res.string.about_license_summary),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            text = stringResource(Res.string.about_spec_attribution),
            color = colors.textMuted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertRuleRow(
    title: String,
    subtitle: String? = null,
    noticeEnabled: Boolean,
    soundEnabled: Boolean,
    onToggleNotice: () -> Unit,
    onToggleSound: () -> Unit,
    onPreview: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SettingsMiniTogglePill(
                label = stringResource(Res.string.alert_floating_notice),
                checked = noticeEnabled,
                onToggle = onToggleNotice,
            )
            SettingsMiniTogglePill(
                label = stringResource(Res.string.alert_sound_cue),
                checked = soundEnabled,
                onToggle = onToggleSound,
            )
            SettingsPreviewSoundPill(
                label = stringResource(Res.string.alert_preview_short),
                onClick = onPreview,
            )
        }
    }
}

@Composable
private fun DndPresetButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.selectedBg else colors.elevatedBg)
            .border(1.dp, if (selected) colors.accent else colors.divider, RoundedCornerShape(8.dp))
            .handCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

private fun formatDndUntil(epochMs: Long): String {
    val ldt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    val mo = ldt.month.number.toString().padStart(2, '0')
    val day = ldt.day.toString().padStart(2, '0')
    val hr = ldt.hour.toString().padStart(2, '0')
    val min = ldt.minute.toString().padStart(2, '0')
    return "$mo-$day $hr:$min"
}

private fun resolveChannelDisplayName(state: TwilightUiState, channelKey: String): String {
    return when {
        channelKey.startsWith("pub:") -> {
            val id = channelKey.removePrefix("pub:")
            val name = state.rooms.firstOrNull { it.id == id }?.name ?: id
            "# $name"
        }
        channelKey.startsWith("mgd:") -> {
            val id = channelKey.removePrefix("mgd:")
            val name = state.myManagedRooms.firstOrNull { it.id == id }?.name
                ?: state.lobbyManagedRooms.firstOrNull { it.id == id }?.name
                ?: id
            "# $name"
        }
        channelKey.startsWith("dm:") -> {
            val id = channelKey.removePrefix("dm:")
            val peer = state.dmConversations.firstOrNull { it.id == id }?.peer?.displayName ?: id
            "@ $peer"
        }
        else -> channelKey
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsVolumeSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val sliderState = remember(valueRange) {
        SliderState(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            steps = 0,
            trackRange = valueRange,
        )
    }
    LaunchedEffect(value) {
        val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
        if (abs(sliderState.value - clamped) > 0.005f) {
            sliderState.value = clamped
        }
    }
    Slider(
        state = sliderState,
        onValueChange = { next ->
            sliderState.value = next
            onValueChange(next)
        },
    )
}

@Composable
private fun SettingsDeviceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    selected -> colors.selectedBg
                    isHovered -> colors.hoverBg
                    else -> colors.elevatedBg
                },
            )
            .border(1.dp, if (selected) colors.accent else colors.divider, RoundedCornerShape(10.dp))
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = TwilightIcons.Check,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
