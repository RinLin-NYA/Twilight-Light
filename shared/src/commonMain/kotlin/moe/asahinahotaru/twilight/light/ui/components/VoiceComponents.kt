/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceMemberSnapshot
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceUiState
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightBannerTone
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightInlineBanner
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListGroup
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSelectableSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_dismiss
import twilight_light.shared.generated.resources.voice_active_count
import twilight_light.shared.generated.resources.voice_audio_settings
import twilight_light.shared.generated.resources.voice_connected_title
import twilight_light.shared.generated.resources.voice_daily_remaining
import twilight_light.shared.generated.resources.voice_dialog_title
import twilight_light.shared.generated.resources.voice_err_audio_device
import twilight_light.shared.generated.resources.voice_err_chat_unavailable
import twilight_light.shared.generated.resources.voice_err_cleanup_pending
import twilight_light.shared.generated.resources.voice_err_daily_limit
import twilight_light.shared.generated.resources.voice_err_disabled
import twilight_light.shared.generated.resources.voice_err_expired
import twilight_light.shared.generated.resources.voice_err_generic
import twilight_light.shared.generated.resources.voice_err_in_use
import twilight_light.shared.generated.resources.voice_err_login_required
import twilight_light.shared.generated.resources.voice_err_mic_disconnected
import twilight_light.shared.generated.resources.voice_err_mic_permission
import twilight_light.shared.generated.resources.voice_err_monthly_limit
import twilight_light.shared.generated.resources.voice_err_network_recovering
import twilight_light.shared.generated.resources.voice_err_quota_unavailable
import twilight_light.shared.generated.resources.voice_err_rate_limited
import twilight_light.shared.generated.resources.voice_err_receiver_recovery
import twilight_light.shared.generated.resources.voice_err_room_full
import twilight_light.shared.generated.resources.voice_err_unsupported
import twilight_light.shared.generated.resources.voice_input_device_section
import twilight_light.shared.generated.resources.voice_join_button
import twilight_light.shared.generated.resources.voice_joining
import twilight_light.shared.generated.resources.voice_leave_button
import twilight_light.shared.generated.resources.voice_master_volume_label
import twilight_light.shared.generated.resources.voice_member_volumes_section
import twilight_light.shared.generated.resources.voice_mic_busy
import twilight_light.shared.generated.resources.voice_mic_off
import twilight_light.shared.generated.resources.voice_mic_on
import twilight_light.shared.generated.resources.voice_output_device_section
import twilight_light.shared.generated.resources.voice_output_muted
import twilight_light.shared.generated.resources.voice_output_on
import twilight_light.shared.generated.resources.voice_recover_button
import twilight_light.shared.generated.resources.voice_refresh_devices
import twilight_light.shared.generated.resources.voice_system_default_device
import kotlin.math.roundToInt

@Composable
fun VoiceHeaderButton(
    voice: VoiceUiState,
    onJoin: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (!voice.available && !voice.joined && voice.members.isEmpty()) return

    val label = when {
        voice.joined -> stringResource(Res.string.voice_active_count, voice.members.size.coerceAtLeast(1))
        voice.busy -> stringResource(Res.string.voice_joining)
        voice.members.isNotEmpty() -> stringResource(Res.string.voice_active_count, voice.members.size)
        else -> stringResource(Res.string.voice_join_button)
    }

    TwilightCompactActionChip(
        label = label,
        icon = if (voice.joined) TwilightIcons.VolumeUp else TwilightIcons.Headphones,
        selected = voice.joined || voice.members.isNotEmpty(),
        enabled = !voice.busy,
        onClick = {
            if (voice.joined) onOpenSettings() else onJoin()
        },
    )
}

