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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.auth_sekai_pass_badge
import twilight_light.shared.generated.resources.auth_sign_in_sekai_pass
import twilight_light.shared.generated.resources.auth_sign_out
import twilight_light.shared.generated.resources.auth_signing_in
import twilight_light.shared.generated.resources.profile_copied_id
import twilight_light.shared.generated.resources.settings_account_card_title
import twilight_light.shared.generated.resources.settings_account_switch
import twilight_light.shared.generated.resources.settings_guest_nickname
import twilight_light.shared.generated.resources.settings_room_visibility_desc
import twilight_light.shared.generated.resources.settings_room_visibility_section
import twilight_light.shared.generated.resources.settings_save_apply
import twilight_light.shared.generated.resources.status_guest_mode
import twilight_light.shared.generated.resources.visibility_hidden
import twilight_light.shared.generated.resources.visibility_offline
import twilight_light.shared.generated.resources.visibility_online

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountPrivacySettingsContent(
    state: TwilightUiState,
    store: TwilightAppStore,
) {
    val colors = LocalTwilightColors.current
    var copiedId by remember { mutableStateOf(false) }

    ExpressiveSettingsGroup(title = stringResource(Res.string.settings_account_card_title)) {
        ExpressiveSettingsItem(position = ExpressivePosition.TOP) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                UserAvatar(
                    displayName = state.activeDisplayName,
                    avatarUrl = state.currentUser?.avatarUrl ?: state.activeAccountRecord?.avatarUrl,
                    size = 54.dp,
                    containerColor = if (state.isAuthenticated) colors.accent else colors.elevatedBg,
                    contentColor = if (state.isAuthenticated) colors.onAccent else colors.textPrimary,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = state.activeDisplayName,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                if (state.isAuthenticated) Res.string.auth_sekai_pass_badge else Res.string.status_guest_mode,
                            ),
                            color = if (state.isAuthenticated) colors.onPrimaryContainer else colors.textSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (state.isAuthenticated) colors.primaryContainer else colors.highestBg)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    val username = state.currentUser?.username.orEmpty()
                    if (state.isAuthenticated && username.isNotBlank()) {
                        Text(
                            text = "@$username",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    val accountId = state.currentUser?.id?.ifBlank { null }
                        ?: state.activeSlot.accountKey.takeIf { state.isAuthenticated }
                    if (!accountId.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(expressiveControlColor(colors))
                                .handCursor()
                                .clickable {
                                    copyTextToPlatformClipboard(accountId)
                                    copiedId = true
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = accountId,
                                color = colors.textMuted,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (copiedId) stringResource(Res.string.profile_copied_id) else "⧉",
                                color = if (copiedId) colors.online else colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }

        ExpressiveSettingsItem(position = ExpressivePosition.BOTTOM) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { store.setShowAccountSwitcherDialog(true) },
                    shape = CircleShape,
                ) {
                    Text(stringResource(Res.string.settings_account_switch))
                }
                if (!state.isAuthenticated) {
                    Button(
                        enabled = !state.authBusy,
                        onClick = store::signInWithSekaiPass,
                        shape = CircleShape,
                    ) {
                        Text(
                            stringResource(
                                if (state.authBusy) Res.string.auth_signing_in else Res.string.auth_sign_in_sekai_pass,
                            ),
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = { store.signOutAccount(state.activeSlot) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                        shape = CircleShape,
                    ) {
                        Text(stringResource(Res.string.auth_sign_out))
                    }
                }
            }
        }
    }

    if (!state.isAuthenticated) {
        var nick by remember(state.guestNickname) { mutableStateOf(state.guestNickname) }
        ExpressiveSettingsGroup(title = stringResource(Res.string.settings_guest_nickname)) {
            ExpressiveSettingsItem(position = ExpressivePosition.SINGLE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = nick,
                        onValueChange = { if (it.length <= 32) nick = it },
                        label = { Text(stringResource(Res.string.settings_guest_nickname)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = nick.trim().isNotEmpty() && nick.trim() != state.guestNickname,
                        onClick = { store.updateGuestNickname(nick) },
                        shape = CircleShape,
                    ) {
                        Text(stringResource(Res.string.settings_save_apply))
                    }
                }
            }
        }
    }

    // Protocol-backed Room Presence Visibility (online / offline / hidden)
    if (state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES) {
        val policy = if (state.workspaceSection == WorkspaceSection.MANAGED_ROOMS) {
            state.activeManagedRoom?.visibilityPolicy ?: "hidden"
        } else {
            "hidden"
        }
        val allowedOptions = buildList {
            add("online" to stringResource(Res.string.visibility_online))
            if (policy != "online") {
                add("offline" to stringResource(Res.string.visibility_offline))
            }
            if (policy == "hidden") {
                add("hidden" to stringResource(Res.string.visibility_hidden))
            }
        }
        ExpressiveSettingsGroup(
            title = stringResource(Res.string.settings_room_visibility_section),
        ) {
            ExpressiveDropdownItem(
                title = stringResource(Res.string.settings_room_visibility_section),
                description = stringResource(Res.string.settings_room_visibility_desc),
                options = allowedOptions,
                selected = state.roomVisibility,
                onSelect = store::setRoomVisibility,
                position = ExpressivePosition.SINGLE,
            )
        }
    }
}
