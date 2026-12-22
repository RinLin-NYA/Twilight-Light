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

import androidx.compose.runtime.Composable
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.protocol.alerts.DoubleTapMessageAction
import moe.asahinahotaru.twilight.light.protocol.alerts.SendShortcutMode
import moe.asahinahotaru.twilight.light.protocol.alerts.TimestampFormatMode
import moe.asahinahotaru.twilight.light.ui.kit.LocalUiDensity
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.double_tap_copy
import twilight_light.shared.generated.resources.double_tap_none
import twilight_light.shared.generated.resources.double_tap_reply
import twilight_light.shared.generated.resources.settings_auto_load_history
import twilight_light.shared.generated.resources.settings_auto_load_history_desc
import twilight_light.shared.generated.resources.settings_auto_space_cjk
import twilight_light.shared.generated.resources.settings_auto_space_cjk_desc
import twilight_light.shared.generated.resources.settings_chat_gestures_section
import twilight_light.shared.generated.resources.settings_chat_input_editing_section
import twilight_light.shared.generated.resources.settings_chat_message_list_section
import twilight_light.shared.generated.resources.settings_collapse_code_blocks
import twilight_light.shared.generated.resources.settings_collapse_code_blocks_desc
import twilight_light.shared.generated.resources.settings_double_tap_section
import twilight_light.shared.generated.resources.settings_fold_long_messages
import twilight_light.shared.generated.resources.settings_fold_long_messages_desc
import twilight_light.shared.generated.resources.settings_format_toolbar_default
import twilight_light.shared.generated.resources.settings_format_toolbar_default_desc
import twilight_light.shared.generated.resources.settings_mask_spoilers
import twilight_light.shared.generated.resources.settings_mask_spoilers_desc
import twilight_light.shared.generated.resources.settings_media_auto_animate
import twilight_light.shared.generated.resources.settings_media_auto_animate_desc
import twilight_light.shared.generated.resources.settings_nako_clear_context
import twilight_light.shared.generated.resources.settings_nako_clear_context_desc
import twilight_light.shared.generated.resources.settings_nako_section
import twilight_light.shared.generated.resources.settings_nako_streaming
import twilight_light.shared.generated.resources.settings_nako_streaming_desc
import twilight_light.shared.generated.resources.settings_remember_reading_pos
import twilight_light.shared.generated.resources.settings_remember_reading_pos_desc
import twilight_light.shared.generated.resources.settings_send_ctrl_enter
import twilight_light.shared.generated.resources.settings_send_ctrl_enter_desc
import twilight_light.shared.generated.resources.settings_send_enter
import twilight_light.shared.generated.resources.settings_send_enter_desc
import twilight_light.shared.generated.resources.settings_send_shortcut_section
import twilight_light.shared.generated.resources.settings_swipe_to_reply
import twilight_light.shared.generated.resources.settings_swipe_to_reply_desc
import twilight_light.shared.generated.resources.settings_timestamp_12h
import twilight_light.shared.generated.resources.settings_timestamp_24h
import twilight_light.shared.generated.resources.settings_timestamp_full
import twilight_light.shared.generated.resources.settings_timestamp_section
import twilight_light.shared.generated.resources.settings_timestamp_smart

