/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.kit

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.Modifier
import moe.asahinahotaru.twilight.light.core.platform.AndroidPlatformContext

actual fun Modifier.horizontalResizeCursor(): Modifier = this

actual fun copyTextToPlatformClipboard(text: String) {
    try {
        val ctx = AndroidPlatformContext.requireContext()
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Twilight Light", text))
    } catch (_: Throwable) {
        // Clipboard unavailable.
    }
}
