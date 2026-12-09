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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class ThemePreset {
    TWILIGHT_DARK,
    ASH,
    ONYX,
    PURE_BLACK,
    LIGHT,
    MONET_DYNAMIC,
}

fun resolveDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

enum class MessageDensity {
    COZY,
    COMPACT,
}

/**
 * Material 3 multi-tier surface ladder and semantic color tokens for Twilight Light.
 *
 * Surface order (dark modes, lowest -> highest):
 * `frameBg` (outer shell & server rail) -> `sidebarBg` (16dp channel/member cards) ->
 * `chatBg` (16dp chat canvas) -> `elevatedBg` (composer capsule & popups) -> `highestBg` (docks & active chips).
 */
@Immutable
data class TwilightColorTokens(
    val isDark: Boolean,
    val frameBg: Color,
    val railBg: Color,
    val sidebarBg: Color,
    val chatBg: Color,
    val elevatedBg: Color,
    val highestBg: Color,
    val hoverBg: Color,
    val selectedBg: Color,
    val divider: Color,
    val accent: Color,
    val onAccent: Color,
    val accentMuted: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val mentionBg: Color,
    val mentionBar: Color,
    val online: Color,
    val idle: Color,
    val dnd: Color,
    val danger: Color,
)

private val TwilightDarkTokens = TwilightColorTokens(
    isDark = true,
    frameBg = Color(0xFF101118),
    railBg = Color(0xFF101118),
    sidebarBg = Color(0xFF171923),
    chatBg = Color(0xFF1D202C),
    elevatedBg = Color(0xFF252938),
    highestBg = Color(0xFF2E3347),
    hoverBg = Color(0x14ECEEF6),
    selectedBg = Color(0x248B7CF6),
    divider = Color(0xFF2D3245),
    accent = Color(0xFF8B7CF6),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x338B7CF6),
    textPrimary = Color(0xFFECEEF6),
    textSecondary = Color(0xFFB6BCCE),
    textMuted = Color(0xFF7F86A0),
    mentionBg = Color(0x26F59E0B),
    mentionBar = Color(0xFFF59E0B),
    online = Color(0xFF23A55A),
    idle = Color(0xFFF0B232),
    dnd = Color(0xFFF23F43),
    danger = Color(0xFFED4245),
)

private val AshTokens = TwilightColorTokens(
    isDark = true,
    frameBg = Color(0xFF1E1F24),
    railBg = Color(0xFF1E1F24),
    sidebarBg = Color(0xFF26272D),
    chatBg = Color(0xFF2F3138),
    elevatedBg = Color(0xFF383A42),
    highestBg = Color(0xFF41444E),
    hoverBg = Color(0x14F2F3F5),
    selectedBg = Color(0x268B7CF6),
    divider = Color(0xFF3E4049),
    accent = Color(0xFF8B7CF6),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x338B7CF6),
    textPrimary = Color(0xFFF2F3F5),
    textSecondary = Color(0xFFB8BDC7),
    textMuted = Color(0xFF848994),
    mentionBg = Color(0x26F0B232),
    mentionBar = Color(0xFFF0B232),
    online = Color(0xFF23A55A),
    idle = Color(0xFFF0B232),
    dnd = Color(0xFFF23F43),
    danger = Color(0xFFED4245),
)

private val OnyxTokens = TwilightColorTokens(
    isDark = true,
    frameBg = Color(0xFF0A0B0E),
    railBg = Color(0xFF0A0B0E),
    sidebarBg = Color(0xFF111217),
    chatBg = Color(0xFF16171D),
    elevatedBg = Color(0xFF1E2028),
    highestBg = Color(0xFF272A34),
    hoverBg = Color(0x14EEF0F6),
    selectedBg = Color(0x268B7CF6),
    divider = Color(0xFF242731),
    accent = Color(0xFF9385F8),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x339385F8),
    textPrimary = Color(0xFFECEEF6),
    textSecondary = Color(0xFFAAB0C2),
    textMuted = Color(0xFF71778A),
    mentionBg = Color(0x26F59E0B),
    mentionBar = Color(0xFFF59E0B),
    online = Color(0xFF23A55A),
    idle = Color(0xFFF0B232),
    dnd = Color(0xFFF23F43),
    danger = Color(0xFFED4245),
)

