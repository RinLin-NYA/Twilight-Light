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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.LocalUiDensity
import moe.asahinahotaru.twilight.light.ui.kit.LocalUseExpandedLayout
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSelectableSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightFloatAsState
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.kit.twilightSideSheetShape
import moe.asahinahotaru.twilight.light.ui.kit.twilightSlideInFromEnd
import moe.asahinahotaru.twilight.light.ui.kit.twilightSlideOutToEnd
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.settingsCanvasColor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_close

/**
 * Unified Material Design 3 Expressive modal dialog backed by native [BasicAlertDialog],
 * following official M3 dialog anatomy:
 * - `28.dp` (`shapes.extraLarge`) container with [AlertDialogDefaults.containerColor]
 * - Centered `24.dp` secondary-tinted hero icon (when [headerIcon] is provided)
 * - Standard `headlineSmall` title + `bodyMedium` supporting subtitle (no custom icon box or
 *   top-right close button chrome)
 * - `24.dp` perimeter spacing and standard M3 bottom action row
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TwilightModalDialog(
    title: String,
    subtitle: String? = null,
    headerIcon: ImageVector? = null,
    onDismiss: () -> Unit,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    minWidth: Dp = 340.dp,
    maxWidth: Dp = 520.dp,
    maxBodyHeight: Dp = 500.dp,
    scrollableBody: Boolean = true,
    headerActions: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(min = minWidth, max = maxWidth)
                .fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = AlertDialogDefaults.containerColor,
            contentColor = colorScheme.onSurface,
            tonalElevation = AlertDialogDefaults.TonalElevation,
            shadowElevation = 6.dp,
        ) {
            TwilightModalBodyLayout(
                title = title,
                subtitle = subtitle,
                headerIcon = headerIcon,
                centerHeader = headerIcon != null && headerActions == null,
                showDefaultCloseAction = footer == null && (dismissOnClickOutside || dismissOnBackPress),
                onDismiss = onDismiss,
                maxBodyHeight = maxBodyHeight,
                scrollableBody = scrollableBody,
                headerActions = headerActions,
                footer = footer,
                content = content,
            )
        }
    }
}

/**
 * Material Design 3 Expressive Modal Side Sheet for large screens (tablets/foldables) and desktop:
 * - Slides in smoothly from the trailing (right) edge with `28.dp` rounded start corners.
 * - Clicking outside the sheet, pressing `Esc` / Back, or invoking `requestDismiss` animates
 *   the drawer out smoothly before notifying [onDismiss].
 */
@Composable
fun TwilightModalSideSheet(
    onDismiss: () -> Unit,
    sheetWidth: Dp = 440.dp,
    containerColor: Color = AlertDialogDefaults.containerColor,
    content: @Composable ColumnScope.(requestDismiss: () -> Unit) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(reduceMotion) }
    var dismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
    }

    fun requestDismiss() {
        if (dismissing) return
        dismissing = true
        if (reduceMotion) {
            onDismiss()
        } else {
            visible = false
            scope.launch {
                delay(150L)
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = ::requestDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::requestDismiss,
                ),
        ) {
            val resolvedWidth = minOf(sheetWidth, maxWidth * 0.92f)
            AnimatedVisibility(
                visible = visible,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = twilightSlideInFromEnd(),
                exit = twilightSlideOutToEnd(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(resolvedWidth)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    shape = twilightSideSheetShape(),
                    color = containerColor,
                    contentColor = colorScheme.onSurface,
                    tonalElevation = AlertDialogDefaults.TonalElevation,
                    shadowElevation = 8.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .imePadding(),
                    ) {
                        content(::requestDismiss)
                    }
                }
            }
        }
    }
}

