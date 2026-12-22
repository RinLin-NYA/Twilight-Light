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

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.material3.dynamicColorScheme
import com.materialkolor.material3.ktx.animateColorScheme

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class ThemePreset {
    /** Twilight signature gray-purple palette (aligned with Nightcord gray-purple). */
    TWILIGHT_DARK,

    /** Nightcord indigo-inspired palette. */
    NIGHTCORD_INDIGO,

    /** Nightcord plum-orchid-inspired palette. */
    NIGHTCORD_PLUM,

    /** Cool neutral slate-ash palette. */
    ASH,

    /** Deep charcoal high-contrast onyx palette. */
    ONYX,

    /** Legacy pure-black preset (migrated transparently to AMOLED pure-black mode). */
    PURE_BLACK,

    /** Legacy light preset (migrated transparently to ThemeMode.LIGHT). */
    LIGHT,

    /** Android 12+ Material You dynamic color scheme with clean fallback. */
    MONET_DYNAMIC,

    /** User-chosen custom seed color combined with ThemePaletteStyle. */
    CUSTOM_SEED,
}

enum class ThemePaletteStyle {
    TONAL_SPOT,
    VIBRANT,
    EXPRESSIVE,
    NEUTRAL,
    MONOCHROME,
}

enum class MemberListStyle {
    EXPRESSIVE_CARDS,
    CLASSIC_COMPACT,
}

enum class MessageDensity {
    COZY,
    COMPACT,
}

fun resolveDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

const val DEFAULT_CUSTOM_SEED_ARGB: Long = 0xFF7B6CE6L

val PresetCustomSeedColors: List<Long> = listOf(
    0xFF7B6CE6L, // Twilight Violet
    0xFF5364D8L, // Nightcord Indigo
    0xFFA463C6L, // Plum Orchid
    0xFF3E8EE0L, // Sky Cerulean
    0xFF289D8FL, // Teal Mint
    0xFF4CA66BL, // Forest Sage
    0xFFD98834L, // Amber Dusk
    0xFFD65A7AL, // Rose Petal
)

fun parseHexColorArgb(raw: String): Long? {
    val cleaned = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
    val rgb = when (cleaned.length) {
        6 -> cleaned.toLongOrNull(16)?.let { 0xFF000000L or it }
        8 -> cleaned.toLongOrNull(16)
        else -> null
    }
    return rgb
}

fun formatHexColor(argb: Long): String {
    val rgb = (argb and 0x00FFFFFFL).toString(16).uppercase().padStart(6, '0')
    return "#$rgb"
}

private fun ThemePaletteStyle.toMaterialKolorStyle(): PaletteStyle = when (this) {
    ThemePaletteStyle.TONAL_SPOT -> PaletteStyle.TonalSpot
    ThemePaletteStyle.VIBRANT -> PaletteStyle.Vibrant
    ThemePaletteStyle.EXPRESSIVE -> PaletteStyle.Expressive
    ThemePaletteStyle.NEUTRAL -> PaletteStyle.Neutral
    ThemePaletteStyle.MONOCHROME -> PaletteStyle.Monochrome
}

/**
 * Generates an authentic Material 3 (2025 spec) ColorScheme for any Twilight Light preset,
 * palette style, dark/light polarity, and optional AMOLED pure-black flattening.
 */
