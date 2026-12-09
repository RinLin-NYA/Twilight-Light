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

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogIndex
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogRegistry
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiEntry
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerEntry
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.emoji_search_placeholder
import twilight_light.shared.generated.resources.picker_tab_emojis
import twilight_light.shared.generated.resources.picker_tab_stickers
import twilight_light.shared.generated.resources.sticker_all_category
import twilight_light.shared.generated.resources.sticker_loading
import twilight_light.shared.generated.resources.sticker_search_placeholder

@Composable
fun StickerPickerPanel(
    stickers: List<StickerEntry>,
    loading: Boolean,
    onSelect: (StickerEntry) -> Unit,
    emojiCatalog: EmojiCatalogIndex = EmojiCatalogRegistry.current,
    onSelectEmoji: (EmojiEntry) -> Unit = {},
    isTouchPlatform: Boolean = false,
    imeHeightDp: Dp = 280.dp,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Stickers, 1 = Emojis
    var query by remember { mutableStateOf("") }
    var selectedStickerCategory by remember { mutableStateOf<String?>(null) }
    var selectedEmojiCategory by remember { mutableStateOf<String?>(null) }
    val categoryRowState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val baseSheetHeight = imeHeightDp.coerceIn(240.dp, 360.dp)
    val expandedSheetHeight = 460.dp
    var expandedSheet by remember { mutableStateOf(false) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(query, isTouchPlatform) {
        if (isTouchPlatform && query.isNotBlank()) {
            expandedSheet = true
        }
    }

    val dragDeltaDp = with(density) { (-dragOffsetPx).toDp() }
    val targetHeight = if (isTouchPlatform) {
        val anchor = if (expandedSheet) expandedSheetHeight else baseSheetHeight
        (anchor + dragDeltaDp).coerceIn(180.dp, 500.dp)
    } else {
        310.dp
    }
    val heightSpec: AnimationSpec<Dp> = if (reduceMotion || dragOffsetPx != 0f) {
        snap()
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    }
    val animatedHeight by animateDpAsState(targetValue = targetHeight, animationSpec = heightSpec)

    val stickerCategories = remember(stickers) {
        val order = EmojiCatalogIndex.STICKER_CATEGORY_ORDER
        stickers.map { it.category }.distinct().sortedWith(
            compareBy<String> { order.indexOf(it.lowercase()).let { idx -> if (idx < 0) 999 else idx } }
                .thenBy { it },
        )
    }
    val filteredStickers = remember(stickers, query, selectedStickerCategory) {
        val q = query.trim().lowercase()
        val matches = stickers.filter { item ->
            (selectedStickerCategory == null || item.category == selectedStickerCategory) &&
                (q.isEmpty() || item.searchKey.contains(q) || EmojiCatalogIndex.stickerCategoryLabel(item.category).lowercase().contains(q))
        }
        if (selectedStickerCategory == null && q.isEmpty()) matches.take(120) else matches
    }

    val emojiCategories = remember(emojiCatalog) { emojiCatalog.categories }
    val filteredEmojis = remember(emojiCatalog, query, selectedEmojiCategory) {
        val q = query.trim()
        when {
            q.isNotEmpty() -> emojiCatalog.search(q, limit = 160)
            selectedEmojiCategory != null -> emojiCatalog.entriesInCategory(selectedEmojiCategory!!)
            else -> emojiCatalog.entries.take(160)
        }
    }

    val panelShape = if (isTouchPlatform) {
        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(22.dp)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(animatedHeight)
            .clip(panelShape)
            .background(colors.elevatedBg)
            .border(1.dp, colors.divider.copy(alpha = 0.55f), panelShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isTouchPlatform) {
            // Draggable MD3E bottom-sheet pill handle (matches IME height, expands on drag up, dismisses on drag down)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { delta ->
                            dragOffsetPx += delta
                        },
                        onDragStopped = {
                            val currentDeltaDp = with(density) { dragOffsetPx.toDp() }
                            when {
                                !expandedSheet && currentDeltaDp > 64.dp && onDismiss != null -> {
                                    onDismiss()
                                }
                                currentDeltaDp < -48.dp -> {
                                    expandedSheet = true
                                }
                                currentDeltaDp > 48.dp -> {
                                    expandedSheet = false
                                }
                            }
                            dragOffsetPx = 0f
                        },
                    )
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colors.textMuted.copy(alpha = 0.55f)),
                )
            }
        }

        // Connected pill tab switcher + search field
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.sidebarBg)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                listOf(
                    0 to stringResource(Res.string.picker_tab_stickers),
                    1 to stringResource(Res.string.picker_tab_emojis),
                ).forEach { (tabIdx, label) ->
                    val sel = activeTab == tabIdx
                    Text(
                        text = label,
                        color = if (sel) colors.onSelected else colors.textSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (sel) colors.selectedBg else Color.Transparent)
                            .handCursor()
                            .clickable { activeTab = tabIdx }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                shape = CircleShape,
                placeholder = {
                    Text(
                        if (activeTab == 0) {
                            stringResource(Res.string.sticker_search_placeholder)
                        } else {
                            stringResource(Res.string.emoji_search_placeholder)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }

        val activeCategories = if (activeTab == 0) stickerCategories else emojiCategories
        if (activeCategories.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CategoryScrollButton(
                    symbol = "‹",
                    enabled = categoryRowState.canScrollBackward,
                    onClick = { coroutineScope.launch { categoryRowState.animateScrollBy(-180f) } },
                )
                LazyRow(
                    state = categoryRowState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(categoryRowState) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Scroll) {
                                        val change = event.changes.firstOrNull() ?: continue
                                        val delta = change.scrollDelta
                                        if (delta.y != 0f && delta.x == 0f) {
                                            change.consume()
                                            coroutineScope.launch {
                                                categoryRowState.scrollBy(delta.y * 48f)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        .pointerInput(categoryRowState) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (down.type != PointerType.Mouse) return@awaitEachGesture
                                var overSlop = 0f
                                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                    change.consume()
                                    overSlop = over
                                } ?: return@awaitEachGesture
                                if (overSlop != 0f) {
                                    coroutineScope.launch { categoryRowState.scrollBy(-overSlop) }
                                }
                                horizontalDrag(drag.id) { change ->
                                    val dx = change.positionChange().x
                                    if (dx != 0f) {
                                        change.consume()
                                        coroutineScope.launch { categoryRowState.scrollBy(-dx) }
                                    }
                                }
                            }
                        },
                ) {
                    item {
                        val isAll = if (activeTab == 0) selectedStickerCategory == null else selectedEmojiCategory == null
                        FilterChip(
                            selected = isAll,
                            onClick = {
                                if (activeTab == 0) selectedStickerCategory = null else selectedEmojiCategory = null
                            },
                            label = { Text(stringResource(Res.string.sticker_all_category)) },
                        )
                    }
                    items(activeCategories) { category ->
                        val isSel = if (activeTab == 0) selectedStickerCategory == category else selectedEmojiCategory == category
                        val label = if (activeTab == 0) {
                            EmojiCatalogIndex.stickerCategoryLabel(category)
                        } else {
                            EmojiCatalogIndex.categoryDisplayLabel(category)
                        }
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                if (activeTab == 0) selectedStickerCategory = category else selectedEmojiCategory = category
                            },
                            label = { Text(label) },
                        )
                    }
                }
                CategoryScrollButton(
                    symbol = "›",
                    enabled = categoryRowState.canScrollForward,
                    onClick = { coroutineScope.launch { categoryRowState.animateScrollBy(180f) } },
                )
            }
        }

        if (activeTab == 0) {
            if (loading && stickers.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.sticker_loading),
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 68.dp),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    items(filteredStickers, key = { it.code }) { sticker ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.sidebarBg)
                                .handCursor()
                                .clickable { onSelect(sticker) }
                                .padding(6.dp),
                        ) {
                            AsyncImage(
                                model = sticker.imageUrl,
                                contentDescription = sticker.label,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(48.dp),
                            )
                            Text(
                                text = sticker.label,
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 46.dp),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                items(filteredEmojis, key = { "${it.category}:${it.shortcode}" }) { emoji ->
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.sidebarBg)
                            .handCursor()
                            .clickable { onSelectEmoji(emoji) }
                            .padding(6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = emoji.url,
                            contentDescription = ":${emoji.shortcode}:",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryScrollButton(
    symbol: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (enabled) colors.sidebarBg else colors.sidebarBg.copy(alpha = 0.35f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            color = if (enabled) colors.textPrimary else colors.textMuted.copy(alpha = 0.45f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}
