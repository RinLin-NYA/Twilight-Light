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

import kotlinx.coroutines.flow.StateFlow

/**
 * Observes OS network reachability so active WebSockets can reconnect immediately on recovery.
 */
interface NetworkMonitor {
    val isOnline: StateFlow<Boolean>
}

expect fun createNetworkMonitor(): NetworkMonitor
