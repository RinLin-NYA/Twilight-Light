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

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import moe.asahinahotaru.twilight.light.di.initTwilightKoin
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

fun main() {
    configureDesktopDisplayScale()
    application {
        initTwilightKoin()
        Window(
            onCloseRequest = ::exitApplication,
            title = "Twilight Light",
            state = rememberWindowState(width = 1200.dp, height = 800.dp),
        ) {
            App()
        }
    }
}

/**
 * Automatically adapts Java2D / Skiko scaling on Linux desktops (Wayland compositors, KDE, GNOME,
 * X11 Xft.dpi) before AWT initializes. macOS and Windows already handle HiDPI natively.
 */
private fun configureDesktopDisplayScale() {
    val osName = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT)
    if (!osName.contains("linux")) return

    System.setProperty("awt.useSystemAAFontSettings", "on")
    System.setProperty("swing.aatext", "true")

    if (!System.getProperty("sun.java2d.uiScale").isNullOrBlank()) return

    val detected = detectLinuxDisplayScale() ?: return
    val clamped = detected.coerceIn(0.75, 4.0)
    if (abs(clamped - 1.0) > 0.02) {
        val formatted = String.format(Locale.ROOT, "%.2f", clamped).trimEnd('0').trimEnd('.')
        System.setProperty("sun.java2d.uiScale.enabled", "true")
        System.setProperty("sun.java2d.uiScale", formatted)
    }
}

internal fun detectLinuxDisplayScale(): Double? {
    // 1. Explicit app or toolkit environment overrides
    listOf("TWILIGHT_UI_SCALE", "QT_SCALE_FACTOR", "GDK_SCALE", "ELM_SCALE", "WINIT_X11_SCALE_FACTOR")
        .firstNotNullOfOrNull { env -> System.getenv(env)?.trim()?.toDoubleOrNull()?.takeIf { it in 0.5..4.0 } }
        ?.let { return it }

    // 2. Wayland compositor queries (scoped to the active compositor for fast startup)
    if (!System.getenv("WAYLAND_DISPLAY").isNullOrBlank()) {
        if (!System.getenv("HYPRLAND_INSTANCE_SIGNATURE").isNullOrBlank()) {
            detectFromHyprland()?.let { return it }
        }
        if (!System.getenv("NIRI_SOCKET").isNullOrBlank()) {
            detectFromNiri()?.let { return it }
        }
        if (!System.getenv("SWAYSOCK").isNullOrBlank()) {
            detectFromSway()?.let { return it }
        }
        val desktop = System.getenv("XDG_CURRENT_DESKTOP").orEmpty().uppercase(Locale.ROOT)
        if (desktop.contains("KDE") || !System.getenv("KDE_FULL_SESSION").isNullOrBlank()) {
            detectFromKde()?.let { return it }
        }
        if (desktop.contains("GNOME") || desktop.contains("GTK")) {
            detectFromGnome()?.let { return it }
        }
        detectFromWlrRandr()?.let { return it }
    }

    // 3. X11 XRDB Xft.dpi (works for X11 and XWayland with KDE/GNOME/Hyprland Xft sync)
    if (!System.getenv("DISPLAY").isNullOrBlank()) {
        detectFromXrdb()?.let { return it }
    }

    // 4. Static KDE / GNOME config fallback
    detectFromKdeConfigFiles()?.let { return it }
    return null
}

private fun detectFromHyprland(): Double? {
    val out = runQuickCommand(listOf("hyprctl", "monitors", "-j")) ?: return null
    val focusedBlock = Regex("""\{[^{}]*"focused"\s*:\s*true[^{}]*\}""").find(out)?.value ?: out
    return Regex(""""scale"\s*:\s*([0-9]+(?:\.[0-9]+)?)""")
        .find(focusedBlock)?.groupValues?.get(1)?.toDoubleOrNull()
        ?.takeIf { it in 0.5..4.0 }
}

private fun detectFromNiri(): Double? {
    val out = runQuickCommand(listOf("niri", "msg", "-j", "outputs")) ?: return null
    return Regex(""""scale"\s*:\s*([0-9]+(?:\.[0-9]+)?)""")
        .findAll(out)
        .mapNotNull { it.groupValues[1].toDoubleOrNull()?.takeIf { s -> s in 0.5..4.0 } }
        .maxOrNull()
}

