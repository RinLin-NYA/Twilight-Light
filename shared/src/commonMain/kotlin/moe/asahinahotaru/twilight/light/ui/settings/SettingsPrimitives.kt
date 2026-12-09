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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors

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

@Composable
fun expressiveAnimatedShape(
    position: ExpressivePosition,
    selected: Boolean = false,
    outerRadius: Dp = 22.dp,
    innerRadius: Dp = 4.dp,
): RoundedCornerShape {
    val reduceMotion = LocalReduceMotion.current
    val spec: AnimationSpec<Dp> = if (reduceMotion) {
        snap()
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
    }
    val topTarget = if (selected || position == ExpressivePosition.SINGLE || position == ExpressivePosition.TOP) {
        outerRadius
    } else {
        innerRadius
    }
    val bottomTarget = if (selected || position == ExpressivePosition.SINGLE || position == ExpressivePosition.BOTTOM) {
        outerRadius
    } else {
        innerRadius
    }
    val top by animateDpAsState(targetValue = topTarget, animationSpec = spec)
    val bottom by animateDpAsState(targetValue = bottomTarget, animationSpec = spec)
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomStart = bottom,
        bottomEnd = bottom,
    )
}

/**
 * Material Design 3 Expressive settings group: accent-colored external section title
 * above tightly spaced (2dp) segmented surface cards.
 */
