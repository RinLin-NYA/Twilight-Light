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

import platform.Foundation.NSRecursiveLock
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter

private object IosPlatformNotificationBridge : PlatformNotificationBridge {
    private val lock = NSRecursiveLock()
    private val idsByChannel = mutableMapOf<String, MutableSet<String>>()
    private var authRequested = false

    private fun ensureAuthorization() {
        lock.lock()
        val shouldRequest = !authRequested
        authRequested = true
        lock.unlock()
        if (!shouldRequest) return
        val center = UNUserNotificationCenter.currentNotificationCenter()
        val options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        center.requestAuthorizationWithOptions(options) { _, _ -> }
    }

    override fun showNotification(payload: OsNotificationPayload) {
        ensureAuthorization()
        val center = UNUserNotificationCenter.currentNotificationCenter()
        val content = UNMutableNotificationContent().apply {
            setTitle(payload.channelLabel.ifBlank { "Twilight Light" })
            val bodyText = if (payload.hideContent) {
                "New message"
            } else {
                val preview = payload.preview.ifBlank { "New message" }
                if (payload.senderName.isNotBlank()) "${payload.senderName}: $preview" else preview
            }
            setBody(bodyText)
            setSound(UNNotificationSound.defaultSound())
            setUserInfo(
                mapOf<Any?, Any?>(
                    "channelKind" to payload.channelKind,
                    "channelId" to payload.channelId,
                    "messageId" to payload.messageId,
                ),
            )
        }
        val identifier = "twilight_${payload.channelKey}_${payload.id}"
        val request = UNNotificationRequest.requestWithIdentifier(
            identifier = identifier,
            content = content,
            trigger = null,
        )
        lock.lock()
        idsByChannel.getOrPut(payload.channelKey) { mutableSetOf() }.add(identifier)
        lock.unlock()
        center.addNotificationRequest(request) { _ -> }
    }

    override fun cancelForChannel(channelKey: String) {
        lock.lock()
        val ids = idsByChannel.remove(channelKey)?.toList().orEmpty()
        lock.unlock()
        if (ids.isEmpty()) return
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.removeDeliveredNotificationsWithIdentifiers(ids)
        center.removePendingNotificationRequestsWithIdentifiers(ids)
    }

    override fun cancelAll() {
        lock.lock()
        idsByChannel.clear()
        lock.unlock()
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.removeAllDeliveredNotifications()
        center.removeAllPendingNotificationRequests()
    }
}

actual fun createPlatformNotificationBridge(): PlatformNotificationBridge = IosPlatformNotificationBridge