private fun detectFromSway(): Double? {
    val out = runQuickCommand(listOf("swaymsg", "-t", "get_outputs")) ?: return null
    val focusedBlock = Regex("""\{[^{}]*"focused"\s*:\s*true[^{}]*\}""").find(out)?.value ?: out
    return Regex(""""scale"\s*:\s*([0-9]+(?:\.[0-9]+)?)""")
        .find(focusedBlock)?.groupValues?.get(1)?.toDoubleOrNull()
        ?.takeIf { it in 0.5..4.0 }
}

private fun detectFromKde(): Double? {
    val out = runQuickCommand(listOf("kscreen-doctor", "-o"))
    if (out != null) {
        val clean = out.replace(Regex("\u001B\\[[;\\d]*m"), "")
        val scale = Regex("""Scale:\s*([0-9]+(?:\.[0-9]+)?)""")
            .findAll(clean)
            .mapNotNull { it.groupValues[1].toDoubleOrNull()?.takeIf { s -> s in 0.5..4.0 } }
            .maxOrNull()
        if (scale != null) return scale
    }
    return detectFromKdeConfigFiles()
}

private fun detectFromKdeConfigFiles(): Double? {
    val home = System.getProperty("user.home").orEmpty()
    if (home.isBlank()) return null

    val kwinrc = File(home, ".config/kwinrc")
    if (kwinrc.isFile) {
        val text = runCatching { kwinrc.readText() }.getOrNull().orEmpty()
        val xwaylandSection = Regex("""\[Xwayland\]([\s\S]*?)(?:\n\[|\z)""").find(text)?.groupValues?.get(1)
        val scale = xwaylandSection?.let {
            Regex("""(?m)^Scale\s*=\s*([0-9]+(?:\.[0-9]+)?)""").find(it)?.groupValues?.get(1)?.toDoubleOrNull()
        }
        if (scale != null && scale in 0.5..4.0) return scale
    }

    val kdeglobals = File(home, ".config/kdeglobals")
    if (kdeglobals.isFile) {
        val text = runCatching { kdeglobals.readText() }.getOrNull().orEmpty()
        val dpi = Regex("""(?m)^forceFontDPI\s*=\s*([0-9]+(?:\.[0-9]+)?)""")
            .find(text)?.groupValues?.get(1)?.toDoubleOrNull()
        if (dpi != null && dpi > 0.0) {
            val factor = dpi / 96.0
            if (factor in 0.5..4.0) return factor
        }
    }
    return null
}

private fun detectFromGnome(): Double? {
    val textScale = runQuickCommand(listOf("gsettings", "get", "org.gnome.desktop.interface", "text-scaling-factor"))
        ?.trim()?.toDoubleOrNull() ?: 1.0
    val intScale = runQuickCommand(listOf("gsettings", "get", "org.gnome.desktop.interface", "scaling-factor"))
        ?.let { Regex("""([0-9]+)""").find(it)?.groupValues?.get(1)?.toDoubleOrNull() }
        ?.takeIf { it >= 1.0 } ?: 1.0
    val combined = textScale * intScale
    return combined.takeIf { it in 0.5..4.0 && abs(it - 1.0) > 0.02 }
}

private fun detectFromWlrRandr(): Double? {
    val out = runQuickCommand(listOf("wlr-randr")) ?: return null
    return Regex("""Scale:\s*([0-9]+(?:\.[0-9]+)?)""")
        .findAll(out)
        .mapNotNull { it.groupValues[1].toDoubleOrNull()?.takeIf { s -> s in 0.5..4.0 } }
        .maxOrNull()
}

private fun detectFromXrdb(): Double? {
    val out = runQuickCommand(listOf("xrdb", "-query")) ?: return null
    val dpi = Regex("""(?m)^Xft\.dpi:\s*([0-9]+(?:\.[0-9]+)?)""")
        .find(out)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
    val factor = dpi / 96.0
    return factor.takeIf { it in 0.5..4.0 }
}

private fun runQuickCommand(cmd: List<String>, timeoutMs: Long = 350L): String? = runCatching {
    val process = ProcessBuilder(cmd).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().readText()
    if (!process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
        process.destroyForcibly()
        return null
    }
    if (process.exitValue() == 0) output else null
}.getOrNull()
