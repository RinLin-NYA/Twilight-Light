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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.settings_audio_processing_section
import twilight_light.shared.generated.resources.settings_embedded_audio_volume
import twilight_light.shared.generated.resources.settings_voice_aec
import twilight_light.shared.generated.resources.settings_voice_agc
import twilight_light.shared.generated.resources.settings_voice_devices_section
import twilight_light.shared.generated.resources.settings_voice_no_devices
import twilight_light.shared.generated.resources.settings_voice_ns
import twilight_light.shared.generated.resources.voice_input_device_section
import twilight_light.shared.generated.resources.voice_master_volume
import twilight_light.shared.generated.resources.voice_member_volumes_section
import twilight_light.shared.generated.resources.voice_output_device_section
import twilight_light.shared.generated.resources.voice_output_muted
import twilight_light.shared.generated.resources.voice_output_on
import twilight_light.shared.generated.resources.voice_refresh_devices
import twilight_light.shared.generated.resources.voice_system_default_device
import kotlin.math.roundToInt

@Composable
internal fun VoiceAudioSettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current
    val voice = state.voice
    val audioPrefs = state.voiceAudioPreferences
    val remoteMembers = voice.members.filter { it.memberId != voice.selfMemberId }

    val pct = if (voice.outputMuted) 0 else (voice.outputVolume * 100f).roundToInt()
    ExpressiveSettingsGroup(
        title = stringResource(Res.string.voice_master_volume, pct),
        trailing = {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (voice.outputMuted) colors.danger.copy(alpha = 0.16f) else expressiveCardColor(colors))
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

    // Audio Input & Output Device Dropdowns
    val defaultDeviceLabel = stringResource(Res.string.voice_system_default_device)
    if (voice.inputDevices.isNotEmpty() || voice.outputDevices.isNotEmpty()) {
        val inputOptions: List<Pair<String?, String>> = buildList {
            add(null to defaultDeviceLabel)
            voice.inputDevices.forEach { dev -> add(dev.id to dev.label) }
        }
        val outputOptions: List<Pair<String?, String>> = buildList {
            add(null to defaultDeviceLabel)
            voice.outputDevices.forEach { dev -> add(dev.id to dev.label) }
        }
        val hasOutput = voice.outputDevices.isNotEmpty()
        ExpressiveSettingsGroup(
            title = stringResource(Res.string.settings_voice_devices_section),
            trailing = {
                TextButton(onClick = store::refreshVoiceDevices) {
                    Text(stringResource(Res.string.voice_refresh_devices))
                }
            },
        ) {
            ExpressiveDropdownItem(
                title = stringResource(Res.string.voice_input_device_section),
                options = inputOptions,
                selected = voice.selectedInputDeviceId,
                onSelect = store::selectVoiceInputDevice,
                position = if (hasOutput) ExpressivePosition.TOP else ExpressivePosition.SINGLE,
            )
            if (hasOutput) {
                ExpressiveDropdownItem(
                    title = stringResource(Res.string.voice_output_device_section),
                    options = outputOptions,
                    selected = voice.selectedOutputDeviceId,
                    onSelect = store::selectVoiceOutputDevice,
                    position = ExpressivePosition.BOTTOM,
                )
            }
        }
    } else {
        ExpressiveSettingsGroup(title = stringResource(Res.string.settings_voice_devices_section)) {
            ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
                Text(
                    text = stringResource(Res.string.settings_voice_no_devices),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    // Audio Processing & Embedded Media Playback
    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_audio_processing_section)) {
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_voice_aec),
            checked = audioPrefs.echoCancellation,
            onCheckedChange = { enabled ->
                store.updateVoiceAudioPreferences { it.copy(echoCancellation = enabled) }
            },
            position = ExpressivePosition.TOP,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_voice_ns),
            checked = audioPrefs.noiseSuppression,
            onCheckedChange = { enabled ->
                store.updateVoiceAudioPreferences { it.copy(noiseSuppression = enabled) }
            },
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_voice_agc),
            checked = audioPrefs.autoGainControl,
            onCheckedChange = { enabled ->
                store.updateVoiceAudioPreferences { it.copy(autoGainControl = enabled) }
            },
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveSliderItem(
            title = stringResource(
                Res.string.settings_embedded_audio_volume,
                (audioPrefs.embeddedAudioVolume * 100f).roundToInt(),
            ),
            valueLabel = "${(audioPrefs.embeddedAudioVolume * 100f).roundToInt()}%",
            value = audioPrefs.embeddedAudioVolume,
            valueRange = 0f..1f,
            onValueChange = { v ->
                store.updateVoiceAudioPreferences { it.copy(embeddedAudioVolume = v.coerceIn(0f, 1f)) }
            },
            position = ExpressivePosition.BOTTOM,
        )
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
