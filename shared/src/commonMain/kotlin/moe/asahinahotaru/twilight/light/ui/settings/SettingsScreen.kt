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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertLevel
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import moe.asahinahotaru.twilight.light.ui.theme.previewTokensFor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.density_compact
import twilight_light.shared.generated.resources.density_cozy
import twilight_light.shared.generated.resources.language_english
import twilight_light.shared.generated.resources.language_system
import twilight_light.shared.generated.resources.language_zh_cn
import twilight_light.shared.generated.resources.nav_settings
import twilight_light.shared.generated.resources.server_auth_issuer_label
import twilight_light.shared.generated.resources.server_delete
import twilight_light.shared.generated.resources.server_oauth_client_id_label
import twilight_light.shared.generated.resources.settings_density_section
import twilight_light.shared.generated.resources.settings_esc_hint
import twilight_light.shared.generated.resources.settings_guest_nickname
import twilight_light.shared.generated.resources.settings_language_section
import twilight_light.shared.generated.resources.settings_oauth_section
import twilight_light.shared.generated.resources.settings_save_apply
import twilight_light.shared.generated.resources.settings_save_oauth
import twilight_light.shared.generated.resources.settings_tab_account_server
import twilight_light.shared.generated.resources.settings_tab_appearance
import twilight_light.shared.generated.resources.settings_tab_language_scale
import twilight_light.shared.generated.resources.settings_tab_notifications
import twilight_light.shared.generated.resources.settings_tab_voice_audio
import twilight_light.shared.generated.resources.alert_default_level_section
import twilight_light.shared.generated.resources.alert_dnd_1h
import twilight_light.shared.generated.resources.alert_dnd_8h
import twilight_light.shared.generated.resources.alert_dnd_active
import twilight_light.shared.generated.resources.alert_dnd_off
import twilight_light.shared.generated.resources.alert_dnd_section
import twilight_light.shared.generated.resources.alert_level_all
import twilight_light.shared.generated.resources.alert_level_default
import twilight_light.shared.generated.resources.alert_level_mentions
import twilight_light.shared.generated.resources.alert_level_muted
import twilight_light.shared.generated.resources.alert_room_override_section
import twilight_light.shared.generated.resources.alert_sound_enabled
import twilight_light.shared.generated.resources.alert_sound_volume
import twilight_light.shared.generated.resources.alert_test_sound
import twilight_light.shared.generated.resources.alert_voice_cues_enabled
import twilight_light.shared.generated.resources.settings_ui_scale_section
import twilight_light.shared.generated.resources.settings_voice_no_devices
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

