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

import kotlinx.coroutines.CompletableDeferred

/**
 * Activity-scoped bridge allowing Android MainActivity to fulfill file pick requests via OpenDocument.
 */
object AndroidFilePickerBridge {
    private var launcher: (() -> Unit)? = null
    private var pending: CompletableDeferred<PickedFile?>? = null

    fun registerLauncher(launch: () -> Unit) {
        launcher = launch
    }

    fun unregisterLauncher() {
        launcher = null
        pending?.complete(null)
        pending = null
    }

    fun onFilePicked(file: PickedFile?) {
        pending?.complete(file)
        pending = null
    }

    internal suspend fun pick(): PickedFile? {
        val launch = launcher ?: return null
        pending?.cancel()
        val deferred = CompletableDeferred<PickedFile?>()
        pending = deferred
        launch()
        return deferred.await()
    }
}

private class AndroidPlatformFilePicker : PlatformFilePicker {
    override suspend fun pickFile(): PickedFile? = AndroidFilePickerBridge.pick()
}

actual fun createPlatformFilePicker(): PlatformFilePicker = AndroidPlatformFilePicker()
