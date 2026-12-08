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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.nio.file.Files

private class DesktopPlatformFilePicker : PlatformFilePicker {
    override suspend fun pickFile(): PickedFile? = withContext(Dispatchers.IO) {
        val selected: File? = runCatching {
            val dialog = FileDialog(null as Frame?, "Select file to upload", FileDialog.LOAD)
            dialog.isVisible = true
            val dir = dialog.directory
            val file = dialog.file
            dialog.dispose()
            if (dir != null && file != null) File(dir, file) else null
        }.getOrNull()

        if (selected == null || !selected.isFile || !selected.canRead()) return@withContext null
        val bytes = selected.readBytes()
        val mime = runCatching { Files.probeContentType(selected.toPath()) }.getOrNull()
            ?: guessMimeByExtension(selected.name)
        PickedFile(name = selected.name, mimeType = mime, bytes = bytes)
    }

    private fun guessMimeByExtension(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "svg" -> "image/svg+xml"
        "pdf" -> "application/pdf"
        "txt" -> "text/plain"
        "json" -> "application/json"
        "mp3" -> "audio/mpeg"
        "ogg" -> "audio/ogg"
        "wav" -> "audio/wav"
        "mp4" -> "video/mp4"
        "zip" -> "application/zip"
        else -> "application/octet-stream"
    }
}

actual fun createPlatformFilePicker(): PlatformFilePicker = DesktopPlatformFilePicker()
