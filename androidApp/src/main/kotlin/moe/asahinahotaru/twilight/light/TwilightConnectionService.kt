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

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.platform.AndroidKeepAliveBridge
import moe.asahinahotaru.twilight.light.core.platform.AndroidPlatformContext
import moe.asahinahotaru.twilight.light.di.getTwilightAppStore

/**
 * Low-priority Android foreground service that keeps multi-room WebSocket connections alive
 * while Twilight Light is in the background.
 */
class TwilightConnectionService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lastNotificationBody: String? = null
    private var observingStore = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AndroidPlatformContext.init(applicationContext)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_KEEP_ALIVE) {
            TwilightLogBuffer.info("KeepAlive", "User stopped background keep-alive from notification")
            AndroidKeepAliveBridge.onUserStoppedKeepAlive?.invoke()
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }

        val initialCount = intent?.getIntExtra(EXTRA_CONNECTED_COUNT, 0) ?: 0
        val body = formatNotificationBody(initialCount)
        lastNotificationBody = body
        val notification = buildNotification(body)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isRunning = true

        startObservingStoreIfNeeded()
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startObservingStoreIfNeeded() {
        if (observingStore) return
        observingStore = true
        val store = runCatching { getTwilightAppStore() }.getOrNull() ?: return
        serviceScope.launch {
            store.state
                .map { it.backgroundKeepAliveEnabled to it.connectedRoomsCount }
                .distinctUntilChanged()
                .collect { (enabled, connectedCount) ->
                    if (!enabled) {
                        stopForegroundAndSelf()
                        return@collect
                    }
                    val nextBody = formatNotificationBody(connectedCount)
                    if (nextBody != lastNotificationBody) {
                        lastNotificationBody = nextBody
                        val manager = getSystemService(NotificationManager::class.java)
                        runCatching {
                            manager?.notify(NOTIFICATION_ID, buildNotification(nextBody))
                        }
                    }
                }
        }
    }

    private fun stopForegroundAndSelf() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Background Connection",
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = "Keeps Twilight Light connected to chat rooms in the background"
            setShowBadge(false)
            setSound(null, null)
            enableLights(false)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun formatNotificationBody(connectedCount: Int): String = when {
        connectedCount <= 0 -> "Reconnecting to chat rooms…"
        connectedCount == 1 -> "Connected · Watching 1 room"
        else -> "Connected · Watching $connectedCount rooms"
    }

    private fun buildNotification(body: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, TwilightConnectionService::class.java).apply {
            action = ACTION_STOP_KEEP_ALIVE
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val smallIcon = applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.sym_action_chat
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val stopAction = Notification.Action.Builder(
            null,
            "Stop",
            stopPending,
        ).build()

        return builder
            .setSmallIcon(smallIcon)
            .setContentTitle("Twilight Light")
            .setContentText(body)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(stopAction)
            .build()
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        const val CHANNEL_ID = "twilight_keep_alive"
        const val NOTIFICATION_ID = 41001
        const val ACTION_STOP_KEEP_ALIVE = "moe.asahinahotaru.twilight.light.ACTION_STOP_KEEP_ALIVE"
        const val EXTRA_CONNECTED_COUNT = "extra_connected_count"
    }
}