private val PureBlackTokens = TwilightColorTokens(
    isDark = true,
    frameBg = Color(0xFF000000),
    railBg = Color(0xFF000000),
    sidebarBg = Color(0xFF08080A),
    chatBg = Color(0xFF000000),
    elevatedBg = Color(0xFF131317),
    highestBg = Color(0xFF1C1C22),
    hoverBg = Color(0x18FFFFFF),
    selectedBg = Color(0x2B8B7CF6),
    divider = Color(0xFF1E1E24),
    accent = Color(0xFF9689FA),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x339689FA),
    textPrimary = Color(0xFFF3F4F8),
    textSecondary = Color(0xFFA7ACBA),
    textMuted = Color(0xFF6E7382),
    mentionBg = Color(0x29F59E0B),
    mentionBar = Color(0xFFF59E0B),
    online = Color(0xFF23A55A),
    idle = Color(0xFFF0B232),
    dnd = Color(0xFFF23F43),
    danger = Color(0xFFED4245),
)

private val LightTokens = TwilightColorTokens(
    isDark = false,
    frameBg = Color(0xFFE5E7F0),
    railBg = Color(0xFFE5E7F0),
    sidebarBg = Color(0xFFF1F2F8),
    chatBg = Color(0xFFFCFCFF),
    elevatedBg = Color(0xFFFFFFFF),
    highestBg = Color(0xFFE8EAF3),
    hoverBg = Color(0x0E1B1E28),
    selectedBg = Color(0x1E6B5CE7),
    divider = Color(0xFFD8DCE8),
    accent = Color(0xFF6B5CE7),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x1F6B5CE7),
    textPrimary = Color(0xFF1B1E28),
    textSecondary = Color(0xFF4F566B),
    textMuted = Color(0xFF7B8296),
    mentionBg = Color(0x22D97706),
    mentionBar = Color(0xFFD97706),
    online = Color(0xFF23A55A),
    idle = Color(0xFFD99316),
    dnd = Color(0xFFDA373C),
    danger = Color(0xFFD93036),
)

private val AshLightTokens = TwilightColorTokens(
    isDark = false,
    frameBg = Color(0xFFE6E8EC),
    railBg = Color(0xFFE6E8EC),
    sidebarBg = Color(0xFFF2F3F5),
    chatBg = Color(0xFFFAFAFC),
    elevatedBg = Color(0xFFFFFFFF),
    highestBg = Color(0xFFE9EBEE),
    hoverBg = Color(0x0E1E1F22),
    selectedBg = Color(0x1F5865F2),
    divider = Color(0xFFD6D9DF),
    accent = Color(0xFF5865F2),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x1F5865F2),
    textPrimary = Color(0xFF1E1F22),
    textSecondary = Color(0xFF4E5058),
    textMuted = Color(0xFF7A7E87),
    mentionBg = Color(0x22D97706),
    mentionBar = Color(0xFFD97706),
    online = Color(0xFF23A55A),
    idle = Color(0xFFD99316),
    dnd = Color(0xFFDA373C),
    danger = Color(0xFFD93036),
)

private val OnyxLightTokens = TwilightColorTokens(
    isDark = false,
    frameBg = Color(0xFFDFE2EA),
    railBg = Color(0xFFDFE2EA),
    sidebarBg = Color(0xFFECEEF4),
    chatBg = Color(0xFFF7F8FB),
    elevatedBg = Color(0xFFFFFFFF),
    highestBg = Color(0xFFE2E5EE),
    hoverBg = Color(0x0F141720),
    selectedBg = Color(0x1E6557E5),
    divider = Color(0xFFCFD4E0),
    accent = Color(0xFF6557E5),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x1E6557E5),
    textPrimary = Color(0xFF141720),
    textSecondary = Color(0xFF454B5E),
    textMuted = Color(0xFF70778C),
    mentionBg = Color(0x22D97706),
    mentionBar = Color(0xFFD97706),
    online = Color(0xFF23A55A),
    idle = Color(0xFFD99316),
    dnd = Color(0xFFDA373C),
    danger = Color(0xFFD93036),
)

private val PureLightTokens = TwilightColorTokens(
    isDark = false,
    frameBg = Color(0xFFF0F1F5),
    railBg = Color(0xFFF0F1F5),
    sidebarBg = Color(0xFFF8F9FB),
    chatBg = Color(0xFFFFFFFF),
    elevatedBg = Color(0xFFFFFFFF),
    highestBg = Color(0xFFECEDF2),
    hoverBg = Color(0x0F0F1117),
    selectedBg = Color(0x1E6B5CE7),
    divider = Color(0xFFDCDEE6),
    accent = Color(0xFF6B5CE7),
    onAccent = Color(0xFFFFFFFF),
    accentMuted = Color(0x1E6B5CE7),
    textPrimary = Color(0xFF0F1117),
    textSecondary = Color(0xFF424754),
    textMuted = Color(0xFF6D7382),
    mentionBg = Color(0x22D97706),
    mentionBar = Color(0xFFD97706),
    online = Color(0xFF1F9A52),
    idle = Color(0xFFD99316),
    dnd = Color(0xFFDA373C),
    danger = Color(0xFFD93036),
)

