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

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import app.cash.sqldelight.driver.native.wrapConnection
import co.touchlab.sqliter.DatabaseConfiguration
import co.touchlab.sqliter.JournalMode
import moe.asahinahotaru.twilight.light.storage.account.AccountDatabase
import moe.asahinahotaru.twilight.light.storage.meta.AppMetaDatabase

class IosDatabaseDriverFactory : DatabaseDriverFactory {

    override fun createMetaDriver(): SqlDriver =
        createConfiguredDriver(AppMetaDatabase.Schema, "app_meta.db")

    override fun createAccountDriver(dbFileName: String): SqlDriver =
        createConfiguredDriver(AccountDatabase.Schema, dbFileName)

    private fun createConfiguredDriver(
        schema: SqlSchema<QueryResult.Value<Unit>>,
        name: String,
    ): SqlDriver = NativeSqliteDriver(
        configuration = DatabaseConfiguration(
            name = name,
            version = schema.version.toInt(),
            create = { connection ->
                wrapConnection(connection) { schema.create(it) }
            },
            upgrade = { connection, oldVersion, newVersion ->
                wrapConnection(connection) { schema.migrate(it, oldVersion.toLong(), newVersion.toLong()) }
            },
            journalMode = JournalMode.WAL,
            extendedConfig = DatabaseConfiguration.Extended(
                foreignKeyConstraints = true,
                busyTimeout = 5000,
            ),
        ),
    )
}

actual fun createDatabaseDriverFactory(): DatabaseDriverFactory = IosDatabaseDriverFactory()
