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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.core.media.SoundCue
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertLevel
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertMode
import moe.asahinahotaru.twilight.light.protocol.alerts.PresenceWatchScope
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightButtonDefaults
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.settingsNestedControlColor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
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
import twilight_light.shared.generated.resources.alert_hide_notification_content
import twilight_light.shared.generated.resources.alert_hide_notification_content_desc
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
import twilight_light.shared.generated.resources.alert_sound_volume_label
import twilight_light.shared.generated.resources.alert_voice_cues_enabled
import twilight_light.shared.generated.resources.settings_auto_watch_managed
import twilight_light.shared.generated.resources.settings_auto_watch_managed_desc
import twilight_light.shared.generated.resources.settings_battery_optimization
import twilight_light.shared.generated.resources.settings_battery_optimization_desc
import twilight_light.shared.generated.resources.settings_bg_connection_desc
import twilight_light.shared.generated.resources.settings_bg_connection_section
import twilight_light.shared.generated.resources.settings_bg_keep_alive
import twilight_light.shared.generated.resources.settings_bg_keep_alive_desc
import twilight_light.shared.generated.resources.settings_max_bg_public_rooms
import twilight_light.shared.generated.resources.settings_max_bg_public_rooms_desc
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

private enum class DndMenuOption {
    OFF,
    ONE_HOUR,
    EIGHT_HOURS,
    TOMORROW,
    MANUAL,
}

