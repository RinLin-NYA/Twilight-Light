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
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.storage.account.AccountDatabase
import moe.asahinahotaru.twilight.light.storage.meta.AppMetaDatabase

interface DatabaseDriverFactory {
    fun createMetaDriver(): SqlDriver
    fun createAccountDriver(dbFileName: String): SqlDriver
}

expect fun createDatabaseDriverFactory(): DatabaseDriverFactory

/**
 * Manages the top-level metadata DB and per-(serverId, accountKey) isolated SQLite databases.
 */
class DatabaseManager(
    private val driverFactory: DatabaseDriverFactory,
) {
    private val metaDriver: SqlDriver by lazy { driverFactory.createMetaDriver() }
    val metaDatabase: AppMetaDatabase by lazy { AppMetaDatabase(metaDriver) }

    private var activeSlot: AccountSlotId? = null
    private var activeAccountDriver: SqlDriver? = null
    private var activeAccountDatabase: AccountDatabase? = null

    fun openAccountDatabase(slotId: AccountSlotId): AccountDatabase {
        if (activeSlot == slotId && activeAccountDatabase != null) {
            return activeAccountDatabase!!
        }
        closeActiveAccountDatabase()
        val driver = driverFactory.createAccountDriver(slotId.dbFileName)
        val db = AccountDatabase(driver)
        activeSlot = slotId
        activeAccountDriver = driver
        activeAccountDatabase = db
        return db
    }

    fun closeActiveAccountDatabase() {
        activeAccountDriver?.close()
        activeAccountDriver = null
        activeAccountDatabase = null
        activeSlot = null
    }

    fun closeAll() {
        closeActiveAccountDatabase()
        metaDriver.close()
    }
}
