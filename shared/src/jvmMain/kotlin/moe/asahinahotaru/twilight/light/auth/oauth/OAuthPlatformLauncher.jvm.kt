/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.auth.oauth

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import moe.asahinahotaru.twilight.light.config.OfficialServerPresets
import java.awt.Desktop
import java.net.InetSocketAddress
import java.net.URI

private const val CALLBACK_TIMEOUT_MS = 5 * 60 * 1000L

private const val SUCCESS_HTML = """<!DOCTYPE html>
<html lang="en">
<head><meta charset="utf-8"><title>Twilight Light</title>
<style>body{font-family:system-ui,sans-serif;background:#1a1b26;color:#e6e8f2;display:flex;align-items:center;justify-content:center;height:100vh;margin:0}
.card{background:#242636;padding:24px 32px;border-radius:12px;text-align:center;max-width:420px;box-shadow:0 8px 30px rgba(0,0,0,.35)}</style>
</head>
<body><div class="card"><h2>Twilight Light</h2><p>Authentication callback received. You may close this browser tab and return to the app.</p></div></body>
</html>"""

private class DesktopLoopbackOAuthLauncher : OAuthPlatformLauncher {
    override suspend fun authenticate(
        authorizeUrlBuilder: (redirectUri: String) -> String,
    ): OAuthBrowserResult = withContext(Dispatchers.IO) {
        val bound = bindFirstAvailablePort()
            ?: return@withContext OAuthBrowserResult.Failed(
                "All loopback ports ${OfficialServerPresets.DESKTOP_LOOPBACK_PORTS} are busy",
            )
        val (server, port) = bound
        val redirectUri = "http://127.0.0.1:$port/callback"
        val callbackDeferred = CompletableDeferred<String>()

        try {
            server.createContext("/callback") { exchange ->
                val rawQuery = exchange.requestURI.rawQuery
                val fullUri = if (rawQuery.isNullOrEmpty()) redirectUri else "$redirectUri?$rawQuery"
                val responseBytes = SUCCESS_HTML.encodeToByteArray()
                exchange.responseHeaders.set("Content-Type", "text/html; charset=utf-8")
                exchange.sendResponseHeaders(200, responseBytes.size.toLong())
                exchange.responseBody.use { it.write(responseBytes) }
                callbackDeferred.complete(fullUri)
            }
            server.start()

            val authorizeUrl = authorizeUrlBuilder(redirectUri)
            if (!openInSystemBrowser(authorizeUrl)) {
                return@withContext OAuthBrowserResult.Failed("Failed to launch system browser for $authorizeUrl")
            }

            val received = withTimeoutOrNull(CALLBACK_TIMEOUT_MS) { callbackDeferred.await() }
            if (received != null) {
                OAuthBrowserResult.CallbackUri(received)
            } else {
                OAuthBrowserResult.Cancelled
            }
        } catch (e: Exception) {
            OAuthBrowserResult.Failed(e.message ?: "Desktop OAuth flow failed")
        } finally {
            try {
                server.stop(0)
            } catch (_: Exception) {
                // Ignore shutdown errors
            }
        }
    }

    private fun bindFirstAvailablePort(): Pair<HttpServer, Int>? {
        for (port in OfficialServerPresets.DESKTOP_LOOPBACK_PORTS) {
            val server = runCatching {
                HttpServer.create(InetSocketAddress("127.0.0.1", port), 0)
            }.getOrNull()
            if (server != null) return server to port
        }
        return null
    }

    private fun openInSystemBrowser(url: String): Boolean {
        val desktopOpened = runCatching {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(url))
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (desktopOpened) return true

        val os = System.getProperty("os.name").orEmpty().lowercase()
        val command = when {
            os.contains("mac") -> listOf("open", url)
            os.contains("win") -> listOf("cmd", "/c", "start", "", url)
            else -> listOf("xdg-open", url)
        }
        return runCatching {
            ProcessBuilder(command).start()
            true
        }.getOrDefault(false)
    }
}

actual fun createOAuthPlatformLauncher(): OAuthPlatformLauncher = DesktopLoopbackOAuthLauncher()
