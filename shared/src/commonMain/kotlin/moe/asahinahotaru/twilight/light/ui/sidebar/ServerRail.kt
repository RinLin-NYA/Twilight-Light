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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.nav_add_server_tooltip
import twilight_light.shared.generated.resources.nav_dms_home_tooltip
import twilight_light.shared.generated.resources.server_menu_add
import twilight_light.shared.generated.resources.server_menu_edit

/**
 * 72dp Discord-style vertical server rail with a dedicated top DMs & Friends icon
 * (scoped to the active server), animated left-edge capsule indicators, and hover shape morphing.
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
    modifier: Modifier = Modifier,
) {
    val colors = LocalTwilightColors.current

    Column(
        modifier = modifier
            .width(72.dp)
            .fillMaxHeight()
            .background(colors.frameBg)
            .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top DMs & Friends icon (follows active server)
        RailIconSlot(
            selected = isDmSelected,
            selectedContainer = colors.accent,
            idleContainer = colors.elevatedBg,
            badgeCount = dmUnreadCount,
            onClick = onSelectDms,
        ) {
            Icon(
                imageVector = TwilightIcons.ChatBubble,
                contentDescription = stringResource(Res.string.nav_dms_home_tooltip),
                tint = if (isDmSelected) colors.onAccent else colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }

        // Subtle separator pill between Home/DMs and Servers
        Box(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .width(32.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(colors.divider),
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
                        selectedContainer = colors.accent,
                        idleContainer = colors.elevatedBg,
                        onClick = { onSelectServer(server.id) },
                    ) {
                        Text(
                            text = monogram,
                            color = if (selected) colors.onAccent else colors.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    DropdownMenu(
                        expanded = showContextMenu,
                        onDismissRequest = { showContextMenu = false },
                        containerColor = colors.elevatedBg,
                    ) {
                        DropdownMenuItem(
                            text = { Text("${server.name} · ${stringResource(Res.string.server_menu_edit)}", color = colors.textPrimary) },
                            onClick = {
                                showContextMenu = false
                                onEditServer(server)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.server_menu_add), color = colors.accent) },
                            onClick = {
                                showContextMenu = false
                                onAddServer()
                            },
                        )
                    }
                }
            }

            item(key = "add-server-button") {
                RailIconSlot(
                    selected = false,
                    selectedContainer = colors.online,
                    idleContainer = colors.elevatedBg,
                    showIndicatorOnHover = false,
                    onClick = onAddServer,
                ) { isHovered ->
                    Icon(
                        imageVector = TwilightIcons.Add,
                        contentDescription = stringResource(Res.string.nav_add_server_tooltip),
                        tint = if (isHovered) Color.White else colors.online,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RailIconSlot(
    selected: Boolean,
    selectedContainer: Color,
    idleContainer: Color,
    showIndicatorOnHover: Boolean = true,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    content: @Composable (isHovered: Boolean) -> Unit,
) {
    val colors = LocalTwilightColors.current
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val dpSpec = if (reduceMotion) {
        snap<Dp>()
    } else {
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
    }
    val colorSpec = if (reduceMotion) snap<Color>() else tween(160)

    val cornerRadius by animateDpAsState(
        targetValue = if (selected || isHovered) 16.dp else 24.dp,
        animationSpec = dpSpec,
    )
    val indicatorHeight by animateDpAsState(
        targetValue = when {
            selected -> 36.dp
            isHovered && showIndicatorOnHover -> 18.dp
            else -> 0.dp
        },
        animationSpec = dpSpec,
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected || isHovered) selectedContainer else idleContainer,
        animationSpec = colorSpec,
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .hoverable(interactionSource)
            .handCursor()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (indicatorHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (-4).dp)
                    .width(8.dp)
                    .height(indicatorHeight)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.textPrimary),
            )
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(cornerRadius))
                .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            content(isHovered)
        }

        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.danger)
                    .border(2.dp, colors.frameBg, RoundedCornerShape(10.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}
