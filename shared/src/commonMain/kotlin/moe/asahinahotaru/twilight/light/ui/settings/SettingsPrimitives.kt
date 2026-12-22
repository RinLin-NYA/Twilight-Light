/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightCompactActionChip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightColorAsState
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightDpAsState
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightFloatAsState
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.kit.twilightMorphingShape
import moe.asahinahotaru.twilight.light.ui.theme.settingsCardColor
import moe.asahinahotaru.twilight.light.ui.theme.settingsNestedControlColor

/**
 * Position of an item inside a Material Design 3 Expressive segmented card group.
 */
enum class ExpressivePosition {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM,
}

fun expressivePositionFor(index: Int, count: Int): ExpressivePosition = when {
    count <= 1 -> ExpressivePosition.SINGLE
    index == 0 -> ExpressivePosition.TOP
    index >= count - 1 -> ExpressivePosition.BOTTOM
    else -> ExpressivePosition.MIDDLE
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun expressiveSegmentShapes(position: ExpressivePosition): ListItemShapes {
    val (index, count) = when (position) {
        ExpressivePosition.SINGLE -> 0 to 1
        ExpressivePosition.TOP -> 0 to 3
        ExpressivePosition.MIDDLE -> 1 to 3
        ExpressivePosition.BOTTOM -> 2 to 3
    }
    return ListItemDefaults.segmentedShapes(index = index, count = count)
}

/**
 * Material Design 3 Expressive settings group: primary-colored external section title
 * above tightly spaced ([ListItemDefaults.SegmentedGap]) segmented surface cards.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSettingsGroup(
    title: String? = null,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        if (!title.isNullOrBlank() || trailing != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            text = title,
                            color = colorScheme.primary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (trailing != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        content = trailing,
                    )
                }
            }
        }
        content()
    }
}

/**
 * Custom-body segmented card inside an [ExpressiveSettingsGroup] (for forms, swatches, sliders,
 * and multi-row action blocks). Standard list rows should prefer [ExpressiveCategoryRow],
 * [ExpressiveSwitchItem], [ExpressiveActionRow], or [ExpressiveDropdownItem], which delegate
 * directly to native Material 3 [SegmentedListItem].
 */
@Composable
fun ExpressiveSettingsItem(
    position: ExpressivePosition = ExpressivePosition.SINGLE,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    containerColor: Color = settingsCardColor(),
    selectedContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 14.dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val topTarget = if (selected || position == ExpressivePosition.SINGLE || position == ExpressivePosition.TOP) {
        20.dp
    } else {
        4.dp
    }
    val bottomTarget = if (selected || position == ExpressivePosition.SINGLE || position == ExpressivePosition.BOTTOM) {
        20.dp
    } else {
        4.dp
    }
    val topRadius by animateTwilightDpAsState(targetValue = topTarget, label = "settingsItemTopRadius")
    val bottomRadius by animateTwilightDpAsState(targetValue = bottomTarget, label = "settingsItemBottomRadius")
    val shape = twilightMorphingShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomEnd = bottomRadius,
        bottomStart = bottomRadius,
    )
    val animatedBg by animateTwilightColorAsState(
        targetValue = if (selected) selectedContainerColor else containerColor,
        label = "settingsItemBg",
    )
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val body: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
                .fillMaxWidth()
                .then(if (enabled) Modifier.handCursor() else Modifier),
            shape = shape,
            color = animatedBg,
            contentColor = contentColor,
            tonalElevation = 0.dp,
            content = body,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = animatedBg,
            contentColor = contentColor,
            tonalElevation = 0.dp,
            content = body,
        )
    }
}

