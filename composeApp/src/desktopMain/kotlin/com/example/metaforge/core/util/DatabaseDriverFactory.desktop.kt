package com.example.metaforge.core.util

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.example.metaforge.data.local.MetaForgeDatabase
import java.io.File
import java.util.Properties

/** Desktop implementation of [DatabaseDriverFactory]: SQLite in one file. */
actual class DatabaseDriverFactory(private val file: File) {
    actual fun createDriver(): SqlDriver =
        JdbcSqliteDriver("jdbc:sqlite:${file.path.replace('\\', '/')}", Properties(), MetaForgeDatabase.Schema)
}
