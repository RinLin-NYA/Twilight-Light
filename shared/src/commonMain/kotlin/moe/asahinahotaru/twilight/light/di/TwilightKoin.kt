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

import moe.asahinahotaru.twilight.light.auth.guest.GuestAuthService
import moe.asahinahotaru.twilight.light.auth.oauth.OAuthPlatformLauncher
import moe.asahinahotaru.twilight.light.auth.oauth.SekaiPassOAuthService
import moe.asahinahotaru.twilight.light.auth.oauth.createOAuthPlatformLauncher
import moe.asahinahotaru.twilight.light.auth.storage.SecureSecretStore
import moe.asahinahotaru.twilight.light.auth.storage.createSecureSecretStore
import moe.asahinahotaru.twilight.light.core.logging.installPlatformCrashHandler
import moe.asahinahotaru.twilight.light.core.platform.AppLifecycleMonitor
import moe.asahinahotaru.twilight.light.core.platform.BackgroundKeepAliveController
import moe.asahinahotaru.twilight.light.core.platform.NetworkMonitor
import moe.asahinahotaru.twilight.light.core.platform.PlatformClipboardMedia
import moe.asahinahotaru.twilight.light.core.platform.PlatformFilePicker
import moe.asahinahotaru.twilight.light.core.platform.PlatformInfo
import moe.asahinahotaru.twilight.light.core.platform.PlatformNotificationBridge
import moe.asahinahotaru.twilight.light.core.platform.createAppLifecycleMonitor
import moe.asahinahotaru.twilight.light.core.platform.createBackgroundKeepAliveController
import moe.asahinahotaru.twilight.light.core.platform.createNetworkMonitor
import moe.asahinahotaru.twilight.light.core.platform.createPlatformClipboardMedia
import moe.asahinahotaru.twilight.light.core.platform.createPlatformFilePicker
import moe.asahinahotaru.twilight.light.core.platform.createPlatformNotificationBridge
import moe.asahinahotaru.twilight.light.core.platform.getPlatformInfo
import moe.asahinahotaru.twilight.light.core.voice.VoiceMediaEngine
import moe.asahinahotaru.twilight.light.core.voice.createPlatformVoiceMediaEngine
import moe.asahinahotaru.twilight.light.domain.state.TwilightAppStore
import moe.asahinahotaru.twilight.light.domain.sync.HistorySyncCoordinator
import moe.asahinahotaru.twilight.light.protocol.dm.SocialAndDmClient
import moe.asahinahotaru.twilight.light.protocol.nako.NakoAiClient
import moe.asahinahotaru.twilight.light.protocol.rooms.ManagedRoomsClient
import moe.asahinahotaru.twilight.light.protocol.rooms.OfficialRoomsClient
import moe.asahinahotaru.twilight.light.protocol.sticker.StickerCatalogClient
import moe.asahinahotaru.twilight.light.protocol.storage.StorageV2Client
import moe.asahinahotaru.twilight.light.protocol.voice.VoiceRestClient
import moe.asahinahotaru.twilight.light.storage.DatabaseDriverFactory
import moe.asahinahotaru.twilight.light.storage.DatabaseManager
import moe.asahinahotaru.twilight.light.storage.createDatabaseDriverFactory
import moe.asahinahotaru.twilight.light.storage.repository.AccountCacheRepository
import moe.asahinahotaru.twilight.light.storage.repository.AppMetaRepository
import org.koin.core.context.startKoin
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools

val coreModule = module {
    single<PlatformInfo> { getPlatformInfo() }
    single<SecureSecretStore> { createSecureSecretStore() }
    single<OAuthPlatformLauncher> { createOAuthPlatformLauncher() }
    single<PlatformFilePicker> { createPlatformFilePicker() }
    single<PlatformClipboardMedia> { createPlatformClipboardMedia() }
    single<AppLifecycleMonitor> { createAppLifecycleMonitor() }
    single<NetworkMonitor> { createNetworkMonitor() }
    single<PlatformNotificationBridge> { createPlatformNotificationBridge() }
    single<BackgroundKeepAliveController> { createBackgroundKeepAliveController() }
    single<VoiceMediaEngine> { createPlatformVoiceMediaEngine() }
    single<DatabaseDriverFactory> { createDatabaseDriverFactory() }
    single { DatabaseManager(get()) }
    single { AppMetaRepository(get()) }
    single { AccountCacheRepository(get()) }
    single { GuestAuthService(get()) }
    single { SekaiPassOAuthService(get(), get()) }
    single { OfficialRoomsClient() }
    single { ManagedRoomsClient() }
    single { SocialAndDmClient() }
    single { StickerCatalogClient() }
    single { StorageV2Client() }
    single { NakoAiClient() }
    single { VoiceRestClient() }
    single { HistorySyncCoordinator() }
    single {
        TwilightAppStore(
            platformInfo = get(),
            metaRepository = get(),
            cacheRepository = get(),
            guestAuthService = get(),
            oauthService = get(),
            officialRoomsClient = get(),
            managedRoomsClient = get(),
            socialAndDmClient = get(),
            stickerCatalogClient = get(),
            storageV2Client = get(),
            nakoAiClient = get(),
            voiceRestClient = get(),
            voiceMediaEngine = get(),
            filePicker = get(),
            clipboardMedia = get(),
            historySyncCoordinator = get(),
            appLifecycleMonitor = get(),
            networkMonitor = get(),
            notificationBridge = get(),
            keepAliveController = get(),
        )
    }
}

fun initTwilightKoin() {
    installPlatformCrashHandler()
    if (KoinPlatformTools.defaultContext().getOrNull() != null) return
    startKoin {
        modules(coreModule)
    }
}

fun getTwilightMetaRepository(): AppMetaRepository {
    initTwilightKoin()
    return KoinPlatformTools.defaultContext().get().get()
}

fun getTwilightAppStore(): TwilightAppStore {
    initTwilightKoin()
    return KoinPlatformTools.defaultContext().get().get()
}
