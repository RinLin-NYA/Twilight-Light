/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.auth.storage

import com.github.javakeyring.Keyring
import com.github.javakeyring.PasswordAccessException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val KEYRING_SERVICE = "moe.asahinahotaru.twilight.light"

/**
 * Native OS credential store backed by Windows Credential Manager, macOS Keychain,
 * or Linux Freedesktop Secret Service (via D-Bus).
 */
class DesktopKeyringSecretStore(
    private val serviceName: String = KEYRING_SERVICE,
) : SecureSecretStore {

    private val lock = Any()
    private var sharedKeyring: Keyring? = null

    override suspend fun get(key: String): String? = withContext(Dispatchers.IO) {
        withKeyring { keyring ->
            try {
                keyring.getPassword(serviceName, key)
            } catch (_: PasswordAccessException) {
                null
            }
        }
    }

    override suspend fun put(key: String, value: String) = withContext(Dispatchers.IO) {
        withKeyring { keyring ->
            keyring.setPassword(serviceName, key, value)
        }
    }

    override suspend fun remove(key: String) = withContext(Dispatchers.IO) {
        withKeyring { keyring ->
            try {
                keyring.deletePassword(serviceName, key)
            } catch (_: PasswordAccessException) {
                // Entry already absent.
            }
        }
    }

    /**
     * Reuses a single OS keyring handle across calls. On Linux, closing a java-keyring handle
     * terminates its DBusConnection executor while its internal JVM shutdown hook remains
     * registered, causing RejectedExecutionException on exit if closed prematurely.
     */
    private inline fun <T> withKeyring(block: (Keyring) -> T): T = synchronized(lock) {
        val keyring = sharedKeyring ?: Keyring.create().also { sharedKeyring = it }
        block(keyring)
    }
}

actual fun createSecureSecretStore(): SecureSecretStore = DesktopKeyringSecretStore()
