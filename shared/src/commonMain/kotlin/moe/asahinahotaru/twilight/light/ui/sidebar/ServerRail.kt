/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.sidebar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightTooltip
import moe.asahinahotaru.twilight.light.ui.kit.TwilightTooltipPosition
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightColorAsState
import moe.asahinahotaru.twilight.light.ui.kit.animateTwilightDpAsState
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.kit.twilightMorphingShape
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightExtendedColors
import moe.asahinahotaru.twilight.light.ui.theme.contrastForegroundFor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.nav_add_server_tooltip
import twilight_light.shared.generated.resources.nav_dms_home_tooltip
import twilight_light.shared.generated.resources.server_menu_add
import twilight_light.shared.generated.resources.server_menu_edit

/**
 * 72dp vertical server rail preserving the morphing squircle + edge capsule indicator identity,
 * upgraded with Material 3 Expressive colors/motion, native [BadgedBox], desktop [TwilightTooltip]s,
 * ripple feedback, and mobile long-press context menus.
 */
@Composable
fun ServerRail(
    servers: List<ServerProfile>,
    activeServerId: String,
    isDmSelected: Boolean,
    dmUnreadCount: Int = 0,
    bottomDockPadding: Dp,
    onSelectDms: () -> Unit,
    onSelectServer: (String) -> Unit,
    onEditServer: (ServerProfile) -> Unit = {},
    onAddServer: () -> Unit,
    isEdgeToEdgeDrawer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalTwilightExtendedColors.current
    val idleRailContainer = if (extended.isDark) {
        colorScheme.surfaceContainerHigh
    } else {
        colorScheme.surfaceContainerLowest
    }

    Column(
        modifier = modifier
            .width(72.dp)
            .fillMaxHeight()
            .background(colorScheme.surfaceContainer)
            .then(if (isEdgeToEdgeDrawer) Modifier.statusBarsPadding() else Modifier)
            .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top DMs & Friends icon
        val dmsTooltip = stringResource(Res.string.nav_dms_home_tooltip)
        RailIconSlot(
            selected = isDmSelected,
            selectedContainer = colorScheme.primary,
            idleContainer = idleRailContainer,
            tooltip = dmsTooltip,
            badgeCount = dmUnreadCount,
            onClick = onSelectDms,
        ) {
            Icon(
                imageVector = TwilightIcons.ChatBubble,
                contentDescription = dmsTooltip,
                tint = if (isDmSelected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }

        HorizontalDivider(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .width(32.dp)
                .clip(CircleShape),
            thickness = 2.dp,
            color = colorScheme.outlineVariant,
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = bottomDockPadding),
        ) {
            items(servers, key = { it.id }) { server ->
                val selected = !isDmSelected && server.id == activeServerId
                val monogram = server.name
                    .trim()
                    .split(Regex("\\s+"))
                    .take(2)
                    .joinToString("") { it.take(1) }
                    .ifEmpty { "N" }
                    .uppercase()

                var showContextMenu by remember(server.id) { mutableStateOf(false) }
                Box(
                    modifier = Modifier.pointerInput(server.id) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                    showContextMenu = true
                                }
                            }
                        }
                    },
                ) {
                    RailIconSlot(
                        selected = selected,
                        selectedContainer = colorScheme.primary,
                        idleContainer = idleRailContainer,
                        tooltip = server.name,
                        onClick = { onSelectServer(server.id) },
                        onLongClick = { showContextMenu = true },
                    ) { isHovered ->
                        Text(
                            text = monogram,
                            color = if (selected || isHovered) colorScheme.onPrimary else colorScheme.onSurface,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    DropdownMenu(
                        expanded = showContextMenu,
                        onDismissRequest = { showContextMenu = false },
                        shape = MaterialTheme.shapes.medium,
                        containerColor = colorScheme.surfaceContainerHigh,
                    ) {
                        DropdownMenuItem(
                            text = { Text("${server.name} · ${stringResource(Res.string.server_menu_edit)}", color = colorScheme.onSurface) },
                            leadingIcon = {
                                Icon(
                                    imageVector = TwilightIcons.Settings,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showContextMenu = false
                                onEditServer(server)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.server_menu_add), color = colorScheme.primary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = TwilightIcons.Add,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(MaterialTheme.shapes.small)
                                .handCursor(),
                            onClick = {
                                showContextMenu = false
                                onAddServer()
                            },
                        )
                    }
                }
            }

            item(key = "add-server-button") {
                val addTooltip = stringResource(Res.string.nav_add_server_tooltip)
                val onOnline = remember(extended.online) { contrastForegroundFor(extended.online) }
                RailIconSlot(
                    selected = false,
                    selectedContainer = extended.online,
                    idleContainer = idleRailContainer,
                    tooltip = addTooltip,
                    showIndicatorOnHover = false,
                    onClick = onAddServer,
                ) { isHovered ->
                    Icon(
                        imageVector = TwilightIcons.Add,
                        contentDescription = addTooltip,
                        tint = if (isHovered) onOnline else extended.online,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RailIconSlot(
    selected: Boolean,
    selectedContainer: Color,
    idleContainer: Color,
    tooltip: String?,
    showIndicatorOnHover: Boolean = true,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable (isHovered: Boolean) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val cornerRadius by animateTwilightDpAsState(
        targetValue = if (selected || isHovered) 16.dp else 24.dp,
        fast = false,
    )
    val indicatorHeight by animateTwilightDpAsState(
        targetValue = when {
            selected -> 36.dp
            isHovered && showIndicatorOnHover -> 18.dp
            else -> 0.dp
        },
        fast = false,
    )
    val bgColor by animateTwilightColorAsState(
        targetValue = if (selected || isHovered) selectedContainer else idleContainer,
        fast = true,
    )
    val morphShape = twilightMorphingShape(cornerRadius)

    TwilightTooltip(
        tooltip = tooltip,
        position = TwilightTooltipPosition.END,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (indicatorHeight > 0.dp) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = (-4).dp)
                        .width(8.dp)
                        .height(indicatorHeight)
                        .clip(CircleShape)
                        .background(colorScheme.onSurface),
                )
            }

            BadgedBox(
                badge = {
                    if (badgeCount > 0) {
                        Badge(
                            containerColor = colorScheme.error,
                            contentColor = colorScheme.onError,
                        ) {
                            Text(if (badgeCount > 99) "99+" else badgeCount.toString())
                        }
                    }
                },
            ) {
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(morphShape)
                        .hoverable(interactionSource)
                        .handCursor()
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = ripple(),
                            onClick = onClick,
                            onLongClick = onLongClick,
                        ),
                    shape = morphShape,
                    color = bgColor,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        content(isHovered)
                    }
                }
            }
        }
    }
}
