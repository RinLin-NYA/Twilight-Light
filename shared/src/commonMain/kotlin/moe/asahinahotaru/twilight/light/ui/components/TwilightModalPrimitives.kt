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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import moe.asahinahotaru.twilight.light.ui.kit.LocalUiDensity
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSelectableSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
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
 * Adaptive Material 3 Expressive modal:
 * - On touch platforms: renders a native [ModalBottomSheet] with drag handle and bottom safe insets.
 * - On desktop: renders [TwilightModalDialog].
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
    val isTouch = LocalUiDensity.current.isTouch
    if (!isTouch) {
        TwilightModalDialog(
            title = title,
            subtitle = subtitle,
            headerIcon = headerIcon,
            onDismiss = onDismiss,
            minWidth = minWidth,
            maxWidth = maxWidth,
            maxBodyHeight = maxBodyHeight,
            scrollableBody = scrollableBody,
            headerActions = headerActions,
            footer = footer,
            content = content,
        )
        return
    }

    val colorScheme = MaterialTheme.colorScheme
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
        Box(modifier = Modifier.navigationBarsPadding()) {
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

        // Scrollable or lazy body
        val bodyModifier = Modifier
            .fillMaxWidth()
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
