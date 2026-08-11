# App shells

## ADDED Requirements

### Requirement: Shells are thin — shared logic, native UI
Each shell SHALL own **only** navigation chrome, seam actuals, DI wiring, and
platform configuration. **UI is native per platform — never shared:** Android
= Jetpack Compose, iOS = SwiftUI (XCFramework + SKIE export), Web =
Compose/Wasm. This is the production KMP idiom (shared business logic, native
frontends) and is what keeps each shell feeling native instead of
lowest-common-denominator. All screens SHALL render machine state from
`shared`; the layout gate SHALL fail on any domain import beyond seam
interfaces, and SHALL fail if any shell introduces a shared-UI module.

#### Scenario: One core, three shells
- **WHEN** the fixture library is loaded on all three shells
- **THEN** library contents, drill queues, and stats are identical, differing only in chrome

### Requirement: Five-tab navigation with mode-routed drill
Navigation SHALL present Library, Add, Drill, Stats (hidden unless enabled),
and Settings; the Drill tab SHALL route to flashcard drill or party by AppMode.
Modal routes cover combo create/edit, battle, auth, sync surfaces, and recently
deleted. State restoration SHALL return to the last tab and surface.

#### Scenario: Mode routing
- **WHEN** AppMode is `party` and the Drill tab opens
- **THEN** the party surface shows, and switching AppMode in Settings reroutes on next entry without restart

### Requirement: Visible degradation on missing seams
A capability whose seam actual reports `Unsupported` SHALL render an explicit
degraded state naming what is unavailable on this platform. It SHALL never
crash, never silently hide a documented feature, and never fake success.

#### Scenario: Web trim
- **WHEN** a user reaches trim on the web shell in v1
- **THEN** the surface states trim is unavailable on web and offers the paths that do work (save untrimmed)

### Requirement: Settings apply live
Settings SHALL mirror the ancestor IA (Practice / Visuals / Library / System)
and apply immediately with self-confirming feedback — no save button. Renamed
labels, custom states, and colors SHALL propagate reactively to every surface.

#### Scenario: Label rename propagates
- **WHEN** the user renames "Moves" to "Weapons"
- **THEN** library, pickers, and stats show the new noun without restart

### Requirement: Auth entry and entitlement gating at the edge
Sign-in SHALL be reachable only from Settings/Sync surfaces. The entitlement
gate SHALL wrap gated surfaces per the contract's pure function; update-required
mode (from appConfig) SHALL block usage only when build < minSupportedBuild,
with the update message shown.

#### Scenario: Never a wall
- **WHEN** a fresh install launches
- **THEN** the user reaches capture and drill without any auth or paywall interaction

### Requirement: Reproducible distribution
`distribute.sh` SHALL build web bundle, Android AAB/APK, and iOS archive from
one version source, each preceded by that shell's smoke gate. A failed smoke
gate SHALL abort that target's build.

#### Scenario: Version singularity
- **WHEN** the version is bumped once
- **THEN** all three artifacts report the same version and build number