@Composable
internal fun NotificationsSettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colorScheme = MaterialTheme.colorScheme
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
        ExpressiveSliderItem(
            title = stringResource(Res.string.alert_sound_volume_label),
            valueLabel = "${(prefs.soundVolume * 100f).roundToInt()}%",
            value = prefs.soundVolume,
            valueRange = 0f..1f,
            onValueChange = { v -> store.updateAlertPreferences { it.copy(soundVolume = v) } },
            position = ExpressivePosition.MIDDLE,
        )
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
        ExpressiveSwitchItem(
            title = stringResource(Res.string.alert_hide_notification_content),
            description = stringResource(Res.string.alert_hide_notification_content_desc),
            checked = prefs.hideNotificationContent,
            onCheckedChange = { enabled -> store.updateAlertPreferences { it.copy(hideNotificationContent = enabled) } },
            position = ExpressivePosition.MIDDLE,
        )
        val currentDndOption = when {
            !dndActive -> DndMenuOption.OFF
            prefs.isDndPermanent() -> DndMenuOption.MANUAL
            else -> DndMenuOption.ONE_HOUR
        }
        val dndOverrideLabel = when {
            !dndActive -> null
            prefs.isDndPermanent() -> stringResource(Res.string.alert_dnd_status_permanent)
            else -> stringResource(Res.string.alert_dnd_status_until, formatDndUntil(prefs.dndUntilMs))
        }
        ExpressiveDropdownItem(
            title = stringResource(Res.string.alert_dnd_section),
            options = listOf(
                DndMenuOption.OFF to stringResource(Res.string.alert_dnd_off),
                DndMenuOption.ONE_HOUR to stringResource(Res.string.alert_dnd_1h),
                DndMenuOption.EIGHT_HOURS to stringResource(Res.string.alert_dnd_8h),
                DndMenuOption.TOMORROW to stringResource(Res.string.alert_dnd_tomorrow),
                DndMenuOption.MANUAL to stringResource(Res.string.alert_dnd_manual),
            ),
            selected = currentDndOption,
            selectedDisplayOverride = dndOverrideLabel,
            accentPill = dndActive,
            onSelect = { opt ->
                when (opt) {
                    DndMenuOption.OFF -> store.setDndDuration(0L)
                    DndMenuOption.ONE_HOUR -> store.setDndDuration(3_600_000L)
                    DndMenuOption.EIGHT_HOURS -> store.setDndDuration(28_800_000L)
                    DndMenuOption.TOMORROW -> store.setDndUntilTomorrow()
                    DndMenuOption.MANUAL -> store.setDndPermanent()
                }
            },
            position = ExpressivePosition.BOTTOM,
        )
    }

    // 1b. Background Keep-Alive & Multi-Room Connection Pool
    val showKeepAliveRows = store.isBackgroundKeepAliveSupported
    val connectionRowCount = (if (showKeepAliveRows) 2 else 0) + 2
    var connectionRowIdx = 0
    ExpressiveSettingsGroup(
        title = stringResource(Res.string.settings_bg_connection_section),
        subtitle = stringResource(Res.string.settings_bg_connection_desc),
    ) {
        if (showKeepAliveRows) {
            ExpressiveSwitchItem(
                title = stringResource(Res.string.settings_bg_keep_alive),
                description = stringResource(Res.string.settings_bg_keep_alive_desc),
                checked = state.backgroundKeepAliveEnabled,
                onCheckedChange = store::setBackgroundKeepAliveEnabled,
                position = expressivePositionFor(connectionRowIdx++, connectionRowCount),
            )
            ExpressiveActionRow(
                title = stringResource(Res.string.settings_battery_optimization),
                description = stringResource(Res.string.settings_battery_optimization_desc),
                icon = TwilightIcons.Settings,
                position = expressivePositionFor(connectionRowIdx++, connectionRowCount),
                onClick = store::openBatteryOptimizationSettings,
            )
        }
        ExpressiveDropdownItem(
            title = stringResource(Res.string.settings_max_bg_public_rooms),
            description = stringResource(Res.string.settings_max_bg_public_rooms_desc),
            options = (1..8).map { count -> count to count.toString() },
            selected = state.maxBackgroundPublicRooms,
            onSelect = store::setMaxBackgroundPublicRooms,
            position = expressivePositionFor(connectionRowIdx++, connectionRowCount),
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_auto_watch_managed),
            description = stringResource(Res.string.settings_auto_watch_managed_desc),
            checked = state.autoWatchManagedRooms,
            onCheckedChange = store::setAutoWatchManagedRooms,
            position = expressivePositionFor(connectionRowIdx, connectionRowCount),
        )
    }

    // 2. Fine-grained Message Alert Rules
    val msgModes = listOf(
        MessageAlertMode.OFF to stringResource(Res.string.alert_mode_off),
        MessageAlertMode.AWAY to stringResource(Res.string.alert_mode_away),
        MessageAlertMode.ALWAYS to stringResource(Res.string.alert_mode_always),
    )
    ExpressiveSettingsGroup(
        title = stringResource(Res.string.alert_message_rules_section),
        trailing = {
            SettingsPreviewSoundPill(
                label = stringResource(Res.string.alert_preview_short),
                onClick = { store.previewAlertSound(SoundCue.MESSAGE) },
            )
        },
    ) {
        ExpressiveDropdownItem(
            title = "${stringResource(Res.string.alert_regular_message_title)} · ${stringResource(Res.string.alert_floating_notice)}",
            options = msgModes,
            selected = prefs.messageNoticeMode,
            onSelect = { mode -> store.updateAlertPreferences { it.copy(messageNoticeMode = mode) } },
            position = ExpressivePosition.TOP,
        )
        ExpressiveDropdownItem(
            title = "${stringResource(Res.string.alert_regular_message_title)} · ${stringResource(Res.string.alert_sound_cue)}",
            options = msgModes,
            selected = prefs.messageSoundMode,
            onSelect = { mode -> store.updateAlertPreferences { it.copy(messageSoundMode = mode) } },
            position = ExpressivePosition.MIDDLE,
        )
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
        ExpressiveDropdownItem(
            title = stringResource(Res.string.alert_presence_scope),
            options = listOf(
                PresenceWatchScope.OFF to stringResource(Res.string.alert_presence_scope_off),
                PresenceWatchScope.FOLLOWED to stringResource(Res.string.alert_presence_scope_followed),
                PresenceWatchScope.ALL to stringResource(Res.string.alert_presence_scope_all),
            ),
            selected = prefs.presenceScope,
            onSelect = { scope -> store.updateAlertPreferences { it.copy(presenceScope = scope) } },
            position = ExpressivePosition.TOP,
        )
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
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                for (entry in prefs.followedMembers.values) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = settingsNestedControlColor(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.displayName,
                                    color = colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entry.userId,
                                    color = colorScheme.onSurfaceVariant,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TwilightIconButton(
                                onClick = { store.unfollowMember(entry.userId) },
                                icon = TwilightIcons.Close,
                                contentDescription = stringResource(Res.string.alert_followed_remove),
                                compact = true,
                                tint = colorScheme.error,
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
                TextButton(
                    onClick = store::resetAllRoomAlertOverrides,
                    colors = TwilightButtonDefaults.destructiveTextColors(),
                    modifier = Modifier.handCursor(),
                ) {
                    Text(stringResource(Res.string.alert_overrides_reset_all))
                }
            }
        } else {
            null
        },
    ) {
        ExpressiveDropdownItem(
            title = stringResource(Res.string.alert_default_level_section),
            options = listOf(
                AlertLevel.ALL to stringResource(Res.string.alert_level_all),
                AlertLevel.MENTIONS_ONLY to stringResource(Res.string.alert_level_mentions),
                AlertLevel.MUTED to stringResource(Res.string.alert_level_muted),
            ),
            selected = prefs.defaultLevel,
            onSelect = { level -> store.updateAlertPreferences { it.copy(defaultLevel = level) } },
            position = ExpressivePosition.TOP,
        )
        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
            if (prefs.roomOverrides.isEmpty()) {
                Text(
                    text = stringResource(Res.string.alert_overrides_empty),
                    color = colorScheme.onSurfaceVariant,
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
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = settingsNestedControlColor(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = channelLabel,
                                color = colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = levelLabel,
                                color = if (level == AlertLevel.MUTED) colorScheme.error else colorScheme.primary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            TwilightIconButton(
                                onClick = { store.setRoomAlertLevel(channelKey, null) },
                                icon = TwilightIcons.Close,
                                contentDescription = stringResource(Res.string.action_close),
                                compact = true,
                                tint = colorScheme.error,
                            )
                        }
                    }
                }
            }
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
    val colorScheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            SettingsPreviewSoundPill(
                label = stringResource(Res.string.alert_preview_short),
                onClick = onPreview,
            )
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
        }
    }
}

private fun formatDndUntil(epochMs: Long): String {
    val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    val hh = dt.hour.toString().padStart(2, '0')
    val mm = dt.minute.toString().padStart(2, '0')
    return "${dt.month.number}/${dt.day} $hh:$mm"
}

private fun resolveChannelDisplayName(state: TwilightUiState, channelKey: String): String {
    val prefix = channelKey.substringBefore(':', "")
    val id = channelKey.substringAfter(':', channelKey)
    return when (prefix) {
        "pub" -> {
            val name = state.rooms.firstOrNull { it.id == id }?.name ?: id
            "# $name"
        }
        "mgd" -> {
            val name = state.myManagedRooms.firstOrNull { it.id == id }?.name
                ?: state.lobbyManagedRooms.firstOrNull { it.id == id }?.name
                ?: id
            "# $name"
        }
        "dm" -> {
            val peer = state.dmConversations.firstOrNull { it.id == id }?.peer
            val name = peer?.displayName?.ifBlank { peer.id } ?: id
            "@ $name"
        }
        else -> channelKey
    }
}
