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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.member_guest_badge
import twilight_light.shared.generated.resources.member_mobile_badge
import twilight_light.shared.generated.resources.members_offline_header
import twilight_light.shared.generated.resources.members_online_header
import twilight_light.shared.generated.resources.nav_members

/**
 * 16dp rounded Discord-style member roster card with Online / Offline sections,
 * presence dots on avatars, identity badges, hover states, and click-to-mention.
 */
@Composable
fun MemberSidebar(
    onlineMembers: List<ChatUserProfile>,
    offlineMembers: List<ChatUserProfile>,
    onMentionMember: (ChatUserProfile) -> Unit,
    onCloseOverlay: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current

    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(16.dp),
        color = colors.sidebarBg,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                        text = "${stringResource(Res.string.nav_members)} (${onlineMembers.size})",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Icon(
                        imageVector = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .handCursor()
                            .clickable(onClick = onCloseOverlay),
                    )
                }
                HorizontalDivider(color = colors.divider.copy(alpha = 0.6f))
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item(key = "header-online") {
                    Text(
                        text = stringResource(Res.string.members_online_header, onlineMembers.size).uppercase(),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    )
                }
                items(onlineMembers, key = { "on:${it.id.ifBlank { it.displayName }}" }) { member ->
                    MemberEntryRow(
                        member = member,
                        online = true,
                        onClick = { onMentionMember(member) },
                    )
                }

                if (offlineMembers.isNotEmpty()) {
                    item(key = "header-offline") {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(Res.string.members_offline_header, offlineMembers.size).uppercase(),
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        )
                    }
                    items(offlineMembers, key = { "off:${it.id.ifBlank { it.displayName }}" }) { member ->
                        MemberEntryRow(
                            member = member,
                            online = false,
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
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val label = member.displayName.ifBlank { member.id }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isHovered) colors.hoverBg else Color.Transparent)
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.size(32.dp)) {
            UserAvatar(
                displayName = label,
                avatarUrl = member.avatarUrl,
                size = 32.dp,
                containerColor = if (online) colors.accentMuted else colors.elevatedBg,
                contentColor = if (online) colors.accent else colors.textMuted,
                contentAlpha = if (online) 1f else 0.55f,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (online) colors.online else colors.textMuted)
                    .border(2.dp, colors.sidebarBg, CircleShape),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = label,
                    color = if (online) colors.textPrimary else colors.textMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (online) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!member.authenticated) {
                    Text(
                        text = stringResource(Res.string.member_guest_badge),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.elevatedBg)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
                if (member.isMobile && online) {
                    Text(
                        text = stringResource(Res.string.member_mobile_badge),
                        color = colors.online,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}