/**
 * Adaptive Material 3 Expressive drawer/sheet:
 * - On expanded screens (tablets/foldables `>= 840.dp` and desktop `>= 600.dp`): renders a
 *   right-edge [TwilightModalSideSheet] with full-height body and docked footer.
 * - On compact mobile viewports: renders a native [ModalBottomSheet] with drag handle and bottom safe insets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TwilightAdaptiveModal(
    title: String,
    subtitle: String? = null,
    headerIcon: ImageVector? = null,
    onDismiss: () -> Unit,
    minWidth: Dp = 340.dp,
    maxWidth: Dp = 520.dp,
    maxBodyHeight: Dp = 500.dp,
    scrollableBody: Boolean = true,
    headerActions: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val useSideSheet = LocalUseExpandedLayout.current
    val colorScheme = MaterialTheme.colorScheme

    if (useSideSheet) {
        val sideWidth = maxWidth.coerceIn(400.dp, 580.dp)
        TwilightModalSideSheet(
            onDismiss = onDismiss,
            sheetWidth = sideWidth,
            containerColor = AlertDialogDefaults.containerColor,
        ) { requestDismiss ->
            // Material 3 Side Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (headerIcon != null) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = AlertDialogDefaults.iconContentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        color = AlertDialogDefaults.titleContentColor,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = AlertDialogDefaults.textContentColor,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (headerActions != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        content = headerActions,
                    )
                }
                TwilightIconButton(
                    onClick = requestDismiss,
                    icon = TwilightIcons.Close,
                    contentDescription = stringResource(Res.string.action_close),
                    compact = true,
                )
            }

            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Full-height scrollable or lazy body
            val bodyModifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .then(if (scrollableBody) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 24.dp, vertical = 16.dp)

            Column(
                modifier = bodyModifier,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )

            // Docked bottom action footer when provided
            if (footer != null) {
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    content = footer,
                )
            }
        }
        return
    }

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = AlertDialogDefaults.containerColor,
        contentColor = colorScheme.onSurface,
    ) {
        Box(
            modifier = Modifier
                .navigationBarsPadding()
                .imePadding(),
        ) {
            TwilightModalBodyLayout(
                title = title,
                subtitle = subtitle,
                headerIcon = headerIcon,
                centerHeader = false,
                showDefaultCloseAction = false,
                onDismiss = onDismiss,
                maxBodyHeight = maxBodyHeight,
                scrollableBody = scrollableBody,
                headerActions = headerActions,
                footer = footer,
                topPadding = 4.dp,
                content = content,
            )
        }
    }
}

@Composable
private fun TwilightModalBodyLayout(
    title: String,
    subtitle: String?,
    headerIcon: ImageVector?,
    centerHeader: Boolean,
    showDefaultCloseAction: Boolean,
    onDismiss: () -> Unit,
    maxBodyHeight: Dp,
    scrollableBody: Boolean,
    headerActions: (@Composable RowScope.() -> Unit)?,
    footer: (@Composable RowScope.() -> Unit)?,
    topPadding: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topPadding, bottom = 20.dp),
    ) {
        // Authentic Material 3 Dialog Header (centered hero icon + headlineSmall, or start-aligned title)
        if (centerHeader) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (headerIcon != null) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = AlertDialogDefaults.iconContentColor,
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .size(24.dp),
                    )
                }
                Text(
                    text = title,
                    color = AlertDialogDefaults.titleContentColor,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = AlertDialogDefaults.textContentColor,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (headerIcon != null) {
                        Icon(
                            imageVector = headerIcon,
                            contentDescription = null,
                            tint = AlertDialogDefaults.iconContentColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        text = title,
                        color = AlertDialogDefaults.titleContentColor,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (headerActions != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            content = headerActions,
                        )
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = AlertDialogDefaults.textContentColor,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Scrollable or lazy body (weight(fill = false) ensures footer stays visible on short viewports)
        val bodyModifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(max = maxBodyHeight)
            .then(if (scrollableBody) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = 24.dp)

        Column(
            modifier = bodyModifier,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )

        // Material 3 bottom action row
        if (footer != null || showDefaultCloseAction) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (footer != null) {
                    footer()
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.handCursor(),
                    ) {
                        Text(stringResource(Res.string.action_close))
                    }
                }
            }
        }
    }
}

/**
 * Material 3 Expressive single-choice descriptive option item backed by native
 * [TwilightSelectableSegmentedListItem] and [RadioButton].
 */
@Composable
fun ModalOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    badge: String? = null,
    index: Int = 0,
    count: Int = 1,
) {
    TwilightSelectableSegmentedListItem(
        index = index,
        count = count,
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        leadingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RadioButton(
                    selected = selected,
                    onClick = null,
                    enabled = enabled,
                )
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        },
        headlineContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!badge.isNullOrBlank()) {
                    TwilightStatusBadge(text = badge)
                }
            }
        },
        supportingContent = {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
            )
        },
    )
}

