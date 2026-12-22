/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.members

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButtonStyle
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import moe.asahinahotaru.twilight.light.ui.theme.MemberListStyle
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.member_guest_badge
import twilight_light.shared.generated.resources.member_mobile_badge
import twilight_light.shared.generated.resources.members_header_online_total
import twilight_light.shared.generated.resources.members_offline_header
import twilight_light.shared.generated.resources.members_online_header
import twilight_light.shared.generated.resources.nav_members

/**
 * Material 3 Expressive member roster card supporting native [TwilightSegmentedListItem]
 * ([MemberListStyle.EXPRESSIVE_CARDS]) and classic compact pill rows ([MemberListStyle.CLASSIC_COMPACT]).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MemberSidebar(
    onlineMembers: List<ChatUserProfile>,
    offlineMembers: List<ChatUserProfile>,
    onMentionMember: (ChatUserProfile) -> Unit,
    memberListStyle: MemberListStyle = MemberListStyle.EXPRESSIVE_CARDS,
    onCloseOverlay: (() -> Unit)? = null,
    isEdgeToEdgeDrawer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val useCards = memberListStyle == MemberListStyle.EXPRESSIVE_CARDS
    val totalMembersCount = onlineMembers.size + offlineMembers.size

    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = if (isEdgeToEdgeDrawer) RectangleShape else MaterialTheme.shapes.large,
        color = colorScheme.surfaceContainerLow,
        contentColor = colorScheme.onSurface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isEdgeToEdgeDrawer) {
                        Modifier.statusBarsPadding().navigationBarsPadding()
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (onCloseOverlay != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (offlineMembers.isNotEmpty()) {
                            stringResource(Res.string.members_header_online_total, onlineMembers.size, totalMembersCount)
                        } else {
                            "${stringResource(Res.string.nav_members)} (${onlineMembers.size})"
                        },
                        color = colorScheme.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TwilightIconButton(
                        onClick = onCloseOverlay,
                        icon = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        style = TwilightIconButtonStyle.TONAL,
                        compact = true,
                    )
                }
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (useCards) ListItemDefaults.SegmentedGap else 2.dp),
            ) {
                item(key = "header-online") {
                    Text(
                        text = stringResource(Res.string.members_online_header, onlineMembers.size),
                        color = colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
                itemsIndexed(
                    items = onlineMembers,
                    key = { _, it -> "on:${it.id.ifBlank { it.displayName }}" },
                ) { idx, member ->
                    MemberEntryRow(
                        member = member,
                        online = true,
                        useCard = useCards,
                        index = idx,
                        count = onlineMembers.size,
                        onClick = { onMentionMember(member) },
                    )
                }

                if (offlineMembers.isNotEmpty()) {
                    item(key = "header-offline") {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(Res.string.members_offline_header, offlineMembers.size),
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                    itemsIndexed(
                        items = offlineMembers,
                        key = { _, it -> "off:${it.id.ifBlank { it.displayName }}" },
                    ) { idx, member ->
                        MemberEntryRow(
                            member = member,
                            online = false,
                            useCard = useCards,
                            index = idx,
                            count = offlineMembers.size,
                            onClick = { onMentionMember(member) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberEntryRow(
    member: ChatUserProfile,
    online: Boolean,
    useCard: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val label = member.displayName.ifBlank { member.id }

    if (useCard) {
        val cardColor = if (online) colorScheme.surfaceContainer else colorScheme.surfaceContainer.copy(alpha = 0.65f)
        TwilightSegmentedListItem(
            index = index,
            count = count,
            onClick = onClick,
            containerColor = cardColor,
            contentColor = if (online) colorScheme.onSurface else colorScheme.onSurfaceVariant,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            leadingContent = {
                MemberAvatarWithDot(
                    label = label,
                    avatarUrl = member.avatarUrl,
                    online = online,
                    cutoutColor = colorScheme.surfaceContainer,
                )
            },
            headlineContent = {
                MemberLabelRow(
                    label = label,
                    member = member,
                    online = online,
                    extendedOnline = extended.online,
                )
            },
        )
    } else {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .handCursor(),
            shape = CircleShape,
            color = Color.Transparent,
            contentColor = if (online) colorScheme.onSurface else colorScheme.onSurfaceVariant,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MemberAvatarWithDot(
                    label = label,
                    avatarUrl = member.avatarUrl,
                    online = online,
                    cutoutColor = colorScheme.surfaceContainerLow,
                )
                MemberLabelRow(
                    label = label,
                    member = member,
                    online = online,
                    extendedOnline = extended.online,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MemberAvatarWithDot(
    label: String,
    avatarUrl: String?,
    online: Boolean,
    cutoutColor: Color,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    Box(modifier = Modifier.size(32.dp)) {
        UserAvatar(
            displayName = label,
            avatarUrl = avatarUrl,
            size = 32.dp,
            containerColor = if (online) colorScheme.primaryContainer else colorScheme.surfaceContainerHighest,
            contentColor = if (online) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
            contentAlpha = if (online) 1f else 0.58f,
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(10.dp)
                .clip(CircleShape)
                .background(if (online) extended.online else colorScheme.outline)
                .border(2.dp, cutoutColor, CircleShape),
        )
    }
}

@Composable
private fun MemberLabelRow(
    label: String,
    member: ChatUserProfile,
    online: Boolean,
    extendedOnline: Color,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            color = if (online) colorScheme.onSurface else colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (online) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (!member.authenticated) {
            TwilightStatusBadge(
                text = stringResource(Res.string.member_guest_badge),
                containerColor = colorScheme.surfaceContainerHighest,
                contentColor = colorScheme.onSurfaceVariant,
                shape = CircleShape,
            )
        }
        if (member.isMobile && online) {
            Text(
                text = stringResource(Res.string.member_mobile_badge),
                color = extendedOnline,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
