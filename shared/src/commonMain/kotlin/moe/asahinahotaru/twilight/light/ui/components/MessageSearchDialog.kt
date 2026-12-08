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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.search_messages_empty
import twilight_light.shared.generated.resources.search_messages_hint
import twilight_light.shared.generated.resources.search_messages_results_count
import twilight_light.shared.generated.resources.search_messages_sender_hint
import twilight_light.shared.generated.resources.search_messages_title
import kotlin.time.Instant

object MessageSearchEngine {
    fun search(
        messages: List<CachedMessageModel>,
        query: String,
        senderFilter: String = "",
        limit: Int = 100,
    ): List<CachedMessageModel> {
        val q = query.trim().lowercase()
        val s = senderFilter.trim().removePrefix("@").lowercase()
        if (q.isEmpty() && s.isEmpty()) return emptyList()
        return messages
            .asReversed()
            .asSequence()
            .filter { msg ->
                val matchesQuery = q.isEmpty() || msg.content.lowercase().contains(q)
                val matchesSender = s.isEmpty() ||
                    msg.senderName.lowercase().contains(s) ||
                    (msg.senderId?.lowercase()?.contains(s) == true)
                matchesQuery && matchesSender
            }
            .take(limit)
            .toList()
    }
}

@Composable
fun MessageSearchDialog(
    messages: List<CachedMessageModel>,
    onJumpToMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    var query by remember { mutableStateOf("") }
    var senderFilter by remember { mutableStateOf("") }

    val results = remember(messages, query, senderFilter) {
        MessageSearchEngine.search(messages, query, senderFilter)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(min = 340.dp, max = 560.dp).fillMaxWidth(),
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
                            imageVector = TwilightIcons.Search,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(Res.string.search_messages_title),
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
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

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(Res.string.search_messages_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = senderFilter,
                    onValueChange = { senderFilter = it },
                    placeholder = { Text(stringResource(Res.string.search_messages_sender_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (query.isNotBlank() || senderFilter.isNotBlank()) {
                    Text(
                        text = stringResource(Res.string.search_messages_results_count, results.size),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }

                HorizontalDivider(color = colors.divider)

                if (results.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.search_messages_empty),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(results, key = { it.messageId }) { msg ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.sidebarBg)
                                    .handCursor()
                                    .clickable {
                                        onJumpToMessage(msg.messageId)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = msg.senderName,
                                        color = colors.accent,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = formatSearchTime(msg.createdAtMs),
                                        color = colors.textMuted,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                                Text(
                                    text = msg.content.replace(Regex("<\\\$SEKAI:Reply:[^>]*>\\s*"), ""),
                                    color = colors.textPrimary,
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

private fun formatSearchTime(epochMs: Long): String {
    val ldt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    val mo = (ldt.month.ordinal + 1).toString().padStart(2, '0')
    val d = ldt.day.toString().padStart(2, '0')
    val h = ldt.hour.toString().padStart(2, '0')
    val m = ldt.minute.toString().padStart(2, '0')
    return "$mo-$d $h:$m"
}
