/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.sidebar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.nav_settings
import twilight_light.shared.generated.resources.status_guest_mode
import twilight_light.shared.generated.resources.voice_audio_settings
import twilight_light.shared.generated.resources.voice_connected_title
import twilight_light.shared.generated.resources.voice_daily_remaining
import twilight_light.shared.generated.resources.voice_leave_button
import twilight_light.shared.generated.resources.voice_mic_off
import twilight_light.shared.generated.resources.voice_mic_on
import twilight_light.shared.generated.resources.voice_output_muted
import twilight_light.shared.generated.resources.voice_output_on
import twilight_light.shared.generated.resources.voice_recover_button
import kotlin.math.roundToInt

/**
 * Floating bottom dock anchored at the bottom of the left sidebar (spanning server rail + channel list),
 * combining the collapsible Discord-style Voice Connection Panel directly above the Account Panel.
 */
@Composable
fun AccountAndVoiceDock(
    state: TwilightUiState,
    store: TwilightAppStore,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val voice = state.voice
    val showVoicePanel = voice.joined

    val accountTopRadius by animateDpAsState(
        targetValue = if (showVoicePanel) 6.dp else 22.dp,
        animationSpec = if (reduceMotion) snap() else tween(180),
    )

    Box(modifier = modifier.fillMaxWidth()) {
        // Soft vertical gradient backdrop so scrolling channels fade cleanly behind the dock
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(if (showVoicePanel) 172.dp else 96.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to colors.frameBg.copy(alpha = 0.85f),
                        1f to colors.frameBg,
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Attached Voice Connection Card (appears seamlessly above AccountPanel when joined)
            AnimatedVisibility(
                visible = showVoicePanel,
                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(
                        topStart = 22.dp,
                        topEnd = 22.dp,
                        bottomStart = 6.dp,
                        bottomEnd = 6.dp,
                    ),
                    color = colors.highestBg,
                    border = BorderStroke(1.dp, colors.divider.copy(alpha = 0.65f)),
                    shadowElevation = 4.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colors.online),
                                    )
                                    Text(
                                        text = "${stringResource(Res.string.voice_connected_title)} (${voice.members.size}/${voice.capacity})",
                                        color = colors.online,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                val roomTitle = state.rooms.firstOrNull { it.id == voice.roomId }?.name
                                    ?: voice.roomId.orEmpty()
                                val quotaSuffix = voice.usage?.daily?.let { daily ->
                                    if (daily.limitMinutes > 0.0) {
                                        val left = (daily.limitMinutes - daily.usedMinutes - daily.reservedMinutes)
                                            .coerceAtLeast(0.0)
                                            .roundToInt()
                                        " · ${stringResource(Res.string.voice_daily_remaining, left)}"
                                    } else {
                                        ""
                                    }
                                }.orEmpty()
                                Text(
                                    text = "# $roomTitle$quotaSuffix",
                                    color = colors.textMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            DockIconButton(
                                icon = TwilightIcons.VolumeUp,
                                contentDescription = stringResource(Res.string.voice_audio_settings),
                                tint = colors.textSecondary,
                                onClick = { store.openSettings(SettingsTab.VOICE_AUDIO) },
                            )
                            DockIconButton(
                                icon = TwilightIcons.CallEnd,
                                contentDescription = stringResource(Res.string.voice_leave_button),
                                tint = colors.danger,
                                activeBg = colors.danger.copy(alpha = 0.16f),
                                onClick = store::leaveVoice,
                            )
                        }

                        if (voice.recoveryNeeded) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.idle.copy(alpha = 0.18f))
                                    .handCursor()
                                    .clickable(onClick = store::recoverVoiceReceiver)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = stringResource(Res.string.voice_recover_button),
                                    color = colors.idle,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // Persistent Floating Account Control Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(
                    topStart = accountTopRadius,
                    topEnd = accountTopRadius,
                    bottomStart = 22.dp,
                    bottomEnd = 22.dp,
                ),
                color = colors.elevatedBg,
                border = BorderStroke(1.dp, colors.divider.copy(alpha = 0.65f)),
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Clickable profile pill -> Account Switcher
                    val profileInteraction = remember { MutableInteractionSource() }
                    val profileHovered by profileInteraction.collectIsHoveredAsState()
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (profileHovered) colors.hoverBg else Color.Transparent)
                            .hoverable(profileInteraction)
                            .handCursor()
                            .clickable { store.setShowAccountSwitcherDialog(true) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.size(34.dp)) {
                            UserAvatar(
                                displayName = state.activeDisplayName,
                                avatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                                size = 34.dp,
                                containerColor = if (state.isAuthenticated) colors.accent else colors.highestBg,
                                contentColor = if (state.isAuthenticated) colors.onAccent else colors.textPrimary,
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(if (state.isAuthenticated) colors.online else colors.idle)
                                    .border(2.dp, colors.elevatedBg, CircleShape),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.activeDisplayName,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (state.isAuthenticated) "SEKAI Pass" else stringResource(Res.string.status_guest_mode),
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Connected MD3E quick-action control group (Mic / Deafen / Settings)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DockIconButton(
                            icon = if (voice.joined && voice.microphone) TwilightIcons.Mic else TwilightIcons.MicOff,
                            contentDescription = if (voice.microphone) {
                                stringResource(Res.string.voice_mic_on)
                            } else {
                                stringResource(Res.string.voice_mic_off)
                            },
                            tint = when {
                                voice.joined && voice.microphone -> colors.online
                                voice.joined -> colors.danger
                                else -> colors.textSecondary
                            },
                            activeBg = when {
                                voice.joined && voice.microphone -> colors.online.copy(alpha = 0.18f)
                                voice.joined -> colors.danger.copy(alpha = 0.16f)
                                else -> null
                            },
                            shape = RoundedCornerShape(
                                topStart = 14.dp,
                                bottomStart = 14.dp,
                                topEnd = 5.dp,
                                bottomEnd = 5.dp,
                            ),
                            enabled = !voice.micBusy && (voice.joined || voice.available),
                            onClick = {
                                if (voice.joined) {
                                    store.toggleVoiceMicrophone()
                                } else if (voice.available) {
                                    store.joinVoice()
                                }
                            },
                        )

                        DockIconButton(
                            icon = if (voice.outputMuted) TwilightIcons.HeadsetOff else TwilightIcons.Headphones,
                            contentDescription = if (voice.outputMuted) {
                                stringResource(Res.string.voice_output_muted)
                            } else {
                                stringResource(Res.string.voice_output_on)
                            },
                            tint = if (voice.outputMuted) colors.danger else colors.textSecondary,
                            activeBg = if (voice.outputMuted) colors.danger.copy(alpha = 0.16f) else null,
                            shape = RoundedCornerShape(5.dp),
                            onClick = store::toggleVoiceOutputMute,
                        )

                        DockIconButton(
                            icon = TwilightIcons.Settings,
                            contentDescription = stringResource(Res.string.nav_settings),
                            tint = colors.textSecondary,
                            shape = RoundedCornerShape(
                                topStart = 5.dp,
                                bottomStart = 5.dp,
                                topEnd = 14.dp,
                                bottomEnd = 14.dp,
                            ),
                            onClick = { store.openSettings() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    activeBg: Color? = null,
    shape: RoundedCornerShape = CircleShape,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetBg = when {
        activeBg != null -> activeBg
        isHovered && enabled -> colors.highestBg
        else -> colors.highestBg.copy(alpha = 0.55f)
    }
    val bg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = if (reduceMotion) snap() else tween(140),
    )

    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(shape)
            .background(bg)
            .hoverable(interactionSource)
            .then(if (enabled) Modifier.handCursor() else Modifier)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
            modifier = Modifier.size(17.dp),
        )
    }
}
