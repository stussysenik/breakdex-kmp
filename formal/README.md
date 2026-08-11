# formal/ — Lean4 machine-checked specifications

Each module models one **pure algorithmic core** of breakdex and proves the invariant
the Kotlin golden-vector / property tests check *empirically*. The proof is the
machine-checked spec; the Kotlin test is the execution oracle. **Both must hold.**

This is not Lean verifying Kotlin. It is Lean verifying the *math* the Kotlin code
implements — the part a screenshot or a passing unit test can never fully settle
(reconvergence under arbitrary reorder/duplication, FSRS interval drift, accumulator
drift). Where the math is the spec, a proof is worth infinitely many examples.

## Workflow (wired into the build)

```
tasks/verify_formal.sh          # lake build — every committed proof must type-check
       └── picked up automatically by verify.sh's tasks/verify_*.sh loop
```

A proof that type-checks in Lean *is* a proof. `lake build` is the oracle. The gate
prints `NOT PROVEN:` for cores not yet modelled — those stay covered by the Kotlin
golden-vector tests until a Lean model lands. Green gate + honest NOT PROVEN beats a
gate that claims more than it checked.

## How to add a model

1. `formal/Formal/<Core>.lean` — define the data, the operation, the invariant.
2. Prove the invariant as a `theorem`. Keep it pure (no `IO`, no `Partial`).
3. Import it from `Formal/Basic.lean`.
4. `cd formal && lake build` must be silent. The gate picks it up automatically.

## What gets modelled (and what doesn't)

**Yes** — pure math with a crisp invariant:
- sync convergence / crash-retry idempotence (`SyncConvergence.lean`) — LWW semilattice
- FSRS interval math — stability/decay converge, no drift
- trim drift-free accumulation — frame-accurate regardless of trim count
- Machine state invariants — illegal transitions are unrepresentable
- Arsenal view-mode cycle + sort fallback chains — grouping iff date-sort ∧ ¬Study

**No** — anything with a side effect, a clock, a network, or a pixel. UI, navigation,
I/O, DB, and design are verified by the Kotlin tests + the visual gate, not Lean.

## Map

| Module | Subsystem | Invariant proved |
|--------|-----------|------------------|
| `SyncConvergence` | sync engine | `(Register, merge)` is a join semilattice → idempotent + commutative + associative |
| `Fsrs` | FSRS scheduler | forgetting-curve no-drift: interval lands exactly on the retention target |
| `Trim` | video trim accumulator | drift-free: handle position depends only on total displacement, never on step count |
| `Machine` | state machine kernel | replay determinism + ignored-event inertness + terminal absorbing + effect purity |
| `Arsenal` | library projection | view-mode 3-cycle + sort fallback chain terminates + grouping iff date-sort ∧ ¬Study |
