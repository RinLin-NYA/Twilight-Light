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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertClassifier
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.LocalUiDensity
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_back
import twilight_light.shared.generated.resources.action_clear
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.search_messages_empty
import twilight_light.shared.generated.resources.search_messages_filter_sender
import twilight_light.shared.generated.resources.search_messages_guide_desc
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
                if (msg.recalled || msg.unverified) return@filter false
                val matchesQuery = q.isEmpty() || MessageAlertClassifier.plainPreview(msg.content, maxLen = 512).lowercase().contains(q)
                val matchesSender = s.isEmpty() ||
                    msg.senderName.lowercase().contains(s) ||
                    (msg.senderId?.lowercase()?.contains(s) == true)
                matchesQuery && matchesSender
            }
            .take(limit)
            .toList()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MessageSearchDialog(
    messages: List<CachedMessageModel>,
    onJumpToMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val isTouch = LocalUiDensity.current.isTouch
    val colorScheme = MaterialTheme.colorScheme
    val keyboardController = LocalSoftwareKeyboardController.current
    val textFieldState = rememberTextFieldState()
    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)
    var senderFilter by remember { mutableStateOf("") }
    var showSenderFilter by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val senderFocusRequester = remember { FocusRequester() }
    val query = textFieldState.text.toString()
    val hasActiveCriteria = query.isNotBlank() || senderFilter.isNotBlank()

    LaunchedEffect(Unit) {
        delay(80)
        try {
            focusRequester.requestFocus()
            keyboardController?.show()
        } catch (_: Exception) {
            // Best-effort initial focus
        }
    }

    LaunchedEffect(showSenderFilter) {
        if (showSenderFilter) {
            delay(60)
            try {
                senderFocusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {
                // Best-effort filter focus
            }
        }
    }

    LaunchedEffect(searchBarState.targetValue) {
        if (isTouch && searchBarState.targetValue == SearchBarValue.Collapsed) {
            onDismiss()
        }
    }

    val results = remember(messages, query, senderFilter) {
        MessageSearchEngine.search(messages, query, senderFilter)
    }

    val inputField: @Composable () -> Unit = {
        SearchBarDefaults.InputField(
            textFieldState = textFieldState,
            searchBarState = searchBarState,
            onSearch = {
                results.firstOrNull()?.let {
                    onJumpToMessage(it.messageId)
                    onDismiss()
                }
            },
            placeholder = {
                Text(
                    text = stringResource(Res.string.search_messages_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                if (isTouch) {
                    TwilightIconButton(
                        onClick = onDismiss,
                        icon = TwilightIcons.ArrowBack,
                        contentDescription = stringResource(Res.string.action_back),
                        compact = true,
                    )
                } else {
                    Icon(
                        imageVector = TwilightIcons.Search,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                    )
                }
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    TwilightIconButton(
                        onClick = { textFieldState.clearText() },
                        icon = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_clear),
                        compact = true,
                    )
                } else if (!isTouch) {
                    TwilightIconButton(
                        onClick = onDismiss,
                        icon = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_close),
                        compact = true,
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
    }

    val bodyContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Lightweight collapsible sender filter chip + result count on the same compact row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val filterActive = showSenderFilter || senderFilter.isNotBlank()
                val filterChipLabel = if (senderFilter.isNotBlank()) {
                    "${stringResource(Res.string.search_messages_filter_sender)}: ${senderFilter.trim()}"
                } else {
                    stringResource(Res.string.search_messages_filter_sender)
                }
                FilterChip(
                    selected = filterActive,
                    onClick = { showSenderFilter = !showSenderFilter },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = colorScheme.surfaceContainer,
                        labelColor = colorScheme.onSurfaceVariant,
                        selectedContainerColor = colorScheme.secondaryContainer,
                        selectedLabelColor = colorScheme.onSecondaryContainer,
                        selectedLeadingIconColor = colorScheme.onSecondaryContainer,
                    ),
                    border = null,
                    leadingIcon = {
                        Icon(
                            imageVector = TwilightIcons.AlternateEmail,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    },
                    trailingIcon = if (senderFilter.isNotBlank()) {
                        {
                            TwilightIconButton(
                                onClick = {
                                    senderFilter = ""
                                    showSenderFilter = false
                                },
                                icon = TwilightIcons.Close,
                                contentDescription = stringResource(Res.string.action_clear),
                                compact = true,
                                iconSize = 14.dp,
                            )
                        }
                    } else {
                        null
                    },
                    label = {
                        Text(
                            text = filterChipLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.handCursor(),
                )

                Spacer(modifier = Modifier.weight(1f))

                if (hasActiveCriteria) {
                    Text(
                        text = stringResource(Res.string.search_messages_results_count, results.size),
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }

            TwilightAnimatedVisibility(
                visible = showSenderFilter,
                expandVertically = true,
                fast = true,
            ) {
                OutlinedTextField(
                    value = senderFilter,
                    onValueChange = { senderFilter = it },
                    placeholder = { Text(stringResource(Res.string.search_messages_sender_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = TwilightIcons.AlternateEmail,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = if (senderFilter.isNotEmpty()) {
                        {
                            TwilightIconButton(
                                onClick = { senderFilter = "" },
                                icon = TwilightIcons.Close,
                                contentDescription = stringResource(Res.string.action_clear),
                                compact = true,
                            )
                        }
                    } else {
                        null
                    },
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                        .focusRequester(senderFocusRequester),
                )
            }

            if (!hasActiveCriteria) {
                // Clean M3E initial guide state when query & sender filter are both blank
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(52.dp),
                        shape = CircleShape,
                        color = colorScheme.secondaryContainer,
                        contentColor = colorScheme.onSecondaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = TwilightIcons.Search,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(Res.string.search_messages_title),
                        color = colorScheme.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(Res.string.search_messages_guide_desc),
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
            } else if (results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.search_messages_empty),
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isTouch) Modifier else Modifier.heightIn(max = 360.dp)),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    itemsIndexed(results, key = { _, it -> it.messageId }) { idx, msg ->
                        TwilightSegmentedListItem(
                            index = idx,
                            count = results.size,
                            onClick = {
                                onJumpToMessage(msg.messageId)
                                onDismiss()
                            },
                            containerColor = colorScheme.surfaceContainer,
                            headlineContent = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = msg.senderName,
                                        color = colorScheme.primary,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = formatSearchTime(msg.createdAtMs),
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            },
                            supportingContent = {
                                Text(
                                    text = MessageAlertClassifier.plainPreview(msg.content, maxLen = 140),
                                    color = colorScheme.onSurface,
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

    if (isTouch) {
        ExpandedFullScreenSearchBar(
            state = searchBarState,
            inputField = inputField,
            colors = SearchBarDefaults.colors(
                containerColor = colorScheme.surfaceContainerHigh,
                dividerColor = colorScheme.outlineVariant,
            ),
        ) {
            bodyContent()
        }
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 40.dp)
                    .widthIn(min = 360.dp, max = 580.dp)
                    .fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = colorScheme.surfaceContainerHigh,
                contentColor = colorScheme.onSurface,
                shadowElevation = 12.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SearchBar(
                        state = searchBarState,
                        inputField = inputField,
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = SearchBarDefaults.colors(
                            containerColor = colorScheme.surfaceContainerHigh,
                            dividerColor = colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider(color = colorScheme.outlineVariant)
                    bodyContent()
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
