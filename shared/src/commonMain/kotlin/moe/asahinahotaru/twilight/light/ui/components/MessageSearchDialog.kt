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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import moe.asahinahotaru.twilight.light.protocol.alerts.MessageAlertClassifier
import moe.asahinahotaru.twilight.light.protocol.chatroom.ChatUserProfile
import moe.asahinahotaru.twilight.light.storage.repository.CachedMessageModel
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.LocalUseExpandedLayout
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSelectableSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_cancel
import twilight_light.shared.generated.resources.action_clear
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.action_confirm
import twilight_light.shared.generated.resources.member_guest_badge
import twilight_light.shared.generated.resources.search_messages_clear_filters
import twilight_light.shared.generated.resources.search_messages_date_last_30_days
import twilight_light.shared.generated.resources.search_messages_date_last_7_days
import twilight_light.shared.generated.resources.search_messages_date_pick_day
import twilight_light.shared.generated.resources.search_messages_date_pick_range
import twilight_light.shared.generated.resources.search_messages_date_today
import twilight_light.shared.generated.resources.search_messages_date_yesterday
import twilight_light.shared.generated.resources.search_messages_empty
import twilight_light.shared.generated.resources.search_messages_filter_date
import twilight_light.shared.generated.resources.search_messages_filter_sender
import twilight_light.shared.generated.resources.search_messages_guide_desc
import twilight_light.shared.generated.resources.search_messages_hint
import twilight_light.shared.generated.resources.search_messages_results_count
import twilight_light.shared.generated.resources.search_messages_sender_empty_members
import twilight_light.shared.generated.resources.search_messages_sender_history_badge
import twilight_light.shared.generated.resources.search_messages_sender_msg_count
import twilight_light.shared.generated.resources.search_messages_sender_no_member_match
import twilight_light.shared.generated.resources.search_messages_sender_search_hint
import twilight_light.shared.generated.resources.search_messages_title
import twilight_light.shared.generated.resources.status_offline
import twilight_light.shared.generated.resources.visibility_online
import kotlin.time.Clock
import kotlin.time.Instant

data class SearchSenderOption(
    val id: String,
    val displayName: String,
    val username: String = "",
    val avatarUrl: String? = null,
    val isOnline: Boolean = false,
    val isRoomMember: Boolean = true,
    val authenticated: Boolean = false,
    val messageCount: Int = 0,
) {
    val dedupKey: String
        get() = id.trim().takeIf { it.isNotEmpty() } ?: "name:${displayName.trim().lowercase()}"
}

enum class SearchDatePreset {
    TODAY,
    YESTERDAY,
    LAST_7_DAYS,
    LAST_30_DAYS,
}

data class SearchDateFilter(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val preset: SearchDatePreset? = null,
) {
    init {
        require(startDate <= endDate) { "startDate ($startDate) must be <= endDate ($endDate)" }
    }

    fun toEpochRange(timeZone: TimeZone = TimeZone.currentSystemDefault()): Pair<Long, Long> {
        val startMs = startDate.atStartOfDayIn(timeZone).toEpochMilliseconds()
        val endExclusiveMs = endDate.plus(DatePeriod(days = 1)).atStartOfDayIn(timeZone).toEpochMilliseconds()
        return startMs to endExclusiveMs
    }
}

private enum class ActiveSearchFilterPanel {
    NONE,
    SENDER,
    DATE,
}

private enum class DatePickerModalMode {
    SINGLE_DAY,
    DATE_RANGE,
}

object MessageSearchEngine {
    fun dateFilterForPreset(preset: SearchDatePreset, today: LocalDate): SearchDateFilter =
        when (preset) {
            SearchDatePreset.TODAY -> SearchDateFilter(today, today, preset)
            SearchDatePreset.YESTERDAY -> {
                val yesterday = today.minus(DatePeriod(days = 1))
                SearchDateFilter(yesterday, yesterday, preset)
            }
            SearchDatePreset.LAST_7_DAYS -> SearchDateFilter(today.minus(DatePeriod(days = 6)), today, preset)
            SearchDatePreset.LAST_30_DAYS -> SearchDateFilter(today.minus(DatePeriod(days = 29)), today, preset)
        }