fun generateTwilightColorScheme(
    preset: ThemePreset,
    darkTheme: Boolean,
    paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TONAL_SPOT,
    customSeedArgb: Long = DEFAULT_CUSTOM_SEED_ARGB,
    amoledPureBlack: Boolean = false,
    dynamicSeedColor: Color? = null,
): ColorScheme {
    val effectiveAmoled = darkTheme && (amoledPureBlack || preset == ThemePreset.PURE_BLACK)
    val seedColor = when (preset) {
        ThemePreset.TWILIGHT_DARK, ThemePreset.LIGHT, ThemePreset.PURE_BLACK ->
            Color(0xFF7B6CE6)
        ThemePreset.MONET_DYNAMIC -> dynamicSeedColor ?: Color(0xFF7B6CE6)
        ThemePreset.NIGHTCORD_INDIGO -> Color(0xFF5364D8)
        ThemePreset.NIGHTCORD_PLUM -> Color(0xFFA463C6)
        ThemePreset.ASH -> Color(0xFF767B91)
        ThemePreset.ONYX -> Color(0xFF8C7DF5)
        ThemePreset.CUSTOM_SEED -> Color(customSeedArgb.toInt())
    }
    val effectiveStyle = when (preset) {
        ThemePreset.ASH -> PaletteStyle.Neutral
        ThemePreset.ONYX -> PaletteStyle.Neutral
        else -> paletteStyle.toMaterialKolorStyle()
    }
    val contrastLevel = when (preset) {
        ThemePreset.ONYX -> 0.25
        else -> 0.0
    }
    val generated = dynamicColorScheme(
        seedColor = seedColor,
        isDark = darkTheme,
        isAmoled = effectiveAmoled,
        style = effectiveStyle,
        contrastLevel = contrastLevel,
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
    )
    return if (effectiveAmoled) {
        applyAmoledSurfaces(generated)
    } else if (preset == ThemePreset.ASH && darkTheme) {
        // Subtle cool-slate surface lift so Ash remains visibly softer than Twilight/Onyx
        generated.copy(
            surfaceContainerLowest = blendToward(generated.surfaceContainerLowest, Color(0xFF23252C), 0.35f),
            surfaceContainerLow = blendToward(generated.surfaceContainerLow, Color(0xFF2B2D35), 0.35f),
            surface = blendToward(generated.surface, Color(0xFF32353E), 0.32f),
            background = blendToward(generated.background, Color(0xFF32353E), 0.32f),
            surfaceContainer = blendToward(generated.surfaceContainer, Color(0xFF2E3039), 0.32f),
            surfaceContainerHigh = blendToward(generated.surfaceContainerHigh, Color(0xFF3A3D47), 0.30f),
            surfaceContainerHighest = blendToward(generated.surfaceContainerHighest, Color(0xFF444854), 0.28f),
        )
    } else {
        generated
    }
}

private fun applyAmoledSurfaces(scheme: ColorScheme): ColorScheme = scheme.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = blendToward(Color(0xFF121217), scheme.surfaceContainerLow, 0.28f),
    surfaceContainer = blendToward(Color(0xFF191A22), scheme.surfaceContainer, 0.30f),
    surfaceContainerHigh = blendToward(Color(0xFF22232D), scheme.surfaceContainerHigh, 0.32f),
    surfaceContainerHighest = blendToward(Color(0xFF2C2D3A), scheme.surfaceContainerHighest, 0.34f),
)

private fun blendToward(base: Color, target: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    val inv = 1f - f
    return Color(
        red = base.red * inv + target.red * f,
        green = base.green * inv + target.green * f,
        blue = base.blue * inv + target.blue * f,
        alpha = base.alpha,
    )
}

/**
 * Minimal domain-specific semantic colors that fall outside Material 3's standard [ColorScheme].
 * All surface, container, accent, error, outline, and text colors must come from
 * `MaterialTheme.colorScheme`.
 */
@Immutable
data class TwilightExtendedColors(
    val isDark: Boolean,
    val online: Color,
    val idle: Color,
    val mentionContainer: Color,
    val mentionIndicator: Color,
)

fun extendedColorsFor(isDark: Boolean): TwilightExtendedColors = TwilightExtendedColors(
    isDark = isDark,
    online = if (isDark) Color(0xFF34C770) else Color(0xFF1F9A52),
    idle = if (isDark) Color(0xFFF0B232) else Color(0xFFD99316),
    mentionContainer = if (isDark) Color(0x28F59E0B) else Color(0x22D97706),
    mentionIndicator = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706),
)

val LocalTwilightExtendedColors = staticCompositionLocalOf { extendedColorsFor(isDark = true) }

/**
 * Computes an accessible foreground color (light or dark) over an arbitrary swatch [background].
 */
fun contrastForegroundFor(background: Color): Color {
    val luminance = 0.2126f * background.red + 0.7152f * background.green + 0.0722f * background.blue
    return if (luminance > 0.52f) Color(0xFF16161C) else Color(0xFFF8F8FC)
}

