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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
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
                    subtitle = room.description.ifBlank { room.id },
                    searchTokens = "${room.name} ${room.id} ${room.description}",
                )
            }
            for (conv in state.dmConversations) {
                val peerName = conv.peer.displayName.ifBlank { conv.peer.id }
                result += QuickSwitcherItem(
                    id = conv.id,
                    kind = QuickSwitcherKind.DIRECT_MESSAGE,
                    title = peerName,
                    subtitle = conv.peer.id,
                    avatarUrl = conv.peer.avatarUrl,
                    searchTokens = "$peerName ${conv.peer.id}",
                )
            }
            val dmPeerIds = state.dmConversations.map { it.peer.id }.toSet()
            for (friend in state.friends.filter { (it.state == "friends" || it.state == "friend") && it.profile.id !in dmPeerIds }) {
                val name = friend.profile.displayName.ifBlank { friend.profile.id }
                result += QuickSwitcherItem(
                    id = friend.profile.id,
                    kind = QuickSwitcherKind.FRIEND,
                    title = name,
                    subtitle = friend.profile.id,
                    avatarUrl = friend.profile.avatarUrl,
                    searchTokens = "$name ${friend.profile.id}",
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
        // Ordered character subsequence match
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

@Composable
fun QuickSwitcherDialog(
    state: TwilightUiState,
    onDismiss: () -> Unit,
    onSelect: (QuickSwitcherItem) -> Unit,
) {
    val palette = LocalTwilightColors.current
    var query by remember { mutableStateOf("") }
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
            // Best-effort focus request
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.elevatedBg,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { keyEvent ->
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
                },
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        selectedIndex = 0
                    },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(Res.string.quick_switcher_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = palette.divider)
                Spacer(Modifier.height(6.dp))

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(Res.string.quick_switcher_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        itemsIndexed(
                            items = filtered,
                            key = { _, item -> "${item.kind.name}:${item.id}" },
                        ) { index, item ->
                            val highlighted = index == selectedIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (highlighted) palette.accentMuted else palette.elevatedBg,
                                    )
                                    .clickable { onSelect(item) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (item.avatarUrl != null || item.kind == QuickSwitcherKind.DIRECT_MESSAGE || item.kind == QuickSwitcherKind.FRIEND) {
                                    UserAvatar(
                                        displayName = item.title,
                                        avatarUrl = item.avatarUrl,
                                        size = 24.dp,
                                        containerColor = palette.sidebarBg,
                                        contentColor = palette.accent,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(palette.sidebarBg),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val glyph = when (item.kind) {
                                            QuickSwitcherKind.PUBLIC_ROOM -> "#"
                                            QuickSwitcherKind.MANAGED_ROOM -> "C"
                                            QuickSwitcherKind.SERVER -> "S"
                                            QuickSwitcherKind.DIRECT_MESSAGE, QuickSwitcherKind.FRIEND -> "@"
                                        }
                                        Text(
                                            text = glyph,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accent,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.subtitle.isNotBlank()) {
                                        Text(
                                            text = item.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                val kindLabel = when (item.kind) {
                                    QuickSwitcherKind.PUBLIC_ROOM -> stringResource(Res.string.quick_switcher_kind_public)
                                    QuickSwitcherKind.MANAGED_ROOM -> stringResource(Res.string.quick_switcher_kind_managed)
                                    QuickSwitcherKind.DIRECT_MESSAGE -> stringResource(Res.string.quick_switcher_kind_dm)
                                    QuickSwitcherKind.FRIEND -> stringResource(Res.string.quick_switcher_kind_friend)
                                    QuickSwitcherKind.SERVER -> stringResource(Res.string.quick_switcher_kind_server)
                                }
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = palette.sidebarBg,
                                ) {
                                    Text(
                                        text = kindLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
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
