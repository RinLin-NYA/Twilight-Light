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

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecDuplicateItem
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

private const val IOS_KEYCHAIN_SERVICE = "moe.asahinahotaru.twilight.light"

@OptIn(ExperimentalForeignApi::class)
class IosKeychainSecretStore(
    private val serviceName: String = IOS_KEYCHAIN_SERVICE,
) : SecureSecretStore {

    override suspend fun get(key: String): String? = memScoped {
        val serviceRef = CFBridgingRetain(NSString.create(string = serviceName))
        val accountRef = CFBridgingRetain(NSString.create(string = key))
        val query = createMutableDict()
        try {
            CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
            CFDictionaryAddValue(query, kSecAttrService, serviceRef)
            CFDictionaryAddValue(query, kSecAttrAccount, accountRef)
            CFDictionaryAddValue(query, kSecReturnData, kCFBooleanTrue)
            CFDictionaryAddValue(query, kSecMatchLimit, kSecMatchLimitOne)

            val resultRef = alloc<CFTypeRefVar>()
            val status = SecItemCopyMatching(query, resultRef.ptr)
            if (status == errSecItemNotFound) return null
            check(status == errSecSuccess) { "Keychain read failed with OSStatus=$status" }

            val data = CFBridgingRelease(resultRef.value) as? NSData ?: return null
            NSString.create(data = data, encoding = NSUTF8StringEncoding) as? String
        } finally {
            CFRelease(query)
            releaseIfNonNull(accountRef)
            releaseIfNonNull(serviceRef)
        }
    }

    override suspend fun put(key: String, value: String) {
        val nsData = NSString.create(string = value).dataUsingEncoding(NSUTF8StringEncoding)
            ?: error("Unable to encode secret value as UTF-8")

        val serviceRef = CFBridgingRetain(NSString.create(string = serviceName))
        val accountRef = CFBridgingRetain(NSString.create(string = key))
        val dataRef = CFBridgingRetain(nsData)
        val addQuery = createMutableDict()
        try {
            CFDictionaryAddValue(addQuery, kSecClass, kSecClassGenericPassword)
            CFDictionaryAddValue(addQuery, kSecAttrService, serviceRef)
            CFDictionaryAddValue(addQuery, kSecAttrAccount, accountRef)
            CFDictionaryAddValue(addQuery, kSecValueData, dataRef)
            CFDictionaryAddValue(
                addQuery,
                kSecAttrAccessible,
                kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
            )

            val status = SecItemAdd(addQuery, null)
            if (status == errSecDuplicateItem) {
                val matchQuery = createMutableDict()
                val updateAttrs = createMutableDict()
                try {
                    CFDictionaryAddValue(matchQuery, kSecClass, kSecClassGenericPassword)
                    CFDictionaryAddValue(matchQuery, kSecAttrService, serviceRef)
                    CFDictionaryAddValue(matchQuery, kSecAttrAccount, accountRef)
                    CFDictionaryAddValue(updateAttrs, kSecValueData, dataRef)
                    val updateStatus = SecItemUpdate(matchQuery, updateAttrs)
                    check(updateStatus == errSecSuccess) {
                        "Keychain update failed with OSStatus=$updateStatus"
                    }
                } finally {
                    CFRelease(updateAttrs)
                    CFRelease(matchQuery)
                }
            } else {
                check(status == errSecSuccess) { "Keychain write failed with OSStatus=$status" }
            }
        } finally {
            CFRelease(addQuery)
            releaseIfNonNull(dataRef)
            releaseIfNonNull(accountRef)
            releaseIfNonNull(serviceRef)
        }
    }

    override suspend fun remove(key: String) {
        val serviceRef = CFBridgingRetain(NSString.create(string = serviceName))
        val accountRef = CFBridgingRetain(NSString.create(string = key))
        val query = createMutableDict()
        try {
            CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
            CFDictionaryAddValue(query, kSecAttrService, serviceRef)
            CFDictionaryAddValue(query, kSecAttrAccount, accountRef)
            val status = SecItemDelete(query)
            check(status == errSecSuccess || status == errSecItemNotFound) {
                "Keychain delete failed with OSStatus=$status"
            }
        } finally {
            CFRelease(query)
            releaseIfNonNull(accountRef)
            releaseIfNonNull(serviceRef)
        }
    }

    private fun createMutableDict(): CFMutableDictionaryRef =
        checkNotNull(
            CFDictionaryCreateMutable(
                kCFAllocatorDefault,
                0,
                kCFTypeDictionaryKeyCallBacks.ptr,
                kCFTypeDictionaryValueCallBacks.ptr,
            ),
        )

    private fun releaseIfNonNull(ref: CFTypeRef?) {
        if (ref != null) CFRelease(ref)
    }
}

actual fun createSecureSecretStore(): SecureSecretStore = IosKeychainSecretStore()
