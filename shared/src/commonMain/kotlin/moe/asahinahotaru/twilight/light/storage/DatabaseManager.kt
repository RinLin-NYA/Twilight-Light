/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.storage

import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.storage.account.AccountDatabase
import moe.asahinahotaru.twilight.light.storage.meta.AppMetaDatabase

interface DatabaseDriverFactory {
    fun createMetaDriver(): SqlDriver
    fun createAccountDriver(dbFileName: String): SqlDriver
}

expect fun createDatabaseDriverFactory(): DatabaseDriverFactory

/**
 * Manages the top-level metadata DB and per-(serverId, accountKey) isolated SQLite databases
 * with strict single-writer serialization across threads and coroutines.
 */
class DatabaseManager(
    private val driverFactory: DatabaseDriverFactory,
) {
    private val dbLock: PlatformDbLock = createPlatformDbLock()

    @OptIn(ExperimentalCoroutinesApi::class)
    val dbDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    private var metaDriverInstance: SqlDriver? = null
    private var metaDatabaseInstance: AppMetaDatabase? = null

    val metaDatabase: AppMetaDatabase
        get() = dbLock.withLock {
            metaDatabaseInstance ?: run {
                val driver = driverFactory.createMetaDriver()
                val db = AppMetaDatabase(driver)
                metaDriverInstance = driver
                metaDatabaseInstance = db
                TwilightLogBuffer.debug("Database", "Opened metadata database (app_meta.db)")
                db
            }
        }

    private var activeSlot: AccountSlotId? = null
    private var activeAccountDriver: SqlDriver? = null
    private var activeAccountDatabase: AccountDatabase? = null

    fun <T> withDbLock(block: () -> T): T = dbLock.withLock(block)

    suspend fun <T> runDb(block: () -> T): T = withContext(dbDispatcher) {
        dbLock.withLock(block)
    }

    fun openAccountDatabase(slotId: AccountSlotId): AccountDatabase = dbLock.withLock {
        if (activeSlot == slotId && activeAccountDatabase != null) {
            return@withLock activeAccountDatabase!!
        }
        closeActiveAccountDatabase()
        TwilightLogBuffer.debug("Database", "Opening account DB for ${slotId.serverId}/${slotId.accountKey} (${slotId.dbFileName})")
        val driver = driverFactory.createAccountDriver(slotId.dbFileName)
        val db = AccountDatabase(driver)
        activeSlot = slotId
        activeAccountDriver = driver
        activeAccountDatabase = db
        db
    }

    fun closeActiveAccountDatabase() {
        dbLock.withLock {
            val prevSlot = activeSlot
            activeAccountDriver?.close()
            activeAccountDriver = null
            activeAccountDatabase = null
            activeSlot = null
            if (prevSlot != null) {
                TwilightLogBuffer.debug("Database", "Closed account DB for ${prevSlot.serverId}/${prevSlot.accountKey}")
            }
        }
    }

    fun closeAll() {
        dbLock.withLock {
            closeActiveAccountDatabase()
            metaDriverInstance?.close()
            metaDriverInstance = null
            metaDatabaseInstance = null
            TwilightLogBuffer.debug("Database", "Closed all SQLite databases")
        }
    }
}
