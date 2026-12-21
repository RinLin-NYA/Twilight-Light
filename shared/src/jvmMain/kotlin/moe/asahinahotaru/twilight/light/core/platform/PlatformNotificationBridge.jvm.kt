/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.platform

import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import java.awt.TrayIcon
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Registers the active desktop [TrayIcon] so OS notifications can prefer native tray balloons
 * with safe fallback to `notify-send` (Linux) or `osascript` (macOS).
 */
object DesktopNotificationBridge {
    @Volatile
    var trayIcon: TrayIcon? = null
}

private object JvmPlatformNotificationBridge : PlatformNotificationBridge {
    override fun showNotification(payload: OsNotificationPayload) {
        val title = payload.channelLabel.ifBlank { "Twilight Light" }
        val body = if (payload.hideContent) {
            "New message"
        } else {
            val preview = payload.preview.ifBlank { "New message" }
            if (payload.senderName.isNotBlank()) "${payload.senderName}: $preview" else preview
        }

        val tray = DesktopNotificationBridge.trayIcon
        if (tray != null) {
            val delivered = runCatching {
                tray.displayMessage(title, body, TrayIcon.MessageType.INFO)
                true
            }.getOrDefault(false)
            if (delivered) return
        }

        val osName = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT)
        if (osName.contains("linux")) {
            thread(isDaemon = true, name = "twilight-notify") {
                runCatching {
                    ProcessBuilder(
                        "notify-send",
                        "-a",
                        "Twilight Light",
                        title,
                        body,
                    ).start()
                }.onFailure { e ->
                    TwilightLogBuffer.debug("Notify", "notify-send unavailable: ${e.message}")
                }
            }
        } else if (osName.contains("mac")) {
            val escapedTitle = title.replace("\\", "\\\\").replace("\"", "\\\"")
            val escapedBody = body.replace("\\", "\\\\").replace("\"", "\\\"")
            thread(isDaemon = true, name = "twilight-notify") {
                runCatching {
                    ProcessBuilder(
                        "osascript",
                        "-e",
                        "display notification \"$escapedBody\" with title \"$escapedTitle\"",
                    ).start()
                }.onFailure { e ->
                    TwilightLogBuffer.debug("Notify", "osascript notification failed: ${e.message}")
                }
            }
        }
    }

    override fun cancelForChannel(channelKey: String) = Unit

    override fun cancelAll() = Unit
}

actual fun createPlatformNotificationBridge(): PlatformNotificationBridge = JvmPlatformNotificationBridge