/**
 * Dedicated dark media viewer color tokens so fullscreen image previews stay immersive and legible
 * in both light and dark app themes without hardcoding colors in feature UI files.
 */
@Immutable
data class MediaViewerColors(
    val canvas: Color,
    val chromeContainer: Color,
    val chromeContent: Color,
    val chromeSecondaryContent: Color,
    val chromeActiveContainer: Color,
    val chromeActiveContent: Color,
)

fun mediaViewerColors(): MediaViewerColors = MediaViewerColors(
    canvas = Color(0xFF0A0A0E),
    chromeContainer = Color(0xFF14141A).copy(alpha = 0.72f),
    chromeContent = Color(0xFFF6F6FA),
    chromeSecondaryContent = Color(0xFFC4C4D0),
    chromeActiveContainer = Color(0xFF7B6CE6).copy(alpha = 0.34f),
    chromeActiveContent = Color(0xFFE5E0FF),
)

enum class SettingsCategoryTone {
    APPEARANCE,
    CHAT,
    NOTIFICATIONS,
    VOICE,
    NETWORK,
    STORAGE,
    ADVANCED,
    ABOUT,
}

@Immutable
data class SettingsCategoryBadgeColors(
    val container: Color,
    val content: Color,
)

/**
 * Harmonious, distinct M3 tonal icon badge hues for Settings Home categories.
 * Destructive `errorContainer` is intentionally excluded and reserved for destructive actions.
 */
@Composable
fun settingsCategoryColors(tone: SettingsCategoryTone): SettingsCategoryBadgeColors {
    val isDark = LocalTwilightExtendedColors.current.isDark
    val colorScheme = MaterialTheme.colorScheme
    return when (tone) {
        SettingsCategoryTone.APPEARANCE -> SettingsCategoryBadgeColors(
            container = colorScheme.primaryContainer,
            content = colorScheme.onPrimaryContainer,
        )
        SettingsCategoryTone.CHAT -> SettingsCategoryBadgeColors(
            container = if (isDark) Color(0xFF1E374B) else Color(0xFFD8EEFF),
            content = if (isDark) Color(0xFF9AD0FA) else Color(0xFF0E5380),
        )
        SettingsCategoryTone.NOTIFICATIONS -> SettingsCategoryBadgeColors(
            container = if (isDark) Color(0xFF3E3018) else Color(0xFFFFECD1),
            content = if (isDark) Color(0xFFF3C46C) else Color(0xFF7D5200),
        )
        SettingsCategoryTone.VOICE -> SettingsCategoryBadgeColors(
            container = if (isDark) Color(0xFF1A3A32) else Color(0xFFD6F3EA),
            content = if (isDark) Color(0xFF83DBBE) else Color(0xFF0E5E48),
        )
        SettingsCategoryTone.NETWORK -> SettingsCategoryBadgeColors(
            container = if (isDark) Color(0xFF282E4E) else Color(0xFFE0E5FF),
            content = if (isDark) Color(0xFFB3C0FF) else Color(0xFF2F3F8C),
        )
        SettingsCategoryTone.STORAGE -> SettingsCategoryBadgeColors(
            container = colorScheme.tertiaryContainer,
            content = colorScheme.onTertiaryContainer,
        )
        SettingsCategoryTone.ADVANCED -> SettingsCategoryBadgeColors(
            container = colorScheme.secondaryContainer,
            content = colorScheme.onSecondaryContainer,
        )
        SettingsCategoryTone.ABOUT -> SettingsCategoryBadgeColors(
            container = if (isDark) Color(0xFF2C3440) else Color(0xFFE3EAF2),
            content = if (isDark) Color(0xFFB4C5D9) else Color(0xFF36495E),
        )
    }
}

/**
 * Android 16 Material 3 Expressive settings canvas color:
 * soft `surfaceContainer` in light mode so white `surfaceContainerLowest` cards stand out cleanly,
 * and `surface` in dark/AMOLED mode so `surfaceContainer` cards lift cleanly without borders.
 */
@Composable
fun settingsCanvasColor(): Color =
    if (LocalTwilightExtendedColors.current.isDark) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

/**
 * Android 16 Material 3 Expressive settings card surface color paired with [settingsCanvasColor].
 */
