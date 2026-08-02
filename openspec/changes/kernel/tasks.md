# Tasks: kernel (M1)

One step → compile → run its test → next. Never commit or stage. Ambiguity →
`NOTES.md`, stop.

## 1. Skeleton
- [x] 1.1 Gradle KMP skeleton: `shared` (android/ios/wasmJs targets), empty
      shells, version catalog. Test: `:shared:allTests` runs (zero tests) on all
      targets.
      **Verified** — wrapper 8.14.3, `:shared:allTests` green. A zero-test run
      reports NO-SOURCE and proves nothing, so a `ToolchainSmokeTest` forces real
      execution: 1 test × 4 targets (androidDebug, androidRelease,
      iosSimulatorArm64, wasmJsBrowser), 0 failures; red/green confirmed by
      inverting the assertion.
      **Deviation** — shells are NOT created. Empty `androidApp/`/`webApp/`
      modules build nothing and are pure scaffolding; `iosApp/` is an Xcode
      project that task 4.2 creates for real. Deferred to 4.2 / the `shell`
      change. See NOTES.md F2.
      **NOT PROVEN:** `iosX64Test` is SKIPPED (arm64 host cannot run x64
      simulator tests); it links but never executes. No physical-device run.
- [x] 1.2 Wire kotlinx-serialization, coroutines, Ktor, SQLDelight plugin
      (schema-empty). Test: build green.
      **Verified** — coroutines 1.10.2, serialization 1.9.0, datetime 0.7.1,
      Ktor 3.2.3 (okhttp/darwin/js engines), SQLDelight 2.1.0 (android/native/
      web-worker drivers) all resolve; `:shared:allTests` still green on all
      four executing targets. SQLDelight declares `BreakdexDatabase` with zero
      `.sq` files so `store` (M2) adds schema without touching the build.

## 2. Primitives
- [ ] 2.1 `Failure` sealed hierarchy + typed result helpers. Test: exhaustive
      when-coverage test compiles without else.
- [ ] 2.2 `AppClock`, UUID, SHA-256 (expect/actual), canonical JSON encoder.
      Test: known-vector hash + stable-order encode.
- [ ] 2.3 Contract fixture round-trip test suite. Test: all fixtures byte-stable.

## 3. Machine
- [ ] 3.1 `Machine<S,E>` runtime with pure transitions, declared effects,
      StateFlow state, ignored-event diagnostics. Test: toy machine — replay of
      an event log reproduces identical states.

## 4. Seams & gate
- [ ] 4.1 Declare seam interfaces (SecureStore, MediaStore, ShakeSensor,
      ShareSheet, Notifier, FS paths) with `Unsupported`-failing default
      actuals. Test: web actual returns `Failure.Unsupported`, no throw.
- [ ] 4.2 Swift export seam (D2/D10): apply SKIE, configure the XCFramework
      task, add a Swift smoke target that iterates the toy machine's state via
      `for await` and switches exhaustively over `Failure`. Test: XCFramework
      assembles; Swift target compiles with no `default:` arm.
- [ ] 4.3 `verify_kernel.sh`: layout grep gate (no domain imports in shells, no
      Compose/system-clock in commonMain domain), no Swift-side domain
      vocabulary in `iosApp/`, run shared tests, print `NOT PROVEN:` lines
      (e.g. iOS device execution). Test: red/green on a seeded violation.
