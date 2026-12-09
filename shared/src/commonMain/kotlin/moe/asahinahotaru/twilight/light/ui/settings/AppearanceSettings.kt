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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.storage.repository.AppLanguage
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.MemberListStyle
import moe.asahinahotaru.twilight.light.ui.theme.MessageDensity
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
import twilight_light.shared.generated.resources.density_compact
import twilight_light.shared.generated.resources.density_cozy
import twilight_light.shared.generated.resources.language_english
import twilight_light.shared.generated.resources.language_system
import twilight_light.shared.generated.resources.language_zh_cn
import twilight_light.shared.generated.resources.member_list_style_cards
import twilight_light.shared.generated.resources.member_list_style_classic
import twilight_light.shared.generated.resources.palette_style_expressive
import twilight_light.shared.generated.resources.palette_style_monochrome
import twilight_light.shared.generated.resources.palette_style_neutral
import twilight_light.shared.generated.resources.palette_style_tonal
import twilight_light.shared.generated.resources.palette_style_vibrant
import twilight_light.shared.generated.resources.settings_density_section
import twilight_light.shared.generated.resources.settings_font_scale_title
import twilight_light.shared.generated.resources.settings_language_section
import twilight_light.shared.generated.resources.settings_member_list_style_title
import twilight_light.shared.generated.resources.settings_reduce_motion_desc
import twilight_light.shared.generated.resources.settings_reduce_motion_title
import twilight_light.shared.generated.resources.settings_save_apply
import twilight_light.shared.generated.resources.settings_ui_scale_section
import twilight_light.shared.generated.resources.theme_amoled_desc
import twilight_light.shared.generated.resources.theme_amoled_title
import twilight_light.shared.generated.resources.theme_ash
import twilight_light.shared.generated.resources.theme_custom_seed
import twilight_light.shared.generated.resources.theme_custom_seed_hex_label
import twilight_light.shared.generated.resources.theme_custom_seed_title
import twilight_light.shared.generated.resources.theme_mode_dark
import twilight_light.shared.generated.resources.theme_mode_light
import twilight_light.shared.generated.resources.theme_mode_section_title
import twilight_light.shared.generated.resources.theme_mode_system
import twilight_light.shared.generated.resources.theme_monet_dynamic
import twilight_light.shared.generated.resources.theme_nightcord_indigo
import twilight_light.shared.generated.resources.theme_nightcord_plum
import twilight_light.shared.generated.resources.theme_onyx
import twilight_light.shared.generated.resources.theme_palette_section_title
import twilight_light.shared.generated.resources.theme_palette_style_title
import twilight_light.shared.generated.resources.theme_twilight
import twilight_light.shared.generated.resources.ui_scale_auto
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceSettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = resolveDarkTheme(state.themeMode, systemDark)

    // 1. Color Mode, Palettes, Custom Seed, Palette Style & AMOLED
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
                            .width(134.dp)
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
        ExpressiveSliderItem(
            title = stringResource(Res.string.settings_font_scale_title, (state.fontScale * 100f).roundToInt()),
            valueLabel = "${(state.fontScale * 100f).roundToInt()}%",
            value = state.fontScale,
            valueRange = 0.85f..1.40f,
            onValueChange = { store.setFontScale((it * 20f).roundToInt() / 20f) },
            position = ExpressivePosition.MIDDLE,
        )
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
