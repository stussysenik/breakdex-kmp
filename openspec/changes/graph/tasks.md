# Tasks: graph (M5)

One step → compile → test → next. Never commit or stage. Ambiguity → `NOTES.md`,
stop.

## 1. Projection
- [ ] 1.1 Projection function + stable ordering. Test: determinism property.
- [ ] 1.2 Discovery (candidates, exclusion, fallback, orphans). Test:
      candidate-set-exact fixture.

## 2. View
- [ ] 2.1 Force-directed view machine (filters, focus, clusters, inspector,
      empty state). Test: focus-reveals-neighborhood state assertions.
- [ ] 2.2 Promotion handoff into combo creation. Test: promotion-is-ordinary-
      creation.
- [ ] 2.3 Spatial canvas + named layouts + ghosts/prune. Test: layout-outlives-
      entity.

## 3. Gate
- [ ] 3.1 `verify_graph.sh`: suites; print `NOT PROVEN:` force-layout visual
      quality (user reviews in `shell`).
