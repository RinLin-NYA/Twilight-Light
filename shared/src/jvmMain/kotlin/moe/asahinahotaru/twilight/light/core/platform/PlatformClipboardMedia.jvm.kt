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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.time.Clock

private class DesktopPlatformClipboardMedia : PlatformClipboardMedia {
    private val uriListFlavor = runCatching {
        DataFlavor("text/uri-list;class=java.lang.String")
    }.getOrNull()

    override fun hasMediaOrFile(): Boolean {
        val clipboard = runCatching { Toolkit.getDefaultToolkit().systemClipboard }.getOrNull()
        if (clipboard != null) {
            val awtHasFile = runCatching { clipboard.isDataFlavorAvailable(DataFlavor.javaFileListFlavor) }
                .getOrDefault(false)
            val awtHasImage = runCatching { clipboard.isDataFlavorAvailable(DataFlavor.imageFlavor) }
                .getOrDefault(false)
            val awtHasUriList = uriListFlavor?.let { flavor ->
                runCatching { clipboard.isDataFlavorAvailable(flavor) }.getOrDefault(false)
            } ?: false

            if (awtHasFile || awtHasImage || awtHasUriList) return true

            val awtHasText = runCatching { clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor) }
                .getOrDefault(false)
            if (awtHasText) return false
        }

        // Wayland fallback when XWayland clipboard does not expose non-text targets
        if (!System.getenv("WAYLAND_DISPLAY").isNullOrBlank()) {
            val types = queryWaylandClipboardTypes()
            return types.any { it == "text/uri-list" || it.startsWith("image/") }
        }
        return false
    }

    override suspend fun readMediaOrFile(): PickedFile? = withContext(Dispatchers.IO) {
        readFromAwtClipboard()?.let { return@withContext it }
        if (!System.getenv("WAYLAND_DISPLAY").isNullOrBlank()) {
            return@withContext readFromWaylandClipboard()
        }
        null
    }

    private fun readFromAwtClipboard(): PickedFile? {
        val clipboard = runCatching { Toolkit.getDefaultToolkit().systemClipboard }.getOrNull() ?: return null
        val contents = runCatching { clipboard.getContents(null) }.getOrNull() ?: return null

        // 1. Standard OS file list flavor
        if (contents.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
            val rawList = runCatching { contents.getTransferData(DataFlavor.javaFileListFlavor) as? List<*> }.getOrNull()
            val file = rawList?.firstNotNullOfOrNull { it as? File }
            if (file != null && file.isFile && file.canRead()) {
                return readFileAsPicked(file)
            }
        }

        // 2. Linux file managers (Dolphin / Nautilus / Thunar) text/uri-list flavor
        if (uriListFlavor != null && contents.isDataFlavorSupported(uriListFlavor)) {
            val rawUris = runCatching { contents.getTransferData(uriListFlavor) as? String }.getOrNull()
            parseFirstLocalFile(rawUris)?.let { file ->
                return readFileAsPicked(file)
            }
        }

        // 3. Copied image / screenshot flavor
        if (contents.isDataFlavorSupported(DataFlavor.imageFlavor)) {
            val image = runCatching { contents.getTransferData(DataFlavor.imageFlavor) as? Image }.getOrNull()
            if (image != null) {
                val pngBytes = encodeImageAsPng(image) ?: return null
                val ts = Clock.System.now().toEpochMilliseconds()
                return PickedFile(
                    name = "clipboard_$ts.png",
                    mimeType = "image/png",
                    bytes = pngBytes,
                )
            }
        }
        return null
    }

    private fun readFromWaylandClipboard(): PickedFile? {
        val types = queryWaylandClipboardTypes()
        if ("text/uri-list" in types) {
            val raw = runCommandBytes(listOf("wl-paste", "--no-newline", "--type", "text/uri-list"))
                ?.decodeToString()
            parseFirstLocalFile(raw)?.let { return readFileAsPicked(it) }
        }
        val preferredImageTypes = listOf("image/png", "image/jpeg", "image/webp", "image/gif")
        val imageType = preferredImageTypes.firstOrNull { it in types }
            ?: types.firstOrNull { it.startsWith("image/") }
            ?: return null
        val bytes = runCommandBytes(listOf("wl-paste", "--type", imageType)) ?: return null
        if (bytes.isEmpty()) return null
        val ext = when (imageType) {
            "image/jpeg" -> "jpg"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            else -> "png"
        }
        val ts = Clock.System.now().toEpochMilliseconds()
        return PickedFile(name = "clipboard_$ts.$ext", mimeType = imageType, bytes = bytes)
    }

    private fun queryWaylandClipboardTypes(): List<String> {
        val bytes = runCommandBytes(listOf("wl-paste", "--list-types"), timeoutMs = 200L) ?: return emptyList()
        return bytes.decodeToString()
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
    }

    private fun runCommandBytes(cmd: List<String>, timeoutMs: Long = 1500L): ByteArray? = runCatching {
        val process = ProcessBuilder(cmd).redirectErrorStream(false).start()
        val out = process.inputStream.readBytes()
        if (!process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
            process.destroyForcibly()
            return null
        }
        if (process.exitValue() == 0) out else null
    }.getOrNull()

    private fun parseFirstLocalFile(uriList: String?): File? {
        if (uriList.isNullOrBlank()) return null
        for (line in uriList.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val file = runCatching { File(URI(trimmed)) }.getOrNull()
            if (file != null && file.isFile && file.canRead()) return file
        }
        return null
    }

    private fun readFileAsPicked(file: File): PickedFile {
        val bytes = file.readBytes()
        val mime = runCatching { Files.probeContentType(file.toPath()) }.getOrNull()
            ?: guessMimeByExtension(file.name)
        return PickedFile(name = file.name, mimeType = mime, bytes = bytes)
    }

    private fun encodeImageAsPng(image: Image): ByteArray? = runCatching {
        val buffered = if (image is BufferedImage) {
            image
        } else {
            val width = image.getWidth(null)
            val height = image.getHeight(null)
            if (width <= 0 || height <= 0) return null
            BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).also { target ->
                val g = target.createGraphics()
                g.drawImage(image, 0, 0, null)
                g.dispose()
            }
        }
        ByteArrayOutputStream().use { baos ->
            ImageIO.write(buffered, "png", baos)
            baos.toByteArray()
        }
    }.getOrNull()

    private fun guessMimeByExtension(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "svg" -> "image/svg+xml"
        "pdf" -> "application/pdf"
        "txt" -> "text/plain"
        "json" -> "application/json"
        "mp3" -> "audio/mpeg"
        "ogg" -> "audio/ogg"
        "wav" -> "audio/wav"
        "mp4" -> "video/mp4"
        "zip" -> "application/zip"
        else -> "application/octet-stream"
    }
}

actual fun createPlatformClipboardMedia(): PlatformClipboardMedia = DesktopPlatformClipboardMedia()
