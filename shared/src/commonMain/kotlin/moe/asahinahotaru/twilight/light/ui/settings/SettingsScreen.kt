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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.MemberListStyle
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import moe.asahinahotaru.twilight.light.ui.theme.PlatformBackHandler
import moe.asahinahotaru.twilight.light.ui.theme.PresetCustomSeedColors
import moe.asahinahotaru.twilight.light.ui.theme.ThemeMode
import moe.asahinahotaru.twilight.light.ui.theme.ThemePaletteStyle
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import moe.asahinahotaru.twilight.light.ui.theme.formatHexColor
import moe.asahinahotaru.twilight.light.ui.theme.parseHexColorArgb
import moe.asahinahotaru.twilight.light.ui.theme.previewTokensFor
import moe.asahinahotaru.twilight.light.ui.theme.resolveDarkTheme
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.member_list_style_cards
import twilight_light.shared.generated.resources.member_list_style_classic
import twilight_light.shared.generated.resources.palette_style_expressive
import twilight_light.shared.generated.resources.palette_style_monochrome
import twilight_light.shared.generated.resources.palette_style_neutral
import twilight_light.shared.generated.resources.palette_style_tonal
import twilight_light.shared.generated.resources.palette_style_vibrant
import twilight_light.shared.generated.resources.settings_font_scale_title
import twilight_light.shared.generated.resources.settings_member_list_style_title
import twilight_light.shared.generated.resources.settings_reduce_motion_desc
import twilight_light.shared.generated.resources.settings_reduce_motion_title
import twilight_light.shared.generated.resources.theme_amoled_desc
import twilight_light.shared.generated.resources.theme_amoled_title
import twilight_light.shared.generated.resources.theme_custom_seed
import twilight_light.shared.generated.resources.theme_custom_seed_hex_label
import twilight_light.shared.generated.resources.theme_custom_seed_title
import twilight_light.shared.generated.resources.theme_nightcord_indigo
import twilight_light.shared.generated.resources.theme_nightcord_plum
import twilight_light.shared.generated.resources.theme_palette_style_title
import twilight_light.shared.generated.resources.about_license_summary
import twilight_light.shared.generated.resources.about_section_title
import twilight_light.shared.generated.resources.about_spec_attribution
import twilight_light.shared.generated.resources.action_back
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
import twilight_light.shared.generated.resources.settings_group_personal
import twilight_light.shared.generated.resources.settings_group_system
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
import twilight_light.shared.generated.resources.settings_summary_cached_messages
import twilight_light.shared.generated.resources.settings_summary_dnd_active
import twilight_light.shared.generated.resources.settings_summary_voice_muted
import twilight_light.shared.generated.resources.settings_summary_voice_volume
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
import twilight_light.shared.generated.resources.theme_mode_dark
import twilight_light.shared.generated.resources.theme_mode_light
import twilight_light.shared.generated.resources.theme_mode_section_title
import twilight_light.shared.generated.resources.theme_mode_system
import twilight_light.shared.generated.resources.theme_monet_dynamic
import twilight_light.shared.generated.resources.theme_onyx
import twilight_light.shared.generated.resources.theme_palette_section_title
import twilight_light.shared.generated.resources.theme_pure_contrast
import twilight_light.shared.generated.resources.theme_twilight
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
 * Full-screen Material Design 3 Expressive Settings overlay:
 * - Wide / Desktop (>= 720dp): two-pane expressive segmented list + expressive detail canvas.
 * - Compact / Mobile (< 720dp): expressive two-level List -> Detail navigation with edge-to-edge
 *   system bar insets and native Back gesture support.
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

            PlatformBackHandler(enabled = true) {
                if (!isWide && state.settingsMobileInDetail) {
                    store.exitSettingsMobileDetail()
                } else {
                    onClose()
                }
            }

            if (isWide) {
                DesktopExpressiveSettings(
                    state = state,
                    store = store,
                    platformInfo = platformInfo,
                    onClose = onClose,
                )
            } else {
                MobileExpressiveSettings(
                    state = state,
                    store = store,
                    platformInfo = platformInfo,
                    onClose = onClose,
                )
            }
        }
    }
}