/**
 * Official Material Design 3 Expressive adaptive sheet for complex multi-section
 * or multi-tab management forms:
 * - On compact mobile viewports: renders a full-width M3E [ModalBottomSheet] drawer with drag
 *   handle, compact header + trailing primary action, optional sticky M3 tab bar, scrollable
 *   `settingsCanvasColor()` content, and safe navigation/IME insets.
 * - On expanded large screens & desktop: renders a spacious right-edge [TwilightModalSideSheet]
 *   with matching `settingsCanvasColor()` surface, optional sticky M3 tab bar, full-height body,
 *   and docked bottom action footer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TwilightFullScreenDialog(
    title: String,
    subtitle: String? = null,
    headerIcon: ImageVector? = null,
    onDismiss: () -> Unit,
    desktopMaxWidth: Dp = 520.dp,
    desktopMaxBodyHeight: Dp = 540.dp,
    scrollableBody: Boolean = true,
    topBarActions: (@Composable RowScope.() -> Unit)? = null,
    desktopFooter: (@Composable RowScope.() -> Unit)? = null,
    stickyHeader: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val useSideSheet = LocalUseExpandedLayout.current
    val colorScheme = MaterialTheme.colorScheme
    val canvasColor = settingsCanvasColor()

    if (!useSideSheet) {
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = canvasColor,
            contentColor = colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!scrollableBody) Modifier.fillMaxHeight(0.82f) else Modifier)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (headerIcon != null) {
                        Icon(
                            imageVector = headerIcon,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = title,
                            color = colorScheme.onSurface,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    topBarActions?.invoke(this)
                }

                if (stickyHeader != null) {
                    stickyHeader()
                } else {
                    HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
                }

                if (scrollableBody) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        content = content,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        content = content,
                    )
                }
            }
        }
    } else {
        TwilightModalSideSheet(
            onDismiss = onDismiss,
            sheetWidth = desktopMaxWidth.coerceIn(440.dp, 560.dp),
            containerColor = canvasColor,
        ) { requestDismiss ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (headerIcon != null) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        color = colorScheme.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                topBarActions?.invoke(this)
                TwilightIconButton(
                    onClick = requestDismiss,
                    icon = TwilightIcons.Close,
                    contentDescription = stringResource(Res.string.action_close),
                    compact = true,
                )
            }

            if (stickyHeader != null) {
                stickyHeader()
            } else {
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
            }

            if (scrollableBody) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    content = content,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    content = content,
                )
            }

            if (desktopFooter != null) {
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    content = desktopFooter,
                )
            }
        }
    }
}

/**
 * Material 3 Expressive primary tab bar with a zero-lag draw-phase **Elastic pill indicator**:
 * - Measures every tab's exact parent-relative bounds and rendered label width in one shared
 *   coordinate space so the indicator never shifts when tab counts or badge counts change.
 * - Reads [PagerState.currentPage] and [PagerState.currentPageOffsetFraction] directly during the
 *   draw phase so finger swipes and programmatic transitions stretch and rebound smoothly at full
 *   frame rate with zero post-swipe delay.
 */
