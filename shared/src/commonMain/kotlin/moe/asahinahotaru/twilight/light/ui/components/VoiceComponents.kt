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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceMemberSnapshot
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceUiState
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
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
import twilight_light.shared.generated.resources.voice_master_volume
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
    val colors = LocalTwilightColors.current
    if (!voice.available && !voice.joined && voice.members.isEmpty()) return

    val (bgColor, fgColor, label) = when {
        voice.joined -> Triple(
            colors.online.copy(alpha = 0.2f),
            colors.online,
            stringResource(Res.string.voice_active_count, voice.members.size.coerceAtLeast(1)),
        )
        voice.busy -> Triple(
            colors.elevatedBg,
            colors.textSecondary,
            stringResource(Res.string.voice_joining),
        )
        voice.members.isNotEmpty() -> Triple(
            colors.accent.copy(alpha = 0.2f),
            colors.accent,
            stringResource(Res.string.voice_active_count, voice.members.size),
        )
        else -> Triple(
            colors.elevatedBg,
            colors.textSecondary,
            stringResource(Res.string.voice_join_button),
        )
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .clickable(enabled = !voice.busy) {
                if (voice.joined) onOpenSettings() else onJoin()
            }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (voice.joined) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.online),
            )
        }
        Text(
            text = label,
            color = fgColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
        )
    }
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
    val colors = LocalTwilightColors.current
    val showPreJoinBar = !voice.joined && voice.available && voice.members.isNotEmpty()
    val showNotice = voice.noticeCode != null
    if (!voice.joined && !showPreJoinBar && !showNotice) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.sidebarBg),
    ) {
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(colors.online),
                    )
                    Text(
                        text = "${stringResource(Res.string.voice_connected_title)} (${voice.members.size}/${voice.capacity})",
                        color = colors.online,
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
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))

                    // Mic toggle pill
                    VoiceActionChip(
                        label = when {
                            voice.micBusy -> stringResource(Res.string.voice_mic_busy)
                            voice.microphone -> stringResource(Res.string.voice_mic_on)
                            else -> stringResource(Res.string.voice_mic_off)
                        },
                        bgColor = if (voice.microphone) colors.online.copy(alpha = 0.22f) else colors.elevatedBg,
                        fgColor = if (voice.microphone) colors.online else colors.textSecondary,
                        enabled = !voice.micBusy,
                        onClick = onToggleMic,
                    )

                    // Output mute / deafen pill
                    VoiceActionChip(
                        label = if (voice.outputMuted) {
                            stringResource(Res.string.voice_output_muted)
                        } else {
                            stringResource(Res.string.voice_output_on)
                        },
                        bgColor = if (voice.outputMuted) colors.danger.copy(alpha = 0.2f) else colors.elevatedBg,
                        fgColor = if (voice.outputMuted) colors.danger else colors.textSecondary,
                        onClick = onToggleOutputMute,
                    )

                    // Audio settings pill
                    VoiceActionChip(
                        label = stringResource(Res.string.voice_audio_settings),
                        bgColor = colors.elevatedBg,
                        fgColor = colors.textSecondary,
                        onClick = onOpenAudioSettings,
                    )

                    if (voice.recoveryNeeded) {
                        VoiceActionChip(
                            label = stringResource(Res.string.voice_recover_button),
                            bgColor = colors.idle.copy(alpha = 0.22f),
                            fgColor = colors.idle,
                            onClick = onRecoverReceiver,
                        )
                    }

                    // Disconnect pill
                    VoiceActionChip(
                        label = stringResource(Res.string.voice_leave_button),
                        bgColor = colors.danger.copy(alpha = 0.2f),
                        fgColor = colors.danger,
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
                        color = colors.textSecondary,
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
                VoiceActionChip(
                    label = if (voice.busy) stringResource(Res.string.voice_joining) else stringResource(Res.string.voice_join_button),
                    bgColor = colors.online.copy(alpha = 0.2f),
                    fgColor = colors.online,
                    enabled = !voice.busy,
                    onClick = onJoin,
                )
            }
        }

        voice.noticeCode?.let { code ->
            val noticeText = localizedVoiceNotice(code)
            val isWarning = code == "network_recovering" || code == "cleanup_pending"
            val tint = if (isWarning) colors.idle else colors.danger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tint.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = noticeText,
                    color = tint,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDismissNotice) {
                    Text(stringResource(Res.string.action_dismiss))
                }
            }
        }
        HorizontalDivider(color = colors.divider)
    }
}

