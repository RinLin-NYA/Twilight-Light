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

/**
 * Reads image or file payloads from the OS clipboard for direct paste-to-upload in chat composers.
 */
interface PlatformClipboardMedia {
    fun hasMediaOrFile(): Boolean
    suspend fun readMediaOrFile(): PickedFile?
}

expect fun createPlatformClipboardMedia(): PlatformClipboardMedia
