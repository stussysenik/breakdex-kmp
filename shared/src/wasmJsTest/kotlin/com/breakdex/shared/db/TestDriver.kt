package com.breakdex.shared.db

import app.cash.sqldelight.driver.worker.createDefaultWebWorkerDriver

/**
 * Store task 3.1 — wasm in-memory driver actual.
 *
 * [createDefaultWebWorkerDriver] is the public sqldelight entry point: it spins
 * up the SQL.js worker that owns the SQLite database inside the Web Worker. A
 * real worker script + OPFS (origin-private file system) is required to actually
 * open and run the database, so — like the android driver — this *compiles* in
 * the wasmJsTest sourceset but does not run headlessly. Running wasm store
 * tests needs a browser with OPFS (`wasmJsBrowserTest`); that execution is
 * NOT PROVEN by verify_store.sh (only the headless iosSimulatorArm64Test runs
 * tests). The default driver is enough to satisfy the type checker; a real
 * shell lands with the web app.
 */
actual fun inMemoryDatabase(): BreakdexDatabase =
    BreakdexDatabase(createDefaultWebWorkerDriver())
