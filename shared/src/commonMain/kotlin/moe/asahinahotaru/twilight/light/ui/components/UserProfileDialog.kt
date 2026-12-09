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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import moe.asahinahotaru.twilight.light.domain.state.ProfileCardState
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionKind
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.dm_accept
import twilight_light.shared.generated.resources.dm_add_friend
import twilight_light.shared.generated.resources.dm_cancel_request
import twilight_light.shared.generated.resources.dm_reject
import twilight_light.shared.generated.resources.dm_remove_friend
import twilight_light.shared.generated.resources.dm_send_message
import twilight_light.shared.generated.resources.member_guest_badge
import twilight_light.shared.generated.resources.mention_user_action
import twilight_light.shared.generated.resources.profile_bio_empty
import twilight_light.shared.generated.resources.profile_copied_id
import twilight_light.shared.generated.resources.profile_follow_presence
import twilight_light.shared.generated.resources.profile_following_presence
import twilight_light.shared.generated.resources.profile_verified_badge

/**
 * Clean-room Discord-style User Profile modal showing identity details, bio, relationship actions,
 * direct message entry, and quick @mention insertion.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProfileDialog(
    card: ProfileCardState,
    state: TwilightUiState,
    store: TwilightAppStore,
    onDismiss: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val profile = card.profile
    val selfId = state.activeSlot.accountKey
    val isSelf = profile.id.isNotBlank() && profile.id == selfId
    val canInteractSocial = state.isAuthenticated && profile.authenticated && profile.id.isNotBlank() && !isSelf
    var copiedId by remember(profile.id) { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(min = 310.dp, max = 420.dp).fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.elevatedBg,
            border = BorderStroke(1.dp, colors.divider),
            shadowElevation = 14.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top accent banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(
                            if (profile.authenticated) colors.accent.copy(alpha = 0.28f) else colors.highestBg,
                        ),
                ) {
                    Icon(
                        imageVector = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        tint = colors.textPrimary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colors.frameBg.copy(alpha = 0.55f))
                            .handCursor()
                            .clickable(onClick = onDismiss)
                            .padding(5.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Avatar + Name + Badges
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(modifier = Modifier.size(62.dp)) {
                            UserAvatar(
                                displayName = profile.displayName.ifBlank { profile.id },
                                avatarUrl = profile.avatarUrl,
                                size = 60.dp,
                                containerColor = colors.accentMuted,
                                contentColor = colors.accent,
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (profile.online) colors.online else colors.textMuted)
                                    .border(2.5.dp, colors.elevatedBg, CircleShape),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = profile.displayName.ifBlank { profile.id },
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (profile.username.isNotBlank()) {
                                    Text(
                                        text = "@${profile.username}",
                                        color = colors.textSecondary,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = if (profile.authenticated) {
                                        stringResource(Res.string.profile_verified_badge)
                                    } else {
                                        stringResource(Res.string.member_guest_badge)
                                    },
                                    color = if (profile.authenticated) colors.accent else colors.textMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            if (profile.authenticated) colors.accentMuted else colors.sidebarBg,
                                        )
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }

                    // Bio card
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.sidebarBg,
                        border = BorderStroke(1.dp, colors.divider),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = profile.bio.ifBlank { stringResource(Res.string.profile_bio_empty) },
                                color = if (profile.bio.isNotBlank()) colors.textPrimary else colors.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (profile.id.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.elevatedBg)
                                        .handCursor()
                                        .clickable {
                                            copyTextToPlatformClipboard(profile.id)
                                            copiedId = true
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = profile.id,
                                        color = colors.textMuted,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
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

                    HorizontalDivider(color = colors.divider)

                    // Action buttons
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (canInteractSocial) {
                            Button(
                                onClick = { store.openDmWithPeer(profile.id) },
                            ) {
                                Text(stringResource(Res.string.dm_send_message))
                            }

                            when (card.relationshipState) {
                                "friends", "friend" -> {
                                    OutlinedButton(
                                        onClick = {
                                            store.performFriendAction(profile.id, "remove", card.requestId)
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                                    ) {
                                        Text(stringResource(Res.string.dm_remove_friend))
                                    }
                                }
                                "incoming" -> {
                                    Button(
                                        onClick = {
                                            store.performFriendAction(profile.id, "accept", card.requestId)
                                        },
                                    ) {
                                        Text(stringResource(Res.string.dm_accept))
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            store.performFriendAction(profile.id, "decline", card.requestId)
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                                    ) {
                                        Text(stringResource(Res.string.dm_reject))
                                    }
                                }
                                "outgoing" -> {
                                    OutlinedButton(
                                        onClick = {
                                            store.performFriendAction(profile.id, "cancel", card.requestId)
                                        },
                                    ) {
                                        Text(stringResource(Res.string.dm_cancel_request))
                                    }
                                }
                                else -> {
                                    OutlinedButton(
                                        onClick = {
                                            store.performFriendAction(profile.id, "request")
                                        },
                                    ) {
                                        Text(stringResource(Res.string.dm_add_friend))
                                    }
                                }
                            }
                        }

                        if (state.workspaceSection != WorkspaceSection.DIRECT_MESSAGES) {
                            OutlinedButton(
                                onClick = {
                                    store.insertMentionIntoDraft(
                                        MentionCandidate(
                                            kind = MentionKind.USER,
                                            id = profile.id,
                                            displayName = profile.displayName.ifBlank { profile.id },
                                        ),
                                    )
                                    onDismiss()
                                },
                            ) {
                                Text(stringResource(Res.string.mention_user_action))
                            }
                        }

                        if (!isSelf && profile.id.isNotBlank()) {
                            val isWatching = state.alertPreferences.followedMembers.containsKey(profile.id)
                            OutlinedButton(
                                onClick = {
                                    store.toggleFollowMember(
                                        userId = profile.id,
                                        displayName = profile.displayName.ifBlank { profile.id },
                                    )
                                },
                            ) {
                                Text(
                                    text = stringResource(
                                        if (isWatching) Res.string.profile_following_presence else Res.string.profile_follow_presence,
                                    ),
                                    color = if (isWatching) colors.accent else colors.textPrimary,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}