@Composable
internal fun ChatInputSettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val prefs = state.chatDisplayPreferences
    val isTouch = LocalUiDensity.current.isTouch

    // 1. Message List: Reading, History & Media
    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_chat_message_list_section)) {
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_fold_long_messages),
            description = stringResource(Res.string.settings_fold_long_messages_desc),
            checked = prefs.foldLongMessages,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(foldLongMessages = enabled) }
            },
            position = ExpressivePosition.TOP,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_collapse_code_blocks),
            description = stringResource(Res.string.settings_collapse_code_blocks_desc),
            checked = prefs.collapseCodeBlocksByDefault,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(collapseCodeBlocksByDefault = enabled) }
            },
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_mask_spoilers),
            description = stringResource(Res.string.settings_mask_spoilers_desc),
            checked = prefs.maskSpoilersByDefault,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(maskSpoilersByDefault = enabled) }
            },
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_auto_load_history),
            description = stringResource(Res.string.settings_auto_load_history_desc),
            checked = prefs.autoLoadHistoryOnTop,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(autoLoadHistoryOnTop = enabled) }
            },
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_remember_reading_pos),
            description = stringResource(Res.string.settings_remember_reading_pos_desc),
            checked = prefs.rememberReadingPosition,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(rememberReadingPosition = enabled) }
            },
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_media_auto_animate),
            description = stringResource(Res.string.settings_media_auto_animate_desc),
            checked = prefs.mediaAutoAnimate,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(mediaAutoAnimate = enabled) }
            },
            position = ExpressivePosition.BOTTOM,
        )
    }

    // 2. Input & Editing: Composer, Formatting & Desktop Send Shortcut
    val sendShortcutDescription = when (prefs.sendShortcut) {
        SendShortcutMode.ENTER_TO_SEND -> stringResource(Res.string.settings_send_enter_desc)
        SendShortcutMode.CTRL_ENTER_TO_SEND -> stringResource(Res.string.settings_send_ctrl_enter_desc)
    }
    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_chat_input_editing_section)) {
        if (!isTouch) {
            ExpressiveDropdownItem(
                title = stringResource(Res.string.settings_send_shortcut_section),
                description = sendShortcutDescription,
                options = listOf(
                    SendShortcutMode.ENTER_TO_SEND to stringResource(Res.string.settings_send_enter),
                    SendShortcutMode.CTRL_ENTER_TO_SEND to stringResource(Res.string.settings_send_ctrl_enter),
                ),
                selected = prefs.sendShortcut,
                onSelect = { mode -> store.updateChatDisplayPreferences { it.copy(sendShortcut = mode) } },
                position = ExpressivePosition.TOP,
            )
        }
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_auto_space_cjk),
            description = stringResource(Res.string.settings_auto_space_cjk_desc),
            checked = prefs.autoSpaceCjk,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(autoSpaceCjk = enabled) }
            },
            position = if (isTouch) ExpressivePosition.TOP else ExpressivePosition.MIDDLE,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_format_toolbar_default),
            description = stringResource(Res.string.settings_format_toolbar_default_desc),
            checked = prefs.expandFormatToolbarByDefault,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(expandFormatToolbarByDefault = enabled) }
            },
            position = ExpressivePosition.BOTTOM,
        )
    }

    // 3. Gestures & Interaction
    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_chat_gestures_section)) {
        ExpressiveDropdownItem(
            title = stringResource(Res.string.settings_timestamp_section),
            options = listOf(
                TimestampFormatMode.SMART_RELATIVE to stringResource(Res.string.settings_timestamp_smart),
                TimestampFormatMode.HOUR_24 to stringResource(Res.string.settings_timestamp_24h),
                TimestampFormatMode.HOUR_12 to stringResource(Res.string.settings_timestamp_12h),
                TimestampFormatMode.FULL_DATE_TIME to stringResource(Res.string.settings_timestamp_full),
            ),
            selected = prefs.timestampFormat,
            onSelect = { mode -> store.updateChatDisplayPreferences { it.copy(timestampFormat = mode) } },
            position = ExpressivePosition.TOP,
        )
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_swipe_to_reply),
            description = stringResource(Res.string.settings_swipe_to_reply_desc),
            checked = prefs.swipeToReplyEnabled,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(swipeToReplyEnabled = enabled) }
            },
            position = ExpressivePosition.MIDDLE,
        )
        ExpressiveDropdownItem(
            title = stringResource(Res.string.settings_double_tap_section),
            options = listOf(
                DoubleTapMessageAction.NONE to stringResource(Res.string.double_tap_none),
                DoubleTapMessageAction.REPLY to stringResource(Res.string.double_tap_reply),
                DoubleTapMessageAction.COPY to stringResource(Res.string.double_tap_copy),
            ),
            selected = prefs.doubleTapAction,
            onSelect = { action -> store.updateChatDisplayPreferences { it.copy(doubleTapAction = action) } },
            position = ExpressivePosition.BOTTOM,
        )
    }

    // 4. Nako AI Preferences
    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_nako_section)) {
        ExpressiveSwitchItem(
            title = stringResource(Res.string.settings_nako_streaming),
            description = stringResource(Res.string.settings_nako_streaming_desc),
            checked = prefs.nakoStreamingEnabled,
            onCheckedChange = { enabled ->
                store.updateChatDisplayPreferences { it.copy(nakoStreamingEnabled = enabled) }
            },
            position = ExpressivePosition.TOP,
        )
        ExpressiveActionRow(
            title = stringResource(Res.string.settings_nako_clear_context),
            description = stringResource(Res.string.settings_nako_clear_context_desc),
            position = ExpressivePosition.BOTTOM,
            onClick = store::clearCurrentNakoContext,
        )
    }
}
