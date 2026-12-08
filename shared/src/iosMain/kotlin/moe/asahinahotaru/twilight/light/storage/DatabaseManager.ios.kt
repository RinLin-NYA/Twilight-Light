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
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import moe.asahinahotaru.twilight.light.storage.account.AccountDatabase
import moe.asahinahotaru.twilight.light.storage.meta.AppMetaDatabase

class IosDatabaseDriverFactory : DatabaseDriverFactory {
    override fun createMetaDriver(): SqlDriver =
        NativeSqliteDriver(AppMetaDatabase.Schema, "app_meta.db")

    override fun createAccountDriver(dbFileName: String): SqlDriver =
        NativeSqliteDriver(AccountDatabase.Schema, dbFileName)
}

actual fun createDatabaseDriverFactory(): DatabaseDriverFactory = IosDatabaseDriverFactory()