@Composable
fun settingsCardColor(): Color =
    if (LocalTwilightExtendedColors.current.isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

/**
 * Nested control surface inside a [settingsCardColor] container.
 */
@Composable
fun settingsNestedControlColor(): Color =
    if (LocalTwilightExtendedColors.current.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

fun previewColorSchemeFor(
    preset: ThemePreset,
    darkTheme: Boolean = true,
    paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TONAL_SPOT,
    customSeedArgb: Long = DEFAULT_CUSTOM_SEED_ARGB,
    amoledPureBlack: Boolean = false,
    dynamicSeedColor: Color? = null,
): ColorScheme {
    val effectiveDark = if (preset == ThemePreset.LIGHT) false else darkTheme
    val effectiveAmoled = effectiveDark && (amoledPureBlack || preset == ThemePreset.PURE_BLACK)
    return generateTwilightColorScheme(
        preset = preset,
        darkTheme = effectiveDark,
        paletteStyle = paletteStyle,
        customSeedArgb = customSeedArgb,
        amoledPureBlack = effectiveAmoled,
        dynamicSeedColor = dynamicSeedColor,
    )
}

val LocalReduceMotion = staticCompositionLocalOf { false }

val TwilightShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val BaseTypography = Typography()

val TwilightTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontWeight = FontWeight.Bold),
    displayMedium = BaseTypography.displayMedium.copy(fontWeight = FontWeight.Bold),
    displaySmall = BaseTypography.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineLarge = BaseTypography.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = BaseTypography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = BaseTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = BaseTypography.bodyLarge,
    bodyMedium = BaseTypography.bodyMedium,
    bodySmall = BaseTypography.bodySmall,
    labelLarge = BaseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = BaseTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
    labelSmall = BaseTypography.labelSmall,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object InstantMotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TwilightTheme(
    preset: ThemePreset = ThemePreset.TWILIGHT_DARK,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TONAL_SPOT,
    customSeedArgb: Long = DEFAULT_CUSTOM_SEED_ARGB,
    amoledPureBlack: Boolean = false,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = if (preset == ThemePreset.LIGHT) {
        false
    } else {
        resolveDarkTheme(themeMode, systemDark)
    }
    val effectiveAmoled = effectiveDark && (amoledPureBlack || preset == ThemePreset.PURE_BLACK)

    val monetSeed = if (preset == ThemePreset.MONET_DYNAMIC) platformDynamicSeedColor() else null
    val fallbackDynamicScheme = if (preset == ThemePreset.MONET_DYNAMIC && monetSeed == null) {
        platformDynamicColorScheme(darkTheme = effectiveDark)?.let { scheme ->
            if (effectiveAmoled) applyAmoledSurfaces(scheme) else scheme
        }
    } else {
        null
    }

    val targetScheme = remember(
        preset,
        effectiveDark,
        paletteStyle,
        customSeedArgb,
        effectiveAmoled,
        monetSeed?.toArgb(),
        fallbackDynamicScheme?.primary?.toArgb(),
        fallbackDynamicScheme?.surface?.toArgb(),
    ) {
        fallbackDynamicScheme ?: generateTwilightColorScheme(
            preset = preset,
            darkTheme = effectiveDark,
            paletteStyle = paletteStyle,
            customSeedArgb = customSeedArgb,
            amoledPureBlack = effectiveAmoled,
            dynamicSeedColor = monetSeed,
        )
    }

    ConfigureSystemBars(isDark = effectiveDark)

    val animatedScheme = if (reduceMotion) {
        targetScheme
    } else {
        animateColorScheme(
            colorScheme = targetScheme,
            animationSpec = { tween(durationMillis = 200) },
        )
    }

    val extendedColors = remember(effectiveDark) { extendedColorsFor(isDark = effectiveDark) }
    val motionScheme = if (reduceMotion) InstantMotionScheme else MotionScheme.expressive()

    CompositionLocalProvider(
        LocalTwilightExtendedColors provides extendedColors,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialExpressiveTheme(
            colorScheme = animatedScheme,
            motionScheme = motionScheme,
            shapes = TwilightShapes,
            typography = TwilightTypography,
            content = content,
        )
    }
}
