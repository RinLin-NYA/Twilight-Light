/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.network

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

actual fun createPlatformHttpEngine(proxyConfig: NetworkProxyConfig): HttpClientEngine =
    OkHttp.create {
        config {
            pingInterval(25, TimeUnit.SECONDS)
            retryOnConnectionFailure(true)
            if (proxyConfig.enabled && proxyConfig.isValid()) {
                val proxyType = when (proxyConfig.type) {
                    NetworkProxyType.HTTP -> Proxy.Type.HTTP
                    NetworkProxyType.SOCKS5 -> Proxy.Type.SOCKS
                }
                proxy(Proxy(proxyType, InetSocketAddress(proxyConfig.host.trim(), proxyConfig.port)))
            }
        }
    }
