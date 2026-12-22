/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.export

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.writeToFile

@OptIn(ExperimentalForeignApi::class)
actual suspend fun saveExportedTextFile(
    suggestedFileName: String,
    mimeType: String,
    content: String,
): String? {
    val dir = NSTemporaryDirectory()
    val safeName = suggestedFileName.replace(Regex("""[\\/\x00-\x1f]"""), "_").ifBlank { "export.txt" }
    val path = if (dir.endsWith("/")) "$dir$safeName" else "$dir/$safeName"
    @Suppress("CAST_NEVER_SUCCEEDS")
    val ok = (content as NSString).writeToFile(
        path = path,
        atomically = true,
        encoding = NSUTF8StringEncoding,
        error = null,
    )
    return if (ok) path else null
}

@OptIn(ExperimentalForeignApi::class)
actual suspend fun saveExportedBytesFile(
    suggestedFileName: String,
    mimeType: String,
    bytes: ByteArray,
): String? {
    val dir = NSTemporaryDirectory()
    val safeName = suggestedFileName.replace(Regex("""[\\/\x00-\x1f]"""), "_").ifBlank { "download.bin" }
    val path = if (dir.endsWith("/")) "$dir$safeName" else "$dir/$safeName"
    val nsData: NSData = if (bytes.isEmpty()) {
        NSData.create(bytes = null, length = 0u)
    } else {
        bytes.usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
        }
    }
    val ok = nsData.writeToFile(path = path, atomically = true)
    return if (ok) path else null
}
