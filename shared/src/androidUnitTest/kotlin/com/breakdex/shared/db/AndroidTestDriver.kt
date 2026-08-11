package com.breakdex.shared.db

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver

/**
 * Store task 3.1 — android in-memory driver actual.
 *
 * Pure-JVM headless driver: [JdbcSqliteDriver] over an in-memory SQLite connection
 * (`JdbcSqliteDriver.IN_MEMORY`). Unlike the production `AndroidSqliteDriver`, it
 * needs no `Context` or instrumentation, so store-flow tests actually *run* on the
 * android JVM unit-test target instead of crashing with "No instrumentation
 * registered". The synchronous schema adapts the generated async schema to a
 * non-suspend [create] so the tables exist before the store opens.
 *
 * The driver does not auto-create the schema (no schema constructor param), so we
 * call `BreakdexDatabase.Schema.synchronous().create(driver)` explicitly.
 */
actual fun inMemoryDatabase(): BreakdexDatabase {
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
    BreakdexDatabase.Schema.synchronous().create(driver)
    return BreakdexDatabase(driver)
}
