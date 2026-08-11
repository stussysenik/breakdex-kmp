import Formal.SyncConvergence
import Formal.Fsrs
import Formal.Trim
import Formal.Machine
import Formal.Arsenal

/-!
# Formal models

Each module models one pure algorithmic core of breakdex and proves the invariant the
Kotlin golden-vector / property tests check empirically. The proofs are the machine-
checked specification; the Kotlin tests are the execution oracle. Both must hold.

| Module | Subsystem | Proves |
|--------|-----------|--------|
| `SyncConvergence` | sync engine | LWW merge is a join semilattice → crash-retry idempotence + convergence |
| `Fsrs` | FSRS scheduler | forgetting-curve no-drift: interval lands exactly on the retention target |
| `Trim` | video trim accumulator | drift-free: handle position depends only on total displacement, never on step count |
| `Machine` | state machine kernel | replay determinism + ignored-event inertness + terminal absorbing + effect purity |
| `Arsenal` | library projection | view-mode 3-cycle + sort fallback chain terminates + grouping iff date-sort ∧ ¬Study |
-/
