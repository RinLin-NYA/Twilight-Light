/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.di

import moe.asahinahotaru.twilight.light.auth.storage.SecureSecretStore
import moe.asahinahotaru.twilight.light.auth.storage.createSecureSecretStore
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.core.platform.getPlatformInfo
import moe.asahinahotaru.twilight.light.storage.DatabaseDriverFactory
import moe.asahinahotaru.twilight.light.storage.DatabaseManager
import moe.asahinahotaru.twilight.light.storage.createDatabaseDriverFactory
import org.koin.core.context.startKoin
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools

val coreModule = module {
    single<PlatformInfo> { getPlatformInfo() }
    single<SecureSecretStore> { createSecureSecretStore() }
    single<DatabaseDriverFactory> { createDatabaseDriverFactory() }
    single { DatabaseManager(get()) }
}

fun initTwilightKoin() {
    if (KoinPlatformTools.defaultContext().getOrNull() != null) return
    startKoin {
        modules(coreModule)
    }
}