/**
 * Material Design 3 Expressive settings category row backed by native [SegmentedListItem],
 * shared by Desktop navigation rail and Mobile top-level settings menu.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveCategoryRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    position: ExpressivePosition,
    selected: Boolean,
    showChevron: Boolean,
    iconBadgeColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val badgeBg by animateTwilightColorAsState(
        targetValue = if (selected) colorScheme.primary else iconBadgeColor,
        label = "categoryBadgeBg",
    )
    val resolvedIconTint by animateTwilightColorAsState(
        targetValue = if (selected) colorScheme.onPrimary else iconTint,
        label = "categoryBadgeTint",
    )
    val colors = ListItemDefaults.segmentedColors(
        containerColor = settingsCardColor(),
        contentColor = colorScheme.onSurface,
        supportingContentColor = colorScheme.onSurfaceVariant,
        leadingContentColor = colorScheme.onSurfaceVariant,
        trailingContentColor = colorScheme.onSurfaceVariant,
        selectedContainerColor = colorScheme.secondaryContainer,
        selectedContentColor = colorScheme.onSecondaryContainer,
        selectedSupportingContentColor = colorScheme.onSecondaryContainer.copy(alpha = 0.82f),
        selectedLeadingContentColor = colorScheme.onSecondaryContainer,
        selectedTrailingContentColor = colorScheme.onSecondaryContainer,
    )

    SegmentedListItem(
        selected = selected,
        onClick = onClick,
        shapes = expressiveSegmentShapes(position),
        modifier = Modifier
            .fillMaxWidth()
            .handCursor(),
        colors = colors,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = resolvedIconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        supportingContent = {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = if (showChevron) {
            {
                Icon(
                    imageVector = TwilightIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Material Design 3 Expressive segmented toggle card backed by toggleable [SegmentedListItem]
 * so the entire row exposes a single accessible toggle target (no nested clickable semantics).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSwitchItem(
    title: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    position: ExpressivePosition = ExpressivePosition.SINGLE,
    enabled: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardColor = settingsCardColor()
    val colors = ListItemDefaults.segmentedColors(
        containerColor = cardColor,
        contentColor = colorScheme.onSurface,
        supportingContentColor = colorScheme.onSurfaceVariant,
        selectedContainerColor = cardColor,
        selectedContentColor = colorScheme.onSurface,
        selectedSupportingContentColor = colorScheme.onSurfaceVariant,
    )

    SegmentedListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        shapes = expressiveSegmentShapes(position),
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.handCursor() else Modifier),
        colors = colors,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        supportingContent = if (!description.isNullOrBlank()) {
            {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        } else {
            null
        },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = {
                    Icon(
                        imageVector = if (checked) TwilightIcons.Check else TwilightIcons.Close,
                        contentDescription = null,
                        tint = if (checked) colorScheme.primary else colorScheme.surfaceContainerHighest,
                        modifier = Modifier.size(13.dp),
                    )
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colorScheme.onPrimary,
                    checkedTrackColor = colorScheme.primary,
                    uncheckedThumbColor = colorScheme.outline,
                    uncheckedTrackColor = colorScheme.surfaceContainerHighest,
                    uncheckedBorderColor = colorScheme.outline,
                ),
            )
        },
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

/**
 * Material Design 3 Expressive segmented action row backed by native [SegmentedListItem].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveActionRow(
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    trailingText: String? = null,
    destructive: Boolean = false,
    position: ExpressivePosition = ExpressivePosition.SINGLE,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val colors = ListItemDefaults.segmentedColors(
        containerColor = settingsCardColor(),
        contentColor = if (destructive) colorScheme.error else colorScheme.onSurface,
        supportingContentColor = colorScheme.onSurfaceVariant,
        leadingContentColor = if (destructive) colorScheme.onErrorContainer else colorScheme.onPrimaryContainer,
        trailingContentColor = colorScheme.onSurfaceVariant,
    )

    SegmentedListItem(
        onClick = onClick,
        shapes = expressiveSegmentShapes(position),
        modifier = Modifier
            .fillMaxWidth()
            .handCursor(),
        colors = colors,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
        leadingContent = if (icon != null) {
            {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(
                            if (destructive) colorScheme.errorContainer else colorScheme.primaryContainer,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (destructive) colorScheme.onErrorContainer else colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            null
        },
        supportingContent = if (!description.isNullOrBlank()) {
            {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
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
                if (!trailingText.isNullOrBlank()) {
                    TwilightStatusBadge(
                        text = trailingText,
                        containerColor = settingsNestedControlColor(),
                        contentColor = colorScheme.onSurfaceVariant,
                        shape = CircleShape,
                    )
                }
                Icon(
                    imageVector = TwilightIcons.ChevronRight,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

/**
 * Material Design 3 Expressive setting row backed by native [SegmentedListItem] and
 * [ExposedDropdownMenuBox] + [ExposedDropdownMenu].
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ExpressiveDropdownItem(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    description: String? = null,
    selectedDisplayOverride: String? = null,
    accentPill: Boolean = false,
    position: ExpressivePosition = ExpressivePosition.SINGLE,
    enabled: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = selectedDisplayOverride
        ?: options.firstOrNull { it.first == selected }?.second
        ?: options.firstOrNull()?.second.orEmpty()
    val chevronRotation by animateTwilightFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        fast = true,
        label = "dropdownChevronRotation",
    )
    val colors = ListItemDefaults.segmentedColors(
        containerColor = settingsCardColor(),
        contentColor = colorScheme.onSurface,
        supportingContentColor = colorScheme.onSurfaceVariant,
        trailingContentColor = colorScheme.onSurfaceVariant,
    )

    SegmentedListItem(
        onClick = { if (enabled && options.isNotEmpty()) expanded = true },
        shapes = expressiveSegmentShapes(position),
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.handCursor() else Modifier),
        colors = colors,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        supportingContent = if (!description.isNullOrBlank()) {
            {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        } else {
            null
        },
        trailingContent = {
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { next ->
                    if (enabled && options.isNotEmpty()) {
                        expanded = next
                    }
                },
            ) {
                val valueColor = when {
                    !enabled -> colorScheme.onSurface.copy(alpha = 0.38f)
                    accentPill -> colorScheme.error
                    expanded -> colorScheme.primary
                    else -> colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .menuAnchor(
                            type = ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                            enabled = false,
                        )
                        .widthIn(max = 188.dp)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = selectedLabel,
                        color = valueColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (expanded || accentPill) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        imageVector = TwilightIcons.ExpandMore,
                        contentDescription = null,
                        tint = valueColor,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation),
                    )
                }

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    matchAnchorWidth = false,
                    shape = MaterialTheme.shapes.medium,
                    containerColor = colorScheme.surfaceContainerHigh,
                ) {
                    for ((value, label) in options) {
                        val isSelected = value == selected
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    color = if (isSelected) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = TwilightIcons.Check,
                                        contentDescription = null,
                                        tint = colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(if (isSelected) colorScheme.secondaryContainer else Color.Transparent)
                                .handCursor(),
                            onClick = {
                                expanded = false
                                onSelect(value)
                            },
                        )
                    }
                }
            }
        },
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun SettingsPreviewSoundPill(
    label: String,
    onClick: () -> Unit,
) {
    TwilightCompactActionChip(
        label = label,
        icon = TwilightIcons.VolumeUp,
        onClick = onClick,
    )
}

@Composable
fun SettingsMiniTogglePill(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    FilterChip(
        selected = checked,
        onClick = onToggle,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
            )
        },
        leadingIcon = if (checked) {
            {
                Icon(
                    imageVector = TwilightIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = settingsNestedControlColor(),
            labelColor = colorScheme.onSurfaceVariant,
            selectedContainerColor = colorScheme.secondaryContainer,
            selectedLabelColor = colorScheme.onSecondaryContainer,
            selectedLeadingIconColor = colorScheme.onSecondaryContainer,
        ),
        border = null,
        modifier = Modifier.handCursor(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsVolumeSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val sliderState = remember(valueRange) {
        SliderState(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            steps = 0,
            trackRange = valueRange,
        )
    }
    LaunchedEffect(value) {
        val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
        if (kotlin.math.abs(sliderState.value - clamped) > 0.005f) {
            sliderState.value = clamped
        }
    }
    Slider(
        state = sliderState,
        onValueChange = { next ->
            sliderState.value = next
            onValueChange(next)
        },
        colors = SliderDefaults.colors(
            thumbColor = colorScheme.primary,
            activeTrackColor = colorScheme.primary,
            inactiveTrackColor = colorScheme.surfaceContainerHighest,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun ExpressiveSliderItem(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    position: ExpressivePosition = ExpressivePosition.SINGLE,
    description: String? = null,
    scaleLabels: Triple<String, String, String>? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    ExpressiveSettingsItem(position = position) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Text(
                text = valueLabel,
                color = colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        SettingsVolumeSlider(
            value = value,
            valueRange = valueRange,
            onValueChange = onValueChange,
        )
        if (scaleLabels != null) {
            val midVal = (valueRange.start + valueRange.endInclusive) / 2f
            val atDefaultMid = kotlin.math.abs(value - midVal) <= (valueRange.endInclusive - valueRange.start) * 0.03f
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = scaleLabels.first,
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .height(4.dp)
                            .background(if (atDefaultMid) colorScheme.primary else colorScheme.outlineVariant),
                    )
                    Text(
                        text = scaleLabels.second,
                        color = if (atDefaultMid) colorScheme.primary else colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (atDefaultMid) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
                Text(
                    text = scaleLabels.third,
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
