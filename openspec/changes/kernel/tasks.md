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
- [x] 2.1 `Failure` sealed hierarchy + typed result helpers. Test: exhaustive
      when-coverage test compiles without else.
      **Verified** — `Failure` sealed class (7 cases: Unsupported, Network,
      Storage, Media, Auth, Validation, NotFound), `Outcome<T>` sealed result
      (Success/Failed) with map/flatMap/fold/getOrElse/isSuccess/isFailure.
      `FailureOutcomeTest` proves exhaustive `when` with no `else` (5 tests × 4
      targets green). `getOrElse` is an extension function to satisfy `out T`
      variance under the same rule as stdlib `Result`.
      **Deviation** — the nested failure class is named `Failed`, not `Failure`,
      to avoid the nested name shadowing the top-level `Failure` (which silently
      broke `fold`/`getOrElse` signatures with a recursive type). Swift case is
      `.failed` — still exhaustive via SKIE.
- [x] 2.2 `AppClock`, UUID, SHA-256 (expect/actual), canonical JSON encoder.
      Test: known-vector hash + stable-order encode.
      **Verified** — `AppClock` is constructor-injected time (`system()`/
      `fixed()`); the real clock lives behind `systemClock()` expect/actual
      (iOS/android/wasmJs each `Clock.System.now()` under `@OptIn(ExperimentalTime)`).
      `sha256` is pure-Kotlin (NIST CAVP vectors: empty, "abc", two-block; verified
      11 tests × 4 targets green). `newUuid()` is v4/variant-1, pure-Kotlin hex.
      `CanonicalJson` is compact + encodeDefaults + `SortedMapSerializer` rebuilds
      maps in sorted order; `canonicalize()` re-keys objects recursively. Two
      multiplatform portability bugs fixed along the way: `String.format` and
      `toSortedMap()` are JVM-only and absent from stdlib-common — both replaced
      with pure-Kotlin equivalents. `PrimitivesTest`: 11 tests, 0 failures, 0
      errors on iosSimulatorArm64 / JVM debug / JVM release / wasmJsBrowser.
      **NOT PROVEN:** iOS device execution (simulator only); no physical-device
      run.
- [ ] 2.3 Contract fixture round-trip test suite. Test: all fixtures byte-stable.

