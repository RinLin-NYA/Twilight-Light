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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.ui.components.UserAvatar
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import moe.asahinahotaru.twilight.light.ui.theme.MemberListStyle
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.member_guest_badge
import twilight_light.shared.generated.resources.member_mobile_badge
import twilight_light.shared.generated.resources.members_offline_header
import twilight_light.shared.generated.resources.members_online_header
import twilight_light.shared.generated.resources.nav_members

/**
 * Material 3 Expressive member roster card supporting both connected segmented cards
 * ([MemberListStyle.EXPRESSIVE_CARDS]) and classic compact rows ([MemberListStyle.CLASSIC_COMPACT]).
 */
@Composable
fun MemberSidebar(
    onlineMembers: List<ChatUserProfile>,
    offlineMembers: List<ChatUserProfile>,
    onMentionMember: (ChatUserProfile) -> Unit,
    memberListStyle: MemberListStyle = MemberListStyle.EXPRESSIVE_CARDS,
    onCloseOverlay: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val useCards = memberListStyle == MemberListStyle.EXPRESSIVE_CARDS

    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(20.dp),
        color = colors.sidebarBg,
        tonalElevation = 0.dp,
        border = if (colors.isAmoled) BorderStroke(1.dp, colors.divider.copy(alpha = 0.45f)) else null,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (onCloseOverlay != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${stringResource(Res.string.nav_members)} (${onlineMembers.size})",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colors.elevatedBg)
                            .handCursor()
                            .clickable(onClick = onCloseOverlay),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = TwilightIcons.Close,
                            contentDescription = stringResource(Res.string.action_close),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (useCards) 2.dp else 1.dp),
            ) {
                item(key = "header-online") {
                    Text(
                        text = stringResource(Res.string.members_online_header, onlineMembers.size),
                        color = colors.accent,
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
                        isFirst = idx == 0,
                        isLast = idx == onlineMembers.lastIndex,
                        onClick = { onMentionMember(member) },
                    )
                }

                if (offlineMembers.isNotEmpty()) {
                    item(key = "header-offline") {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(Res.string.members_offline_header, offlineMembers.size),
                            color = colors.textMuted,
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
                            isFirst = idx == 0,
                            isLast = idx == offlineMembers.lastIndex,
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
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val label = member.displayName.ifBlank { member.id }

    val rowShape = if (useCard) {
        val topRadius = if (isFirst) 18.dp else 5.dp
        val bottomRadius = if (isLast) 18.dp else 5.dp
        RoundedCornerShape(
            topStart = topRadius,
            topEnd = topRadius,
            bottomStart = bottomRadius,
            bottomEnd = bottomRadius,
        )
    } else {
        CircleShape
    }

    val targetBg = when {
        useCard && isHovered -> colors.highestBg
        useCard -> colors.elevatedBg.copy(alpha = if (online) 0.92f else 0.58f)
        isHovered -> colors.hoverBg
        else -> Color.Transparent
    }
    val animatedBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = if (reduceMotion) snap() else tween(140),
    )

    val statusBorderColor = if (useCard) colors.elevatedBg else colors.sidebarBg

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick),
        shape = rowShape,
        color = animatedBg,
        border = if (useCard && colors.isAmoled) {
            BorderStroke(0.75.dp, colors.divider.copy(alpha = 0.45f))
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (useCard) 11.dp else 9.dp,
                    vertical = if (useCard) 8.dp else 6.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(modifier = Modifier.size(32.dp)) {
                UserAvatar(
                    displayName = label,
                    avatarUrl = member.avatarUrl,
                    size = 32.dp,
                    containerColor = if (online) colors.primaryContainer else colors.highestBg,
                    contentColor = if (online) colors.onPrimaryContainer else colors.textMuted,
                    contentAlpha = if (online) 1f else 0.58f,
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (online) colors.online else colors.textMuted)
                        .border(2.dp, statusBorderColor, CircleShape),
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
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.highestBg)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                    if (member.isMobile && online) {
                        Text(
                            text = stringResource(Res.string.member_mobile_badge),
                            color = colors.online,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