@Composable
fun TwilightPrimaryTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    pagerState: PagerState? = null,
    containerColor: Color = Color.Transparent,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return
    val clamped = selectedIndex.coerceIn(0, tabs.lastIndex)
    val colorScheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    val indicatorColor = colorScheme.primary

    // Parent-relative (leftPx, widthPx) and actual text width per tab, reset cleanly when tab count changes.
    val tabLefts = remember(tabs.size) { mutableStateListOf(*Array(tabs.size) { 0f }) }
    val tabWidths = remember(tabs.size) { mutableStateListOf(*Array(tabs.size) { 0f }) }
    val textWidths = remember(tabs.size) { mutableStateListOf(*Array(tabs.size) { 0f }) }

    val fallbackAnimatedPage by animateTwilightFloatAsState(
        targetValue = clamped.toFloat(),
        fast = false,
        label = "tabIndicatorFallbackPage",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp)
                .drawWithContent {
                    drawContent()
                    val lastIdx = (tabs.size - 1).coerceAtLeast(0)
                    val continuousPage = if (pagerState != null) {
                        (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                            .coerceIn(0f, lastIdx.toFloat())
                    } else {
                        fallbackAnimatedPage.coerceIn(0f, lastIdx.toFloat())
                    }

                    val floorIdx = continuousPage.toInt().coerceIn(0, lastIdx)
                    val ceilIdx = (floorIdx + 1).coerceAtMost(lastIdx)
                    val rawT = (continuousPage - floorIdx).coerceIn(0f, 1f)
                    val t = when {
                        rawT < 0.006f -> 0f
                        rawT > 0.994f -> 1f
                        else -> rawT
                    }

                    fun spanOf(idx: Int): Pair<Float, Float> {
                        val left = tabLefts.getOrElse(idx) { 0f }
                        val width = tabWidths.getOrElse(idx) { 0f }
                        if (width <= 0f) return 0f to 0f
                        val labelW = textWidths.getOrElse(idx) { 0f }.takeIf { it > 0f } ?: (width * 0.65f)
                        val maxPillW = (width - 12.dp.toPx()).coerceAtLeast(24.dp.toPx())
                        val pillW = (labelW + 8.dp.toPx()).coerceIn(24.dp.toPx(), maxPillW)
                        val center = left + width / 2f
                        return (center - pillW / 2f) to (center + pillW / 2f)
                    }

                    val (fromL, fromR) = spanOf(floorIdx)
                    val (toL, toR) = spanOf(ceilIdx)
                    if (fromR > fromL && toR > toL) {
                        // Zero-lag elastic pill indicator:
                        // - Center tracks the page 1:1 with zero tail drag.
                        // - Width stretches symmetrically via sin²(πt) (peaking at midpoint t=0.5,
                        //   with zero slope at both ends and >90% retracted by t=0.9) and is clamped
                        //   inside [min(fromL, toL), max(fromR, toR)] so it settles cleanly with the page.
                        val fromCenter = (fromL + fromR) / 2f
                        val toCenter = (toL + toR) / 2f
                        val fromW = fromR - fromL
                        val toW = toR - toL
                        val center = fromCenter + (toCenter - fromCenter) * t
                        val baseW = fromW + (toW - fromW) * t
                        val extraStretch = if (reduceMotion) {
                            0f
                        } else {
                            val s = sin(PI * t.toDouble()).toFloat()
                            (s * s) * abs(toCenter - fromCenter) * 0.72f
                        }
                        val minBound = minOf(fromL, toL)
                        val maxBound = maxOf(fromR, toR)
                        val halfW = (baseW + extraStretch) / 2f
                        val startX = (center - halfW).coerceIn(minBound, maxBound)
                        val endX = (center + halfW).coerceIn(minBound, maxBound)
                        val indicatorH = 3.dp.toPx()
                        val pillWidth = (endX - startX).coerceAtLeast(indicatorH)
                        drawRoundRect(
                            color = indicatorColor,
                            topLeft = Offset(x = startX, y = size.height - indicatorH),
                            size = Size(width = pillWidth, height = indicatorH),
                            cornerRadius = CornerRadius(indicatorH / 2f, indicatorH / 2f),
                        )
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, label ->
                val isSelected = idx == clamped
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            val newLeft = coords.positionInParent().x
                            val newWidth = coords.size.width.toFloat()
                            if (tabLefts[idx] != newLeft) tabLefts[idx] = newLeft
                            if (tabWidths[idx] != newWidth) tabWidths[idx] = newWidth
                        }
                        .clickable { onSelect(idx) }
                        .handCursor()
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { layoutResult ->
                            val newTextW = layoutResult.size.width.toFloat()
                            if (textWidths[idx] != newTextW) textWidths[idx] = newTextW
                        },
                    )
                }
            }
        }
        HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
    }
}

/**
 * Official Material 3 Expressive connected [ToggleButton] group using
 * [ButtonGroupDefaults.connectedLeadingButtonShapes] / middle / trailing morphing shapes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> TwilightConnectedButtonGroup(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { idx, (value, label) ->
            val isSelected = selected == value
            val shapes = when {
                options.size == 1 -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                idx == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                idx == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = isSelected,
                onCheckedChange = { if (enabled) onSelect(value) },
                enabled = enabled,
                shapes = shapes,
                colors = FilledTonalToggleButtonDefaults.colors(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .then(if (enabled) Modifier.handCursor() else Modifier),
            ) {
                Text(
                    text = label,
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
 * Native Material 3 [SingleChoiceSegmentedButtonRow] tab selector for multi-tab modals.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModalTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(
        modifier = modifier.fillMaxWidth(),
    ) {
        tabs.forEachIndexed { idx, label ->
            SegmentedButton(
                selected = idx == selectedIndex,
                onClick = { onSelect(idx) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                modifier = Modifier.handCursor(),
                label = {
                    Text(
                        text = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}
