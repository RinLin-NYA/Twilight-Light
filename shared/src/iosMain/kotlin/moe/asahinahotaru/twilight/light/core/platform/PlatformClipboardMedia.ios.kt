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

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.UIKit.UIPasteboard
import platform.posix.memcpy
import kotlin.time.Clock

@OptIn(ExperimentalForeignApi::class)
private class IosPlatformClipboardMedia : PlatformClipboardMedia {
    override fun hasMediaOrFile(): Boolean {
        val pb = UIPasteboard.generalPasteboard
        return pb.dataForPasteboardType("public.png") != null ||
            pb.dataForPasteboardType("public.jpeg") != null
    }

    override suspend fun readMediaOrFile(): PickedFile? {
        val pb = UIPasteboard.generalPasteboard
        val png = pb.dataForPasteboardType("public.png")
        if (png != null) {
            val bytes = png.toByteArray() ?: return null
            val ts = Clock.System.now().toEpochMilliseconds()
            return PickedFile(name = "clipboard_$ts.png", mimeType = "image/png", bytes = bytes)
        }
        val jpeg = pb.dataForPasteboardType("public.jpeg")
        if (jpeg != null) {
            val bytes = jpeg.toByteArray() ?: return null
            val ts = Clock.System.now().toEpochMilliseconds()
            return PickedFile(name = "clipboard_$ts.jpg", mimeType = "image/jpeg", bytes = bytes)
        }
        return null
    }

    private fun NSData.toByteArray(): ByteArray? {
        val len = length.toInt()
        if (len <= 0) return null
        val src = bytes ?: return null
        return ByteArray(len).apply {
            usePinned { pinned ->
                memcpy(pinned.addressOf(0), src, length)
            }
        }
    }
}

actual fun createPlatformClipboardMedia(): PlatformClipboardMedia = IosPlatformClipboardMedia()
