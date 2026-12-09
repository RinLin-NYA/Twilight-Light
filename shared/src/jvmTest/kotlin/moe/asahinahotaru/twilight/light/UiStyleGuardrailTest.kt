/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light

import androidx.compose.ui.graphics.Color
import moe.asahinahotaru.twilight.light.ui.theme.ThemePaletteStyle
import moe.asahinahotaru.twilight.light.ui.theme.ThemePreset
import moe.asahinahotaru.twilight.light.ui.theme.TwilightShapes
import moe.asahinahotaru.twilight.light.ui.theme.contrastForegroundFor
import moe.asahinahotaru.twilight.light.ui.theme.generateTwilightColorScheme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Static style guardrails enforcing Material Design 3 Expressive single-track conventions across
 * `ui/`, `renderer/compose/`, and `desktopApp/`.
 *
 * Only `ui/theme/` and `ui/kit/` may define low-level shape/color/motion primitives.
 * Feature UI files must consume `MaterialTheme.colorScheme`, `MaterialTheme.shapes`,
 * `MaterialTheme.motionScheme`, `LocalTwilightExtendedColors`, `TwilightIcons`, and `ui/kit/`.
 */
class UiStyleGuardrailTest {

    private val repoRoot: File by lazy {
        var dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        while (!File(dir, "settings.gradle.kts").exists() && dir.parentFile != null) {
            dir = dir.parentFile
        }
        dir
    }

    private val primitiveAllowlistPrefixes: List<String> = listOf(
        "ui/theme/",
        "ui/kit/",
        "ui/icons/",
    )

    private fun collectUiSourceFiles(): List<Pair<String, File>> {
        val sharedRoot = File(repoRoot, "shared/src/commonMain/kotlin/moe/asahinahotaru/twilight/light")
        val results = mutableListOf<Pair<String, File>>()
        for (sub in listOf("ui", "renderer/compose")) {
            val dir = File(sharedRoot, sub)
            if (!dir.exists()) continue
            dir.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .forEach { file ->
                    val rel = file.relativeTo(sharedRoot).invariantSeparatorsPath
                    results += rel to file
                }
        }
        val desktopMain = File(repoRoot, "desktopApp/src/main/kotlin/moe/asahinahotaru/twilight/light/main.kt")
        if (desktopMain.exists()) {
            results += "desktopApp/main.kt" to desktopMain
        }
        return results.sortedBy { it.first }
    }

    @Test
    fun amoledSurfaceLadderHasLegibleTonalContrastWithoutBorders() {
        val scheme = generateTwilightColorScheme(
            preset = ThemePreset.TWILIGHT_DARK,
            darkTheme = true,
            paletteStyle = ThemePaletteStyle.EXPRESSIVE,
            amoledPureBlack = true,
        )
        assertEquals(Color.Black, scheme.background)
        assertEquals(Color.Black, scheme.surface)
        assertEquals(Color.Black, scheme.surfaceContainerLowest)

        fun luminance(c: Color): Float = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
        val lowest = luminance(scheme.surfaceContainerLowest)
        val low = luminance(scheme.surfaceContainerLow)
        val mid = luminance(scheme.surfaceContainer)
        val high = luminance(scheme.surfaceContainerHigh)
        val highest = luminance(scheme.surfaceContainerHighest)

        assertTrue(low > lowest + 0.04f, "surfaceContainerLow ($low) must lift visibly above pure black ($lowest)")
        assertTrue(mid > low, "surfaceContainer ($mid) must exceed surfaceContainerLow ($low)")
        assertTrue(high > mid, "surfaceContainerHigh ($high) must exceed surfaceContainer ($mid)")
        assertTrue(highest > high, "surfaceContainerHighest ($highest) must exceed surfaceContainerHigh ($high)")
    }

    @Test
    fun contrastForegroundAdaptsToLightAndDarkSwatches() {
        val onLight = contrastForegroundFor(Color(0xFFF5F5F5))
        val onDark = contrastForegroundFor(Color(0xFF1A1A22))
        assertTrue(onLight.red < 0.2f, "Expected dark ink on light swatch")
        assertTrue(onDark.red > 0.8f, "Expected light ink on dark swatch")
    }

    @Test
    fun twilightShapesAreInitialized() {
        assertTrue(TwilightShapes.extraSmall != TwilightShapes.extraLarge)
    }

    @Test
    fun migratedUiFilesObeyMaterial3ExpressiveGuardrails() {
        val hardcodedColorRegex = Regex("""Color\(\s*0x|Color\.White\b|Color\.Black\b""")
        val hardcodedRadiusRegex = Regex("""RoundedCornerShape\(""")
        val legacyTokensRegex = Regex("""\bLocalTwilightColors\b|\bTwilightColorTokens\b""")
        val amoledBorderHackRegex = Regex("""isAmoled.*BorderStroke|BorderStroke.*isAmoled""")
        val hardcodedMotionRegex = Regex("""\b(tween|spring)\(""")
        val unicodePseudoIconRegex = Regex("""["'][✓⧉✕▾▸‹›▶⏸❐□↓↻]["']""")

        val violations = mutableListOf<String>()

        for ((relPath, file) in collectUiSourceFiles()) {
            if (primitiveAllowlistPrefixes.any { relPath.startsWith(it) }) continue

            val text = file.readText()
            val lines = text.lines()

            lines.forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("import ")) {
                    return@forEachIndexed
                }
                val loc = "$relPath:${idx + 1}"
                if (hardcodedColorRegex.containsMatchIn(trimmed)) {
                    violations += "[$loc] Hardcoded Color literal: $trimmed"
                }
                if (hardcodedRadiusRegex.containsMatchIn(trimmed)) {
                    violations += "[$loc] Hardcoded RoundedCornerShape (use MaterialTheme.shapes or CircleShape): $trimmed"
                }
                if (legacyTokensRegex.containsMatchIn(trimmed)) {
                    violations += "[$loc] Legacy LocalTwilightColors usage (use MaterialTheme.colorScheme / LocalTwilightExtendedColors): $trimmed"
                }
                if (amoledBorderHackRegex.containsMatchIn(trimmed)) {
                    violations += "[$loc] Conditional isAmoled BorderStroke hack (rely on AMOLED tonal surface ladder): $trimmed"
                }
                if (hardcodedMotionRegex.containsMatchIn(trimmed)) {
                    violations += "[$loc] Hardcoded tween/spring (use MaterialTheme.motionScheme / ui/kit/TwilightMotion): $trimmed"
                }
                if (unicodePseudoIconRegex.containsMatchIn(trimmed)) {
                    violations += "[$loc] Unicode pseudo-icon literal (use TwilightIcons): $trimmed"
                }
            }

            // Detect disconnected .hoverable(interactionSource) followed by .clickable( without interactionSource
            val disconnectedHoverClick = Regex(
                """\.hoverable\(\s*([a-zA-Z_][a-zA-Z0-9_]*)[^)]*\)(?:(?!interactionSource).){0,220}\.clickable\((?!\s*interactionSource)""",
                setOf(RegexOption.DOT_MATCHES_ALL),
            )
            if (disconnectedHoverClick.containsMatchIn(text)) {
                violations += "[$relPath] Disconnected .hoverable(interactionSource) + .clickable() without passing the same interactionSource"
            }
        }

        assertTrue(
            violations.isEmpty(),
            "M3E UI style guardrail violations found:\n" + violations.joinToString("\n"),
        )
    }
}
