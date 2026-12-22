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

import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.asahinahotaru.twilight.light.core.platform.AndroidPlatformContext
import java.io.File

actual suspend fun saveExportedTextFile(
    suggestedFileName: String,
    mimeType: String,
    content: String,
): String? = withContext(Dispatchers.IO) {
    val context = AndroidPlatformContext.requireContext()
    val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        ?: File(context.filesDir, "exports")
    baseDir.mkdirs()
    val target = File(baseDir, sanitizeExportName(suggestedFileName))
    target.writeText(content, Charsets.UTF_8)
    target.absolutePath
}

actual suspend fun saveExportedBytesFile(
    suggestedFileName: String,
    mimeType: String,
    bytes: ByteArray,
): String? = withContext(Dispatchers.IO) {
    val context = AndroidPlatformContext.requireContext()
    val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        ?: File(context.filesDir, "exports")
    baseDir.mkdirs()
    val target = File(baseDir, sanitizeExportName(suggestedFileName))
    target.writeBytes(bytes)
    target.absolutePath
}

private fun sanitizeExportName(name: String): String =
    name.replace(Regex("""[\\/\x00-\x1f]"""), "_").ifBlank { "download.bin" }