@Composable
fun ExpressiveSettingsGroup(
    title: String? = null,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalTwilightColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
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
                            color = colors.accent,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = colors.textMuted,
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

internal fun expressiveCardColor(colors: moe.asahinahotaru.twilight.light.ui.theme.TwilightColorTokens): Color =
    if (colors.isDark) colors.sidebarBg else colors.elevatedBg

internal fun expressiveControlColor(colors: moe.asahinahotaru.twilight.light.ui.theme.TwilightColorTokens): Color =
    if (colors.isDark) colors.elevatedBg else colors.sidebarBg

/**
 * Single segmented card inside an [ExpressiveSettingsGroup].
 */
@Composable
fun ExpressiveSettingsItem(
    position: ExpressivePosition = ExpressivePosition.SINGLE,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    containerColor: Color = expressiveCardColor(LocalTwilightColors.current),
    selectedContainerColor: Color = LocalTwilightColors.current.selectedBg,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 14.dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val shape = expressiveAnimatedShape(position = position, selected = selected)
    val bgTarget = when {
        selected -> selectedContainerColor
        onClick != null && enabled && isHovered -> expressiveControlColor(colors)
        else -> containerColor
    }
    val animatedBg by animateColorAsState(targetValue = bgTarget)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (onClick != null && enabled) {
                    Modifier
                        .hoverable(interactionSource)
                        .handCursor()
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = animatedBg,
        tonalElevation = 0.dp,
        border = if (colors.isAmoled && !selected) {
            BorderStroke(0.75.dp, colors.divider.copy(alpha = 0.45f))
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

/**
 * Material Design 3 Expressive settings category row shared by both Desktop navigation pane
 * and Mobile top-level settings menu.
 */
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
    val colors = LocalTwilightColors.current
    val badgeBg by animateColorAsState(
        targetValue = if (selected) colors.accent else iconBadgeColor,
    )
    val resolvedIconTint by animateColorAsState(
        targetValue = if (selected) colors.onAccent else iconTint,
    )

    ExpressiveSettingsItem(
        position = position,
        selected = selected,
        onClick = onClick,
        containerColor = expressiveCardColor(colors),
        selectedContainerColor = colors.selectedBg,
        horizontalPadding = 14.dp,
        verticalPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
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
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = if (selected) colors.onSelected else colors.textPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = if (selected) colors.onSelected.copy(alpha = 0.8f) else colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = TwilightIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * Material Design 3 Expressive segmented toggle card with check thumb icon.
 */
@Composable
fun ExpressiveSwitchItem(
    title: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    position: ExpressivePosition = ExpressivePosition.SINGLE,
    enabled: Boolean = true,
) {
    val colors = LocalTwilightColors.current
    ExpressiveSettingsItem(
        position = position,
        enabled = enabled,
        onClick = { onCheckedChange(!checked) },
        verticalPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 36.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = if (enabled) colors.textPrimary else colors.textMuted,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = if (enabled) onCheckedChange else null,
                enabled = enabled,
                thumbContent = {
                    Icon(
                        imageVector = if (checked) TwilightIcons.Check else TwilightIcons.Close,
                        contentDescription = null,
                        tint = if (checked) colors.accent else colors.elevatedBg,
                        modifier = Modifier.size(13.dp),
                    )
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accent,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.elevatedBg,
                    uncheckedBorderColor = colors.divider,
                ),
            )
        }
    }
}

/**
 * Material Design 3 Expressive selectable option item with animated pill morphing and check badge.
 */
@Composable
fun ExpressiveRadioItem(
    title: String,
    description: String? = null,
    selected: Boolean,
    position: ExpressivePosition = ExpressivePosition.SINGLE,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    ExpressiveSettingsItem(
        position = position,
        selected = selected,
        onClick = onClick,
        selectedContainerColor = colors.selectedBg,
        verticalPadding = 13.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = if (selected) colors.onSelected else colors.textPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                )
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        color = if (selected) colors.onSelected.copy(alpha = 0.8f) else colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.accent else Color.Transparent)
                    .border(
                        width = if (selected) 0.dp else 2.dp,
                        color = if (selected) Color.Transparent else colors.textMuted.copy(alpha = 0.65f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = TwilightIcons.Check,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

/**
 * Material Design 3 Expressive Connected Segmented Button Group (2..3 equal-width options).
 * Outer ends are fully pill-rounded (20dp), inner seams are crisp (4dp), and the active
 * segment morphs to a full pill with accent fill and check icon.
 */
@Composable
fun <T> ExpressiveConnectedButtonGroup(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val spec: AnimationSpec<Dp> = if (reduceMotion) {
        snap()
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isSelected = value == selected
            val interactionSource = remember { MutableInteractionSource() }
            val isHovered by interactionSource.collectIsHoveredAsState()

            val startRadius by animateDpAsState(
                targetValue = if (isSelected || index == 0) 20.dp else 4.dp,
                animationSpec = spec,
            )
            val endRadius by animateDpAsState(
                targetValue = if (isSelected || index == options.lastIndex) 20.dp else 4.dp,
                animationSpec = spec,
            )
            val shape = RoundedCornerShape(
                topStart = startRadius,
                bottomStart = startRadius,
                topEnd = endRadius,
                bottomEnd = endRadius,
            )
            val bgColor by animateColorAsState(
                targetValue = when {
                    isSelected -> colors.accent
                    isHovered -> colors.highestBg
                    else -> expressiveControlColor(colors)
                },
            )
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) colors.onAccent else colors.textPrimary,
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(shape)
                    .background(bgColor)
                    .hoverable(interactionSource)
                    .handCursor()
                    .clickable { onSelect(value) }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = TwilightIcons.Check,
                        contentDescription = null,
                        tint = fgColor,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Text(
                    text = label,
                    color = fgColor,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Material Design 3 Expressive pill wrap group for 4+ options (scales, timestamps, DND presets).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ExpressivePillWrapGroup(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for ((value, label) in options) {
            val isSelected = value == selected
            val interactionSource = remember { MutableInteractionSource() }
            val isHovered by interactionSource.collectIsHoveredAsState()
            val bgColor by animateColorAsState(
                targetValue = when {
                    isSelected -> colors.accent
                    isHovered -> colors.highestBg
                    else -> expressiveControlColor(colors)
                },
            )
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) colors.onAccent else colors.textPrimary,
            )
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(CircleShape)
                    .background(bgColor)
                    .hoverable(interactionSource)
                    .handCursor()
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = TwilightIcons.Check,
                        contentDescription = null,
                        tint = fgColor,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = label,
                    color = fgColor,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ExpressiveCircleIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    containerColor: Color = expressiveCardColor(LocalTwilightColors.current),
    contentColor: Color = LocalTwilightColors.current.textPrimary,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val bg by animateColorAsState(if (isHovered) colors.highestBg else containerColor)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
fun SettingsPreviewSoundPill(
    label: String,
    onClick: () -> Unit,
) {
    val colors = LocalTwilightColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (isHovered) colors.highestBg else expressiveControlColor(colors))
            .hoverable(interactionSource)
            .handCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = TwilightIcons.VolumeUp,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            color = colors.textPrimary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun SettingsMiniTogglePill(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    accentColor: Color = LocalTwilightColors.current.accent,
) {
    val colors = LocalTwilightColors.current
    val bg by animateColorAsState(
        targetValue = if (checked) accentColor.copy(alpha = 0.2f) else expressiveControlColor(colors),
    )
    val fg by animateColorAsState(
        targetValue = if (checked) accentColor else colors.textSecondary,
    )
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .handCursor()
            .clickable(onClick = onToggle)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (checked) {
            Icon(
                imageVector = TwilightIcons.Check,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsVolumeSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val colors = LocalTwilightColors.current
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
            thumbColor = colors.accent,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.highestBg,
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
) {
    val colors = LocalTwilightColors.current
    ExpressiveSettingsItem(position = position) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Text(
                text = valueLabel,
                color = colors.accent,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        SettingsVolumeSlider(
            value = value,
            valueRange = valueRange,
            onValueChange = onValueChange,
        )
    }
}

@Composable
fun ExpressiveExpandableItem(
    title: String,
    summary: String? = null,
    initiallyExpanded: Boolean = false,
    position: ExpressivePosition = ExpressivePosition.SINGLE,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(180),
    )

    ExpressiveSettingsItem(
        position = position,
        onClick = { expanded = !expanded },
        verticalPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!summary.isNullOrBlank()) {
                    Text(
                        text = summary,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = TwilightIcons.ChevronRight,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(rotation),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    }
}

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
    val colors = LocalTwilightColors.current
    val titleColor = if (destructive) colors.danger else colors.textPrimary
    val iconColor = if (destructive) colors.danger else colors.accent
    ExpressiveSettingsItem(
        position = position,
        onClick = onClick,
        verticalPadding = 13.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (destructive) colors.danger.copy(alpha = 0.14f) else colors.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (destructive) iconColor else colors.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = titleColor,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (!trailingText.isNullOrBlank()) {
                Text(
                    text = trailingText,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(expressiveControlColor(colors))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Icon(
                imageVector = TwilightIcons.ChevronRight,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Material Design 3 Expressive setting row with title + optional description on the left
 * and a clean tonal dropdown selector pill + popup menu on the right.
 */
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
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = selectedDisplayOverride
        ?: options.firstOrNull { it.first == selected }?.second
        ?: options.firstOrNull()?.second.orEmpty()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(160),
    )

    ExpressiveSettingsItem(
        position = position,
        enabled = enabled,
        onClick = { if (enabled && options.isNotEmpty()) expanded = true },
        verticalPadding = 14.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = if (enabled) colors.textPrimary else colors.textMuted,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Box {
                val valueColor = when {
                    !enabled -> colors.textMuted
                    accentPill -> colors.danger
                    expanded -> colors.accent
                    else -> colors.textSecondary
                }
                Row(
                    modifier = Modifier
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
                        tint = if (expanded || accentPill) valueColor else colors.textMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation),
                    )
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    for ((value, label) in options) {
                        val isSelected = value == selected
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    color = if (isSelected) colors.onSelected else colors.textPrimary,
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
                                        tint = colors.onSelected,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) colors.selectedBg else Color.Transparent),
                            onClick = {
                                expanded = false
                                onSelect(value)
                            },
                        )
                    }
                }
            }
        }
    }
}
