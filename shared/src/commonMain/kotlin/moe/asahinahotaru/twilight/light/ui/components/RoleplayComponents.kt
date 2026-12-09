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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButtonStyle
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSegmentedListGroup
import moe.asahinahotaru.twilight.light.ui.kit.TwilightSelectableSegmentedListItem
import moe.asahinahotaru.twilight.light.ui.kit.TwilightStatusBadge
import moe.asahinahotaru.twilight.light.ui.kit.handCursor
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
import twilight_light.shared.generated.resources.action_clear
import twilight_light.shared.generated.resources.action_close
import twilight_light.shared.generated.resources.roleplay_add_action
import twilight_light.shared.generated.resources.roleplay_add_placeholder
import twilight_light.shared.generated.resources.roleplay_badge
import twilight_light.shared.generated.resources.roleplay_command_hint
import twilight_light.shared.generated.resources.roleplay_custom_section
import twilight_light.shared.generated.resources.roleplay_default_section
import twilight_light.shared.generated.resources.roleplay_dialog_title
import twilight_light.shared.generated.resources.roleplay_remove_action
import twilight_light.shared.generated.resources.roleplay_self_identity
import twilight_light.shared.generated.resources.roleplay_speaking_as
import twilight_light.shared.generated.resources.roleplay_use_self

/**
 * Compact identity capsule rendered above the composer inside `nightcord-roleplay`.
 */
@Composable
fun RoleplayIdentityBar(
    serverProfile: ServerProfile,
    selfDisplayName: String,
    selfAvatarUrl: String?,
    activeRole: String?,
    onOpenSelector: () -> Unit,
    onClearRole: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val effectiveName = activeRole ?: stringResource(Res.string.roleplay_self_identity, selfDisplayName)
    val avatarUrl = activeRole?.let { RoleplayProtocol.defaultAvatarUrl(serverProfile, it) } ?: selfAvatarUrl
    val avatarFallback = activeRole ?: selfDisplayName

    Surface(
        onClick = onOpenSelector,
        modifier = modifier
            .fillMaxWidth()
            .handCursor(),
        shape = MaterialTheme.shapes.small,
        color = if (activeRole != null) colorScheme.secondaryContainer else colorScheme.surfaceContainerHigh,
        contentColor = if (activeRole != null) colorScheme.onSecondaryContainer else colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UserAvatar(
                displayName = avatarFallback,
                avatarUrl = avatarUrl,
                size = 24.dp,
                containerColor = colorScheme.primaryContainer,
                contentColor = colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(Res.string.roleplay_speaking_as, effectiveName),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (activeRole != null) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (activeRole != null) {
                TwilightStatusBadge(
                    text = stringResource(Res.string.roleplay_badge),
                    containerColor = colorScheme.tertiaryContainer,
                    contentColor = colorScheme.onTertiaryContainer,
                )
                TwilightIconButton(
                    onClick = onClearRole,
                    icon = TwilightIcons.Close,
                    contentDescription = stringResource(Res.string.action_clear),
                    compact = true,
                    iconSize = 15.dp,
                )
            } else {
                Icon(
                    imageVector = TwilightIcons.ExpandMore,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun RoleplaySelectorDialog(
    serverProfile: ServerProfile,
    selfDisplayName: String,
    selfAvatarUrl: String?,
    customRoles: List<String>,
    activeRole: String?,
    onSelectRole: (String?) -> Unit,
    onAddCustomRole: (String) -> String?,
    onRemoveCustomRole: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var newRoleName by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    TwilightAdaptiveModal(
        title = stringResource(Res.string.roleplay_dialog_title),
        headerIcon = TwilightIcons.Roleplay,
        onDismiss = onDismiss,
        maxWidth = 480.dp,
        maxBodyHeight = 460.dp,
        footer = {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_close))
            }
        },
    ) {
        TwilightSegmentedListGroup {
            RoleOptionRow(
                index = 0,
                count = 1,
                label = stringResource(Res.string.roleplay_use_self) + " ($selfDisplayName)",
                avatarName = selfDisplayName,
                avatarUrl = selfAvatarUrl,
                selected = activeRole == null,
                onClick = { onSelectRole(null) },
            )
        }

        Text(
            text = stringResource(Res.string.roleplay_default_section),
            style = MaterialTheme.typography.titleSmall,
            color = colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        TwilightSegmentedListGroup {
            val defaults = RoleplayProtocol.DEFAULT_ROLES
            defaults.forEachIndexed { idx, role ->
                RoleOptionRow(
                    index = idx,
                    count = defaults.size,
                    label = role,
                    avatarName = role,
                    avatarUrl = RoleplayProtocol.defaultAvatarUrl(serverProfile, role),
                    selected = activeRole == role,
                    onClick = { onSelectRole(role) },
                )
            }
        }

        Text(
            text = stringResource(
                Res.string.roleplay_custom_section,
                customRoles.size,
                RoleplayProtocol.MAX_CUSTOM_ROLES,
            ),
            style = MaterialTheme.typography.titleSmall,
            color = colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        if (customRoles.isNotEmpty()) {
            TwilightSegmentedListGroup {
                customRoles.forEachIndexed { idx, role ->
                    RoleOptionRow(
                        index = idx,
                        count = customRoles.size,
                        label = role,
                        avatarName = role,
                        avatarUrl = null,
                        selected = activeRole == role,
                        onClick = { onSelectRole(role) },
                        onDelete = { onRemoveCustomRole(role) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = newRoleName,
                onValueChange = {
                    newRoleName = it
                    validationError = null
                },
                singleLine = true,
                isError = validationError != null,
                shape = MaterialTheme.shapes.small,
                placeholder = {
                    Text(
                        text = stringResource(Res.string.roleplay_add_placeholder),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                modifier = Modifier.weight(1f),
            )
            Button(
                enabled = newRoleName.isNotBlank() && customRoles.size < RoleplayProtocol.MAX_CUSTOM_ROLES,
                onClick = {
                    val err = onAddCustomRole(newRoleName)
                    if (err == null) {
                        newRoleName = ""
                        validationError = null
                    } else {
                        validationError = err
                    }
                },
            ) {
                Text(stringResource(Res.string.roleplay_add_action))
            }
        }
        if (validationError != null) {
            Text(
                text = validationError.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.error,
            )
        }
        Text(
            text = stringResource(Res.string.roleplay_command_hint),
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RoleOptionRow(
    index: Int,
    count: Int,
    label: String,
    avatarName: String,
    avatarUrl: String?,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    TwilightSelectableSegmentedListItem(
        index = index,
        count = count,
        selected = selected,
        onClick = onClick,
        containerColor = colorScheme.surfaceContainer,
        leadingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RadioButton(selected = selected, onClick = null)
                UserAvatar(
                    displayName = avatarName,
                    avatarUrl = avatarUrl,
                    size = 28.dp,
                    containerColor = colorScheme.primaryContainer,
                    contentColor = colorScheme.onPrimaryContainer,
                )
            }
        },
        headlineContent = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = if (onDelete != null) {
            {
                TwilightIconButton(
                    onClick = onDelete,
                    icon = TwilightIcons.Delete,
                    contentDescription = stringResource(Res.string.roleplay_remove_action),
                    style = TwilightIconButtonStyle.DESTRUCTIVE_TONAL,
                    compact = true,
                )
            }
        } else {
            null
        },
    )
}
