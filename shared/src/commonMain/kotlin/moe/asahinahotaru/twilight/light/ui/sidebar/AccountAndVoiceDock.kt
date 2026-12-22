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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.SettingsTab
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.protocol.chatroom.RoomConnectionState
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.LocalUiDensity
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButtonStyle
import moe.asahinahotaru.twilight.light.ui.kit.TwilightTooltip
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightDpAsState
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.kit.twilightMorphingShape
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.auth_switch_account
import twilight_light.shared.generated.resources.nav_settings
import twilight_light.shared.generated.resources.profile_view_action
import twilight_light.shared.generated.resources.status_guest_mode
import twilight_light.shared.generated.resources.visibility_hidden
import twilight_light.shared.generated.resources.visibility_offline
import twilight_light.shared.generated.resources.visibility_online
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
 * Dedicated bottom dock below the server rail and channel list, pairing the collapsible
 * Voice Connection Panel above the Account Control Card with a connected M3E quick-action group.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AccountAndVoiceDock(
    state: TwilightUiState,
    store: TwilightAppStore,
    modifier: Modifier = Modifier,
    startPadding: Dp = 8.dp,
    endPadding: Dp = 8.dp,
    onBeforeOpenSettings: (() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val density = LocalUiDensity.current
    val voice = state.voice
    val showVoicePanel = voice.joined

    val accountTopRadius by animateTwilightDpAsState(
        targetValue = if (showVoicePanel) 6.dp else 20.dp,
        fast = false,
    )
    val dockButtonSize = if (density.isTouch) 38.dp else 32.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = endPadding),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Attached Voice Connection Card
        TwilightAnimatedVisibility(
            visible = showVoicePanel,
            expandVertically = true,
            fast = false,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = twilightMorphingShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = 6.dp,
                    bottomEnd = 6.dp,
                ),
                color = colorScheme.surfaceContainerHighest,
                contentColor = colorScheme.onSurface,
                shadowElevation = 0.dp,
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                        .background(extended.online),
                                )
                                Text(
                                    text = "${stringResource(Res.string.voice_connected_title)} (${voice.members.size}/${voice.capacity})",
                                    color = extended.online,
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
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        TwilightIconButton(
                            onClick = {
                                onBeforeOpenSettings?.invoke()
                                store.openSettings(SettingsTab.VOICE_AUDIO)
                            },
                            icon = TwilightIcons.VolumeUp,
                            contentDescription = stringResource(Res.string.voice_audio_settings),
                            style = TwilightIconButtonStyle.TONAL,
                            compact = true,
                        )
                        TwilightIconButton(
                            onClick = store::leaveVoice,
                            icon = TwilightIcons.CallEnd,
                            contentDescription = stringResource(Res.string.voice_leave_button),
                            style = TwilightIconButtonStyle.DESTRUCTIVE_TONAL,
                            compact = true,
                        )
                    }

                    if (voice.recoveryNeeded) {
                        TwilightCompactActionChip(
                            label = stringResource(Res.string.voice_recover_button),
                            icon = TwilightIcons.Refresh,
                            emphasized = true,
                            onClick = store::recoverVoiceReceiver,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // Account Control Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = twilightMorphingShape(
                topStart = accountTopRadius,
                topEnd = accountTopRadius,
                bottomStart = 20.dp,
                bottomEnd = 20.dp,
            ),
            color = colorScheme.surfaceContainerLow,
            contentColor = colorScheme.onSurface,
            shadowElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Clickable profile pill -> Presence visibility & Account menu (or Account Switcher for guests)
                var showAccountMenu by remember { mutableStateOf(false) }
                val canChangeVisibility = state.isAuthenticated &&
                    state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES &&
                    state.connectionState == RoomConnectionState.CONNECTED
                val visibilityLabel = when (state.roomVisibility) {
                    "offline" -> stringResource(Res.string.visibility_offline)
                    "hidden" -> stringResource(Res.string.visibility_hidden)
                    else -> stringResource(Res.string.visibility_online)
                }
                val statusDotColor = when {
                    !state.isAuthenticated -> extended.idle
                    state.roomVisibility == "offline" -> colorScheme.outline
                    state.roomVisibility == "hidden" -> colorScheme.surfaceContainerLow
                    else -> extended.online
                }

                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = {
                            if (state.isAuthenticated) {
                                showAccountMenu = true
                            } else {
                                store.setShowAccountSwitcherDialog(true)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .handCursor(),
                        shape = CircleShape,
                        color = Color.Transparent,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.size(34.dp)) {
                                UserAvatar(
                                    displayName = state.activeDisplayName,
                                    avatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                                    size = 34.dp,
                                    containerColor = if (state.isAuthenticated) {
                                        colorScheme.primary
                                    } else {
                                        colorScheme.surfaceContainerHighest
                                    },
                                    contentColor = if (state.isAuthenticated) {
                                        colorScheme.onPrimary
                                    } else {
                                        colorScheme.onSurface
                                    },
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(statusDotColor)
                                        .border(
                                            width = 2.dp,
                                            color = if (state.isAuthenticated && state.roomVisibility == "hidden") {
                                                colorScheme.outline
                                            } else {
                                                colorScheme.surfaceContainerLow
                                            },
                                            shape = CircleShape,
                                        ),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.activeDisplayName,
                                    color = colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (state.isAuthenticated) {
                                        visibilityLabel
                                    } else {
                                        stringResource(Res.string.status_guest_mode)
                                    },
                                    color = colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (state.isAuthenticated) {
                        DropdownMenu(
                            expanded = showAccountMenu,
                            onDismissRequest = { showAccountMenu = false },
                            shape = MaterialTheme.shapes.medium,
                            containerColor = colorScheme.surfaceContainerHigh,
                        ) {
                            listOf(
                                "online" to stringResource(Res.string.visibility_online),
                                "offline" to stringResource(Res.string.visibility_offline),
                                "hidden" to stringResource(Res.string.visibility_hidden),
                            ).forEach { (vis, label) ->
                                val selected = state.roomVisibility == vis
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    },
                                    leadingIcon = {
                                        if (selected) {
                                            Icon(
                                                imageVector = TwilightIcons.Check,
                                                contentDescription = null,
                                                tint = colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.size(18.dp))
                                        }
                                    },
                                    enabled = canChangeVisibility,
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(if (selected) colorScheme.secondaryContainer else Color.Transparent)
                                        .then(if (canChangeVisibility) Modifier.handCursor() else Modifier),
                                    onClick = {
                                        showAccountMenu = false
                                        store.setRoomVisibility(vis)
                                    },
                                )
                            }

                            HorizontalDivider(color = colorScheme.outlineVariant)

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(Res.string.profile_view_action),
                                        color = colorScheme.onSurface,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = TwilightIcons.People,
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .handCursor(),
                                onClick = {
                                    showAccountMenu = false
                                    val selfProfile = state.currentUser?.takeIf { it.id.isNotBlank() }
                                        ?: ChatUserProfile(
                                            id = state.activeSlot.accountKey,
                                            displayName = state.activeDisplayName,
                                            authenticated = true,
                                            avatarUrl = state.activeAccountRecord?.avatarUrl,
                                            online = state.roomVisibility == "online",
                                        )
                                    store.openProfileCard(selfProfile)
                                },
                            )

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(Res.string.auth_switch_account),
                                        color = colorScheme.onSurface,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = TwilightIcons.SwapHoriz,
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .handCursor(),
                                onClick = {
                                    showAccountMenu = false
                                    store.setShowAccountSwitcherDialog(true)
                                },
                            )
                        }
                    }
                }

                // Connected MD3E quick-action control group (Mic / Deafen / Settings)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val micEnabled = !voice.micBusy && (voice.joined || voice.available)
                    val micActive = voice.joined && voice.microphone
                    val micTooltip = if (voice.microphone) {
                        stringResource(Res.string.voice_mic_on)
                    } else {
                        stringResource(Res.string.voice_mic_off)
                    }
                    TwilightTooltip(tooltip = micTooltip) {
                        FilledTonalIconToggleButton(
                            checked = voice.joined,
                            onCheckedChange = {
                                if (voice.joined) {
                                    store.toggleVoiceMicrophone()
                                } else if (voice.available) {
                                    store.joinVoice()
                                }
                            },
                            enabled = micEnabled,
                            shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                                containerColor = colorScheme.surfaceContainerHighest,
                                contentColor = colorScheme.onSurfaceVariant,
                                checkedContainerColor = if (micActive) {
                                    extended.online.copy(alpha = 0.22f)
                                } else {
                                    colorScheme.errorContainer
                                },
                                checkedContentColor = if (micActive) {
                                    extended.online
                                } else {
                                    colorScheme.onErrorContainer
                                },
                            ),
                            modifier = Modifier
                                .size(dockButtonSize)
                                .then(if (micEnabled) Modifier.handCursor() else Modifier),
                        ) {
                            Icon(
                                imageVector = if (micActive) TwilightIcons.Mic else TwilightIcons.MicOff,
                                contentDescription = micTooltip,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }

                    val deafenTooltip = if (voice.outputMuted) {
                        stringResource(Res.string.voice_output_muted)
                    } else {
                        stringResource(Res.string.voice_output_on)
                    }
                    TwilightTooltip(tooltip = deafenTooltip) {
                        FilledTonalIconToggleButton(
                            checked = voice.outputMuted,
                            onCheckedChange = { store.toggleVoiceOutputMute() },
                            shape = MaterialTheme.shapes.extraSmall,
                            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                                containerColor = colorScheme.surfaceContainerHighest,
                                contentColor = colorScheme.onSurfaceVariant,
                                checkedContainerColor = colorScheme.errorContainer,
                                checkedContentColor = colorScheme.onErrorContainer,
                            ),
                            modifier = Modifier
                                .size(dockButtonSize)
                                .handCursor(),
                        ) {
                            Icon(
                                imageVector = if (voice.outputMuted) TwilightIcons.HeadsetOff else TwilightIcons.Headphones,
                                contentDescription = deafenTooltip,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }

                    val settingsTooltip = stringResource(Res.string.nav_settings)
                    TwilightTooltip(tooltip = settingsTooltip) {
                        FilledTonalIconButton(
                            onClick = {
                                onBeforeOpenSettings?.invoke()
                                store.openSettings()
                            },
                            shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colorScheme.surfaceContainerHighest,
                                contentColor = colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier
                                .size(dockButtonSize)
                                .handCursor(),
                        ) {
                            Icon(
                                imageVector = TwilightIcons.Settings,
                                contentDescription = settingsTooltip,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