@Composable
fun VoiceChannelStrip(
    voice: VoiceUiState,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleOutputMute: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onRecoverReceiver: () -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val showPreJoinBar = !voice.joined && voice.available && voice.members.isNotEmpty()
    val showNotice = voice.noticeCode != null
    if (!voice.joined && !showPreJoinBar && !showNotice) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colorScheme.surfaceContainerLow,
        contentColor = colorScheme.onSurface,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (voice.joined) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(extended.online),
                        )
                        Text(
                            text = "${stringResource(Res.string.voice_connected_title)} (${voice.members.size}/${voice.capacity})",
                            color = extended.online,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        voice.usage?.daily?.let { daily ->
                            val remaining = (daily.limitMinutes - daily.usedMinutes - daily.reservedMinutes)
                                .coerceAtLeast(0.0)
                                .roundToInt()
                            if (daily.limitMinutes > 0.0) {
                                Text(
                                    text = stringResource(Res.string.voice_daily_remaining, remaining),
                                    color = colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))

                        TwilightCompactActionChip(
                            label = when {
                                voice.micBusy -> stringResource(Res.string.voice_mic_busy)
                                voice.microphone -> stringResource(Res.string.voice_mic_on)
                                else -> stringResource(Res.string.voice_mic_off)
                            },
                            icon = if (voice.microphone) TwilightIcons.Mic else TwilightIcons.MicOff,
                            selected = voice.microphone,
                            enabled = !voice.micBusy,
                            onClick = onToggleMic,
                        )

                        TwilightCompactActionChip(
                            label = if (voice.outputMuted) {
                                stringResource(Res.string.voice_output_muted)
                            } else {
                                stringResource(Res.string.voice_output_on)
                            },
                            icon = if (voice.outputMuted) TwilightIcons.HeadsetOff else TwilightIcons.Headphones,
                            destructive = voice.outputMuted,
                            selected = voice.outputMuted,
                            onClick = onToggleOutputMute,
                        )

                        TwilightCompactActionChip(
                            label = stringResource(Res.string.voice_audio_settings),
                            icon = TwilightIcons.Settings,
                            onClick = onOpenAudioSettings,
                        )

                        if (voice.recoveryNeeded) {
                            TwilightCompactActionChip(
                                label = stringResource(Res.string.voice_recover_button),
                                icon = TwilightIcons.Refresh,
                                emphasized = true,
                                onClick = onRecoverReceiver,
                            )
                        }

                        TwilightCompactActionChip(
                            label = stringResource(Res.string.voice_leave_button),
                            icon = TwilightIcons.CallEnd,
                            destructive = true,
                            onClick = onLeave,
                        )
                    }

                    if (voice.members.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (member in voice.members) {
                                val isSelf = member.memberId == voice.selfMemberId
                                val isSpeaking = member.memberId in voice.speakingMemberIds
                                VoiceParticipantChip(
                                    member = member,
                                    isSelf = isSelf,
                                    isSpeaking = isSpeaking,
                                    onClick = {
                                        if (!isSelf) onOpenAudioSettings()
                                    },
                                )
                            }
                        }
                    }
                }
            } else if (showPreJoinBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${stringResource(Res.string.voice_active_count, voice.members.size)}:",
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        for (member in voice.members) {
                            VoiceParticipantChip(
                                member = member,
                                isSelf = false,
                                isSpeaking = false,
                                onClick = onJoin,
                            )
                        }
                    }
                    TwilightCompactActionChip(
                        label = if (voice.busy) {
                            stringResource(Res.string.voice_joining)
                        } else {
                            stringResource(Res.string.voice_join_button)
                        },
                        icon = TwilightIcons.VolumeUp,
                        emphasized = true,
                        enabled = !voice.busy,
                        onClick = onJoin,
                    )
                }
            }

            voice.noticeCode?.let { code ->
                val isWarning = code == "network_recovering" || code == "cleanup_pending"
                TwilightInlineBanner(
                    message = localizedVoiceNotice(code),
                    icon = if (isWarning) TwilightIcons.Info else TwilightIcons.ErrorOutline,
                    tone = if (isWarning) TwilightBannerTone.WARNING else TwilightBannerTone.ERROR,
                    actions = {
                        TextButton(onClick = onDismissNotice) {
                            Text(stringResource(Res.string.action_dismiss))
                        }
                    },
                )
            }
            HorizontalDivider(color = colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun VoiceParticipantChip(
    member: VoiceMemberSnapshot,
    isSelf: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val borderColor = when {
        isSpeaking -> extended.online
        member.microphone -> colorScheme.primary.copy(alpha = 0.55f)
        else -> colorScheme.outlineVariant
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.handCursor(),
        shape = CircleShape,
        color = if (isSpeaking) extended.online.copy(alpha = 0.16f) else colorScheme.surfaceContainerHigh,
        contentColor = colorScheme.onSurface,
        border = BorderStroke(if (isSpeaking) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 9.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            UserAvatar(
                displayName = member.user.displayName.ifBlank { member.memberId },
                avatarUrl = member.user.avatarUrl,
                size = 22.dp,
                containerColor = if (isSpeaking) extended.online else colorScheme.primary,
                contentColor = colorScheme.onPrimary,
            )
            Text(
                text = member.user.displayName.ifBlank { member.memberId } + if (isSelf) " ·" else "",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSpeaking) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = if (member.microphone) TwilightIcons.Mic else TwilightIcons.MicOff,
                contentDescription = null,
                tint = if (member.microphone) extended.online else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
fun VoiceAudioSettingsDialog(
    voice: VoiceUiState,
    onSetOutputVolume: (Float) -> Unit,
    onToggleOutputMute: () -> Unit,
    onSetMemberVolume: (String, Float) -> Unit,
    onSelectInputDevice: (String?) -> Unit,
    onSelectOutputDevice: (String?) -> Unit,
    onRefreshDevices: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val remoteMembers = voice.members.filter { it.memberId != voice.selfMemberId }

    TwilightAdaptiveModal(
        title = stringResource(Res.string.voice_dialog_title),
        headerIcon = TwilightIcons.Headphones,
        onDismiss = onDismiss,
        maxWidth = 480.dp,
        maxBodyHeight = 460.dp,
        footer = {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_close))
            }
        },
    ) {
        // Master volume
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val pct = if (voice.outputMuted) 0 else (voice.outputVolume * 100f).roundToInt()
                    Text(
                        text = stringResource(Res.string.voice_master_volume_label),
                        color = colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "$pct%",
                        color = colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TwilightCompactActionChip(
                        label = stringResource(
                            if (voice.outputMuted) Res.string.voice_output_muted else Res.string.voice_output_on,
                        ),
                        icon = if (voice.outputMuted) TwilightIcons.HeadsetOff else TwilightIcons.Headphones,
                        destructive = voice.outputMuted,
                        selected = voice.outputMuted,
                        onClick = onToggleOutputMute,
                    )
                }
                VoiceVolumeSlider(
                    value = if (voice.outputMuted) 0f else voice.outputVolume,
                    valueRange = 0f..2f,
                    onValueChange = onSetOutputVolume,
                )
            }
        }

        // Desktop / enumerated audio input & output devices
        if (voice.inputDevices.isNotEmpty() || voice.outputDevices.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.voice_input_device_section),
                    color = colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onRefreshDevices) {
                    Text(stringResource(Res.string.voice_refresh_devices))
                }
            }
            val inputEntries: List<Pair<String?, String>> = listOf(
                null to stringResource(Res.string.voice_system_default_device),
            ) + voice.inputDevices.map { it.id to it.label }
            TwilightSegmentedListGroup {
                inputEntries.forEachIndexed { idx, (id, label) ->
                    DeviceOptionRow(
                        index = idx,
                        count = inputEntries.size,
                        label = label,
                        selected = voice.selectedInputDeviceId == id,
                        onClick = { onSelectInputDevice(id) },
                    )
                }
            }

            if (voice.outputDevices.isNotEmpty()) {
                Text(
                    text = stringResource(Res.string.voice_output_device_section),
                    color = colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                val outputEntries: List<Pair<String?, String>> = listOf(
                    null to stringResource(Res.string.voice_system_default_device),
                ) + voice.outputDevices.map { it.id to it.label }
                TwilightSegmentedListGroup {
                    outputEntries.forEachIndexed { idx, (id, label) ->
                        DeviceOptionRow(
                            index = idx,
                            count = outputEntries.size,
                            label = label,
                            selected = voice.selectedOutputDeviceId == id,
                            onClick = { onSelectOutputDevice(id) },
                        )
                    }
                }
            }
        }

        // Per-member volumes
        if (remoteMembers.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.voice_member_volumes_section),
                color = colorScheme.primary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (member in remoteMembers) {
                        val vol = voice.memberVolumes[member.memberId] ?: 1f
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = member.user.displayName.ifBlank { member.memberId },
                                    color = colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${(vol * 100f).roundToInt()}%",
                                    color = colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            VoiceVolumeSlider(
                                value = vol,
                                valueRange = 0f..1.5f,
                                onValueChange = { onSetMemberVolume(member.memberId, it) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceVolumeSlider(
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
        if (kotlin.math.abs(sliderState.value - clamped) > 0.005f) {
            sliderState.value = clamped
        }
    }
    val colorScheme = MaterialTheme.colorScheme
    Slider(
        state = sliderState,
        onValueChange = { next ->
            sliderState.value = next
            onValueChange(next)
        },
        colors = SliderDefaults.colors(
            thumbColor = colorScheme.primary,
            activeTrackColor = colorScheme.primary,
            inactiveTrackColor = colorScheme.surfaceContainerHighest,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DeviceOptionRow(
    index: Int,
    count: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TwilightSelectableSegmentedListItem(
        index = index,
        count = count,
        selected = selected,
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        leadingContent = {
            RadioButton(selected = selected, onClick = null)
        },
        headlineContent = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
fun localizedVoiceNotice(code: String): String = when (code) {
    "login_required" -> stringResource(Res.string.voice_err_login_required)
    "voice_disabled" -> stringResource(Res.string.voice_err_disabled)
    "room_full" -> stringResource(Res.string.voice_err_room_full)
    "voice_in_use" -> stringResource(Res.string.voice_err_in_use)
    "membership_expired", "invalid_token", "invalid_ticket" -> stringResource(Res.string.voice_err_expired)
    "rate_limited" -> stringResource(Res.string.voice_err_rate_limited)
    "chat_unavailable", "ticket_timeout" -> stringResource(Res.string.voice_err_chat_unavailable)
    "voice_monthly_limit" -> stringResource(Res.string.voice_err_monthly_limit)
    "voice_daily_limit" -> stringResource(Res.string.voice_err_daily_limit)
    "voice_quota_expired", "voice_quota_unavailable" -> stringResource(Res.string.voice_err_quota_unavailable)
    "mic_permission_denied" -> stringResource(Res.string.voice_err_mic_permission)
    "audio_device_unavailable" -> stringResource(Res.string.voice_err_audio_device)
    "mic_disconnected" -> stringResource(Res.string.voice_err_mic_disconnected)
    "receiver_recovery_needed" -> stringResource(Res.string.voice_err_receiver_recovery)
    "network_recovering" -> stringResource(Res.string.voice_err_network_recovering)
    "cleanup_pending" -> stringResource(Res.string.voice_err_cleanup_pending)
    "voice_unsupported_platform" -> stringResource(Res.string.voice_err_unsupported)
    else -> stringResource(Res.string.voice_err_generic)
}