@Composable
private fun DesktopExpressiveSettings(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
    onClose: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Row(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left M3 Expressive Category List pane
        Column(
            modifier = Modifier
                .width(304.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = stringResource(Res.string.nav_settings),
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )

            SettingsCategoryListGroups(
                state = state,
                showSelectionHighlight = true,
                showChevrons = false,
                onSelectCategory = store::selectSettingsTab,
            )

            Spacer(modifier = Modifier.weight(1f, fill = false))
            Text(
                text = "${state.activeServer.name} · ${platformInfo.displayName}",
                color = colors.textMuted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        // Right M3 Expressive Content surface (same frameBg canvas so segmented cards pop cleanly)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(24.dp))
                .background(colors.frameBg),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 84.dp, top = 22.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                Text(
                    text = settingsTabTitle(state.settingsTab),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                SettingsTabContent(state = state, store = store, platformInfo = platformInfo)
            }

            // Top-right tonal circular ESC close button
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ExpressiveCircleIconButton(
                    icon = TwilightIcons.Close,
                    contentDescription = stringResource(Res.string.action_close),
                    onClick = onClose,
                    containerColor = expressiveCardColor(colors),
                    contentColor = colors.textPrimary,
                    size = 40.dp,
                )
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

@Composable
private fun MobileExpressiveSettings(
    state: TwilightUiState,
    store: TwilightAppStore,
    platformInfo: PlatformInfo,
    onClose: () -> Unit,
) {
    val colors = LocalTwilightColors.current

    AnimatedContent(
        targetState = state.settingsMobileInDetail,
        transitionSpec = {
            if (targetState) {
                (slideInHorizontally(tween(220)) { it / 3 } + fadeIn(tween(180)))
                    .togetherWith(slideOutHorizontally(tween(220)) { -it / 5 } + fadeOut(tween(140)))
            } else {
                (slideInHorizontally(tween(220)) { -it / 3 } + fadeIn(tween(180)))
                    .togetherWith(slideOutHorizontally(tween(220)) { it / 5 } + fadeOut(tween(140)))
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { inDetail ->
        if (!inDetail) {
            // Level 1: Material Design 3 Expressive Settings Category List
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.frameBg),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(Res.string.nav_settings),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    ExpressiveCircleIconButton(
                        icon = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        onClick = onClose,
                        containerColor = expressiveCardColor(colors),
                        contentColor = colors.textPrimary,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // Expressive Account Hero Card
                    ExpressiveSettingsItem(
                        position = ExpressivePosition.SINGLE,
                        onClick = { store.selectSettingsTab(SettingsTab.MY_ACCOUNT) },
                        containerColor = expressiveCardColor(colors),
                        horizontalPadding = 16.dp,
                        verticalPadding = 16.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            UserAvatar(
                                displayName = state.activeDisplayName,
                                avatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                                size = 50.dp,
                                containerColor = if (state.isAuthenticated) colors.accent else colors.elevatedBg,
                                contentColor = if (state.isAuthenticated) colors.onAccent else colors.textPrimary,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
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
                                    text = "${
                                        stringResource(
                                            if (state.isAuthenticated) Res.string.auth_sekai_pass_badge else Res.string.status_guest_mode,
                                        )
                                    } · ${state.activeServer.name}",
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = TwilightIcons.ChevronRight,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    SettingsCategoryListGroups(
                        state = state,
                        showSelectionHighlight = false,
                        showChevrons = true,
                        onSelectCategory = store::selectSettingsTab,
                    )

                    Text(
                        text = "Twilight Light · ${platformInfo.displayName}",
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 4.dp, bottom = 12.dp),
                    )
                }
            }
        } else {
            // Level 2: Material Design 3 Expressive Category Detail View
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.frameBg),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExpressiveCircleIconButton(
                        icon = TwilightIcons.ArrowBack,
                        contentDescription = stringResource(Res.string.action_back),
                        onClick = store::exitSettingsMobileDetail,
                        containerColor = expressiveCardColor(colors),
                        contentColor = colors.textPrimary,
                    )
                    Text(
                        text = settingsTabTitle(state.settingsTab),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    ExpressiveCircleIconButton(
                        icon = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        onClick = onClose,
                        containerColor = expressiveCardColor(colors),
                        contentColor = colors.textSecondary,
                        size = 36.dp,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    SettingsTabContent(state = state, store = store, platformInfo = platformInfo)
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

private data class SettingsCategoryDescriptor(
    val tab: SettingsTab,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val badgeBg: Color,
    val badgeTint: Color,
)

@Composable
private fun SettingsCategoryListGroups(
    state: TwilightUiState,
    showSelectionHighlight: Boolean,
    showChevrons: Boolean,
    onSelectCategory: (SettingsTab) -> Unit,
) {
    val colors = LocalTwilightColors.current
    val now = Clock.System.now().toEpochMilliseconds()

    val accountSummary = if (state.isAuthenticated) {
        "${state.activeDisplayName} · ${stringResource(Res.string.auth_sekai_pass_badge)}"
    } else {
        "${state.activeDisplayName} · ${stringResource(Res.string.status_guest_mode)}"
    }
    val appearanceSummary = "${themeModeLabel(state.themeMode)} · ${themePresetLabel(state.themePreset)}"
    val chatSummary = when (state.chatDisplayPreferences.sendShortcut) {
        SendShortcutMode.ENTER_TO_SEND -> stringResource(Res.string.settings_send_enter)
        SendShortcutMode.CTRL_ENTER_TO_SEND -> stringResource(Res.string.settings_send_ctrl_enter)
    }
    val notificationsSummary = if (state.alertPreferences.isDndActive(now)) {
        stringResource(Res.string.settings_summary_dnd_active)
    } else {
        when (state.alertPreferences.defaultLevel) {
            AlertLevel.ALL -> stringResource(Res.string.alert_level_all)
            AlertLevel.MENTIONS_ONLY -> stringResource(Res.string.alert_level_mentions)
            AlertLevel.MUTED -> stringResource(Res.string.alert_level_muted)
        }
    }
    val voiceSummary = if (state.voice.outputMuted) {
        stringResource(Res.string.settings_summary_voice_muted)
    } else {
        stringResource(Res.string.settings_summary_voice_volume, (state.voice.outputVolume * 100f).roundToInt())
    }
    val storageSummary = stringResource(Res.string.settings_summary_cached_messages, state.cachedMessageCount)

    val personalGroup = listOf(
        SettingsCategoryDescriptor(
            tab = SettingsTab.MY_ACCOUNT,
            icon = TwilightIcons.People,
            title = stringResource(Res.string.settings_tab_my_account),
            subtitle = accountSummary,
            badgeBg = colors.accent.copy(alpha = 0.16f),
            badgeTint = colors.accent,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.APPEARANCE_DISPLAY,
            icon = TwilightIcons.Palette,
            title = stringResource(Res.string.settings_tab_appearance_display),
            subtitle = appearanceSummary,
            badgeBg = colors.online.copy(alpha = 0.16f),
            badgeTint = colors.online,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.CHAT_INPUT,
            icon = TwilightIcons.ChatBubble,
            title = stringResource(Res.string.settings_tab_chat_input),
            subtitle = chatSummary,
            badgeBg = colors.idle.copy(alpha = 0.18f),
            badgeTint = colors.idle,
        ),
    )

    val systemGroup = listOf(
        SettingsCategoryDescriptor(
            tab = SettingsTab.NOTIFICATIONS_PRESENCE,
            icon = TwilightIcons.Notifications,
            title = stringResource(Res.string.settings_tab_notifications_presence),
            subtitle = notificationsSummary,
            badgeBg = colors.danger.copy(alpha = 0.15f),
            badgeTint = colors.danger,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.VOICE_AUDIO,
            icon = TwilightIcons.VolumeUp,
            title = stringResource(Res.string.settings_tab_voice_audio),
            subtitle = voiceSummary,
            badgeBg = colors.accent.copy(alpha = 0.16f),
            badgeTint = colors.accent,
        ),
        SettingsCategoryDescriptor(
            tab = SettingsTab.STORAGE_ABOUT,
            icon = TwilightIcons.Storage,
            title = stringResource(Res.string.settings_tab_storage_about),
            subtitle = storageSummary,
            badgeBg = colors.elevatedBg,
            badgeTint = colors.textSecondary,
        ),
    )

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_group_personal)) {
        personalGroup.forEachIndexed { idx, item ->
            ExpressiveCategoryRow(
                icon = item.icon,
                title = item.title,
                subtitle = item.subtitle,
                position = expressivePositionFor(idx, personalGroup.size),
                selected = showSelectionHighlight && state.settingsTab == item.tab,
                showChevron = showChevrons,
                iconBadgeColor = item.badgeBg,
                iconTint = item.badgeTint,
                onClick = { onSelectCategory(item.tab) },
            )
        }
    }

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_group_system)) {
        systemGroup.forEachIndexed { idx, item ->
            ExpressiveCategoryRow(
                icon = item.icon,
                title = item.title,
                subtitle = item.subtitle,
                position = expressivePositionFor(idx, systemGroup.size),
                selected = showSelectionHighlight && state.settingsTab == item.tab,
                showChevron = showChevrons,
                iconBadgeColor = item.badgeBg,
                iconTint = item.badgeTint,
                onClick = { onSelectCategory(item.tab) },
            )
        }
    }
}

@Composable
private fun settingsTabTitle(tab: SettingsTab): String = when (tab) {
    SettingsTab.MY_ACCOUNT -> stringResource(Res.string.settings_tab_my_account)
    SettingsTab.APPEARANCE_DISPLAY -> stringResource(Res.string.settings_tab_appearance_display)
    SettingsTab.CHAT_INPUT -> stringResource(Res.string.settings_tab_chat_input)
    SettingsTab.NOTIFICATIONS_PRESENCE -> stringResource(Res.string.settings_tab_notifications_presence)
    SettingsTab.VOICE_AUDIO -> stringResource(Res.string.settings_tab_voice_audio)
    SettingsTab.STORAGE_ABOUT -> stringResource(Res.string.settings_tab_storage_about)
}

@Composable
private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(Res.string.theme_mode_system)
    ThemeMode.LIGHT -> stringResource(Res.string.theme_mode_light)
    ThemeMode.DARK -> stringResource(Res.string.theme_mode_dark)
}

@Composable
private fun themePresetLabel(preset: ThemePreset): String = when (preset) {
    ThemePreset.TWILIGHT_DARK, ThemePreset.LIGHT, ThemePreset.PURE_BLACK -> stringResource(Res.string.theme_twilight)
    ThemePreset.NIGHTCORD_INDIGO -> stringResource(Res.string.theme_nightcord_indigo)
    ThemePreset.NIGHTCORD_PLUM -> stringResource(Res.string.theme_nightcord_plum)
    ThemePreset.ASH -> stringResource(Res.string.theme_ash)
    ThemePreset.ONYX -> stringResource(Res.string.theme_onyx)
    ThemePreset.MONET_DYNAMIC -> stringResource(Res.string.theme_monet_dynamic)
    ThemePreset.CUSTOM_SEED -> stringResource(Res.string.theme_custom_seed)
}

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

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_account_card_title)) {
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                UserAvatar(
                    displayName = state.activeDisplayName,
                    avatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                    size = 54.dp,
                    containerColor = if (state.isAuthenticated) colors.accent else colors.elevatedBg,
                    contentColor = if (state.isAuthenticated) colors.onAccent else colors.textPrimary,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                .clip(CircleShape)
                                .background(if (state.isAuthenticated) colors.accentMuted else colors.elevatedBg)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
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
                                .clip(CircleShape)
                                .background(colors.elevatedBg)
                                .handCursor()
                                .clickable {
                                    copyTextToPlatformClipboard(accountId)
                                    copiedId = true
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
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
        }

        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { store.setShowAccountSwitcherDialog(true) },
                    shape = CircleShape,
                ) {
                    Text(stringResource(Res.string.settings_account_switch))
                }
                if (!state.isAuthenticated) {
                    Button(
                        enabled = !state.authBusy,
                        onClick = store::signInWithSekaiPass,
                        shape = CircleShape,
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
                        shape = CircleShape,
                    ) {
                        Text(stringResource(Res.string.auth_sign_out))
                    }
                }
            }
        }
    }

    if (!state.isAuthenticated) {
        var nick by remember(state.guestNickname) { mutableStateOf(state.guestNickname) }
        ExpressiveSettingsGroup(title = stringResource(Res.string.settings_guest_nickname)) {
            ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = nick.trim().isNotEmpty() && nick.trim() != state.guestNickname,
                        onClick = { store.updateGuestNickname(nick) },
                        shape = CircleShape,
                    ) {
                        Text(stringResource(Res.string.settings_save_apply))
                    }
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
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = resolveDarkTheme(state.themeMode, systemDark)

    // 1. Color Mode (Follow System / Light / Dark) + Palette cards + Palette Style + AMOLED
    ExpressiveSettingsGroup(title = stringResource(Res.string.theme_mode_section_title)) {
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            ExpressiveConnectedButtonGroup(
                options = listOf(
                    ThemeMode.SYSTEM to stringResource(Res.string.theme_mode_system),
                    ThemeMode.LIGHT to stringResource(Res.string.theme_mode_light),
                    ThemeMode.DARK to stringResource(Res.string.theme_mode_dark),
                ),
                selected = state.themeMode,
                onSelect = store::setThemeMode,
            )
        }

        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Text(
                text = stringResource(Res.string.theme_palette_section_title),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val presets = listOf(
                    ThemePreset.TWILIGHT_DARK to stringResource(Res.string.theme_twilight),
                    ThemePreset.NIGHTCORD_INDIGO to stringResource(Res.string.theme_nightcord_indigo),
                    ThemePreset.NIGHTCORD_PLUM to stringResource(Res.string.theme_nightcord_plum),
                    ThemePreset.ASH to stringResource(Res.string.theme_ash),
                    ThemePreset.ONYX to stringResource(Res.string.theme_onyx),
                    ThemePreset.MONET_DYNAMIC to stringResource(Res.string.theme_monet_dynamic),
                    ThemePreset.CUSTOM_SEED to stringResource(Res.string.theme_custom_seed),
                )
                for ((preset, label) in presets) {
                    val preview = previewTokensFor(
                        preset = preset,
                        darkTheme = effectiveDark,
                        paletteStyle = state.themePaletteStyle,
                        customSeedArgb = state.customSeedColorArgb,
                        amoledPureBlack = state.amoledPureBlack,
                    )
                    val selected = state.themePreset == preset ||
                        (preset == ThemePreset.TWILIGHT_DARK && (state.themePreset == ThemePreset.LIGHT || state.themePreset == ThemePreset.PURE_BLACK))
                    Surface(
                        modifier = Modifier
                            .width(136.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .handCursor()
                            .clickable { store.setThemePreset(preset) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) colors.selectedBg else expressiveControlColor(colors),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) colors.accent else colors.divider.copy(alpha = 0.65f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(preview.frameBg)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(preview.sidebarBg),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(preview.chatBg),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(14.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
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
                                    color = if (selected) colors.onSelected else colors.textPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = TwilightIcons.Check,
                                            contentDescription = null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(11.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.themePreset == ThemePreset.CUSTOM_SEED) {
            ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
                var hexInput by remember(state.customSeedColorArgb) {
                    mutableStateOf(formatHexColor(state.customSeedColorArgb))
                }
                Text(
                    text = stringResource(Res.string.theme_custom_seed_title),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (seedArgb in PresetCustomSeedColors) {
                        val isCurrent = (seedArgb and 0x00FFFFFFL) == (state.customSeedColorArgb and 0x00FFFFFFL)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(seedArgb.toInt()))
                                .border(
                                    width = if (isCurrent) 2.5.dp else 1.dp,
                                    color = if (isCurrent) colors.textPrimary else colors.divider,
                                    shape = CircleShape,
                                )
                                .handCursor()
                                .clickable { store.setCustomSeedColorArgb(seedArgb) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isCurrent) {
                                Icon(
                                    imageVector = TwilightIcons.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val parsedHex = parseHexColorArgb(hexInput)
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { if (it.length <= 9) hexInput = it },
                        label = { Text(stringResource(Res.string.theme_custom_seed_hex_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = parsedHex != null && parsedHex != state.customSeedColorArgb,
                        onClick = { parsedHex?.let(store::setCustomSeedColorArgb) },
                        shape = CircleShape,
                    ) {
                        Text(stringResource(Res.string.settings_save_apply))
                    }
                }
            }
        }

        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Text(
                text = stringResource(Res.string.theme_palette_style_title),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            ExpressivePillWrapGroup(
                options = listOf(
                    ThemePaletteStyle.TONAL_SPOT to stringResource(Res.string.palette_style_tonal),
                    ThemePaletteStyle.VIBRANT to stringResource(Res.string.palette_style_vibrant),
                    ThemePaletteStyle.EXPRESSIVE to stringResource(Res.string.palette_style_expressive),
                    ThemePaletteStyle.NEUTRAL to stringResource(Res.string.palette_style_neutral),
                    ThemePaletteStyle.MONOCHROME to stringResource(Res.string.palette_style_monochrome),
                ),
                selected = state.themePaletteStyle,
                onSelect = store::setThemePaletteStyle,
            )
        }

        ExpressiveSwitchItem(
            title = stringResource(Res.string.theme_amoled_title),
            description = stringResource(Res.string.theme_amoled_desc),
            checked = state.amoledPureBlack,
            onCheckedChange = store::setAmoledPureBlack,
            position = ExpressivePosition.BOTTOM,
        )
    }

    // 2. Display Density, Member List Style, Text Scale, UI Scale & Motion
    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_density_section)) {
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            ExpressiveConnectedButtonGroup(
                options = listOf(
                    MessageDensity.COZY to stringResource(Res.string.density_cozy),
                    MessageDensity.COMPACT to stringResource(Res.string.density_compact),
                ),
                selected = state.messageDensity,
                onSelect = store::setMessageDensity,
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Text(
                text = stringResource(Res.string.settings_member_list_style_title),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            ExpressiveConnectedButtonGroup(
                options = listOf(
                    MemberListStyle.EXPRESSIVE_CARDS to stringResource(Res.string.member_list_style_cards),
                    MemberListStyle.CLASSIC_COMPACT to stringResource(Res.string.member_list_style_classic),
                ),
                selected = state.memberListStyle,
                onSelect = store::setMemberListStyle,
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Text(
                text = stringResource(Res.string.settings_font_scale_title, (state.fontScale * 100f).roundToInt()),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            SettingsVolumeSlider(
                value = state.fontScale,
                valueRange = 0.85f..1.40f,
                onValueChange = { store.setFontScale((it * 20f).roundToInt() / 20f) },
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Text(
                text = stringResource(Res.string.settings_ui_scale_section),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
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
            ExpressivePillWrapGroup(
                options = scalePresets,
                selected = matchedScale,
                onSelect = store::setUiScaleOverride,
            )
        }
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_reduce_motion_title),
            description = stringResource(Res.string.settings_reduce_motion_desc),
            checked = state.reduceMotion,
            onCheckedChange = store::setReduceMotion,
            position = ExpressivePosition.BOTTOM,
        )
    }

    // 3. Language
    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_language_section)) {
        ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
            ExpressiveConnectedButtonGroup(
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
}

@Composable
private fun ChatInputTab(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val prefs = state.chatDisplayPreferences

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_chat_reading_section)) {
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_fold_long_messages),
            description = stringResource(Res.string.settings_fold_long_messages_desc),
            checked = prefs.foldLongMessages,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(foldLongMessages = enabled) }
            },
            position = ExpressivePosition.TOP,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_collapse_code_blocks),
            description = stringResource(Res.string.settings_collapse_code_blocks_desc),
            checked = prefs.collapseCodeBlocksByDefault,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(collapseCodeBlocksByDefault = enabled) }
            },
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_mask_spoilers),
            description = stringResource(Res.string.settings_mask_spoilers_desc),
            checked = prefs.maskSpoilersByDefault,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(maskSpoilersByDefault = enabled) }
            },
            position = ExpressivePosition.BOTTOM,
        )
    }

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_send_shortcut_section)) {
        ExpressiveRadioItem(
            title = stringResource(Res.string.settings_send_enter),
            description = stringResource(Res.string.settings_send_enter_desc),
            selected = prefs.sendShortcut == SendShortcutMode.ENTER_TO_SEND,
            position = ExpressivePosition.TOP,
            onClick = { store.updateChatDisplayPreferences { it.copy(sendShortcut = SendShortcutMode.ENTER_TO_SEND) } },
        )
        ExpressiveRadioItem(
            title = stringResource(Res.string.settings_send_ctrl_enter),
            description = stringResource(Res.string.settings_send_ctrl_enter_desc),
            selected = prefs.sendShortcut == SendShortcutMode.CTRL_ENTER_TO_SEND,
            position = ExpressivePosition.BOTTOM,
            onClick = { store.updateChatDisplayPreferences { it.copy(sendShortcut = SendShortcutMode.CTRL_ENTER_TO_SEND) } },
        )
    }

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_timestamp_section)) {
        ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
            ExpressivePillWrapGroup(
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

    // 1. Sound & Do Not Disturb master group
    ExpressiveSettingsGroup(
        title = stringResource(Res.string.alert_sound_master_title),
        subtitle = stringResource(Res.string.alert_sound_master_desc),
    ) {
        ExpressiveSwitchItem(
            title = stringResource(Res.string.alert_sound_enabled),
            checked = prefs.soundEnabled,
            onCheckedChange = { enabled -> store.updateAlertPreferences { it.copy(soundEnabled = enabled) } },
            position = ExpressivePosition.TOP,
        )
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Text(
                text = stringResource(Res.string.alert_sound_volume, (prefs.soundVolume * 100f).roundToInt()),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            SettingsVolumeSlider(
                value = prefs.soundVolume,
                valueRange = 0f..1f,
                onValueChange = { v -> store.updateAlertPreferences { it.copy(soundVolume = v) } },
            )
        }
        ExpressiveSwitchItem(
            title = stringResource(Res.string.alert_away_only),
            description = stringResource(Res.string.alert_away_only_desc),
            checked = prefs.awayOnly,
            onCheckedChange = { enabled -> store.updateAlertPreferences { it.copy(awayOnly = enabled) } },
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.alert_voice_cues_enabled),
            checked = prefs.voiceSoundsEnabled,
            onCheckedChange = { enabled -> store.updateAlertPreferences { it.copy(voiceSoundsEnabled = enabled) } },
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.alert_dnd_section),
                    color = if (dndActive) colors.danger else colors.textPrimary,
                    style = MaterialTheme.typography.bodyLarge,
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
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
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
    ExpressiveSettingsGroup(title = stringResource(Res.string.alert_message_rules_section)) {
        val msgModes = listOf(
            MessageAlertMode.OFF to stringResource(Res.string.alert_mode_off),
            MessageAlertMode.AWAY to stringResource(Res.string.alert_mode_away),
            MessageAlertMode.ALWAYS to stringResource(Res.string.alert_mode_always),
        )
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.alert_regular_message_title),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyLarge,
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
                style = MaterialTheme.typography.labelMedium,
            )
            ExpressiveConnectedButtonGroup(
                options = msgModes,
                selected = prefs.messageNoticeMode,
                onSelect = { mode -> store.updateAlertPreferences { it.copy(messageNoticeMode = mode) } },
            )
            Text(
                text = stringResource(Res.string.alert_sound_cue),
                color = colors.textMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            ExpressiveConnectedButtonGroup(
                options = msgModes,
                selected = prefs.messageSoundMode,
                onSelect = { mode -> store.updateAlertPreferences { it.copy(messageSoundMode = mode) } },
            )
        }

        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            AlertRuleRow(
                title = stringResource(Res.string.alert_rule_reply),
                noticeEnabled = prefs.replyNotice,
                soundEnabled = prefs.replySound,
                onToggleNotice = { store.updateAlertPreferences { it.copy(replyNotice = !it.replyNotice) } },
                onToggleSound = { store.updateAlertPreferences { it.copy(replySound = !it.replySound) } },
                onPreview = { store.previewAlertSound(SoundCue.REPLY) },
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            AlertRuleRow(
                title = stringResource(Res.string.alert_rule_mention),
                noticeEnabled = prefs.mentionNotice,
                soundEnabled = prefs.mentionSound,
                onToggleNotice = { store.updateAlertPreferences { it.copy(mentionNotice = !it.mentionNotice) } },
                onToggleSound = { store.updateAlertPreferences { it.copy(mentionSound = !it.mentionSound) } },
                onPreview = { store.previewAlertSound(SoundCue.MENTION) },
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
            AlertRuleRow(
                title = stringResource(Res.string.alert_rule_everyone),
                noticeEnabled = prefs.everyoneNotice,
                soundEnabled = prefs.everyoneSound,
                onToggleNotice = { store.updateAlertPreferences { it.copy(everyoneNotice = !it.everyoneNotice) } },
                onToggleSound = { store.updateAlertPreferences { it.copy(everyoneSound = !it.everyoneSound) } },
                onPreview = { store.previewAlertSound(SoundCue.EVERYONE) },
            )
        }
    }

    // 3. Member Presence & Watchlist
    ExpressiveSettingsGroup(title = stringResource(Res.string.alert_presence_section)) {
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            Text(
                text = stringResource(Res.string.alert_presence_scope),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            ExpressiveConnectedButtonGroup(
                options = listOf(
                    PresenceWatchScope.OFF to stringResource(Res.string.alert_presence_scope_off),
                    PresenceWatchScope.FOLLOWED to stringResource(Res.string.alert_presence_scope_followed),
                    PresenceWatchScope.ALL to stringResource(Res.string.alert_presence_scope_all),
                ),
                selected = prefs.presenceScope,
                onSelect = { scope -> store.updateAlertPreferences { it.copy(presenceScope = scope) } },
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            AlertRuleRow(
                title = stringResource(Res.string.alert_presence_online_title),
                subtitle = stringResource(Res.string.alert_presence_online_desc),
                noticeEnabled = prefs.onlineNotice,
                soundEnabled = prefs.onlineSound,
                onToggleNotice = { store.updateAlertPreferences { it.copy(onlineNotice = !it.onlineNotice) } },
                onToggleSound = { store.updateAlertPreferences { it.copy(onlineSound = !it.onlineSound) } },
                onPreview = { store.previewAlertSound(SoundCue.PRESENCE_ONLINE) },
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            AlertRuleRow(
                title = stringResource(Res.string.alert_presence_offline_title),
                subtitle = stringResource(Res.string.alert_presence_offline_desc),
                noticeEnabled = prefs.offlineNotice,
                soundEnabled = prefs.offlineSound,
                onToggleNotice = { store.updateAlertPreferences { it.copy(offlineNotice = !it.offlineNotice) } },
                onToggleSound = { store.updateAlertPreferences { it.copy(offlineSound = !it.offlineSound) } },
                onPreview = { store.previewAlertSound(SoundCue.PRESENCE_OFFLINE) },
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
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
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.elevatedBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.displayName,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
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
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }

    // 4. Default Level & Overridden Channels Management
    ExpressiveSettingsGroup(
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
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            Text(
                text = stringResource(Res.string.alert_default_level_section),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            ExpressiveConnectedButtonGroup(
                options = listOf(
                    AlertLevel.ALL to stringResource(Res.string.alert_level_all),
                    AlertLevel.MENTIONS_ONLY to stringResource(Res.string.alert_level_mentions),
                    AlertLevel.MUTED to stringResource(Res.string.alert_level_muted),
                ),
                selected = prefs.defaultLevel,
                onSelect = { level -> store.updateAlertPreferences { it.copy(defaultLevel = level) } },
            )
        }
        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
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
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.elevatedBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = channelLabel,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = levelLabel,
                            color = if (level == AlertLevel.MUTED) colors.danger else colors.accent,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        ExpressiveCircleIconButton(
                            icon = TwilightIcons.Close,
                            contentDescription = stringResource(Res.string.action_close),
                            onClick = { store.setRoomAlertLevel(channelKey, null) },
                            containerColor = colors.sidebarBg,
                            contentColor = colors.textMuted,
                            size = 28.dp,
                        )
                    }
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

    val pct = if (voice.outputMuted) 0 else (voice.outputVolume * 100f).roundToInt()
    ExpressiveSettingsGroup(
        title = stringResource(Res.string.voice_master_volume, pct),
        trailing = {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (voice.outputMuted) colors.danger.copy(alpha = 0.16f) else colors.sidebarBg)
                    .handCursor()
                    .clickable(onClick = store::toggleVoiceOutputMute)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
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
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    ) {
        ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
            SettingsVolumeSlider(
                value = if (voice.outputMuted) 0f else voice.outputVolume,
                valueRange = 0f..2f,
                onValueChange = store::setVoiceOutputVolume,
            )
        }
    }

    if (voice.inputDevices.isNotEmpty() || voice.outputDevices.isNotEmpty()) {
        val inputCount = 1 + voice.inputDevices.size
        ExpressiveSettingsGroup(
            title = stringResource(Res.string.voice_input_device_section),
            trailing = {
                TextButton(onClick = store::refreshVoiceDevices) {
                    Text(stringResource(Res.string.voice_refresh_devices))
                }
            },
        ) {
            ExpressiveRadioItem(
                title = stringResource(Res.string.voice_system_default_device),
                selected = voice.selectedInputDeviceId == null,
                position = expressivePositionFor(0, inputCount),
                onClick = { store.selectVoiceInputDevice(null) },
            )
            voice.inputDevices.forEachIndexed { idx, dev ->
                ExpressiveRadioItem(
                    title = dev.label,
                    selected = voice.selectedInputDeviceId == dev.id,
                    position = expressivePositionFor(idx + 1, inputCount),
                    onClick = { store.selectVoiceInputDevice(dev.id) },
                )
            }
        }

        if (voice.outputDevices.isNotEmpty()) {
            val outputCount = 1 + voice.outputDevices.size
            ExpressiveSettingsGroup(title = stringResource(Res.string.voice_output_device_section)) {
                ExpressiveRadioItem(
                    title = stringResource(Res.string.voice_system_default_device),
                    selected = voice.selectedOutputDeviceId == null,
                    position = expressivePositionFor(0, outputCount),
                    onClick = { store.selectVoiceOutputDevice(null) },
                )
                voice.outputDevices.forEachIndexed { idx, dev ->
                    ExpressiveRadioItem(
                        title = dev.label,
                        selected = voice.selectedOutputDeviceId == dev.id,
                        position = expressivePositionFor(idx + 1, outputCount),
                        onClick = { store.selectVoiceOutputDevice(dev.id) },
                    )
                }
            }
        }
    } else {
        ExpressiveSettingsGroup(title = stringResource(Res.string.voice_input_device_section)) {
            ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
                Text(
                    text = stringResource(Res.string.settings_voice_no_devices),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    if (remoteMembers.isNotEmpty()) {
        ExpressiveSettingsGroup(title = stringResource(Res.string.voice_member_volumes_section)) {
            remoteMembers.forEachIndexed { idx, member ->
                val vol = voice.memberVolumes[member.memberId] ?: 1f
                ExpressiveSettingsItem(position = expressivePositionFor(idx, remoteMembers.size)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = member.user.displayName.ifBlank { member.memberId },
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${(vol * 100f).roundToInt()}%",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelLarge,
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

    ExpressiveSettingsGroup(title = stringResource(Res.string.storage_local_cache_section)) {
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.storage_db_file_label),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = state.activeSlot.dbFileName,
                    color = colors.textPrimary,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        ExpressiveSettingsItem(position = ExpressivePosition.MIDDLE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.storage_cached_messages_label),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = state.cachedMessageCount.toString(),
                    color = colors.accent,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = store::clearCurrentChannelCache,
                    shape = CircleShape,
                ) {
                    Text(stringResource(Res.string.storage_clear_channel_cache))
                }
                OutlinedButton(
                    onClick = {
                        val loader = SingletonImageLoader.get(platformContext)
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                        imageCacheCleared = true
                    },
                    shape = CircleShape,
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
                    shape = CircleShape,
                ) {
                    Text(stringResource(Res.string.storage_clear_all_cache))
                }
            }
        }
    }

    ExpressiveSettingsGroup(title = stringResource(Res.string.about_section_title)) {
        ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
            Text(
                text = "Twilight Light · ${platformInfo.displayName}",
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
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
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.accent else expressiveControlColor(colors))
            .handCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (selected) {
            Icon(
                imageVector = TwilightIcons.Check,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = label,
            color = if (selected) colors.onAccent else colors.textPrimary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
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
