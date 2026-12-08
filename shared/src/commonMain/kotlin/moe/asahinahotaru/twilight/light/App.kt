/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import moe.asahinahotaru.twilight.light.core.platform.getPlatformInfo
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import moe.asahinahotaru.twilight.light.ui.theme.TwilightTheme
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.app_name
import twilight_light.shared.generated.resources.app_tagline
import twilight_light.shared.generated.resources.isolation_label
import twilight_light.shared.generated.resources.isolation_value
import twilight_light.shared.generated.resources.nav_direct_messages
import twilight_light.shared.generated.resources.nav_official_rooms
import twilight_light.shared.generated.resources.platform_label
import twilight_light.shared.generated.resources.server_label
import twilight_light.shared.generated.resources.status_foundation_ready
import twilight_light.shared.generated.resources.status_guest_mode
import twilight_light.shared.generated.resources.theme_discord_dark
import twilight_light.shared.generated.resources.theme_light
import twilight_light.shared.generated.resources.theme_monet_dynamic
import twilight_light.shared.generated.resources.theme_section_title
import twilight_light.shared.generated.resources.theme_twilight_dark

@OptIn(ExperimentalLayoutApi::class)
@Composable
@Preview
fun App() {
    var activeTheme by remember { mutableStateOf(ThemePreset.TWILIGHT_DARK) }
    val platformInfo = remember { getPlatformInfo() }
    val officialServer = OfficialServerPresets.NIGHTCORD

    TwilightTheme(preset = activeTheme) {
        val colors = LocalTwilightColors.current
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.railBg)
                .safeDrawingPadding(),
        ) {
            // Level 0: Discord-inspired 72dp Server Rail
            Column(
                modifier = Modifier
                    .width(72.dp)
                    .fillMaxHeight()
                    .background(colors.railBg)
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "TL",
                        color = colors.onAccent,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.width(32.dp),
                    color = colors.divider,
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.elevatedBg)
                        .border(2.dp, colors.accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "N",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Level 2: Main Workspace Pane
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(colors.chatBg)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(Res.string.app_name),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(Res.string.app_tagline),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.elevatedBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.status_foundation_ready),
                            color = colors.accent,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        InfoRow(
                            label = stringResource(Res.string.server_label),
                            value = "${officialServer.name} (${officialServer.chatBaseUrl})",
                        )
                        InfoRow(
                            label = stringResource(Res.string.platform_label),
                            value = "${platformInfo.displayName} · ${stringResource(Res.string.status_guest_mode)}",
                        )
                        InfoRow(
                            label = stringResource(Res.string.isolation_label),
                            value = stringResource(Res.string.isolation_value),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(Res.string.theme_section_title),
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeChip(
                            label = stringResource(Res.string.theme_twilight_dark),
                            selected = activeTheme == ThemePreset.TWILIGHT_DARK,
                            onClick = { activeTheme = ThemePreset.TWILIGHT_DARK },
                        )
                        ThemeChip(
                            label = stringResource(Res.string.theme_discord_dark),
                            selected = activeTheme == ThemePreset.DISCORD_DARK,
                            onClick = { activeTheme = ThemePreset.DISCORD_DARK },
                        )
                        ThemeChip(
                            label = stringResource(Res.string.theme_light),
                            selected = activeTheme == ThemePreset.LIGHT,
                            onClick = { activeTheme = ThemePreset.LIGHT },
                        )
                        ThemeChip(
                            label = stringResource(Res.string.theme_monet_dynamic),
                            selected = activeTheme == ThemePreset.MONET_DYNAMIC,
                            onClick = { activeTheme = ThemePreset.MONET_DYNAMIC },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PreviewBadge(stringResource(Res.string.nav_official_rooms))
                    PreviewBadge(stringResource(Res.string.nav_direct_messages))
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = LocalTwilightColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            color = colors.textMuted,
            style = MaterialTheme.typography.labelSmall,
        )
        Text(
            text = value,
            color = colors.textPrimary,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ThemeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
    )
}

@Composable
private fun PreviewBadge(text: String) {
    val colors = LocalTwilightColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.sidebarBg)
            .clickable {}
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            color = colors.textSecondary,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
