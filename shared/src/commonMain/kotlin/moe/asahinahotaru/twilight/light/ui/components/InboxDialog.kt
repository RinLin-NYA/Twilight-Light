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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertKind
import moe.asahinahotaru.twilight.light.protocol.alerts.InboxAlertItem
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.inbox_clear_all
import twilight_light.shared.generated.resources.inbox_empty
import twilight_light.shared.generated.resources.inbox_kind_dm
import twilight_light.shared.generated.resources.inbox_kind_everyone
import twilight_light.shared.generated.resources.inbox_kind_mention
import twilight_light.shared.generated.resources.inbox_kind_offline
import twilight_light.shared.generated.resources.inbox_kind_online
import twilight_light.shared.generated.resources.inbox_kind_reply
import twilight_light.shared.generated.resources.inbox_mark_all_read
import twilight_light.shared.generated.resources.inbox_title
import kotlin.time.Instant

@Composable
fun InboxDialog(
    items: List<InboxAlertItem>,
    onSelectAlert: (InboxAlertItem) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalTwilightColors.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(min = 340.dp, max = 540.dp).fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.elevatedBg,
            border = BorderStroke(1.dp, colors.divider),
            shadowElevation = 14.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = TwilightIcons.Notifications,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(19.dp),
                        )
                        Text(
                            text = stringResource(Res.string.inbox_title),
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (items.any { it.unread }) {
                            TextButton(onClick = onMarkAllRead) {
                                Text(stringResource(Res.string.inbox_mark_all_read))
                            }
                        }
                        if (items.isNotEmpty()) {
                            TextButton(onClick = onClearAll) {
                                Text(stringResource(Res.string.inbox_clear_all), color = colors.textSecondary)
                            }
                        }
                        Icon(
                            imageVector = TwilightIcons.Close,
                            contentDescription = stringResource(Res.string.action_close),
                            tint = colors.textSecondary,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .handCursor()
                                .clickable(onClick = onDismiss)
                                .padding(4.dp),
                        )
                    }
                }

                HorizontalDivider(color = colors.divider)

                if (items.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.inbox_empty),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 22.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(items, key = { it.id }) { alert ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (alert.unread) colors.selectedBg else colors.sidebarBg)
                                    .handCursor()
                                    .clickable {
                                        onSelectAlert(alert)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (alert.unread) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            AlertKindPill(alert.kind)
                                            Text(
                                                text = "${alert.senderName} · ${alert.channelLabel}",
                                                color = colors.textPrimary,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = formatInboxClock(alert.timestampMs),
                                            color = colors.textMuted,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                    Text(
                                        text = alert.preview,
                                        color = colors.textSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingAlertToast(
    alert: InboxAlertItem,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    LaunchedEffect(alert.id) {
        delay(4500L)
        onDismiss()
    }

    Surface(
        modifier = modifier
            .widthIn(min = 260.dp, max = 360.dp)
            .handCursor()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(12.dp),
        color = colors.elevatedBg,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.55f)),
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = TwilightIcons.Notifications,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.padding(top = 2.dp).size(18.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AlertKindPill(alert.kind)
                    Text(
                        text = alert.senderName,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = alert.preview,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = TwilightIcons.Close,
                contentDescription = stringResource(Res.string.action_close),
                tint = colors.textMuted,
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .handCursor()
                    .clickable(onClick = onDismiss)
                    .padding(2.dp),
            )
        }
    }
}

@Composable
private fun AlertKindPill(kind: AlertKind) {
    val colors = LocalTwilightColors.current
    val (label, bg, fg) = when (kind) {
        AlertKind.MENTION -> Triple(stringResource(Res.string.inbox_kind_mention), colors.accentMuted, colors.accent)
        AlertKind.REPLY -> Triple(stringResource(Res.string.inbox_kind_reply), colors.online.copy(alpha = 0.16f), colors.online)
        AlertKind.EVERYONE -> Triple(stringResource(Res.string.inbox_kind_everyone), colors.idle.copy(alpha = 0.2f), colors.idle)
        AlertKind.DIRECT_MESSAGE -> Triple(stringResource(Res.string.inbox_kind_dm), colors.accentMuted, colors.accent)
        AlertKind.PRESENCE_ONLINE -> Triple(stringResource(Res.string.inbox_kind_online), colors.online.copy(alpha = 0.16f), colors.online)
        AlertKind.PRESENCE_OFFLINE -> Triple(stringResource(Res.string.inbox_kind_offline), colors.sidebarBg, colors.textMuted)
        AlertKind.MESSAGE -> Triple("#", colors.sidebarBg, colors.textMuted)
    }
    Text(
        text = label,
        color = fg,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

private fun formatInboxClock(epochMs: Long): String {
    val ldt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    val h = ldt.hour.toString().padStart(2, '0')
    val m = ldt.minute.toString().padStart(2, '0')
    return "$h:$m"
}
