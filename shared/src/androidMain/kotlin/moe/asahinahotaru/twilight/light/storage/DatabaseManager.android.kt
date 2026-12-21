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
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.platform.AndroidPlatformContext
import moe.asahinahotaru.twilight.light.storage.account.AccountDatabase
import moe.asahinahotaru.twilight.light.storage.meta.AppMetaDatabase

class AndroidDatabaseDriverFactory(
    private val context: Context,
) : DatabaseDriverFactory {

    override fun createMetaDriver(): SqlDriver =
        AndroidSqliteDriver(
            schema = AppMetaDatabase.Schema,
            context = context,
            name = "app_meta.db",
            callback = createCallback(AppMetaDatabase.Schema, "app_meta.db"),
        )

    override fun createAccountDriver(dbFileName: String): SqlDriver =
        AndroidSqliteDriver(
            schema = AccountDatabase.Schema,
            context = context,
            name = dbFileName,
            callback = createCallback(AccountDatabase.Schema, dbFileName),
        )

    private fun createCallback(
        schema: SqlSchema<QueryResult.Value<Unit>>,
        name: String,
    ): AndroidSqliteDriver.Callback = object : AndroidSqliteDriver.Callback(schema) {
        override fun onConfigure(db: SupportSQLiteDatabase) {
            super.onConfigure(db)
            db.enableWriteAheadLogging()
            db.setForeignKeyConstraintsEnabled(true)
            runCatching {
                db.query("PRAGMA busy_timeout = 5000;").use { cursor ->
                    cursor.moveToFirst()
                }
            }.onFailure { e ->
                TwilightLogBuffer.warn("Database", "Failed to apply Android busy_timeout on '$name': ${e.message}")
            }
        }

        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
            TwilightLogBuffer.info("Database", "Migrating Android SQLite '$name' from v$oldVersion to v$newVersion")
            super.onUpgrade(db, oldVersion, newVersion)
        }
    }
}

actual fun createDatabaseDriverFactory(): DatabaseDriverFactory =
    AndroidDatabaseDriverFactory(AndroidPlatformContext.requireContext())
