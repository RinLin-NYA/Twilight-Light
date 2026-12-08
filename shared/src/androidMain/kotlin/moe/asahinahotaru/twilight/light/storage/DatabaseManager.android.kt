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

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import moe.asahinahotaru.twilight.light.core.platform.AndroidPlatformContext
import moe.asahinahotaru.twilight.light.storage.account.AccountDatabase
import moe.asahinahotaru.twilight.light.storage.meta.AppMetaDatabase

class AndroidDatabaseDriverFactory(
    private val context: Context,
) : DatabaseDriverFactory {
    override fun createMetaDriver(): SqlDriver =
        AndroidSqliteDriver(AppMetaDatabase.Schema, context, "app_meta.db")

    override fun createAccountDriver(dbFileName: String): SqlDriver =
        AndroidSqliteDriver(AccountDatabase.Schema, context, dbFileName)
}

actual fun createDatabaseDriverFactory(): DatabaseDriverFactory =
    AndroidDatabaseDriverFactory(AndroidPlatformContext.requireContext())
