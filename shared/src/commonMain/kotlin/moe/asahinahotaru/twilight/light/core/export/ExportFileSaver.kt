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

/**
 * Persists an exported text document (Markdown or JSON) to a platform-appropriate location
 * and returns the saved path on success, or null if cancelled / failed.
 */
expect suspend fun saveExportedTextFile(
    suggestedFileName: String,
    mimeType: String,
    content: String,
): String?

/**
 * Persists binary file bytes (e.g. original images or shareable cards) to a platform-appropriate
 * location and returns the saved path on success, or null if cancelled / failed.
 */
expect suspend fun saveExportedBytesFile(
    suggestedFileName: String,
    mimeType: String,
    bytes: ByteArray,
): String?
