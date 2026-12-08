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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.protocol.roleplay.RoleplayProtocol
import moe.asahinahotaru.twilight.light.ui.theme.LocalTwilightColors
import org.jetbrains.compose.resources.stringResource
import twilight_light.shared.generated.resources.Res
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
    val palette = LocalTwilightColors.current
    val effectiveName = activeRole ?: stringResource(Res.string.roleplay_self_identity, selfDisplayName)
    val avatarUrl = activeRole?.let { RoleplayProtocol.defaultAvatarUrl(serverProfile, it) } ?: selfAvatarUrl
    val avatarFallback = activeRole ?: selfDisplayName

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (activeRole != null) palette.accentMuted else palette.elevatedBg)
            .clickable(onClick = onOpenSelector)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            displayName = avatarFallback,
            avatarUrl = avatarUrl,
            size = 24.dp,
            containerColor = palette.sidebarBg,
            contentColor = palette.accent,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(Res.string.roleplay_speaking_as, effectiveName),
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary,
            fontWeight = if (activeRole != null) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (activeRole != null) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.accent,
            ) {
                Text(
                    text = stringResource(Res.string.roleplay_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "✕",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onClearRole)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        } else {
            Text(
                text = "▾",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted,
            )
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
    val palette = LocalTwilightColors.current
    var newRoleName by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.roleplay_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Self identity option
                RoleOptionRow(
                    label = stringResource(Res.string.roleplay_use_self) + " ($selfDisplayName)",
                    avatarName = selfDisplayName,
                    avatarUrl = selfAvatarUrl,
                    selected = activeRole == null,
                    onClick = { onSelectRole(null) },
                )

                HorizontalDivider(color = palette.divider)

                Text(
                    text = stringResource(Res.string.roleplay_default_section),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                )
                for (role in RoleplayProtocol.DEFAULT_ROLES) {
                    RoleOptionRow(
                        label = role,
                        avatarName = role,
                        avatarUrl = RoleplayProtocol.defaultAvatarUrl(serverProfile, role),
                        selected = activeRole == role,
                        onClick = { onSelectRole(role) },
                    )
                }

                HorizontalDivider(color = palette.divider)

                Text(
                    text = stringResource(
                        Res.string.roleplay_custom_section,
                        customRoles.size,
                        RoleplayProtocol.MAX_CUSTOM_ROLES,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                )
                for (role in customRoles) {
                    RoleOptionRow(
                        label = role,
                        avatarName = role,
                        avatarUrl = null,
                        selected = activeRole == role,
                        onClick = { onSelectRole(role) },
                        onDelete = { onRemoveCustomRole(role) },
                    )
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
                        color = palette.danger,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(Res.string.roleplay_command_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_close))
            }
        },
    )
}

@Composable
private fun RoleOptionRow(
    label: String,
    avatarName: String,
    avatarUrl: String?,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val palette = LocalTwilightColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) palette.accentMuted else palette.sidebarBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            displayName = avatarName,
            avatarUrl = avatarUrl,
            size = 28.dp,
            containerColor = palette.elevatedBg,
            contentColor = palette.accent,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onDelete != null) {
            TextButton(onClick = onDelete) {
                Text(
                    text = stringResource(Res.string.roleplay_remove_action),
                    color = palette.danger,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
