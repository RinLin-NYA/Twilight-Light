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
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.storage.account.AccountDatabase
import moe.asahinahotaru.twilight.light.storage.meta.AppMetaDatabase
import java.io.File
import java.util.Properties

class JvmDatabaseDriverFactory(
    private val dataDir: File = defaultDesktopDataDir(),
) : DatabaseDriverFactory {

    override fun createMetaDriver(): SqlDriver {
        dataDir.mkdirs()
        return openFileDriver(File(dataDir, "app_meta.db"), AppMetaDatabase.Schema)
    }

    override fun createAccountDriver(dbFileName: String): SqlDriver {
        val accountsDir = File(dataDir, "accounts").apply { mkdirs() }
        return openFileDriver(File(accountsDir, dbFileName), AccountDatabase.Schema)
    }

    private fun openFileDriver(
        file: File,
        schema: SqlSchema<QueryResult.Value<Unit>>,
    ): SqlDriver {
        val properties = Properties().apply {
            setProperty("foreign_keys", "true")
            setProperty("journal_mode", "WAL")
            setProperty("busy_timeout", "5000")
            setProperty("synchronous", "NORMAL")
        }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}", properties)
        val currentVersion = driver.executeQuery(
            identifier = null,
            sql = "PRAGMA user_version;",
            mapper = { cursor ->
                val value = if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L
                QueryResult.Value(value)
            },
            parameters = 0,
        ).value

        if (currentVersion == 0L) {
            TwilightLogBuffer.debug("Database", "Creating JVM SQLite '${file.name}' schema v${schema.version}")
            schema.create(driver)
            driver.execute(null, "PRAGMA user_version = ${schema.version};", 0)
        } else if (currentVersion < schema.version) {
            TwilightLogBuffer.info("Database", "Migrating JVM SQLite '${file.name}' from v$currentVersion to v${schema.version}")
            schema.migrate(driver, currentVersion, schema.version)
            driver.execute(null, "PRAGMA user_version = ${schema.version};", 0)
        }
        return driver
    }

    companion object {
        fun defaultDesktopDataDir(): File {
            val os = System.getProperty("os.name").orEmpty().lowercase()
            val home = System.getProperty("user.home").orEmpty()
            return when {
                os.contains("win") -> {
                    val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: home
                    File(appData, "TwilightLight")
                }
                os.contains("mac") -> File(home, "Library/Application Support/TwilightLight")
                else -> {
                    val xdgData = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
                        ?: "$home/.local/share"
                    File(xdgData, "twilight-light")
                }
            }
        }
    }
}

actual fun createDatabaseDriverFactory(): DatabaseDriverFactory = JvmDatabaseDriverFactory()
