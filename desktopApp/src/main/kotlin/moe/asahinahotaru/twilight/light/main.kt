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

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import moe.asahinahotaru.twilight.light.core.platform.DesktopLifecycleBridge
import moe.asahinahotaru.twilight.light.core.platform.DesktopNotificationBridge
import moe.asahinahotaru.twilight.light.core.platform.PickedFile
import moe.asahinahotaru.twilight.light.di.getTwilightAppStore
import moe.asahinahotaru.twilight.light.di.getTwilightMetaRepository
import moe.asahinahotaru.twilight.light.di.initTwilightKoin
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.state.TwilightUiState
import moe.asahinahotaru.twilight.light.domain.state.WorkspaceSection
import moe.asahinahotaru.twilight.light.storage.repository.DesktopWindowBounds
import moe.asahinahotaru.twilight.light.ui.icons.TwilightIcons
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButton
import moe.asahinahotaru.twilight.light.ui.kit.TwilightIconButtonStyle
import moe.asahinahotaru.twilight.light.ui.kit.rememberDesktopWindowLabels
import moe.asahinahotaru.twilight.light.ui.theme.generateTwilightColorScheme
import moe.asahinahotaru.twilight.light.ui.theme.resolveDarkTheme
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import java.awt.dnd.DropTargetEvent
import java.awt.dnd.DropTargetListener
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import java.awt.image.BufferedImage
import java.io.File
import java.net.URI
import java.nio.file.Files
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MAX_DROP_FILE_BYTES = 100L * 1024L * 1024L