@Composable
private fun VoiceParticipantChip(
    member: VoiceMemberSnapshot,
    isSelf: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val borderColor = when {
        isSpeaking -> colors.online
        member.microphone -> colors.accent.copy(alpha = 0.55f)
        else -> colors.divider
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isSpeaking) colors.online.copy(alpha = 0.14f) else colors.elevatedBg)
            .border(
                width = if (isSpeaking) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onClick)
            .padding(start = 4.dp, end = 9.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        UserAvatar(
            displayName = member.user.displayName.ifBlank { member.memberId },
            avatarUrl = member.user.avatarUrl,
            size = 22.dp,
            containerColor = if (isSpeaking) colors.online else colors.accent,
            contentColor = Color.White,
        )
        Text(
            text = member.user.displayName.ifBlank { member.memberId } + if (isSelf) " ·" else "",
            color = colors.textPrimary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSpeaking) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (member.microphone) "ON" else "OFF",
            color = if (member.microphone) colors.online else colors.textMuted,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun VoiceActionChip(
    label: String,
    bgColor: Color,
    fgColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = if (enabled) fgColor else fgColor.copy(alpha = 0.5f),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    )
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
    val colors = LocalTwilightColors.current
    val remoteMembers = voice.members.filter { it.memberId != voice.selfMemberId }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedBg,
        title = {
            Text(
                text = stringResource(Res.string.voice_dialog_title),
                color = colors.textPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Master volume
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val pct = if (voice.outputMuted) 0 else (voice.outputVolume * 100f).roundToInt()
                        Text(
                            text = stringResource(Res.string.voice_master_volume, pct),
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        TextButton(onClick = onToggleOutputMute) {
                            Text(
                                if (voice.outputMuted) {
                                    stringResource(Res.string.voice_output_on)
                                } else {
                                    stringResource(Res.string.voice_output_muted)
                                },
                            )
                        }
                    }
                    VoiceVolumeSlider(
                        value = if (voice.outputMuted) 0f else voice.outputVolume,
                        valueRange = 0f..2f,
                        onValueChange = onSetOutputVolume,
                    )
                }

                // Desktop / enumerated audio input devices
                if (voice.inputDevices.isNotEmpty() || voice.outputDevices.isNotEmpty()) {
                    HorizontalDivider(color = colors.divider)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(Res.string.voice_input_device_section),
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        TextButton(onClick = onRefreshDevices) {
                            Text(stringResource(Res.string.voice_refresh_devices))
                        }
                    }
                    DeviceOptionRow(
                        label = stringResource(Res.string.voice_system_default_device),
                        selected = voice.selectedInputDeviceId == null,
                        onClick = { onSelectInputDevice(null) },
                    )
                    for (dev in voice.inputDevices) {
                        DeviceOptionRow(
                            label = dev.label,
                            selected = voice.selectedInputDeviceId == dev.id,
                            onClick = { onSelectInputDevice(dev.id) },
                        )
                    }

                    if (voice.outputDevices.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(Res.string.voice_output_device_section),
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        DeviceOptionRow(
                            label = stringResource(Res.string.voice_system_default_device),
                            selected = voice.selectedOutputDeviceId == null,
                            onClick = { onSelectOutputDevice(null) },
                        )
                        for (dev in voice.outputDevices) {
                            DeviceOptionRow(
                                label = dev.label,
                                selected = voice.selectedOutputDeviceId == dev.id,
                                onClick = { onSelectOutputDevice(dev.id) },
                            )
                        }
                    }
                }

                // Per-member volumes
                if (remoteMembers.isNotEmpty()) {
                    HorizontalDivider(color = colors.divider)
                    Text(
                        text = stringResource(Res.string.voice_member_volumes_section),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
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
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${(vol * 100f).roundToInt()}%",
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.labelSmall,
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_close))
            }
        },
    )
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
    Slider(
        state = sliderState,
        onValueChange = { next ->
            sliderState.value = next
            onValueChange(next)
        },
    )
}

@Composable
private fun DeviceOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.accentMuted else colors.sidebarBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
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
            Text(
                text = "✓",
                color = colors.accent,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun localizedVoiceNotice(code: String): String = when (code) {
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
