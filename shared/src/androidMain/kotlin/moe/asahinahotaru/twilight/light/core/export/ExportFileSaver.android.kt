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
    val target = File(baseDir, suggestedFileName)
    target.writeText(content, Charsets.UTF_8)
    target.absolutePath
}
