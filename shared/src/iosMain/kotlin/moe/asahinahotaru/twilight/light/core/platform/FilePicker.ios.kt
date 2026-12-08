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
 * Host bridge allowing iOS SwiftUI / UIKit to fulfill document picker requests.
 */
object IosFilePickerBridge {
    private var launcher: (() -> Unit)? = null
    private var pending: CompletableDeferred<PickedFile?>? = null

    fun registerLauncher(launch: () -> Unit) {
        launcher = launch
    }

    fun onFilePicked(name: String, mimeType: String, bytes: ByteArray) {
        pending?.complete(PickedFile(name = name, mimeType = mimeType, bytes = bytes))
        pending = null
    }

    fun onCancelled() {
        pending?.complete(null)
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

private class IosPlatformFilePicker : PlatformFilePicker {
    override suspend fun pickFile(): PickedFile? = IosFilePickerBridge.pick()
}

actual fun createPlatformFilePicker(): PlatformFilePicker = IosPlatformFilePicker()
