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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.File

actual suspend fun saveExportedTextFile(
    suggestedFileName: String,
    mimeType: String,
    content: String,
): String? = saveExportedBytesFile(
    suggestedFileName = suggestedFileName,
    mimeType = mimeType,
    bytes = content.encodeToByteArray(),
)

actual suspend fun saveExportedBytesFile(
    suggestedFileName: String,
    mimeType: String,
    bytes: ByteArray,
): String? = withContext(Dispatchers.IO) {
    val safeName = suggestedFileName.replace(Regex("""[\\/\x00-\x1f]"""), "_").ifBlank { "download.bin" }
    val targetFile: File = if (!GraphicsEnvironment.isHeadless()) {
        val dialog = FileDialog(null as Frame?, "Save File", FileDialog.SAVE)
        dialog.file = safeName
        dialog.isVisible = true
        val dir = dialog.directory
        val file = dialog.file
        dialog.dispose()
        if (dir == null || file == null) return@withContext null
        File(dir, file)
    } else {
        val home = System.getProperty("user.home").orEmpty()
        val exportsDir = File(home, "Downloads").takeIf { it.isDirectory } ?: File(home)
        File(exportsDir, safeName)
    }
    targetFile.parentFile?.mkdirs()
    targetFile.writeBytes(bytes)
    targetFile.absolutePath
}
