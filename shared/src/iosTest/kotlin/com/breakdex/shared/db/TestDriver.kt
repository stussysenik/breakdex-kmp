package com.breakdex.shared.db

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.native.NativeSqliteDriver

/**
 * iOS: an in-memory native SQLite driver (no file, fresh per call).
 *
 * The generated [BreakdexDatabase.Schema] is asynchronous (see build.gradle.kts
 * `generateAsync`, required by the web-worker driver). The native driver needs a
 * *synchronous* schema, so we adapt with the sqldelight-provided
 * [synchronous] extension — the documented bridge for exactly this mix.
 *
 * Isolation: passing just `":memory:"` as the *name* is NOT enough — the driver
 * defaults `inMemory = false`, which makes sqliter treat `:memory:` as a literal
 * *on-disk filename* (so every test shares one file). We mirror the driver's own
 * `inMemoryDriver` helper: `inMemory = true` + `name = null`, which yields a
 * genuinely private `:memory:` database per connection. The `onConfiguration`
 * hook is the documented seam for exactly this override.
 */
actual fun inMemoryDatabase(): BreakdexDatabase =
    BreakdexDatabase(
        NativeSqliteDriver(
            schema = BreakdexDatabase.Schema.synchronous(),
            name = ":memory:",
            onConfiguration = { it.copy(name = null, inMemory = true) },
        ),
    )
