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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.domain.state.ProfileCardState
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionCandidate
import moe.asahinahotaru.twilight.light.protocol.chatroom.MentionKind
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightButtonDefaults
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.copyTextToPlatformClipboard
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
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
 * Adaptive Material 3 Expressive User Profile modal (Dialog on desktop, ModalBottomSheet on touch)
 * showing identity details, bio, relationship actions, direct message entry, and quick @mention.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProfileDialog(
    card: ProfileCardState,
    state: TwilightUiState,
    store: TwilightAppStore,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val profile = card.profile
    val selfId = state.activeSlot.accountKey
    val isSelf = profile.id.isNotBlank() && profile.id == selfId
    val canInteractSocial = state.isAuthenticated && profile.authenticated && profile.id.isNotBlank() && !isSelf
    var copiedId by remember(profile.id) { mutableStateOf(false) }

    TwilightAdaptiveModal(
        title = profile.displayName.ifBlank { profile.id },
        subtitle = if (profile.username.isNotBlank()) "@${profile.username}" else null,
        onDismiss = onDismiss,
        maxWidth = 440.dp,
    ) {
        // Profile identity card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = colorScheme.surfaceContainer,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(modifier = Modifier.size(62.dp)) {
                    UserAvatar(
                        displayName = profile.displayName.ifBlank { profile.id },
                        avatarUrl = profile.avatarUrl,
                        size = 60.dp,
                        containerColor = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer,
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (profile.online) extended.online else colorScheme.outline)
                            .border(2.5.dp, colorScheme.surfaceContainer, CircleShape),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TwilightStatusBadge(
                        text = if (profile.authenticated) {
                            stringResource(Res.string.profile_verified_badge)
                        } else {
                            stringResource(Res.string.member_guest_badge)
                        },
                        containerColor = if (profile.authenticated) {
                            colorScheme.primaryContainer
                        } else {
                            colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (profile.authenticated) {
                            colorScheme.onPrimaryContainer
                        } else {
                            colorScheme.onSurfaceVariant
                        },
                        shape = CircleShape,
                    )
                    if (profile.id.isNotBlank()) {
                        TwilightCompactActionChip(
                            label = if (copiedId) {
                                stringResource(Res.string.profile_copied_id)
                            } else {
                                profile.id
                            },
                            icon = if (copiedId) TwilightIcons.Check else TwilightIcons.ContentCopy,
                            selected = copiedId,
                            onClick = {
                                copyTextToPlatformClipboard(profile.id)
                                copiedId = true
                            },
                        )
                    }
                }
            }
        }

        // Bio card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = colorScheme.surfaceContainer,
        ) {
            Text(
                text = profile.bio.ifBlank { stringResource(Res.string.profile_bio_empty) },
                color = if (profile.bio.isNotBlank()) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            )
        }

        // Action buttons
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (canInteractSocial) {
                Button(
                    onClick = { store.openDmWithPeer(profile.id) },
                    shape = CircleShape,
                    modifier = Modifier.handCursor(),
                ) {
                    Icon(
                        imageVector = TwilightIcons.ChatBubble,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(Res.string.dm_send_message))
                }

                when (card.relationshipState) {
                    "friends", "friend" -> {
                        OutlinedButton(
                            onClick = {
                                store.performFriendAction(profile.id, "remove", card.requestId)
                            },
                            colors = TwilightButtonDefaults.destructiveOutlinedColors(),
                            border = TwilightButtonDefaults.destructiveBorder(),
                            shape = CircleShape,
                            modifier = Modifier.handCursor(),
                        ) {
                            Text(stringResource(Res.string.dm_remove_friend))
                        }
                    }
                    "incoming" -> {
                        Button(
                            onClick = {
                                store.performFriendAction(profile.id, "accept", card.requestId)
                            },
                            shape = CircleShape,
                            modifier = Modifier.handCursor(),
                        ) {
                            Text(stringResource(Res.string.dm_accept))
                        }
                        OutlinedButton(
                            onClick = {
                                store.performFriendAction(profile.id, "decline", card.requestId)
                            },
                            colors = TwilightButtonDefaults.destructiveOutlinedColors(),
                            border = TwilightButtonDefaults.destructiveBorder(),
                            shape = CircleShape,
                            modifier = Modifier.handCursor(),
                        ) {
                            Text(stringResource(Res.string.dm_reject))
                        }
                    }
                    "outgoing" -> {
                        OutlinedButton(
                            onClick = {
                                store.performFriendAction(profile.id, "cancel", card.requestId)
                            },
                            shape = CircleShape,
                            modifier = Modifier.handCursor(),
                        ) {
                            Text(stringResource(Res.string.dm_cancel_request))
                        }
                    }
                    else -> {
                        FilledTonalButton(
                            onClick = {
                                store.performFriendAction(profile.id, "request")
                            },
                            shape = CircleShape,
                            modifier = Modifier.handCursor(),
                        ) {
                            Icon(
                                imageVector = TwilightIcons.PersonAdd,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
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
                    shape = CircleShape,
                    modifier = Modifier.handCursor(),
                ) {
                    Icon(
                        imageVector = TwilightIcons.AlternateEmail,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(Res.string.mention_user_action))
                }
            }

            if (!isSelf && profile.id.isNotBlank()) {
                val isWatching = state.alertPreferences.followedMembers.containsKey(profile.id)
                if (isWatching) {
                    FilledTonalButton(
                        onClick = {
                            store.toggleFollowMember(
                                userId = profile.id,
                                displayName = profile.displayName.ifBlank { profile.id },
                            )
                        },
                        shape = CircleShape,
                        modifier = Modifier.handCursor(),
                    ) {
                        Icon(
                            imageVector = TwilightIcons.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(Res.string.profile_following_presence))
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            store.toggleFollowMember(
                                userId = profile.id,
                                displayName = profile.displayName.ifBlank { profile.id },
                            )
                        },
                        shape = CircleShape,
                        modifier = Modifier.handCursor(),
                    ) {
                        Icon(
                            imageVector = TwilightIcons.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(Res.string.profile_follow_presence))
                    }
                }
            }
        }
    }
}