    fun buildSenderOptions(
        onlineMembers: List<ChatUserProfile>,
        offlineMembers: List<ChatUserProfile>,
        messages: List<CachedMessageModel>,
    ): List<SearchSenderOption> {
        val msgCounts = HashMap<String, Int>()
        val msgLatestName = HashMap<String, String>()
        val msgLatestAvatar = HashMap<String, String>()
        val msgOrder = LinkedHashSet<String>()

        for (msg in messages) {
            if (msg.recalled || msg.unverified) continue
            val trimmedName = msg.senderName.trim()
            val trimmedId = msg.senderId?.trim().orEmpty()
            if (trimmedName.isEmpty() && trimmedId.isEmpty()) continue
            val key = trimmedId.takeIf { it.isNotEmpty() } ?: "name:${trimmedName.lowercase()}"
            msgCounts[key] = (msgCounts[key] ?: 0) + 1
            if (trimmedName.isNotEmpty()) msgLatestName[key] = trimmedName
            val avatar = msg.senderAvatarUrl?.trim()
            if (!avatar.isNullOrEmpty()) msgLatestAvatar[key] = avatar
            msgOrder += key
        }

        val seenKeys = HashSet<String>()
        val options = mutableListOf<SearchSenderOption>()

        fun addMember(profile: ChatUserProfile, online: Boolean) {
            val name = profile.displayName.trim()
            val id = profile.id.trim()
            if (name.isEmpty() && id.isEmpty()) return
            val key = id.takeIf { it.isNotEmpty() } ?: "name:${name.lowercase()}"
            if (!seenKeys.add(key)) return
            val resolvedName = name.ifEmpty { msgLatestName[key].orEmpty().ifEmpty { id } }
            val resolvedAvatar = profile.avatarUrl?.trim()?.takeIf { it.isNotEmpty() } ?: msgLatestAvatar[key]
            val count = msgCounts[key] ?: msgCounts["name:${resolvedName.lowercase()}"] ?: 0
            options += SearchSenderOption(
                id = id,
                displayName = resolvedName,
                username = profile.username.trim(),
                avatarUrl = resolvedAvatar,
                isOnline = online,
                isRoomMember = true,
                authenticated = profile.authenticated || id.isNotEmpty(),
                messageCount = count,
            )
        }

        for (m in onlineMembers) addMember(m, online = true)
        for (m in offlineMembers) addMember(m, online = false)

        for (key in msgOrder) {
            if (!seenKeys.add(key)) continue
            val isIdKey = !key.startsWith("name:")
            val id = if (isIdKey) key else ""
            val name = msgLatestName[key].orEmpty().ifEmpty { id }
            if (name.isEmpty()) continue
            options += SearchSenderOption(
                id = id,
                displayName = name,
                username = "",
                avatarUrl = msgLatestAvatar[key],
                isOnline = false,
                isRoomMember = false,
                authenticated = id.isNotEmpty(),
                messageCount = msgCounts[key] ?: 0,
            )
        }

        return options.sortedWith(
            compareByDescending<SearchSenderOption> { it.isOnline }
                .thenByDescending { it.isRoomMember }
                .thenByDescending { it.messageCount }
                .thenBy { it.displayName.lowercase() },
        )
    }

    fun filterSenderOptions(
        options: List<SearchSenderOption>,
        query: String,
    ): List<SearchSenderOption> {
        val needle = query.trim().removePrefix("@").lowercase()
        if (needle.isEmpty()) return options
        return options.filter { option ->
            option.displayName.lowercase().contains(needle) ||
                (option.username.isNotBlank() && option.username.lowercase().contains(needle)) ||
                (option.id.isNotBlank() && option.id.lowercase().contains(needle))
        }
    }

