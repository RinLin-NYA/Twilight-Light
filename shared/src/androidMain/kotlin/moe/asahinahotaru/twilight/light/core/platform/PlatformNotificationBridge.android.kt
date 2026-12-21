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

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.protocol.alerts.AlertKind

object AndroidNotificationExtras {
    const val CHANNEL_KIND = "twilight_channel_kind"
    const val CHANNEL_ID = "twilight_channel_id"
    const val MESSAGE_ID = "twilight_message_id"

    const val CHANNEL_MENTIONS = "twilight_mentions"
    const val CHANNEL_DM = "twilight_dm"
    const val CHANNEL_MESSAGES = "twilight_messages"
}

private object AndroidPlatformNotificationBridge : PlatformNotificationBridge {
    private val lock = Any()
    private val activeIdsByChannel = mutableMapOf<String, MutableSet<Int>>()
    @Volatile
    private var channelsCreated = false

    override fun showNotification(payload: OsNotificationPayload) {
        val context = AndroidPlatformContext.getContextOrNull() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = runCatching {
            context.getSystemService(NotificationManager::class.java)
        }.getOrNull() ?: return

        ensureChannels(manager)

        val channelId = when (payload.kind) {
            AlertKind.MENTION, AlertKind.REPLY, AlertKind.EVERYONE -> AndroidNotificationExtras.CHANNEL_MENTIONS
            AlertKind.DIRECT_MESSAGE -> AndroidNotificationExtras.CHANNEL_DM
            else -> AndroidNotificationExtras.CHANNEL_MESSAGES
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AndroidNotificationExtras.CHANNEL_KIND, payload.channelKind)
            putExtra(AndroidNotificationExtras.CHANNEL_ID, payload.channelId)
            putExtra(AndroidNotificationExtras.MESSAGE_ID, payload.messageId)
        }
        val pendingIntent = launchIntent?.let {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            PendingIntent.getActivity(context, payload.id, it, flags)
        }

        val title = payload.channelLabel.ifBlank { "Twilight Light" }
        val body = if (payload.hideContent) {
            "New message"
        } else {
            val preview = payload.preview.ifBlank { "New message" }
            if (payload.senderName.isNotBlank()) "${payload.senderName}: $preview" else preview
        }

        val smallIcon = context.applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.sym_action_chat
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }
        builder
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
        if (!payload.hideContent && body.length > 48) {
            builder.setStyle(Notification.BigTextStyle().bigText(body))
        }
        if (pendingIntent != null) {
            builder.setContentIntent(pendingIntent)
        }

        runCatching {
            manager.notify(payload.id, builder.build())
            synchronized(lock) {
                activeIdsByChannel.getOrPut(payload.channelKey) { mutableSetOf() }.add(payload.id)
            }
        }.onFailure { e ->
            TwilightLogBuffer.warn("Notify", "Android notification failed: ${e.message}")
        }
    }

    override fun cancelForChannel(channelKey: String) {
        val context = AndroidPlatformContext.getContextOrNull() ?: return
        val manager = runCatching {
            context.getSystemService(NotificationManager::class.java)
        }.getOrNull() ?: return
        val ids = synchronized(lock) { activeIdsByChannel.remove(channelKey)?.toList().orEmpty() }
        for (id in ids) {
            runCatching { manager.cancel(id) }
        }
    }

    override fun cancelAll() {
        val context = AndroidPlatformContext.getContextOrNull() ?: return
        val manager = runCatching {
            context.getSystemService(NotificationManager::class.java)
        }.getOrNull() ?: return
        val ids = synchronized(lock) {
            val all = activeIdsByChannel.values.flatten()
            activeIdsByChannel.clear()
            all
        }
        for (id in ids) {
            runCatching { manager.cancel(id) }
        }
    }

    private fun ensureChannels(manager: NotificationManager) {
        if (channelsCreated || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        synchronized(lock) {
            if (channelsCreated) return
            val channels = listOf(
                NotificationChannel(
                    AndroidNotificationExtras.CHANNEL_MENTIONS,
                    "Mentions & Replies",
                    NotificationManager.IMPORTANCE_HIGH,
                ),
                NotificationChannel(
                    AndroidNotificationExtras.CHANNEL_DM,
                    "Direct Messages",
                    NotificationManager.IMPORTANCE_HIGH,
                ),
                NotificationChannel(
                    AndroidNotificationExtras.CHANNEL_MESSAGES,
                    "Room Messages",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
            channels.forEach { manager.createNotificationChannel(it) }
            channelsCreated = true
        }
    }
}

actual fun createPlatformNotificationBridge(): PlatformNotificationBridge = AndroidPlatformNotificationBridge
