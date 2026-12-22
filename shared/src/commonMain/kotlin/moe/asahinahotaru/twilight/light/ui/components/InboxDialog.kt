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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertKind
import moe.asahinahotaru.twilight.light.protocol.alerts.InboxAlertItem
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.LocalUseExpandedLayout
import moe.asahinahotaru.twilight.light.ui.kit.TwilightButtonDefaults
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.inbox_clear_all
import twilight_light.shared.generated.resources.inbox_empty
import twilight_light.shared.generated.resources.inbox_empty_title
import twilight_light.shared.generated.resources.inbox_kind_dm
import twilight_light.shared.generated.resources.inbox_kind_everyone
import twilight_light.shared.generated.resources.inbox_kind_mention
import twilight_light.shared.generated.resources.inbox_kind_offline
import twilight_light.shared.generated.resources.inbox_kind_online
import twilight_light.shared.generated.resources.inbox_kind_reply
import twilight_light.shared.generated.resources.inbox_mark_all_read
import twilight_light.shared.generated.resources.inbox_title
import kotlin.time.Instant

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InboxDialog(
    items: List<InboxAlertItem>,
    onSelectAlert: (InboxAlertItem) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val useSideSheet = LocalUseExpandedLayout.current

    TwilightAdaptiveModal(
        title = stringResource(Res.string.inbox_title),
        headerIcon = TwilightIcons.Notifications,
        onDismiss = onDismiss,
        maxWidth = 540.dp,
        maxBodyHeight = 440.dp,
        scrollableBody = false,
        headerActions = {
            if (items.any { it.unread }) {
                TextButton(onClick = onMarkAllRead) {
                    Text(stringResource(Res.string.inbox_mark_all_read))
                }
            }
            if (items.isNotEmpty()) {
                TextButton(
                    onClick = onClearAll,
                    colors = TwilightButtonDefaults.destructiveTextColors(),
                ) {
                    Text(stringResource(Res.string.inbox_clear_all))
                }
            }
        },
    ) {
        if (items.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                    color = colorScheme.secondaryContainer,
                    contentColor = colorScheme.onSecondaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = TwilightIcons.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(Res.string.inbox_empty_title),
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(Res.string.inbox_empty),
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (useSideSheet) Modifier.weight(1f) else Modifier.heightIn(max = 390.dp)),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                itemsIndexed(items, key = { _, it -> it.id }) { index, alert ->
                    TwilightSegmentedListItem(
                        index = index,
                        count = items.size,
                        onClick = {
                            onSelectAlert(alert)
                            onDismiss()
                        },
                        containerColor = if (alert.unread) {
                            colorScheme.secondaryContainer
                        } else {
                            colorScheme.surfaceContainer
                        },
                        contentColor = if (alert.unread) {
                            colorScheme.onSecondaryContainer
                        } else {
                            colorScheme.onSurface
                        },
                        leadingContent = if (alert.unread) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.primary),
                                )
                            }
                        } else {
                            null
                        },
                        headlineContent = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AlertKindPill(alert.kind)
                                Text(
                                    text = "${alert.senderName} · ${alert.channelLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = formatInboxClock(alert.timestampMs),
                                    color = colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        },
                        supportingContent = {
                            Text(
                                text = alert.preview,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun AlertKindPill(kind: AlertKind) {
    val colorScheme = MaterialTheme.colorScheme
    val useSideSheet = LocalUseExpandedLayout.current
    val extended = LocalTwilightExtendedColors.current
    val (label, bg, fg) = when (kind) {
        AlertKind.MENTION -> Triple(
            stringResource(Res.string.inbox_kind_mention),
            colorScheme.primaryContainer,
            colorScheme.onPrimaryContainer,
        )
        AlertKind.REPLY -> Triple(
            stringResource(Res.string.inbox_kind_reply),
            extended.online.copy(alpha = 0.16f),
            extended.online,
        )
        AlertKind.EVERYONE -> Triple(
            stringResource(Res.string.inbox_kind_everyone),
            extended.idle.copy(alpha = 0.2f),
            extended.idle,
        )
        AlertKind.DIRECT_MESSAGE -> Triple(
            stringResource(Res.string.inbox_kind_dm),
            colorScheme.tertiaryContainer,
            colorScheme.onTertiaryContainer,
        )
        AlertKind.PRESENCE_ONLINE -> Triple(
            stringResource(Res.string.inbox_kind_online),
            extended.online.copy(alpha = 0.16f),
            extended.online,
        )
        AlertKind.PRESENCE_OFFLINE -> Triple(
            stringResource(Res.string.inbox_kind_offline),
            colorScheme.surfaceContainerHighest,
            colorScheme.onSurfaceVariant,
        )
        AlertKind.MESSAGE -> Triple(
            "#",
            colorScheme.surfaceContainerHighest,
            colorScheme.onSurfaceVariant,
        )
    }
    TwilightStatusBadge(
        text = label,
        containerColor = bg,
        contentColor = fg,
    )
}

private fun formatInboxClock(epochMs: Long): String {
    val ldt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    val h = ldt.hour.toString().padStart(2, '0')
    val m = ldt.minute.toString().padStart(2, '0')
    return "$h:$m"
}
