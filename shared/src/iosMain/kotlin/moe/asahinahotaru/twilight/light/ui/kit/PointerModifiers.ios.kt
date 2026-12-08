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

import androidx.compose.ui.Modifier
import platform.UIKit.UIPasteboard

actual fun Modifier.horizontalResizeCursor(): Modifier = this

actual fun copyTextToPlatformClipboard(text: String) {
    UIPasteboard.generalPasteboard.string = text
}
