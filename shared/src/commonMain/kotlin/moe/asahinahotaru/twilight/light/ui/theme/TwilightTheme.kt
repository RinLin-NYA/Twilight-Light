/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemePreset {
    TWILIGHT_DARK,
    DISCORD_DARK,
    LIGHT,
    MONET_DYNAMIC,
}

/**
 * 4-tier Discord-inspired surface ladder plus semantic accents.
 */
@Immutable
data class TwilightColorTokens(
    val isDark: Boolean,
    val railBg: Color,
    val sidebarBg: Color,
    val chatBg: Color,
    val elevatedBg: Color,
    val divider: Color,
    val accent: Color,
    val onAccent: Color,
    val accentMuted: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val online: Color,
    val idle: Color,
    val dnd: Color,
    val danger: Color,
)

private val TwilightDarkTokens = TwilightColorTokens(
    isDark = true,
    railBg = Color(0xFF111218),
    sidebarBg = Color(0xFF171923),
    chatBg = Color(0xFF1D202C),
    elevatedBg = Color(0xFF262A3A),
    divider = Color(0xFF2E3346),
    accent = Color(0xFF8B7CF6),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x338B7CF6),
    textPrimary = Color(0xFFECEEF6),
    textSecondary = Color(0xFFB5BACD),
    textMuted = Color(0xFF7F86A0),
    online = Color(0xFF3BA55D),
    idle = Color(0xFFFAA81A),
    dnd = Color(0xFFED4245),
    danger = Color(0xFFF04747),
)

private val DiscordDarkTokens = TwilightColorTokens(
    isDark = true,
    railBg = Color(0xFF1E1F22),
    sidebarBg = Color(0xFF2B2D31),
    chatBg = Color(0xFF313338),
    elevatedBg = Color(0xFF383A40),
    divider = Color(0xFF3F4147),
    accent = Color(0xFF5865F2),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x335865F2),
    textPrimary = Color(0xFFF2F3F5),
    textSecondary = Color(0xFFB5BAC1),
    textMuted = Color(0xFF80848E),
    online = Color(0xFF23A55A),
    idle = Color(0xFFF0B232),
    dnd = Color(0xFFF23F43),
    danger = Color(0xFFDA373C),
)

private val LightTokens = TwilightColorTokens(
    isDark = false,
    railBg = Color(0xFFE3E5EC),
    sidebarBg = Color(0xFFEEEFF5),
    chatBg = Color(0xFFFAFBFD),
    elevatedBg = Color(0xFFFFFFFF),
    divider = Color(0xFFD8DCE6),
    accent = Color(0xFF6B5CE7),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x1F6B5CE7),
    textPrimary = Color(0xFF1B1E28),
    textSecondary = Color(0xFF4F566B),
    textMuted = Color(0xFF7B8296),
    online = Color(0xFF23A55A),
    idle = Color(0xFFD99316),
    dnd = Color(0xFFDA373C),
    danger = Color(0xFFD93036),
)

private fun monetTokensFrom(scheme: ColorScheme, isDark: Boolean): TwilightColorTokens =
    TwilightColorTokens(
        isDark = isDark,
        railBg = scheme.surfaceContainerLowest,
        sidebarBg = scheme.surfaceContainerLow,
        chatBg = scheme.surface,
        elevatedBg = scheme.surfaceContainerHigh,
        divider = scheme.outlineVariant,
        accent = scheme.primary,
        onAccent = scheme.onPrimary,
        accentMuted = scheme.primaryContainer,
        textPrimary = scheme.onSurface,
        textSecondary = scheme.onSurfaceVariant,
        textMuted = scheme.outline,
        online = if (isDark) Color(0xFF3BA55D) else Color(0xFF23A55A),
        idle = if (isDark) Color(0xFFFAA81A) else Color(0xFFD99316),
        dnd = scheme.error,
        danger = scheme.error,
    )

private fun TwilightColorTokens.toMaterialColorScheme(): ColorScheme =
    if (isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentMuted,
            background = chatBg,
            onBackground = textPrimary,
            surface = chatBg,
            onSurface = textPrimary,
            surfaceVariant = elevatedBg,
            onSurfaceVariant = textSecondary,
            surfaceContainerLowest = railBg,
            surfaceContainerLow = sidebarBg,
            surfaceContainer = chatBg,
            surfaceContainerHigh = elevatedBg,
            outline = textMuted,
            outlineVariant = divider,
            error = danger,
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentMuted,
            background = chatBg,
            onBackground = textPrimary,
            surface = chatBg,
            onSurface = textPrimary,
            surfaceVariant = elevatedBg,
            onSurfaceVariant = textSecondary,
            surfaceContainerLowest = railBg,
            surfaceContainerLow = sidebarBg,
            surfaceContainer = chatBg,
            surfaceContainerHigh = elevatedBg,
            outline = textMuted,
            outlineVariant = divider,
            error = danger,
        )
    }

val LocalTwilightColors = staticCompositionLocalOf { TwilightDarkTokens }

@Composable
fun TwilightTheme(
    preset: ThemePreset = ThemePreset.TWILIGHT_DARK,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dynamicScheme = if (preset == ThemePreset.MONET_DYNAMIC) {
        platformDynamicColorScheme(darkTheme = systemDark)
    } else {
        null
    }

    val tokens = when (preset) {
        ThemePreset.TWILIGHT_DARK -> TwilightDarkTokens
        ThemePreset.DISCORD_DARK -> DiscordDarkTokens
        ThemePreset.LIGHT -> LightTokens
        ThemePreset.MONET_DYNAMIC -> if (dynamicScheme != null) {
            monetTokensFrom(dynamicScheme, systemDark)
        } else if (systemDark) {
            TwilightDarkTokens
        } else {
            LightTokens
        }
    }

    val colorScheme = dynamicScheme ?: tokens.toMaterialColorScheme()

    CompositionLocalProvider(LocalTwilightColors provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
