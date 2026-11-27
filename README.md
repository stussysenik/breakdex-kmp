# Breakdex KMP

A Kotlin Multiplatform core driving thin Android, iOS and web shells for one move database.

**Reviewed 2026-11-27** · 2026-08-02 → 2026-08-11 · 3 commits

- **What it is** — Gradle `shared` module with SQLDelight and Kotlin serialization; shells land per milestone
- **Focus** — proving a single domain core can serve every platform without duplicating rules
- **Learning outcome** — run the same state machine inside a SwiftUI shell and a JVM test
- **Innovation** — empty shell modules stay absent until M6, so scaffolding never masquerades as progress
- **Build** — 9 days, 3 commits

## Screenshots / evidence

![SwiftUI shell over the shared core, held at its idle state](iosApp/_breakdex_sim.png)

## Run

```bash
./verify.sh
./status.sh
```

## Details

- Gates print `NOT PROVEN:` alongside passes — green means only what actually ran
- Specs are staged in waves M1–M6 under `openspec/changes/`
