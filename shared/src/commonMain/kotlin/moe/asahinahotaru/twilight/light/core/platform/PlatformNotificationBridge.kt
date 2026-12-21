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

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertKind

data class OsNotificationPayload(
    val id: Int,
    val channelKey: String,
    val channelKind: String,
    val channelId: String,
    val channelLabel: String,
    val messageId: String,
    val senderName: String,
    val preview: String,
    val kind: AlertKind,
    val hideContent: Boolean,
)

data class NotificationNavTarget(
    val channelKind: String,
    val channelId: String,
    val messageId: String = "",
)

/**
 * Shared navigation bus fed by OS notification tap handlers (Android Activity Intent, iOS UNUserNotificationCenter).
 */
object NotificationNavigationBus {
    private val _targets = MutableSharedFlow<NotificationNavTarget>(extraBufferCapacity = 8)
    val targets: SharedFlow<NotificationNavTarget> = _targets.asSharedFlow()

    fun emit(target: NotificationNavTarget) {
        _targets.tryEmit(target)
    }
}

/**
 * Delivers OS-native local notifications across Android, Desktop JVM, and iOS.
 */
interface PlatformNotificationBridge {
    fun showNotification(payload: OsNotificationPayload)
    fun cancelForChannel(channelKey: String)
    fun cancelAll()
}

expect fun createPlatformNotificationBridge(): PlatformNotificationBridge
