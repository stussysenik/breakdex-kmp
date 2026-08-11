# Proposal: shell

> **Depends on: D2/D6 (proposed — user-gated), `kernel` and all feature
> changes. M6. The user reviews every shell visually — the shells are the
> creative surface.**

## Why
The shells are where "frontends are just app shells" becomes checkable: three
thin applications over one shared core, each owning only chrome, seam actuals,
and wiring. This change also carries everything that only exists at the edge —
navigation, settings IA, auth entry, entitlement gating, degradation policy,
and distribution.

## What Changes
- **Navigation** — five-tab shell (Library, Add, Drill, Stats*, Settings; Stats
  hidden by default), modal routes (combo create/edit, battle, auth, sync
  surfaces, recently deleted, system status), deep-linkable per platform.
  Drill tab routes by AppMode (anki | party).
- **Android shell** — Compose; Media3 playback + Transformer trim actuals,
  CameraX capture, shake sensor, share sheet, notification channel, secure
  storage, SQLDelight Android driver.
- **iOS shell** — SwiftUI over the shared core (D2); XCFramework + SKIE export
  (D10) exposes `StateFlow` as `AsyncSequence` and sealed `Failure` as exhaustive
  Swift enums. AVFoundation playback/trim actuals, Photos/camera pickers, share
  sheet, local notifications, Keychain, native SQLDelight driver. Media feel is
  the D2 falsifier watchpoint — user reviews scrubbing/playback before M6 closes.
- **Web shell** — Compose/Wasm (D6); SQLDelight OPFS-backed driver, httpOnly-
  cookie sessions, drag-drop import, download-based export. Capabilities with
  no web seam (camera trim, shake, notifications v1) degrade **visibly** per
  kernel law — never crash, never fake.
- **Settings IA** — Practice / Visuals / Library / System sections mirroring
  the ancestor: app mode, learning engine, view composer, theme, typography,
  accessibility (color-blind/monochrome), custom states and colors (arbitrary
  ARGB), global labels, categories, backup/reset, sync surfaces. Live
  self-confirming changes — no save ceremony.
- **Auth & gate** — Settings-entered Google OAuth (never a wall), entitlement
  gate wiring, invite redemption surface, update-required mode from appConfig.
- **Distribution** — `distribute.sh` targets: web bundle, Android AAB/APK, iOS
  archive; versioning from one source; per-shell smoke gates.

## Dependencies
- All prior changes; D2/D6 must be `agreed` before implementation starts.

## Non-goals
- No feature logic in shells (layout gate enforces).
- No StoreKit IAP in v1 (web checkout only, ancestor parity); no Android
  billing.
- No tablet/desktop-idiomatic layouts beyond responsive behavior.

## Success criteria
- The fixture library renders and drills on all three shells from the same
  `shared` binary — the M6 gate.
- Layout gate stays green: shells contain zero domain imports beyond seams.
- Web degradation review: every unsupported capability shows an honest state.
- The user approves each shell visually (their instrument, their gate).