fun previewTokensFor(preset: ThemePreset, darkTheme: Boolean = true): TwilightColorTokens = when (preset) {
    ThemePreset.TWILIGHT_DARK -> if (darkTheme) TwilightDarkTokens else LightTokens
    ThemePreset.ASH -> if (darkTheme) AshTokens else AshLightTokens
    ThemePreset.ONYX -> if (darkTheme) OnyxTokens else OnyxLightTokens
    ThemePreset.PURE_BLACK -> if (darkTheme) PureBlackTokens else PureLightTokens
    ThemePreset.LIGHT -> LightTokens
    ThemePreset.MONET_DYNAMIC -> if (darkTheme) TwilightDarkTokens else LightTokens
}

private fun monetTokensFrom(scheme: ColorScheme, isDark: Boolean): TwilightColorTokens =
    TwilightColorTokens(
        isDark = isDark,
        frameBg = scheme.surfaceContainerLowest,
        railBg = scheme.surfaceContainerLowest,
        sidebarBg = scheme.surfaceContainerLow,
        chatBg = scheme.surface,
        elevatedBg = scheme.surfaceContainerHigh,
        highestBg = scheme.surfaceContainerHighest,
        hoverBg = scheme.onSurface.copy(alpha = 0.08f),
        selectedBg = scheme.primary.copy(alpha = 0.16f),
        divider = scheme.outlineVariant,
        accent = scheme.primary,
        onAccent = scheme.onPrimary,
        accentMuted = scheme.primaryContainer,
        textPrimary = scheme.onSurface,
        textSecondary = scheme.onSurfaceVariant,
        textMuted = scheme.outline,
        mentionBg = if (isDark) Color(0x26F59E0B) else Color(0x22D97706),
        mentionBar = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706),
        online = if (isDark) Color(0xFF23A55A) else Color(0xFF1E8E4E),
        idle = if (isDark) Color(0xFFF0B232) else Color(0xFFD99316),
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
            surfaceContainerLowest = frameBg,
            surfaceContainerLow = sidebarBg,
            surfaceContainer = frameBg,
            surfaceContainerHigh = elevatedBg,
            surfaceContainerHighest = highestBg,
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
            surfaceContainerLowest = frameBg,
            surfaceContainerLow = sidebarBg,
            surfaceContainer = frameBg,
            surfaceContainerHigh = elevatedBg,
            surfaceContainerHighest = highestBg,
            outline = textMuted,
            outlineVariant = divider,
            error = danger,
        )
    }

val LocalTwilightColors = staticCompositionLocalOf { TwilightDarkTokens }

@Composable
private fun animateToken(target: Color): Color {
    val value by animateColorAsState(targetValue = target, animationSpec = tween(durationMillis = 180))
    return value
}

@Composable
fun TwilightTheme(
    preset: ThemePreset = ThemePreset.TWILIGHT_DARK,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = if (preset == ThemePreset.LIGHT) {
        false
    } else {
        resolveDarkTheme(themeMode, systemDark)
    }
    val dynamicScheme = if (preset == ThemePreset.MONET_DYNAMIC) {
        platformDynamicColorScheme(darkTheme = effectiveDark)
    } else {
        null
    }

    val targetTokens = when (preset) {
        ThemePreset.MONET_DYNAMIC -> if (dynamicScheme != null) {
            monetTokensFrom(dynamicScheme, effectiveDark)
        } else {
            previewTokensFor(ThemePreset.TWILIGHT_DARK, darkTheme = effectiveDark)
        }
        else -> previewTokensFor(preset, darkTheme = effectiveDark)
    }

    ConfigureSystemBars(isDark = targetTokens.isDark)

    val animatedTokens = targetTokens.copy(
        frameBg = animateToken(targetTokens.frameBg),
        railBg = animateToken(targetTokens.railBg),
        sidebarBg = animateToken(targetTokens.sidebarBg),
        chatBg = animateToken(targetTokens.chatBg),
        elevatedBg = animateToken(targetTokens.elevatedBg),
        highestBg = animateToken(targetTokens.highestBg),
        divider = animateToken(targetTokens.divider),
        accent = animateToken(targetTokens.accent),
        textPrimary = animateToken(targetTokens.textPrimary),
        textSecondary = animateToken(targetTokens.textSecondary),
    )

    val colorScheme = dynamicScheme ?: animatedTokens.toMaterialColorScheme()

    CompositionLocalProvider(LocalTwilightColors provides animatedTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
