# Proposal: media

> **Depends on: I5 (agreed), `store`, `kernel` seams. M3. This is the
> durability seam — the data-safety posture of the whole product rests here.**

## Why
Breakdex's contract with the user is "your footage is never lost and never
touched." The ancestor earned that with a declarative storage truth, a
content-addressed master, self-healing resolution, layered cleanup, and a
two-copy guard before local bytes are freed. The KMP edition re-specifies that
posture platform-neutrally: playback and bytes (`media-runtime`) stay separate
from durability (`media-durability`) so the seam remains visible.

## What Changes
- **media-runtime** — import pipeline (copy, hash, thumbnail, manifest row),
  trim (platform seam: AVFoundation on iOS, Media3 Transformer on Android,
  unsupported-visible on web v1), playback handles with a single-playing-surface
  coordinator, per-move export/share via shell seams.
- **media-durability** — DB-declared storage truth (semantic path
  `Moves/{category}/{name}/` + content-addressed master `.breakdex-master/
  videos/ab/cd/<sha256>.mp4`), self-healing resolution chain, write guard,
  layered cleanup with orphan quarantine (never silent deletion), asset
  manifest lifecycle (soft-delete, 30-day grace, tombstone reasons).
- **Backup fan-out** — `AssetStorageProvider` port (upload/download/verify/
  delete-remote against a provider), provider adapters staged per shell
  (iCloud, Drive, S3 — all opt-in, off by default), sync_operations queue,
  **two-copy guard** (local bytes freed only with ≥2 verified copies),
  **circuit breaker** (block bulk ops touching >25% of the library), on-demand
  re-download, Space Manager surface.

## Dependencies
- `contract` rule: bytes never in sync.v1 — pointers + hash only.
- Shell changes fill the platform seams; until then actuals fail typed.

## Non-goals
- No transcoding, ever (I5). No third-party vendor as source of truth.
- No full video editor (trim only in v1).
- No Photos-album reverse-sync/archive recovery in this change — specified as a
  follow-up change once iOS shell seams exist (ancestor parity noted).

## Success criteria
- Lifecycle gate: import → rename (file moves atomically) → corrupt the semantic
  path → resolution self-heals from master → delete → orphan quarantined —
  scripted end-to-end on CI filesystem.
- Two-copy property: no code path frees local bytes with copyCount < 2; the
  guard is enforced in one place and grep-gated against bypass.
- Crash mid-import leaves either a complete asset or nothing referenced — never
  a dangling manifest row.
