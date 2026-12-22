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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.LocalUiDensity
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSelectableSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_back
import twilight_light.shared.generated.resources.action_clear
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.quick_switcher_empty
import twilight_light.shared.generated.resources.quick_switcher_kind_dm
import twilight_light.shared.generated.resources.quick_switcher_kind_friend
import twilight_light.shared.generated.resources.quick_switcher_kind_managed
import twilight_light.shared.generated.resources.quick_switcher_kind_public
import twilight_light.shared.generated.resources.quick_switcher_kind_server
import twilight_light.shared.generated.resources.quick_switcher_placeholder

enum class QuickSwitcherKind {
    PUBLIC_ROOM,
    MANAGED_ROOM,
    DIRECT_MESSAGE,
    FRIEND,
    SERVER,
}

data class QuickSwitcherItem(
    val id: String,
    val kind: QuickSwitcherKind,
    val title: String,
    val subtitle: String = "",
    val avatarUrl: String? = null,
    val searchTokens: String = "$title $subtitle $id",
)

object QuickSwitcherEngine {
    fun buildItems(state: TwilightUiState): List<QuickSwitcherItem> {
        val result = mutableListOf<QuickSwitcherItem>()

        for (room in state.rooms) {
            result += QuickSwitcherItem(
                id = room.id,
                kind = QuickSwitcherKind.PUBLIC_ROOM,
                title = "#${room.name}",
                subtitle = room.description.ifBlank { room.id },
                searchTokens = "${room.name} ${room.id} ${room.description}",
            )
        }

        if (state.isAuthenticated) {
            val allManaged = (state.myManagedRooms + state.lobbyManagedRooms).distinctBy { it.id }
            for (room in allManaged) {
                result += QuickSwitcherItem(
                    id = room.id,
                    kind = QuickSwitcherKind.MANAGED_ROOM,
                    title = room.name,
                    subtitle = room.description.trim(),
                    searchTokens = "${room.name} ${room.id} ${room.description}",
                )
            }
            for (conv in state.dmConversations) {
                val peerName = conv.peer.displayName.ifBlank { conv.peer.id }
                val handleSubtitle = conv.peer.username
                    .trim()
                    .takeIf { it.isNotBlank() && !it.equals(peerName, ignoreCase = true) }
                    ?.let { "@$it" }
                    .orEmpty()
                result += QuickSwitcherItem(
                    id = conv.id,
                    kind = QuickSwitcherKind.DIRECT_MESSAGE,
                    title = peerName,
                    subtitle = handleSubtitle,
                    avatarUrl = conv.peer.avatarUrl,
                    searchTokens = "$peerName ${conv.peer.username} ${conv.peer.id}",
                )
            }
            val dmPeerIds = state.dmConversations.map { it.peer.id }.toSet()
            for (friend in state.friends.filter { (it.state == "friends" || it.state == "friend") && it.profile.id !in dmPeerIds }) {
                val name = friend.profile.displayName.ifBlank { friend.profile.id }
                val handleSubtitle = friend.profile.username
                    .trim()
                    .takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) }
                    ?.let { "@$it" }
                    .orEmpty()
                result += QuickSwitcherItem(
                    id = friend.profile.id,
                    kind = QuickSwitcherKind.FRIEND,
                    title = name,
                    subtitle = handleSubtitle,
                    avatarUrl = friend.profile.avatarUrl,
                    searchTokens = "$name ${friend.profile.username} ${friend.profile.id}",
                )
            }
        }

        for (server in state.servers) {
            result += QuickSwitcherItem(
                id = server.id,
                kind = QuickSwitcherKind.SERVER,
                title = server.name,
                subtitle = server.chatBaseUrl,
                searchTokens = "${server.name} ${server.chatBaseUrl}",
            )
        }

        return result
    }

    fun filter(items: List<QuickSwitcherItem>, query: String): List<QuickSwitcherItem> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return items.take(24)

        return items
            .mapNotNull { item ->
                val score = matchScore(item, needle)
                if (score > 0) item to score else null
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(24)
    }

    private fun matchScore(item: QuickSwitcherItem, needle: String): Int {
        val titleLower = item.title.lowercase()
        val haystack = item.searchTokens.lowercase()
        if (titleLower == needle || titleLower == "#$needle") return 100
        if (titleLower.startsWith(needle) || titleLower.startsWith("#$needle")) return 80
        if (titleLower.contains(needle)) return 60
        if (haystack.contains(needle)) return 40
        var qi = 0
        for (ch in haystack) {
            if (ch == needle[qi]) {
                qi++
                if (qi == needle.length) return 20
            }
        }
        return 0
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QuickSwitcherDialog(
    state: TwilightUiState,
    onDismiss: () -> Unit,
    onSelect: (QuickSwitcherItem) -> Unit,
) {
    val isTouch = LocalUiDensity.current.isTouch
    val colorScheme = MaterialTheme.colorScheme
    val textFieldState = rememberTextFieldState()
    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)
    val query = textFieldState.text.toString()
    val allItems = remember(
        state.servers,
        state.rooms,
        state.myManagedRooms,
        state.lobbyManagedRooms,
        state.dmConversations,
        state.friends,
        state.isAuthenticated,
    ) {
        QuickSwitcherEngine.buildItems(state)
    }
    val filtered = remember(allItems, query) { QuickSwitcherEngine.filter(allItems, query) }
    var selectedIndex by remember(filtered) { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
            // Best-effort initial focus
        }
    }

    LaunchedEffect(searchBarState.targetValue) {
        if (isTouch && searchBarState.targetValue == SearchBarValue.Collapsed) {
            onDismiss()
        }
    }

    val keyModifier = Modifier.onPreviewKeyEvent { keyEvent ->
        if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (keyEvent.key) {
            Key.Escape -> {
                onDismiss()
                true
            }
            Key.DirectionDown -> {
                if (filtered.isNotEmpty()) {
                    selectedIndex = (selectedIndex + 1) % filtered.size
                }
                true
            }
            Key.DirectionUp -> {
                if (filtered.isNotEmpty()) {
                    selectedIndex = (selectedIndex - 1 + filtered.size) % filtered.size
                }
                true
            }
            Key.Enter, Key.NumPadEnter -> {
                val target = filtered.getOrNull(selectedIndex)
                if (target != null) {
                    onSelect(target)
                }
                true
            }
            else -> false
        }
    }

    val inputField: @Composable () -> Unit = {
        SearchBarDefaults.InputField(
            textFieldState = textFieldState,
            searchBarState = searchBarState,
            onSearch = {
                filtered.getOrNull(selectedIndex)?.let(onSelect)
            },
            placeholder = {
                Text(
                    text = stringResource(Res.string.quick_switcher_placeholder),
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
                        onClick = {
                            textFieldState.clearText()
                            selectedIndex = 0
                        },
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

    val resultsContent: @Composable () -> Unit = {
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(Res.string.quick_switcher_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isTouch) Modifier else Modifier.heightIn(max = 380.dp)),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                itemsIndexed(
                    items = filtered,
                    key = { _, item -> "${item.kind.name}:${item.id}" },
                ) { index, item ->
                    val highlighted = !isTouch && index == selectedIndex
                    val kindLabel = when (item.kind) {
                        QuickSwitcherKind.PUBLIC_ROOM -> stringResource(Res.string.quick_switcher_kind_public)
                        QuickSwitcherKind.MANAGED_ROOM -> stringResource(Res.string.quick_switcher_kind_managed)
                        QuickSwitcherKind.DIRECT_MESSAGE -> stringResource(Res.string.quick_switcher_kind_dm)
                        QuickSwitcherKind.FRIEND -> stringResource(Res.string.quick_switcher_kind_friend)
                        QuickSwitcherKind.SERVER -> stringResource(Res.string.quick_switcher_kind_server)
                    }
                    val kindIcon = when (item.kind) {
                        QuickSwitcherKind.PUBLIC_ROOM -> TwilightIcons.Hash
                        QuickSwitcherKind.MANAGED_ROOM -> TwilightIcons.PublicGlobe
                        QuickSwitcherKind.SERVER -> TwilightIcons.Dns
                        QuickSwitcherKind.DIRECT_MESSAGE, QuickSwitcherKind.FRIEND -> TwilightIcons.AlternateEmail
                    }

                    TwilightSelectableSegmentedListItem(
                        index = index,
                        count = filtered.size,
                        selected = highlighted,
                        onClick = { onSelect(item) },
                        containerColor = colorScheme.surfaceContainer,
                        leadingContent = {
                            if (item.avatarUrl != null ||
                                item.kind == QuickSwitcherKind.DIRECT_MESSAGE ||
                                item.kind == QuickSwitcherKind.FRIEND
                            ) {
                                UserAvatar(
                                    displayName = item.title,
                                    avatarUrl = item.avatarUrl,
                                    size = 32.dp,
                                    containerColor = colorScheme.primaryContainer,
                                    contentColor = colorScheme.onPrimaryContainer,
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.size(32.dp),
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = colorScheme.surfaceContainerHighest,
                                    contentColor = colorScheme.primary,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = kindIcon,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        },
                        headlineContent = {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        supportingContent = if (item.subtitle.isNotBlank()) {
                            {
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            null
                        },
                        trailingContent = {
                            TwilightStatusBadge(
                                text = kindLabel,
                                containerColor = colorScheme.surfaceContainerHighest,
                                contentColor = colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                }
            }
        }
    }

    if (isTouch) {
        ExpandedFullScreenSearchBar(
            state = searchBarState,
            inputField = inputField,
            modifier = keyModifier,
            colors = SearchBarDefaults.colors(
                containerColor = colorScheme.surfaceContainerHigh,
                dividerColor = colorScheme.outlineVariant,
            ),
        ) {
            resultsContent()
        }
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 40.dp)
                    .widthIn(min = 360.dp, max = 560.dp)
                    .fillMaxWidth()
                    .then(keyModifier),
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
                    resultsContent()
                }
            }
        }
    }
}
