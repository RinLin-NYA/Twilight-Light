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

import android.app.Activity
import android.app.Application
import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private object AndroidAppLifecycleMonitor : AppLifecycleMonitor {
    private val _isForeground = MutableStateFlow(true)
    override val isForeground: StateFlow<Boolean> = _isForeground.asStateFlow()

    private val lock = Any()
    private val startedActivityHashes = mutableSetOf<Int>()
    @Volatile
    private var registered = false

    fun ensureRegistered() {
        if (registered) return
        val app = AndroidPlatformContext.getContextOrNull()?.applicationContext as? Application ?: return
        synchronized(lock) {
            if (registered) return
            app.registerActivityLifecycleCallbacks(
                object : Application.ActivityLifecycleCallbacks {
                    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
                    override fun onActivityStarted(activity: Activity) {
                        synchronized(lock) {
                            startedActivityHashes += System.identityHashCode(activity)
                            _isForeground.value = true
                        }
                    }

                    override fun onActivityResumed(activity: Activity) {
                        synchronized(lock) {
                            startedActivityHashes += System.identityHashCode(activity)
                            _isForeground.value = true
                        }
                    }

                    override fun onActivityPaused(activity: Activity) = Unit

                    override fun onActivityStopped(activity: Activity) {
                        synchronized(lock) {
                            startedActivityHashes -= System.identityHashCode(activity)
                            if (startedActivityHashes.isEmpty()) {
                                _isForeground.value = false
                            }
                        }
                    }

                    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

                    override fun onActivityDestroyed(activity: Activity) {
                        synchronized(lock) {
                            startedActivityHashes -= System.identityHashCode(activity)
                            if (startedActivityHashes.isEmpty()) {
                                _isForeground.value = false
                            }
                        }
                    }
                },
            )
            registered = true
        }
    }
}

actual fun createAppLifecycleMonitor(): AppLifecycleMonitor {
    AndroidAppLifecycleMonitor.ensureRegistered()
    return AndroidAppLifecycleMonitor
}
