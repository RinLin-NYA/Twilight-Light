/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.protocol.push

import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId

/**
 * Reserved abstraction for M4 upstream-coordinated native background push notifications.
 */
interface PushRegistrar {
    suspend fun registerDevice(slotId: AccountSlotId, deviceToken: String)
    suspend fun unregisterDevice(slotId: AccountSlotId)
}
