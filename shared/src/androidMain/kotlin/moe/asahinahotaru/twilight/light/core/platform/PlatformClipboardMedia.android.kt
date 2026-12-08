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

import android.content.ClipboardManager
import android.content.Context
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class AndroidPlatformClipboardMedia : PlatformClipboardMedia {
    override fun hasMediaOrFile(): Boolean {
        val context = AndroidPlatformContext.requireContext()
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        val clip = manager.primaryClip ?: return false
        if (clip.itemCount == 0) return false
        return clip.getItemAt(0).uri != null
    }

    override suspend fun readMediaOrFile(): PickedFile? = withContext(Dispatchers.IO) {
        val context = AndroidPlatformContext.requireContext()
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@withContext null
        val clip = manager.primaryClip ?: return@withContext null
        if (clip.itemCount == 0) return@withContext null
        val uri = clip.getItemAt(0).uri ?: return@withContext null
        val resolver = context.contentResolver
        runCatching {
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: "clipboard_attachment"
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            PickedFile(name = name, mimeType = mime, bytes = bytes)
        }.getOrNull()
    }
}

actual fun createPlatformClipboardMedia(): PlatformClipboardMedia = AndroidPlatformClipboardMedia()
