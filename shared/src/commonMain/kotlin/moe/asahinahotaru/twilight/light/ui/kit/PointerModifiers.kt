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
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon

/** Applies a pointing-hand cursor on desktop platforms; no-op on touch devices. */
fun Modifier.handCursor(): Modifier = pointerHoverIcon(PointerIcon.Hand)

/** Applies a horizontal resize cursor on desktop platforms; no-op on touch devices. */
expect fun Modifier.horizontalResizeCursor(): Modifier

/** Copies plain UTF-8 text to the OS clipboard. */
expect fun copyTextToPlatformClipboard(text: String)
