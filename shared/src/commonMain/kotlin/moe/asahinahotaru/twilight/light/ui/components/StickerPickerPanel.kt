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

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogIndex
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiCatalogRegistry
import moe.asahinahotaru.twilight.light.protocol.emoji.EmojiEntry
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerEntry
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightAnimatedVisibility
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButtonStyle
import moe.asahinahotaru.twilight.light.ui.kit.TwilightLoadingIndicator
import moe.asahinahotaru.twilight.light.ui.kit.TwilightTooltip
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.kit.twilightMorphingShape
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_clear
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.emoji_search_placeholder
import twilight_light.shared.generated.resources.picker_tab_emojis
import twilight_light.shared.generated.resources.picker_tab_stickers
import twilight_light.shared.generated.resources.sticker_all_category
import twilight_light.shared.generated.resources.sticker_loading
import twilight_light.shared.generated.resources.sticker_search_placeholder

/**
 * Material 3 Expressive Sticker & Emoji picker:
 * - Touch/mobile: full-width docked bottom tray (~48% viewport height) with 4-column large thumbnails.
 * - Desktop: compact floating popover card with tooltips and captions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StickerPickerPanel(
    stickers: List<StickerEntry>,
    loading: Boolean,
    onSelect: (StickerEntry) -> Unit,
    emojiCatalog: EmojiCatalogIndex = EmojiCatalogRegistry.current,
    onSelectEmoji: (EmojiEntry) -> Unit = {},
    isTouchPlatform: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    var activeTab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val searchState = rememberTextFieldState(initialText = "")
    var selectedStickerCategory by remember { mutableStateOf<String?>(null) }
    var selectedEmojiCategory by remember { mutableStateOf<String?>(null) }
    var longPressedLabel by remember { mutableStateOf<String?>(null) }
    val categoryRowState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(searchState) {
        snapshotFlow { searchState.text.toString() }.collect { current ->
            if (current != query) {
                query = current
            }
        }
    }

    LaunchedEffect(longPressedLabel) {
        if (longPressedLabel != null) {
            delay(1600)
            longPressedLabel = null
        }
    }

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
        twilightMorphingShape(
            topStart = 24.dp,
            topEnd = 24.dp,
            bottomStart = 0.dp,
            bottomEnd = 0.dp,
        )
    } else {
        MaterialTheme.shapes.large
    }

    BoxWithConstraints(modifier = modifier) {
        val sizeModifier = if (isTouchPlatform) {
            val boundedHeight = if (maxHeight != Dp.Infinity) {
                (maxHeight * 0.48f).coerceIn(360.dp, 420.dp).coerceAtMost(maxHeight)
            } else {
                400.dp
            }
            Modifier
                .fillMaxWidth()
                .height(boundedHeight)
        } else {
            Modifier
                .width(400.dp)
                .height(440.dp)
        }

        Surface(
            modifier = sizeModifier,
            shape = panelShape,
            color = colorScheme.surfaceContainerHigh,
            contentColor = colorScheme.onSurface,
            shadowElevation = if (isTouchPlatform) 10.dp else 14.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = 12.dp,
                            vertical = if (isTouchPlatform) 8.dp else 10.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (isTouchPlatform) 6.dp else 8.dp),
                ) {
                    // Compact M3 SingleChoiceSegmentedButtonRow tab switcher + optional close button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val tabs = listOf(
                            stringResource(Res.string.picker_tab_stickers),
                            stringResource(Res.string.picker_tab_emojis),
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (isTouchPlatform) 36.dp else 40.dp),
                        ) {
                            tabs.forEachIndexed { idx, label ->
                                SegmentedButton(
                                    selected = activeTab == idx,
                                    onClick = { activeTab = idx },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                                    modifier = Modifier.handCursor(),
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }

                        if (onDismiss != null) {
                            TwilightIconButton(
                                onClick = onDismiss,
                                icon = TwilightIcons.Close,
                                contentDescription = stringResource(Res.string.action_close),
                                style = TwilightIconButtonStyle.TONAL,
                                compact = true,
                            )
                        }
                    }

                    // Compact pill search bar to maximize vertical room for the sticker/emoji grid
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isTouchPlatform) 38.dp else 40.dp),
                        shape = CircleShape,
                        color = colorScheme.surfaceContainerHighest,
                        contentColor = colorScheme.onSurface,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = TwilightIcons.Search,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (searchState.text.isEmpty()) {
                                    Text(
                                        text = if (activeTab == 0) {
                                            stringResource(Res.string.sticker_search_placeholder)
                                        } else {
                                            stringResource(Res.string.emoji_search_placeholder)
                                        },
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    state = searchState,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
                                    cursorBrush = SolidColor(colorScheme.primary),
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (searchState.text.isNotEmpty()) {
                                TwilightIconButton(
                                    onClick = {
                                        searchState.clearText()
                                        query = ""
                                    },
                                    icon = TwilightIcons.Close,
                                    contentDescription = stringResource(Res.string.action_clear),
                                    compact = true,
                                    iconSize = 15.dp,
                                )
                            }
                        }
                    }

                    // Uniform M3E tonal character/category filter chips + right-edge fade scrim
                    val activeCategories = if (activeTab == 0) stickerCategories else emojiCategories
                    if (activeCategories.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (!isTouchPlatform) {
                                TwilightIconButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            if (reduceMotion) {
                                                categoryRowState.scrollBy(-180f)
                                            } else {
                                                categoryRowState.animateScrollBy(-180f)
                                            }
                                        }
                                    },
                                    icon = TwilightIcons.ChevronLeft,
                                    contentDescription = null,
                                    tooltip = null,
                                    enabled = categoryRowState.canScrollBackward,
                                    compact = true,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                LazyRow(
                                    state = categoryRowState,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    contentPadding = PaddingValues(end = 24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxSize()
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
                                        PickerCategoryChip(
                                            label = stringResource(Res.string.sticker_all_category),
                                            selected = isAll,
                                            onClick = {
                                                if (activeTab == 0) selectedStickerCategory = null else selectedEmojiCategory = null
                                            },
                                        )
                                    }
                                    items(activeCategories) { category ->
                                        val isSel = if (activeTab == 0) selectedStickerCategory == category else selectedEmojiCategory == category
                                        val label = if (activeTab == 0) {
                                            EmojiCatalogIndex.stickerCategoryLabel(category)
                                        } else {
                                            EmojiCatalogIndex.categoryDisplayLabel(category)
                                        }
                                        PickerCategoryChip(
                                            label = label,
                                            selected = isSel,
                                            onClick = {
                                                if (activeTab == 0) selectedStickerCategory = category else selectedEmojiCategory = category
                                            },
                                        )
                                    }
                                }
                                if (categoryRowState.canScrollForward) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .width(28.dp)
                                            .fillMaxHeight()
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        colorScheme.surfaceContainerHigh.copy(alpha = 0f),
                                                        colorScheme.surfaceContainerHigh,
                                                    ),
                                                ),
                                            ),
                                    )
                                }
                            }
                            if (!isTouchPlatform) {
                                TwilightIconButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            if (reduceMotion) {
                                                categoryRowState.scrollBy(180f)
                                            } else {
                                                categoryRowState.animateScrollBy(180f)
                                            }
                                        }
                                    },
                                    icon = TwilightIcons.ChevronRight,
                                    contentDescription = null,
                                    tooltip = null,
                                    enabled = categoryRowState.canScrollForward,
                                    compact = true,
                                )
                            }
                        }
                    }

                    // Sticker or Emoji Grid
                    if (activeTab == 0) {
                        if (loading && stickers.isEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                TwilightLoadingIndicator(size = 32.dp)
                                Text(
                                    text = stringResource(Res.string.sticker_loading),
                                    color = colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = if (isTouchPlatform) GridCells.Fixed(4) else GridCells.Adaptive(minSize = 68.dp),
                                contentPadding = PaddingValues(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(if (isTouchPlatform) 8.dp else 6.dp),
                                verticalArrangement = Arrangement.spacedBy(if (isTouchPlatform) 8.dp else 6.dp),
                                modifier = Modifier.fillMaxWidth().weight(1f),
                            ) {
                                items(filteredStickers, key = { it.code }) { sticker ->
                                    TwilightTooltip(tooltip = sticker.label) {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(MaterialTheme.shapes.small)
                                                .handCursor()
                                                .combinedClickable(
                                                    onClick = { onSelect(sticker) },
                                                    onLongClick = { longPressedLabel = sticker.label },
                                                ),
                                            shape = MaterialTheme.shapes.small,
                                            color = colorScheme.surfaceContainer,
                                            contentColor = colorScheme.onSurfaceVariant,
                                        ) {
                                            if (isTouchPlatform) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    AsyncImage(
                                                        model = sticker.imageUrl,
                                                        contentDescription = sticker.label,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.size(68.dp),
                                                    )
                                                }
                                            } else {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier.padding(6.dp),
                                                ) {
                                                    AsyncImage(
                                                        model = sticker.imageUrl,
                                                        contentDescription = sticker.label,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.size(48.dp),
                                                    )
                                                    Text(
                                                        text = sticker.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 44.dp),
                            contentPadding = PaddingValues(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        ) {
                            items(filteredEmojis, key = { "${it.category}:${it.shortcode}" }) { emoji ->
                                TwilightTooltip(tooltip = ":${emoji.shortcode}:") {
                                    Surface(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .handCursor()
                                            .combinedClickable(
                                                onClick = { onSelectEmoji(emoji) },
                                                onLongClick = { longPressedLabel = ":${emoji.shortcode}:" },
                                            ),
                                        shape = MaterialTheme.shapes.small,
                                        color = colorScheme.surfaceContainer,
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(6.dp),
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
                }

                // Lightweight long-press sticker/emoji name preview pill on touch
                TwilightAnimatedVisibility(
                    visible = longPressedLabel != null,
                    fast = true,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.inverseSurface,
                        contentColor = colorScheme.inverseOnSurface,
                        shadowElevation = 4.dp,
                    ) {
                        Text(
                            text = longPressedLabel.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colorScheme.surfaceContainer,
            labelColor = colorScheme.onSurfaceVariant,
            selectedContainerColor = colorScheme.secondaryContainer,
            selectedLabelColor = colorScheme.onSecondaryContainer,
        ),
        border = null,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        },
        modifier = Modifier
            .height(30.dp)
            .handCursor(),
    )
}
