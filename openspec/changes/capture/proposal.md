# Proposal: capture

> **Depends on: I1, I5 (agreed), `store`, `media`. M3.**

## Why
Fast capture is the product's first promise: a tired breaker logs a move or
combo in seconds, from camera, photo library, or files, without ever risking the
original bytes. The add flow is where the atom model is enforced at entry.

## What Changes
- **Add fork** — one Add surface forking Create Move vs Create Combo.
- **Move flow** — pick/record video → optional trim → name + category + count
  (1–16 beats) → save. Import copies bytes via the `media` import pipeline
  (originals untouched, name preserved, contentHash computed).
- **Combo flow** — ordered move picking with the beat-grid overlay (proportional
  count blocks, timeline, count axis, toggle) and a summary bar (total moves,
  total counts, estimated time @100 BPM).
- **Dedup by content** — every picker tile carries exactly four info slots
  (thumbnail+duration, display name, one secondary fact, membership state);
  a video whose contentHash already exists offers the existing move instead of
  duplicating.
- **Combo duplicate** — clone as a new `idea` sketch with a provenance journal
  row (`duplicate` kind).
- **Flow-order preference** — edit-after-metadata vs edit-while-adding, per
  Prefs.

## Dependencies
- `media` import pipeline and trim capability; camera/photos/files seams from
  `kernel`, filled per shell.

## Non-goals
- No video editor beyond trim (the ancestor's full editor is deferred; the seam
  exists in `media`).
- No pose/move-analysis (deferred entirely from KMP v1 — revisit post-M6).
- No "Open with Breakdex" intake (share-sheet/intent/drag-drop) in this change;
  it lands as a shell-stage addition once the import pipeline is proven.

## Success criteria
- Import property: for any source video, bytes on disk after save are hash-equal
  to the source; the original file is unmodified.
- Dedup scenario: importing the same file twice never creates a second move.
- A full move capture (pick → save) completes in ≤3 user steps beyond naming.
