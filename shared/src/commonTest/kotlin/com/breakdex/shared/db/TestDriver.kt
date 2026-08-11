package com.breakdex.shared.db

/**
 * Store task 2.1 — an in-memory [BreakdexDatabase] per platform.
 *
 * The driver is platform-specific (native/JDBC/web-worker), so this is an
 * `expect` factory: [commonTest] declares it, each platform's test sourceset
 * provides an `actual` over its in-memory driver. Tests construct a fresh store
 * via [store] and never share state between cases.
 */
expect fun inMemoryDatabase(): BreakdexDatabase

/** Convenience: a fresh reactive store over an in-memory database. */
fun inMemoryStore(): BreakdexStore = BreakdexStore(inMemoryDatabase())