fun main() {
    initTwilightKoin()
    val metaRepository = getTwilightMetaRepository()
    val savedScaleOverride = runCatching { metaRepository.getUiScaleOverride() }.getOrNull()
    val savedBounds = runCatching { metaRepository.getDesktopWindowBounds() }.getOrNull()

    configureDesktopDisplayScale(savedScaleOverride?.toDouble())

    application {
        val store = remember { getTwilightAppStore() }
        val appState by store.state.collectAsState()
        val initialPlacement = if (savedBounds?.maximized == true) {
            WindowPlacement.Maximized
        } else {
            WindowPlacement.Floating
        }
        val initialSize = DpSize(
            width = (savedBounds?.widthDp ?: 1200).coerceIn(640, 3840).dp,
            height = (savedBounds?.heightDp ?: 800).coerceIn(480, 2160).dp,
        )
        val savedX = savedBounds?.xDp
        val savedY = savedBounds?.yDp
        val initialPosition = if (savedX != null && savedY != null) {
            WindowPosition.Absolute(
                x = savedX.coerceIn(0, 3200).dp,
                y = savedY.coerceIn(0, 1800).dp,
            )
        } else {
            WindowPosition.PlatformDefault
        }
        val windowState = rememberWindowState(
            placement = initialPlacement,
            position = initialPosition,
            size = initialSize,
        )
        var isDragOverFiles by remember { mutableStateOf(false) }
        var windowVisible by remember { mutableStateOf(true) }

        fun shutdownApp() {
            try {
                metaRepository.setDesktopWindowBounds(captureWindowBounds(windowState))
            } catch (_: Exception) {
                // Best-effort persistence on exit
            }
            store.close()
            exitApplication()
        }

        val trayColors = remember(
            appState.themePreset,
            appState.themeMode,
            appState.themePaletteStyle,
            appState.customSeedColorArgb,
            appState.amoledPureBlack,
        ) {
            val scheme = generateTwilightColorScheme(
                preset = appState.themePreset,
                darkTheme = resolveDarkTheme(appState.themeMode, systemDark = true),
                paletteStyle = appState.themePaletteStyle,
                customSeedArgb = appState.customSeedColorArgb,
                amoledPureBlack = appState.amoledPureBlack,
            )
            scheme.primary.toArgb() to scheme.onPrimary.toArgb()
        }

        val traySupported = remember { runCatching { SystemTray.isSupported() }.getOrDefault(false) }
        DisposableEffect(appState.desktopMinimizeToTray, traySupported, trayColors) {
            if (!appState.desktopMinimizeToTray || !traySupported) {
                onDispose {}
            } else {
                val tray = runCatching { SystemTray.getSystemTray() }.getOrNull()
                val icon = if (tray != null) {
                    val popup = PopupMenu().apply {
                        add(
                            MenuItem("Show Twilight Light").apply {
                                addActionListener {
                                    SwingUtilities.invokeLater { windowVisible = true }
                                }
                            },
                        )
                        addSeparator()
                        add(
                            MenuItem("Quit").apply {
                                addActionListener {
                                    SwingUtilities.invokeLater { shutdownApp() }
                                }
                            },
                        )
                    }
                    TrayIcon(
                        createDesktopTrayImage(
                            outerArgb = trayColors.first,
                            innerArgb = trayColors.second,
                        ),
                        "Twilight Light",
                        popup,
                    ).apply {
                        isImageAutoSize = true
                        addActionListener {
                            SwingUtilities.invokeLater { windowVisible = true }
                        }
                    }
                } else {
                    null
                }
                if (tray != null && icon != null) {
                    try {
                        tray.add(icon)
                        DesktopNotificationBridge.trayIcon = icon
                    } catch (_: Exception) {
                        // Best-effort tray icon registration
                    }
                }
                onDispose {
                    if (DesktopNotificationBridge.trayIcon === icon) {
                        DesktopNotificationBridge.trayIcon = null
                    }
                    if (tray != null && icon != null) {
                        try {
                            tray.remove(icon)
                        } catch (_: Exception) {
                            // Best-effort tray icon removal
                        }
                    }
                }
            }
        }

        // Debounced persistence of window bounds while resizing/moving
        LaunchedEffect(windowState) {
            snapshotFlow { captureWindowBounds(windowState) }
                .distinctUntilChanged()
                .collectLatest { bounds ->
                    delay(400L)
                    try {
                        metaRepository.setDesktopWindowBounds(bounds)
                    } catch (_: Exception) {
                        // Best-effort persistence
                    }
                }
        }

        val useCustomTitleBar = appState.desktopCustomTitleBar
        key(useCustomTitleBar) {
            Window(
                onCloseRequest = {
                    if (appState.desktopMinimizeToTray && traySupported) {
                        windowVisible = false
                    } else {
                        shutdownApp()
                    }
                },
                visible = windowVisible,
                undecorated = useCustomTitleBar,
                title = "Twilight Light",
                state = windowState,
            ) {
                LaunchedEffect(windowVisible) {
                    if (!windowVisible) {
                        DesktopLifecycleBridge.setForeground(false)
                    } else {
                        DesktopLifecycleBridge.setForeground(window.isFocused)
                    }
                }
                DisposableEffect(window) {
                    val focusListener = object : WindowFocusListener {
                        override fun windowGainedFocus(e: WindowEvent?) {
                            DesktopLifecycleBridge.setForeground(windowVisible)
                        }

                        override fun windowLostFocus(e: WindowEvent?) {
                            DesktopLifecycleBridge.setForeground(false)
                        }
                    }
                    window.addWindowFocusListener(focusListener)
                    DesktopLifecycleBridge.setForeground(windowVisible && window.isFocused)
                    onDispose {
                        window.removeWindowFocusListener(focusListener)
                    }
                }

                DisposableEffect(window) {
                    val listener = object : DropTargetListener {
                        override fun dragEnter(dtde: DropTargetDragEvent) {
                            if (hasSupportedFileFlavor(dtde.transferable)) {
                                dtde.acceptDrag(DnDConstants.ACTION_COPY)
                                isDragOverFiles = true
                            } else {
                                dtde.rejectDrag()
                            }
                        }

                        override fun dragOver(dtde: DropTargetDragEvent) {
                            if (hasSupportedFileFlavor(dtde.transferable)) {
                                dtde.acceptDrag(DnDConstants.ACTION_COPY)
                                isDragOverFiles = true
                            } else {
                                dtde.rejectDrag()
                            }
                        }

                        override fun dropActionChanged(dtde: DropTargetDragEvent) = Unit

                        override fun dragExit(dte: DropTargetEvent) {
                            isDragOverFiles = false
                        }

                        override fun drop(dtde: DropTargetDropEvent) {
                            isDragOverFiles = false
                            if (!hasSupportedFileFlavor(dtde.transferable)) {
                                dtde.rejectDrop()
                                return
                            }
                            dtde.acceptDrop(DnDConstants.ACTION_COPY)
                            val droppedFiles = extractDroppedFiles(dtde.transferable)
                            dtde.dropComplete(droppedFiles.isNotEmpty())
                            val firstFile = droppedFiles.firstOrNull { it.isFile && it.canRead() } ?: return
                            if (firstFile.length() > MAX_DROP_FILE_BYTES) return
                            val picked = readDroppedFile(firstFile) ?: return
                            store.uploadExternalFile(picked)
                        }
                    }
                    val previous = window.dropTarget
                    window.dropTarget = DropTarget(window, DnDConstants.ACTION_COPY, listener, true)
                    onDispose {
                        window.dropTarget = previous
                    }
                }

                val customBarSlot: (@Composable () -> Unit)? = if (useCustomTitleBar) {
                    {
                        DesktopCustomTitleBar(
                            state = appState,
                            store = store,
                            isMaximized = windowState.placement == WindowPlacement.Maximized,
                            onMinimize = { windowState.isMinimized = true },
                            onToggleMaximize = {
                                windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
                                    WindowPlacement.Floating
                                } else {
                                    WindowPlacement.Maximized
                                }
                            },
                            onClose = {
                                if (appState.desktopMinimizeToTray && traySupported) {
                                    windowVisible = false
                                } else {
                                    shutdownApp()
                                }
                            },
                        )
                    }
                } else {
                    null
                }

                App(
                    isDragOverFiles = isDragOverFiles,
                    topWindowBar = customBarSlot,
                )
            }
        }
    }
}