    fun search(
        messages: List<CachedMessageModel>,
        query: String,
        senderFilter: String = "",
        senderId: String? = null,
        dateFilter: SearchDateFilter? = null,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
        limit: Int = 100,
    ): List<CachedMessageModel> {
        val q = query.trim().lowercase()
        val s = senderFilter.trim().removePrefix("@").lowercase()
        val exactId = senderId?.trim()?.takeIf { it.isNotEmpty() }
        if (q.isEmpty() && s.isEmpty() && exactId == null && dateFilter == null) return emptyList()
        val dateRange = dateFilter?.toEpochRange(timeZone)

        return messages
            .asReversed()
            .asSequence()
            .filter { msg ->
                if (msg.recalled || msg.unverified) return@filter false
                val matchesQuery = q.isEmpty() ||
                    MessageAlertClassifier.plainPreview(msg.content, maxLen = 512).lowercase().contains(q)
                val matchesSender = when {
                    exactId != null -> {
                        msg.senderId?.trim() == exactId ||
                            (msg.senderId.isNullOrBlank() && s.isNotEmpty() && msg.senderName.trim().lowercase() == s)
                    }
                    s.isNotEmpty() -> {
                        msg.senderName.lowercase().contains(s) ||
                            (msg.senderId?.lowercase()?.contains(s) == true)
                    }
                    else -> true
                }
                val matchesDate = dateRange == null ||
                    (msg.createdAtMs >= dateRange.first && msg.createdAtMs < dateRange.second)
                matchesQuery && matchesSender && matchesDate
            }
            .take(limit)
            .toList()
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun MessageSearchDialog(
    messages: List<CachedMessageModel>,
    onlineMembers: List<ChatUserProfile> = emptyList(),
    offlineMembers: List<ChatUserProfile> = emptyList(),
    onJumpToMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val useSideSheet = LocalUseExpandedLayout.current
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val timeZone = remember { TimeZone.currentSystemDefault() }
    val today = remember(timeZone) {
        Instant.fromEpochMilliseconds(Clock.System.now().toEpochMilliseconds())
            .toLocalDateTime(timeZone)
            .date
    }

    var query by remember { mutableStateOf("") }
    var selectedSender by remember { mutableStateOf<SearchSenderOption?>(null) }
    var senderSearchText by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf<SearchDateFilter?>(null) }
    var activeFilterPanel by remember { mutableStateOf(ActiveSearchFilterPanel.NONE) }
    var activeDatePickerModal by remember { mutableStateOf<DatePickerModalMode?>(null) }

    val focusRequester = remember { FocusRequester() }
    val senderFocusRequester = remember { FocusRequester() }

    val allSenderOptions = remember(onlineMembers, offlineMembers, messages) {
        MessageSearchEngine.buildSenderOptions(onlineMembers, offlineMembers, messages)
    }
    val filteredSenderOptions = remember(allSenderOptions, senderSearchText) {
        MessageSearchEngine.filterSenderOptions(allSenderOptions, senderSearchText)
    }
    val avatarLookup = remember(allSenderOptions) {
        buildMap<String, String> {
            for (opt in allSenderOptions) {
                val url = opt.avatarUrl?.takeIf { it.isNotBlank() } ?: continue
                if (opt.id.isNotBlank()) put(opt.id, url)
                put("name:${opt.displayName.lowercase()}", url)
            }
        }
    }

    val effectiveSenderId = selectedSender?.id?.takeIf { it.isNotBlank() }
    val effectiveSenderText = selectedSender?.displayName ?: senderSearchText
    val hasSenderFilter = selectedSender != null || senderSearchText.isNotBlank()
    val hasDateFilter = dateFilter != null
    val hasActiveCriteria = query.isNotBlank() || hasSenderFilter || hasDateFilter

    LaunchedEffect(Unit) {
        delay(120)
        try {
            focusRequester.requestFocus()
            keyboardController?.show()
        } catch (_: Exception) {
            // Best-effort initial focus
        }
    }

    LaunchedEffect(activeFilterPanel) {
        when (activeFilterPanel) {
            ActiveSearchFilterPanel.SENDER -> {
                delay(80)
                try {
                    senderFocusRequester.requestFocus()
                    keyboardController?.show()
                } catch (_: Exception) {
                    // Best-effort sender input focus
                }
            }
            ActiveSearchFilterPanel.DATE -> {
                keyboardController?.hide()
            }
            ActiveSearchFilterPanel.NONE -> Unit
        }
    }

    val results = remember(messages, query, effectiveSenderText, effectiveSenderId, dateFilter, timeZone) {
        MessageSearchEngine.search(
            messages = messages,
            query = query,
            senderFilter = effectiveSenderText,
            senderId = effectiveSenderId,
            dateFilter = dateFilter,
            timeZone = timeZone,
        )
    }

    val senderChipLabel = when {
        selectedSender != null -> selectedSender!!.displayName
        senderSearchText.isNotBlank() -> senderSearchText.trim()
        else -> stringResource(Res.string.search_messages_filter_sender)
    }

    val dateChipLabel = when (val df = dateFilter) {
        null -> stringResource(Res.string.search_messages_filter_date)
        else -> formatDateFilterChipLabel(df, today.year)
    }

    val searchInputBar: @Composable () -> Unit = {
        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    text = stringResource(Res.string.search_messages_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = TwilightIcons.Search,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    TwilightIconButton(
                        onClick = { query = "" },
                        icon = TwilightIcons.Close,
                        contentDescription = stringResource(Res.string.action_clear),
                        compact = true,
                    )
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colorScheme.surfaceContainerHighest,
                unfocusedContainerColor = colorScheme.surfaceContainerHighest,
                disabledContainerColor = colorScheme.surfaceContainerHighest,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    keyboardController?.hide()
                    results.firstOrNull()?.let {
                        onJumpToMessage(it.messageId)
                        onDismiss()
                    }
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
    }

    val searchBodyContent: @Composable (Modifier) -> Unit = { resultsModifier ->
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Search input field inside pill container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 16.dp,
                        vertical = if (useSideSheet) 10.dp else 4.dp,
                    ),
            ) {
                searchInputBar()
            }

            // Filter chips row (Sender + Date)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val senderChipSelected = hasSenderFilter || activeFilterPanel == ActiveSearchFilterPanel.SENDER
                FilterChip(
                    selected = senderChipSelected,
                    onClick = {
                        activeFilterPanel = if (activeFilterPanel == ActiveSearchFilterPanel.SENDER) {
                            ActiveSearchFilterPanel.NONE
                        } else {
                            ActiveSearchFilterPanel.SENDER
                        }
                    },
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
                    trailingIcon = if (hasSenderFilter) {
                        {
                            TwilightIconButton(
                                onClick = {
                                    selectedSender = null
                                    senderSearchText = ""
                                    if (activeFilterPanel == ActiveSearchFilterPanel.SENDER) {
                                        activeFilterPanel = ActiveSearchFilterPanel.NONE
                                    }
                                },
                                icon = TwilightIcons.Close,
                                contentDescription = stringResource(Res.string.action_clear),
                                compact = true,
                                iconSize = 14.dp,
                            )
                        }
                    } else {
                        {
                            Icon(
                                imageVector = TwilightIcons.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    },
                    label = {
                        Text(
                            text = senderChipLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 160.dp),
                        )
                    },
                    modifier = Modifier.handCursor(),
                )

                val dateChipSelected = hasDateFilter || activeFilterPanel == ActiveSearchFilterPanel.DATE
                FilterChip(
                    selected = dateChipSelected,
                    onClick = {
                        activeFilterPanel = if (activeFilterPanel == ActiveSearchFilterPanel.DATE) {
                            ActiveSearchFilterPanel.NONE
                        } else {
                            ActiveSearchFilterPanel.DATE
                        }
                    },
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
                            imageVector = TwilightIcons.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    },
                    trailingIcon = if (hasDateFilter) {
                        {
                            TwilightIconButton(
                                onClick = {
                                    dateFilter = null
                                    if (activeFilterPanel == ActiveSearchFilterPanel.DATE) {
                                        activeFilterPanel = ActiveSearchFilterPanel.NONE
                                    }
                                },
                                icon = TwilightIcons.Close,
                                contentDescription = stringResource(Res.string.action_clear),
                                compact = true,
                                iconSize = 14.dp,
                            )
                        }
                    } else {
                        {
                            Icon(
                                imageVector = TwilightIcons.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    },
                    label = {
                        Text(
                            text = dateChipLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp),
                        )
                    },
                    modifier = Modifier.handCursor(),
                )
            }

            // Expandable Room Member Selector + Auxiliary Input Panel
            TwilightAnimatedVisibility(
                visible = activeFilterPanel == ActiveSearchFilterPanel.SENDER,
                expandVertically = true,
                fast = true,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.large,
                    color = colorScheme.surfaceContainer,
                    contentColor = colorScheme.onSurface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = senderSearchText,
                            onValueChange = { next ->
                                senderSearchText = next
                                if (selectedSender != null) {
                                    selectedSender = null
                                }
                            },
                            placeholder = {
                                Text(
                                    text = stringResource(Res.string.search_messages_sender_search_hint),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = TwilightIcons.AlternateEmail,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            trailingIcon = if (senderSearchText.isNotEmpty()) {
                                {
                                    TwilightIconButton(
                                        onClick = { senderSearchText = "" },
                                        icon = TwilightIcons.Close,
                                        contentDescription = stringResource(Res.string.action_clear),
                                        compact = true,
                                    )
                                }
                            } else {
                                null
                            },
                            shape = MaterialTheme.shapes.medium,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(senderFocusRequester),
                        )

                        if (allSenderOptions.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.search_messages_sender_empty_members),
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                            )
                        } else if (filteredSenderOptions.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.search_messages_sender_no_member_match),
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp),
                                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                            ) {
                                itemsIndexed(
                                    items = filteredSenderOptions,
                                    key = { _, opt -> opt.dedupKey },
                                ) { idx, option ->
                                    val isSelected = selectedSender?.dedupKey == option.dedupKey
                                    val subtitle = when {
                                        !option.isRoomMember -> stringResource(Res.string.search_messages_sender_history_badge)
                                        !option.authenticated -> stringResource(Res.string.member_guest_badge)
                                        option.username.isNotBlank() &&
                                            !option.username.equals(option.displayName, ignoreCase = true) -> "@${option.username}"
                                        else -> ""
                                    }
                                    TwilightSelectableSegmentedListItem(
                                        index = idx,
                                        count = filteredSenderOptions.size,
                                        selected = isSelected,
                                        onClick = {
                                            if (isSelected) {
                                                selectedSender = null
                                                senderSearchText = ""
                                            } else {
                                                selectedSender = option
                                                senderSearchText = ""
                                                activeFilterPanel = ActiveSearchFilterPanel.NONE
                                                keyboardController?.hide()
                                            }
                                        },
                                        containerColor = colorScheme.surfaceContainerLow,
                                        leadingContent = {
                                            UserAvatar(
                                                displayName = option.displayName,
                                                avatarUrl = option.avatarUrl,
                                                size = 28.dp,
                                                containerColor = colorScheme.primaryContainer,
                                                contentColor = colorScheme.onPrimaryContainer,
                                                contentAlpha = if (option.isOnline) 1f else 0.65f,
                                            )
                                        },
                                        headlineContent = {
                                            Text(
                                                text = option.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        supportingContent = if (subtitle.isNotBlank()) {
                                            {
                                                Text(
                                                    text = subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        trailingContent = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                if (option.messageCount > 0) {
                                                    Text(
                                                        text = stringResource(
                                                            Res.string.search_messages_sender_msg_count,
                                                            option.messageCount,
                                                        ),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                if (option.isRoomMember) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(7.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (option.isOnline) extended.online else colorScheme.outline,
                                                                ),
                                                        )
                                                        Text(
                                                            text = stringResource(
                                                                if (option.isOnline) Res.string.visibility_online else Res.string.status_offline,
                                                            ),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (option.isOnline) extended.online else colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = TwilightIcons.Check,
                                                        contentDescription = null,
                                                        tint = colorScheme.primary,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Expandable Date Filter Panel (Quick Presets + Custom Single Date / Date Range Picker)
            TwilightAnimatedVisibility(
                visible = activeFilterPanel == ActiveSearchFilterPanel.DATE,
                expandVertically = true,
                fast = true,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.large,
                    color = colorScheme.surfaceContainer,
                    contentColor = colorScheme.onSurface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val presets = listOf(
                                SearchDatePreset.TODAY to stringResource(Res.string.search_messages_date_today),
                                SearchDatePreset.YESTERDAY to stringResource(Res.string.search_messages_date_yesterday),
                                SearchDatePreset.LAST_7_DAYS to stringResource(Res.string.search_messages_date_last_7_days),
                                SearchDatePreset.LAST_30_DAYS to stringResource(Res.string.search_messages_date_last_30_days),
                            )
                            presets.forEach { (preset, label) ->
                                val isPresetSelected = dateFilter?.preset == preset
                                FilterChip(
                                    selected = isPresetSelected,
                                    onClick = {
                                        dateFilter = if (isPresetSelected) {
                                            null
                                        } else {
                                            MessageSearchEngine.dateFilterForPreset(preset, today)
                                        }
                                        activeFilterPanel = ActiveSearchFilterPanel.NONE
                                    },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = colorScheme.surfaceContainerLow,
                                        labelColor = colorScheme.onSurface,
                                        selectedContainerColor = colorScheme.primaryContainer,
                                        selectedLabelColor = colorScheme.onPrimaryContainer,
                                    ),
                                    border = null,
                                    label = { Text(label) },
                                    modifier = Modifier.handCursor(),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { activeDatePickerModal = DatePickerModalMode.SINGLE_DAY },
                                modifier = Modifier.weight(1f).handCursor(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = TwilightIcons.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = stringResource(Res.string.search_messages_date_pick_day),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FilledTonalButton(
                                onClick = { activeDatePickerModal = DatePickerModalMode.DATE_RANGE },
                                modifier = Modifier.weight(1f).handCursor(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = TwilightIcons.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = stringResource(Res.string.search_messages_date_pick_range),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Result count + Clear all filters status bar
            if (hasActiveCriteria) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(Res.string.search_messages_results_count, results.size),
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                    if (hasSenderFilter || hasDateFilter) {
                        TextButton(
                            onClick = {
                                selectedSender = null
                                senderSearchText = ""
                                dateFilter = null
                                activeFilterPanel = ActiveSearchFilterPanel.NONE
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.handCursor(),
                        ) {
                            Text(
                                text = stringResource(Res.string.search_messages_clear_filters),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(top = 4.dp),
            )

            // Search results or guide / empty states
            Box(modifier = resultsModifier.fillMaxWidth()) {
                if (!hasActiveCriteria) {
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
                            .padding(vertical = 36.dp, horizontal = 24.dp),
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
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    ) {
                        itemsIndexed(results, key = { _, it -> it.messageId }) { idx, msg ->
                            val resolvedAvatar = msg.senderAvatarUrl?.takeIf { it.isNotBlank() }
                                ?: msg.senderId?.trim()?.let { avatarLookup[it] }
                                ?: avatarLookup["name:${msg.senderName.trim().lowercase()}"]
                            TwilightSegmentedListItem(
                                index = idx,
                                count = results.size,
                                onClick = {
                                    onJumpToMessage(msg.messageId)
                                    onDismiss()
                                },
                                containerColor = colorScheme.surfaceContainer,
                                leadingContent = {
                                    UserAvatar(
                                        displayName = msg.senderName,
                                        avatarUrl = resolvedAvatar,
                                        size = 32.dp,
                                        containerColor = colorScheme.primaryContainer,
                                        contentColor = colorScheme.onPrimaryContainer,
                                    )
                                },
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
                                            text = formatSearchTime(msg.createdAtMs, today.year),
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
    }

    if (!useSideSheet) {
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = colorScheme.surfaceContainerHigh,
            contentColor = colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.86f)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                searchBodyContent(Modifier.weight(1f))
            }
        }
    } else {
        TwilightModalSideSheet(
            onDismiss = onDismiss,
            sheetWidth = 460.dp,
            containerColor = colorScheme.surfaceContainerHigh,
        ) { requestDismiss ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = TwilightIcons.Search,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(Res.string.search_messages_title),
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TwilightIconButton(
                    onClick = requestDismiss,
                    icon = TwilightIcons.Close,
                    contentDescription = stringResource(Res.string.action_close),
                    compact = true,
                )
            }
            searchBodyContent(Modifier.weight(1f))
        }
    }

    // Native Material 3 DatePicker / DateRangePicker Dialogs
    when (activeDatePickerModal) {
        DatePickerModalMode.SINGLE_DAY -> {
            val initialUtcMs = (dateFilter?.startDate ?: today)
                .atStartOfDayIn(TimeZone.UTC)
                .toEpochMilliseconds()
            val pickerState = rememberDatePickerState(
                initialSelectedDateMillis = initialUtcMs,
                initialDisplayedMonthMillis = initialUtcMs,
            )
            DatePickerDialog(
                onDismissRequest = { activeDatePickerModal = null },
                confirmButton = {
                    TextButton(
                        enabled = pickerState.selectedDateMillis != null,
                        onClick = {
                            val utcMs = pickerState.selectedDateMillis
                            if (utcMs != null) {
                                val picked = utcMillisToLocalDate(utcMs)
                                dateFilter = SearchDateFilter(picked, picked, preset = null)
                                activeFilterPanel = ActiveSearchFilterPanel.NONE
                            }
                            activeDatePickerModal = null
                        },
                    ) {
                        Text(stringResource(Res.string.action_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDatePickerModal = null }) {
                        Text(stringResource(Res.string.action_cancel))
                    }
                },
            ) {
                DatePicker(state = pickerState)
            }
        }

        DatePickerModalMode.DATE_RANGE -> {
            val initialStartUtcMs = dateFilter?.startDate?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds()
            val initialEndUtcMs = dateFilter?.endDate?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds()
            val initialMonthUtcMs = (dateFilter?.startDate ?: today)
                .atStartOfDayIn(TimeZone.UTC)
                .toEpochMilliseconds()
            val rangeState = rememberDateRangePickerState(
                initialSelectedStartDateMillis = initialStartUtcMs,
                initialSelectedEndDateMillis = initialEndUtcMs,
                initialDisplayedMonthMillis = initialMonthUtcMs,
            )
            DatePickerDialog(
                onDismissRequest = { activeDatePickerModal = null },
                confirmButton = {
                    TextButton(
                        enabled = rangeState.selectedStartDateMillis != null,
                        onClick = {
                            val startMs = rangeState.selectedStartDateMillis
                            val endMs = rangeState.selectedEndDateMillis ?: startMs
                            if (startMs != null && endMs != null) {
                                val startDate = utcMillisToLocalDate(startMs)
                                val endDate = utcMillisToLocalDate(endMs)
                                val normalizedStart = minOf(startDate, endDate)
                                val normalizedEnd = maxOf(startDate, endDate)
                                dateFilter = SearchDateFilter(normalizedStart, normalizedEnd, preset = null)
                                activeFilterPanel = ActiveSearchFilterPanel.NONE
                            }
                            activeDatePickerModal = null
                        },
                    ) {
                        Text(stringResource(Res.string.action_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDatePickerModal = null }) {
                        Text(stringResource(Res.string.action_cancel))
                    }
                },
            ) {
                DateRangePicker(
                    state = rangeState,
                    title = {
                        Text(
                            text = stringResource(Res.string.search_messages_date_pick_range),
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp),
                        )
                    },
                    headline = {
                        val startStr = rangeState.selectedStartDateMillis?.let {
                            formatFullDate(utcMillisToLocalDate(it))
                        } ?: "----"
                        val endStr = rangeState.selectedEndDateMillis?.let {
                            formatFullDate(utcMillisToLocalDate(it))
                        } ?: "----"
                        Text(
                            text = "$startStr ~ $endStr",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 12.dp),
                        )
                    },
                    showModeToggle = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(500.dp),
                )
            }
        }

        null -> Unit
    }
}

private fun utcMillisToLocalDate(utcMillis: Long): LocalDate =
    Instant.fromEpochMilliseconds(utcMillis).toLocalDateTime(TimeZone.UTC).date

@Composable
private fun formatDateFilterChipLabel(filter: SearchDateFilter, currentYear: Int): String =
    when (filter.preset) {
        SearchDatePreset.TODAY -> stringResource(Res.string.search_messages_date_today)
        SearchDatePreset.YESTERDAY -> stringResource(Res.string.search_messages_date_yesterday)
        SearchDatePreset.LAST_7_DAYS -> stringResource(Res.string.search_messages_date_last_7_days)
        SearchDatePreset.LAST_30_DAYS -> stringResource(Res.string.search_messages_date_last_30_days)
        null -> {
            if (filter.startDate == filter.endDate) {
                formatShortDate(filter.startDate, currentYear)
            } else {
                "${formatShortDate(filter.startDate, currentYear)} ~ ${formatShortDate(filter.endDate, currentYear)}"
            }
        }
    }

private fun formatFullDate(date: LocalDate): String {
    val mo = (date.month.ordinal + 1).toString().padStart(2, '0')
    val d = date.day.toString().padStart(2, '0')
    return "${date.year}-$mo-$d"
}

private fun formatShortDate(date: LocalDate, currentYear: Int): String {
    val mo = (date.month.ordinal + 1).toString().padStart(2, '0')
    val d = date.day.toString().padStart(2, '0')
    return if (date.year == currentYear) "$mo-$d" else "${date.year}-$mo-$d"
}

private fun formatSearchTime(epochMs: Long, currentYear: Int): String {
    val ldt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    val mo = (ldt.month.ordinal + 1).toString().padStart(2, '0')
    val d = ldt.day.toString().padStart(2, '0')
    val h = ldt.hour.toString().padStart(2, '0')
    val m = ldt.minute.toString().padStart(2, '0')
    return if (ldt.year == currentYear) "$mo-$d $h:$m" else "${ldt.year}-$mo-$d $h:$m"
}