/**
 * Discord-style full-screen dual-pane Settings overlay (Esc to return to chat).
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
                        modifier = Modifier.width(236.dp).fillMaxHeight(),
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
                                icon = TwilightIcons.Palette,
                                label = stringResource(Res.string.settings_tab_appearance),
                                selected = state.settingsTab == SettingsTab.APPEARANCE,
                                onClick = { store.selectSettingsTab(SettingsTab.APPEARANCE) },
                            )
                            SettingsNavEntry(
                                icon = TwilightIcons.Translate,
                                label = stringResource(Res.string.settings_tab_language_scale),
                                selected = state.settingsTab == SettingsTab.LANGUAGE_SCALE,
                                onClick = { store.selectSettingsTab(SettingsTab.LANGUAGE_SCALE) },
                            )
                            SettingsNavEntry(
                                icon = TwilightIcons.People,
                                label = stringResource(Res.string.settings_tab_account_server),
                                selected = state.settingsTab == SettingsTab.ACCOUNT_SERVER,
                                onClick = { store.selectSettingsTab(SettingsTab.ACCOUNT_SERVER) },
                            )
                            SettingsNavEntry(
                                icon = TwilightIcons.VolumeUp,
                                label = stringResource(Res.string.settings_tab_voice_audio),
                                selected = state.settingsTab == SettingsTab.VOICE_AUDIO,
                                onClick = { store.selectSettingsTab(SettingsTab.VOICE_AUDIO) },
                            )
                            SettingsNavEntry(
                                icon = TwilightIcons.Notifications,
                                label = stringResource(Res.string.settings_tab_notifications),
                                selected = state.settingsTab == SettingsTab.NOTIFICATIONS,
                                onClick = { store.selectSettingsTab(SettingsTab.NOTIFICATIONS) },
                            )

                            Spacer(modifier = Modifier.weight(1f))
                            HorizontalDivider(color = colors.divider)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${platformInfo.displayName}\n${state.activeSlot.dbFileName}",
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
                                    .widthIn(max = 700.dp)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 28.dp, vertical = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                SettingsTabContent(state = state, store = store, platformInfo = platformInfo)
                            }

                            // Top-right Discord-style circular ESC close button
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
                                SettingsTab.APPEARANCE -> stringResource(Res.string.settings_tab_appearance)
                                SettingsTab.LANGUAGE_SCALE -> stringResource(Res.string.settings_tab_language_scale)
                                SettingsTab.ACCOUNT_SERVER -> stringResource(Res.string.settings_tab_account_server)
                                SettingsTab.VOICE_AUDIO -> stringResource(Res.string.settings_tab_voice_audio)
                                SettingsTab.NOTIFICATIONS -> stringResource(Res.string.settings_tab_notifications)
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
                        verticalArrangement = Arrangement.spacedBy(18.dp),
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
    val colors = LocalTwilightColors.current

    when (state.settingsTab) {
        SettingsTab.APPEARANCE -> {
            Text(
                text = stringResource(Res.string.settings_tab_appearance),
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            // 6 Theme Preset visual preview cards
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(Res.string.theme_section_title),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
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
                                .width(142.dp)
                                .handCursor()
                                .clickable { store.setThemePreset(preset) },
                            shape = RoundedCornerShape(12.dp),
                            color = colors.sidebarBg,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) colors.accent else colors.divider,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                // Mini surface ladder swatch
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

            HorizontalDivider(color = colors.divider)

            // Message density toggle (Cozy / Compact)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.settings_density_section),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val densities = listOf(
                        MessageDensity.COZY to stringResource(Res.string.density_cozy),
                        MessageDensity.COMPACT to stringResource(Res.string.density_compact),
                    )
                    for ((densityOption, label) in densities) {
                        val selected = state.messageDensity == densityOption
                        Surface(
                            modifier = Modifier
                                .width(142.dp)
                                .handCursor()
                                .clickable { store.setMessageDensity(densityOption) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) colors.selectedBg else colors.sidebarBg,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) colors.accent else colors.divider,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) colors.textPrimary else colors.textSecondary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = TwilightIcons.Check,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        SettingsTab.LANGUAGE_SCALE -> {
            Text(
                text = stringResource(Res.string.settings_tab_language_scale),
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.settings_language_section),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.appLanguage == AppLanguage.SYSTEM,
                        onClick = { store.setAppLanguage(AppLanguage.SYSTEM) },
                        label = { Text(stringResource(Res.string.language_system)) },
                    )
                    FilterChip(
                        selected = state.appLanguage == AppLanguage.ENGLISH,
                        onClick = { store.setAppLanguage(AppLanguage.ENGLISH) },
                        label = { Text(stringResource(Res.string.language_english)) },
                    )
                    FilterChip(
                        selected = state.appLanguage == AppLanguage.ZH_CN,
                        onClick = { store.setAppLanguage(AppLanguage.ZH_CN) },
                        label = { Text(stringResource(Res.string.language_zh_cn)) },
                    )
                }
            }

            HorizontalDivider(color = colors.divider)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.settings_ui_scale_section),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                val presets: List<Pair<Float?, String>> = listOf(
                    null to stringResource(Res.string.ui_scale_auto),
                    1.0f to "1.0x",
                    1.25f to "1.25x",
                    1.5f to "1.5x",
                    1.75f to "1.75x",
                    2.0f to "2.0x",
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for ((scaleVal, label) in presets) {
                        val isSelected = if (scaleVal == null) {
                            state.uiScaleOverride == null
                        } else {
                            state.uiScaleOverride != null && abs(state.uiScaleOverride - scaleVal) < 0.02f
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { store.setUiScaleOverride(scaleVal) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        SettingsTab.ACCOUNT_SERVER -> {
            Text(
                text = stringResource(Res.string.settings_tab_account_server),
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            var nick by remember(state.guestNickname) { mutableStateOf(state.guestNickname) }
            var issuer by remember(state.activeServer.id) { mutableStateOf(state.activeServer.authIssuer.orEmpty()) }
            var clientId by remember(state.activeServer.id) { mutableStateOf(state.activeServer.oauthClientId.orEmpty()) }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nick,
                    onValueChange = { nick = it },
                    label = { Text(stringResource(Res.string.settings_guest_nickname)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { store.updateGuestNickname(nick) }) {
                        Text(stringResource(Res.string.settings_save_apply))
                    }
                }
            }

            HorizontalDivider(color = colors.divider)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${stringResource(Res.string.settings_oauth_section)} · ${state.activeServer.name}",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = issuer,
                    onValueChange = { issuer = it },
                    label = { Text(stringResource(Res.string.server_auth_issuer_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text(stringResource(Res.string.server_oauth_client_id_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!state.activeServer.isOfficial) {
                        OutlinedButton(onClick = { store.deleteServer(state.activeServer.id) }) {
                            Text(stringResource(Res.string.server_delete), color = colors.danger)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    Button(
                        onClick = {
                            store.updateServerOAuthConfig(
                                state.activeServer.id,
                                issuer.trim().ifEmpty { null },
                                clientId.trim().ifEmpty { null },
                            )
                        },
                    ) {
                        Text(stringResource(Res.string.settings_save_oauth))
                    }
                }
            }

            HorizontalDivider(color = colors.divider)

            Text(
                text = "Server: ${state.activeServer.chatBaseUrl}\nRuntime: ${platformInfo.displayName}",
                color = colors.textMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        SettingsTab.VOICE_AUDIO -> {
            val voice = state.voice
            val remoteMembers = voice.members.filter { it.memberId != voice.selfMemberId }

            Text(
                text = stringResource(Res.string.settings_tab_voice_audio),
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            // Master Output Volume
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.sidebarBg,
                border = BorderStroke(1.dp, colors.divider),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val pct = if (voice.outputMuted) 0 else (voice.outputVolume * 100f).roundToInt()
                        Text(
                            text = stringResource(Res.string.voice_master_volume, pct),
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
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
                                    text = if (voice.outputMuted) {
                                        stringResource(Res.string.voice_output_muted)
                                    } else {
                                        stringResource(Res.string.voice_output_on)
                                    },
                                    color = if (voice.outputMuted) colors.danger else colors.textPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                    SettingsVolumeSlider(
                        value = if (voice.outputMuted) 0f else voice.outputVolume,
                        valueRange = 0f..2f,
                        onValueChange = store::setVoiceOutputVolume,
                    )
                }
            }

            // Input & Output devices
            if (voice.inputDevices.isNotEmpty() || voice.outputDevices.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(Res.string.voice_input_device_section),
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TextButton(onClick = store::refreshVoiceDevices) {
                            Text(stringResource(Res.string.voice_refresh_devices))
                        }
                    }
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(Res.string.voice_output_device_section),
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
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
                Text(
                    text = stringResource(Res.string.settings_voice_no_devices),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            // Remote participant individual volumes
            if (remoteMembers.isNotEmpty()) {
                HorizontalDivider(color = colors.divider)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(Res.string.voice_member_volumes_section),
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    for (member in remoteMembers) {
                        val vol = voice.memberVolumes[member.memberId] ?: 1f
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.sidebarBg,
                            border = BorderStroke(1.dp, colors.divider),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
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
        }

        SettingsTab.NOTIFICATIONS -> {
            val prefs = state.alertPreferences
            val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
            val dndActive = prefs.isDndActive(now)
            val currentChannelKey = when (state.workspaceSection) {
                WorkspaceSection.PUBLIC_ROOMS -> "pub:${state.activeRoomId}"
                WorkspaceSection.MANAGED_ROOMS -> "mgd:${state.activeManagedRoomId}"
                WorkspaceSection.DIRECT_MESSAGES -> "dm:${state.activeDmId}"
            }

            Text(
                text = stringResource(Res.string.settings_tab_notifications),
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            // Sound Effects Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.sidebarBg,
                border = BorderStroke(1.dp, colors.divider),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = prefs.soundEnabled,
                            onClick = { store.updateAlertPreferences { it.copy(soundEnabled = !it.soundEnabled) } },
                            label = { Text(stringResource(Res.string.alert_sound_enabled)) },
                        )
                        FilterChip(
                            selected = prefs.voiceSoundsEnabled,
                            onClick = {
                                store.updateAlertPreferences { it.copy(voiceSoundsEnabled = !it.voiceSoundsEnabled) }
                            },
                            label = { Text(stringResource(Res.string.alert_voice_cues_enabled)) },
                        )
                        OutlinedButton(onClick = store::testAlertSound) {
                            Text(stringResource(Res.string.alert_test_sound))
                        }
                    }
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
            }

            // Do Not Disturb
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (dndActive) {
                        "${stringResource(Res.string.alert_dnd_section)} · ${stringResource(Res.string.alert_dnd_active)}"
                    } else {
                        stringResource(Res.string.alert_dnd_section)
                    },
                    color = if (dndActive) colors.danger else colors.textSecondary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !dndActive,
                        onClick = { store.setDndDuration(0L) },
                        label = { Text(stringResource(Res.string.alert_dnd_off)) },
                    )
                    FilterChip(
                        selected = false,
                        onClick = { store.setDndDuration(3_600_000L) },
                        label = { Text(stringResource(Res.string.alert_dnd_1h)) },
                    )
                    FilterChip(
                        selected = false,
                        onClick = { store.setDndDuration(28_800_000L) },
                        label = { Text(stringResource(Res.string.alert_dnd_8h)) },
                    )
                }
            }

            HorizontalDivider(color = colors.divider)

            // Default alert level
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.alert_default_level_section),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        AlertLevel.ALL to stringResource(Res.string.alert_level_all),
                        AlertLevel.MENTIONS_ONLY to stringResource(Res.string.alert_level_mentions),
                        AlertLevel.MUTED to stringResource(Res.string.alert_level_muted),
                    ).forEach { (level, label) ->
                        FilterChip(
                            selected = prefs.defaultLevel == level,
                            onClick = { store.updateAlertPreferences { it.copy(defaultLevel = level) } },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // Per-channel override for currently active channel
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.alert_room_override_section),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                val overrideLevel = prefs.roomOverrides[currentChannelKey]
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = overrideLevel == null,
                        onClick = { store.setRoomAlertLevel(currentChannelKey, null) },
                        label = { Text(stringResource(Res.string.alert_level_default)) },
                    )
                    listOf(
                        AlertLevel.ALL to stringResource(Res.string.alert_level_all),
                        AlertLevel.MENTIONS_ONLY to stringResource(Res.string.alert_level_mentions),
                        AlertLevel.MUTED to stringResource(Res.string.alert_level_muted),
                    ).forEach { (level, label) ->
                        FilterChip(
                            selected = overrideLevel == level,
                            onClick = { store.setRoomAlertLevel(currentChannelKey, level) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }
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
                    else -> colors.sidebarBg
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