@Composable
private fun WindowScope.DesktopCustomTitleBar(
    state: TwilightUiState,
    store: TwilightAppStore,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val labels = rememberDesktopWindowLabels()
    val channelLabel = when (state.workspaceSection) {
        WorkspaceSection.PUBLIC_ROOMS -> "# ${state.activeRoom.name}"
        WorkspaceSection.MANAGED_ROOMS -> state.activeManagedRoom?.let { "# ${it.name}" } ?: "Rooms"
        WorkspaceSection.DIRECT_MESSAGES -> state.activeDmConversation?.peer?.displayName?.ifBlank { "DM" } ?: "DMs"
    }

    WindowDraggableArea(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(colorScheme.surfaceContainerLowest)
                .pointerInput(onToggleMaximize) {
                    detectTapGestures(onDoubleTap = { onToggleMaximize() })
                }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Left: Browser-style Back / Forward channel history
            TwilightIconButton(
                onClick = store::navigateChannelBack,
                icon = TwilightIcons.ArrowBack,
                contentDescription = labels.back,
                enabled = state.canNavigateBack,
                compact = true,
                iconSize = 16.dp,
            )
            TwilightIconButton(
                onClick = store::navigateChannelForward,
                icon = TwilightIcons.ArrowForward,
                contentDescription = labels.forward,
                enabled = state.canNavigateForward,
                compact = true,
                iconSize = 16.dp,
            )

            // Center: Active server + channel title
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${state.activeServer.name}  ·  $channelLabel",
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Right: Window controls (Material Symbols Rounded + M3 IconButtons)
            TwilightIconButton(
                onClick = onMinimize,
                icon = TwilightIcons.Minimize,
                contentDescription = labels.minimize,
                compact = true,
                iconSize = 16.dp,
            )
            TwilightIconButton(
                onClick = onToggleMaximize,
                icon = if (isMaximized) TwilightIcons.FilterNone else TwilightIcons.CropSquare,
                contentDescription = if (isMaximized) labels.restore else labels.maximize,
                compact = true,
                iconSize = 15.dp,
            )
            TwilightIconButton(
                onClick = onClose,
                icon = TwilightIcons.Close,
                contentDescription = labels.close,
                style = TwilightIconButtonStyle.DESTRUCTIVE_TONAL,
                compact = true,
                iconSize = 15.dp,
            )
        }
    }
}

