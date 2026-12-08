/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.auth.model

import kotlinx.serialization.Serializable
import moe.asahinahotaru.twilight.light.core.crypto.Sha256

@Serializable
enum class AccountType {
    GUEST,
    SEKAI_PASS,
}

/**
 * Uniquely scopes local databases, cookies, and secret storage to a (server, account) pair.
 */
@Serializable
data class AccountSlotId(
    val serverId: String,
    val accountKey: String,
) {
    val dbFileName: String
        get() = "acc_${Sha256.hex("$serverId|$accountKey").take(16)}.db"

    val secretNamespace: String
        get() = "tl.${Sha256.hex(serverId).take(12)}.${Sha256.hex(accountKey).take(12)}"

    companion object {
        const val GUEST_KEY = "guest"

        fun guest(serverId: String): AccountSlotId = AccountSlotId(serverId, GUEST_KEY)
        fun sekaiPass(serverId: String, subject: String): AccountSlotId =
            AccountSlotId(serverId, "sekai:$subject")
    }
}