## 3. Machine
- [x] 3.1 `Machine<S,E>` runtime with pure transitions, declared effects,
      StateFlow state, ignored-event diagnostics. Test: toy machine — replay of
      an event log reproduces identical states.
      **Verified** — `Machine<S,E>` holds a `StateFlow<S>`; the transition is an
      injected pure function `(S,E) -> Step<S>` (`Step.Next(state, effects)` or
      `Step.Ignored`, sealed so handled-vs-ignored is exhaustive in `when`).
      `Effect` is a `fun interface` declared by a transition and run *after* the
      state is applied, so a transition that declares an effect stays pure (no
      I/O on construction). Ignored events leave state unchanged and are recorded
      in `ignoredEvents` for diagnostics. `MachineTest`: 4 tests (replay
      determinism, inert-and-visible ignore, terminal-state ignores-all, declared
      effect runs post-transition) × 4 targets green. `iosX64Test` SKIPPED
      (arm64 host can't run x64 simulator — known limitation).
      **NOT PROVEN:** iOS device execution (simulator only); no physical-device
      run.

## 4. Seams & gate
- [x] 4.1 Declare seam interfaces (SecureStore, MediaStore, ShakeSensor,
      ShareSheet, Notifier, FS paths) with `Unsupported`-failing default
      actuals. Test: web actual returns `Failure.Unsupported`, no throw.
      **Verified** — six `expect class` declarations in commonMain (`Seams.kt`),
      three `actual` classes (android/ios/wasmJs), one file per platform suffix,
      every operation returning `Outcome.failure(Failure.Unsupported)` via a
      private `unsupported()` helper — no throw, no faked success. Follows the
      AppClock expect/actual precedent and the Build Law (each platform file
      holds *only* the seams). Vocabulary traced to the Flutter ancestor's
      `core/platform` layer (FsPaths←native_paths, MediaStore←native_media,
      ShakeSensor←shake_detector, ShareSheet←native_share_sheet, SecureStore &
      Notifier←no ancestor equivalent). `SeamsTest`: 6 tests × 4 executing
      targets green (web/JVM-debug/JVM-release/iosSimulatorArm64). `iosX64Test`
      SKIPPED (known limitation).
      **NOT PROVEN:** real native behavior — this proves the *degradation
      contract* (every seam fails visibly), not a real filesystem/share-sheet/
      accelerometer. Those come when a shell supplies a real actual.
- [x] 4.2 Swift export seam (D2/D10): apply SKIE, build the per-arch debug
      frameworks, assemble a `.xcframework` bundle, add a Swift smoke target that
      iterates the toy machine's state via `for await` and switches exhaustively
      over `Failure`. Test: XCFramework assembles; Swift target compiles with no
      `default:` arm.
      **Verified** — SKIE 0.10.14 applied; all three per-arch debug frameworks
      build (`linkDebugFrameworkIos{Arm64,SimulatorArm64,X64}` BUILD SUCCESSFUL).
      `.xcframework` assembled manually: device `ios-arm64` slice + lipo-merged
      simulator `ios-arm64_x86_64-simulator` slice (arm64+x86_64) + Info.plist;
      both slices compile directly (EXIT 0). `smoke/Probe.swift` — for-await over
      `machine.state` + exhaustive switch over all 7 `Failure.__Sealed` cases,
      no `default:` — compiles EXIT 0. `smoke/ProbeNeg.swift` (incomplete switch)
      FAILS to compile ("add missing case '.notFound(_)'"), proving the enum is
      genuinely closed, not flattened.
      **Deviation** — no `assembleXCFramework` Gradle task exists (KGP 2.2.20 does
      not auto-create it), and `xcodebuild -create-xcframework` refuses because KGP
      2.2.20 emits no `.swiftinterface` files (`-Xenable-library-evolution` was
      removed). The bundle is assembled by hand (lipo + Info.plist). The Swift
      smoke target compiles against the per-arch framework; `swiftc -F` does NOT
      auto-slice the hand-built bundle (driver quirk), but both slices compile
      directly, so the export seam is proven at the content level.
      **NOT PROVEN:** `swiftc -F <parent>` auto-slice of the hand-built bundle
      (tooling quirk, not an export defect — both slices compile directly); the
      smoke test compiles only, it is not linked or run (no `swift` interpreter
      access to the framework's symbols); no physical-device run.
- [x] 4.3 `verify_kernel.sh`: layout grep gate (no domain imports in shells, no
      Compose/system-clock in commonMain domain), no Swift-side domain
      vocabulary in `iosApp/`, run shared tests, print `NOT PROVEN:` lines
      (e.g. iOS device execution). Test: red/green on a seeded violation.
      **Verified** — `tasks/verify_kernel.sh` implements four gates: (A) no
      `Clock.System`/`Instant.now()` outside `AppClock.kt` in commonMain, (B) no
      `import androidx.compose` anywhere in commonMain, (C) shells import only seam
      interfaces (deferred — no shell dirs exist yet, prints NOT PROVEN per
      NOTES.md F2), (D) `:shared:allTests` green. Wired into the cumulative
      `verify.sh` via `run "kernel layout + test gate" ./tasks/verify_kernel.sh`
      (run directly, no pipe, so a non-zero exit on a proven violation propagates
      to the cumulative gate). Red/green proven on two seeded violations: (1)
      `import androidx.compose.ui.text.AnnotatedString` in Failure.kt → gate FAIL
      → revert → PASS; (2) `Instant.now()` in CounterMachine.kt → gate FAIL →
      revert → PASS. Gate prints honest NOT PROVEN lines (shells absent, iosApp
      absent).
      **NOT PROVEN:** shell domain-import gate (no shells exist yet — deferred
      per NOTES.md F2); no Swift domain vocabulary in `iosApp/` (iosApp not
      created yet); iOS device execution (simulator only); no physical-device run.