private fun createDesktopTrayImage(
    outerArgb: Int,
    innerArgb: Int,
): BufferedImage {
    val size = 24
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.color = java.awt.Color(outerArgb, true)
    g.fillOval(2, 2, size - 4, size - 4)
    g.color = java.awt.Color(innerArgb, true)
    g.fillOval(8, 8, size - 16, size - 16)
    g.dispose()
    return image
}

private fun captureWindowBounds(windowState: WindowState): DesktopWindowBounds {
    val pos = windowState.position
    val xDp = if (pos is WindowPosition.Absolute) pos.x.value.roundToInt() else null
    val yDp = if (pos is WindowPosition.Absolute) pos.y.value.roundToInt() else null
    return DesktopWindowBounds(
        widthDp = windowState.size.width.value.roundToInt().coerceIn(640, 4096),
        heightDp = windowState.size.height.value.roundToInt().coerceIn(480, 2560),
        xDp = xDp,
        yDp = yDp,
        maximized = windowState.placement == WindowPlacement.Maximized,
    )
}

private val uriListFlavor: DataFlavor? = runCatching {
    DataFlavor("text/uri-list;class=java.lang.String")
}.getOrNull()

private fun hasSupportedFileFlavor(transferable: Transferable): Boolean {
    if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) return true
    val uriFlavor = uriListFlavor
    return uriFlavor != null && transferable.isDataFlavorSupported(uriFlavor)
}

private fun extractDroppedFiles(transferable: Transferable): List<File> {
    if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
        val raw = runCatching { transferable.getTransferData(DataFlavor.javaFileListFlavor) }.getOrNull()
        val files = (raw as? List<*>)?.filterIsInstance<File>().orEmpty()
        if (files.isNotEmpty()) return files
    }
    val uriFlavor = uriListFlavor
    if (uriFlavor != null && transferable.isDataFlavorSupported(uriFlavor)) {
        val raw = runCatching { transferable.getTransferData(uriFlavor) as? String }.getOrNull().orEmpty()
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { line ->
                runCatching { File(URI(line)) }.getOrNull()
            }
            .toList()
    }
    return emptyList()
}

private fun readDroppedFile(file: File): PickedFile? {
    val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
    val detectedMime = runCatching { Files.probeContentType(file.toPath()) }.getOrNull()
        ?: guessMimeByExtension(file.extension)
    return PickedFile(
        name = file.name,
        mimeType = detectedMime,
        bytes = bytes,
    )
}

private fun guessMimeByExtension(ext: String): String = when (ext.lowercase(Locale.ROOT)) {
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    "bmp" -> "image/bmp"
    "svg" -> "image/svg+xml"
    "mp4" -> "video/mp4"
    "webm" -> "video/webm"
    "mp3" -> "audio/mpeg"
    "ogg" -> "audio/ogg"
    "wav" -> "audio/wav"
    "pdf" -> "application/pdf"
    "txt", "md", "log" -> "text/plain"
    "json" -> "application/json"
    "zip" -> "application/zip"
    else -> "application/octet-stream"
}

/**
 * Automatically adapts Java2D / Skiko scaling on Linux desktops (Wayland compositors, KDE, GNOME,
 * X11 Xft.dpi) before AWT initializes. Explicit user overrides in Settings take precedence.
 */
private fun configureDesktopDisplayScale(userOverrideScale: Double?) {
    val osName = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT)
    if (osName.contains("linux")) {
        System.setProperty("awt.useSystemAAFontSettings", "on")
        System.setProperty("swing.aatext", "true")
    }

    if (!System.getProperty("sun.java2d.uiScale").isNullOrBlank()) return

    val targetScale = userOverrideScale ?: if (osName.contains("linux")) detectLinuxDisplayScale() else null
    if (targetScale == null) return
    val clamped = targetScale.coerceIn(0.75, 4.0)
    if (abs(clamped - 1.0) > 0.02 || userOverrideScale != null) {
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
