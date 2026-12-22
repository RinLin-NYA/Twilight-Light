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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.settings_audio_processing_section
import twilight_light.shared.generated.resources.settings_embedded_audio_volume_label
import twilight_light.shared.generated.resources.settings_voice_aec
import twilight_light.shared.generated.resources.settings_voice_agc
import twilight_light.shared.generated.resources.settings_voice_devices_section
import twilight_light.shared.generated.resources.settings_voice_no_devices
import twilight_light.shared.generated.resources.settings_voice_ns
import twilight_light.shared.generated.resources.voice_audio_output_active
import twilight_light.shared.generated.resources.voice_audio_output_deafened
import twilight_light.shared.generated.resources.voice_input_device_section
import twilight_light.shared.generated.resources.voice_master_volume_label
import twilight_light.shared.generated.resources.voice_member_volumes_section
import twilight_light.shared.generated.resources.voice_output_device_section
import twilight_light.shared.generated.resources.voice_refresh_devices
import twilight_light.shared.generated.resources.voice_system_default_device
import twilight_light.shared.generated.resources.voice_volume_default_marker
import kotlin.math.roundToInt

@Composable
internal fun VoiceAudioSettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colorScheme = MaterialTheme.colorScheme
    val voice = state.voice
    val audioPrefs = state.voiceAudioPreferences
    val remoteMembers = voice.members.filter { it.memberId != voice.selfMemberId }

    val pct = if (voice.outputMuted) 0 else (voice.outputVolume * 100f).roundToInt()
    ExpressiveSettingsGroup(
        title = stringResource(Res.string.voice_master_volume_label),
        trailing = {
            TwilightCompactActionChip(
                label = stringResource(
                    if (voice.outputMuted) Res.string.voice_audio_output_deafened else Res.string.voice_audio_output_active,
                ),
                icon = if (voice.outputMuted) TwilightIcons.VolumeOff else TwilightIcons.VolumeUp,
                destructive = voice.outputMuted,
                selected = voice.outputMuted,
                onClick = store::toggleVoiceOutputMute,
            )
        },
    ) {
        ExpressiveSliderItem(
            title = stringResource(Res.string.voice_master_volume_label),
            valueLabel = "$pct%",
            value = if (voice.outputMuted) 0f else voice.outputVolume,
            valueRange = 0f..2f,
            onValueChange = store::setVoiceOutputVolume,
            position = ExpressivePosition.SINGLE,
            scaleLabels = Triple(
                "0%",
                stringResource(Res.string.voice_volume_default_marker),
                "200%",
            ),
        )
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
                TextButton(
                    onClick = store::refreshVoiceDevices,
                    modifier = Modifier.handCursor(),
                ) {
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
                    color = colorScheme.onSurfaceVariant,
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
            title = stringResource(Res.string.settings_embedded_audio_volume_label),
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
                ExpressiveSliderItem(
                    title = member.user.displayName.ifBlank { member.memberId },
                    valueLabel = "${(vol * 100f).roundToInt()}%",
                    value = vol,
                    valueRange = 0f..1.5f,
                    onValueChange = { store.setVoiceMemberVolume(member.memberId, it) },
                    position = expressivePositionFor(idx, remoteMembers.size),
                )
            }
        }
    }
}
