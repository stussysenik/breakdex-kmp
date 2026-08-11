import Init.Grind.Ordered.Rat

/-!
# FSRS interval math (forgetting curve)

Model of the FSRS-5 scheduling core: the exponential forgetting curve and the
interval computation. Proves the invariant the Kotlin golden-vector tests check
empirically — that the schedule has **no drift**: the interval a learner is
given is *exactly* the time at which their memory of the move decays to the
desired retention. Reviewing at that interval lands precisely on the target,
never above (wasted review) or below (forgotten).

## The forgetting curve

Memory decays as `R(t) = (1 + t / (9·S))⁻¹` where `S` is the stability of the
memory (in days) and `t` is the time since the last review. This is the
FSRS-5 retention function. Stability grows on a successful review and the next
interval is derived from it.

## Correspondence to the Kotlin code

| Here | There | Where |
|------|-------|-------|
| `R` | the FSRS-5 retention function | `fsrs_service.dart` (delegates to `package:fsrs`) |
| `interval` | next interval from stability + desired retention | `FsrsService.processReview` |
| `interval_hits_retention` | schedule lands exactly on the retention target | FSRS-5 algorithm spec |

## Why this is the load-bearing invariant

A spaced-repetition schedule drifts if the interval it assigns does not match
the time memory actually reaches the target retention. If the interval is too
long, the learner forgets (retention overshoots below target); too short, they
waste time on over-learned material. The identity `R(interval S r) = r` says the
schedule is self-consistent — the math the Kotlin code implements keeps the
learner exactly on the retention curve. The golden-vector tests assert this
numerically; the theorem below proves it for all positive stabilities and all
retention targets in the valid range `(0, 1)`.

See `openspec/changes/contract/` and `DOCS/BREAKDEX.mdx`.
-/

namespace Fsrs

/-- Retrievability `R(t, S) = (1 + t / (9·S))⁻¹`.

    The probability the learner recalls the move `t` days after review, given a
    memory stability `S`. `S > 0` so the denominator is always positive and the
    curve is well-defined. At `t = 0` recall is perfect (`R = 1`); as `t → ∞`,
    `R → 0` (eventual forgetting). -/
def R (t S : Rat) : Rat :=
  (1 + t / (9 * S))⁻¹

/-- The next interval: the time at which retrievability drops to the desired
    retention `r`.

    Solve `R(t, S) = r` for `t`: `(1 + t/(9·S))⁻¹ = r` ⟹ `t = 9·S·(1/r − 1)`.
    This is the FSRS-5 interval formula (before fuzzing and the max-interval
    clamp, which are modeled separately). -/
def interval (S r : Rat) : Rat :=
  9 * S * (1 / r - 1)

/-- **No-drift theorem**: the interval is exactly the time retrievability hits
    the target retention.

    For any positive stability `S` and any valid retention target `r ∈ (0,1)`,
    reviewing after `interval S r` days lands the learner precisely on `r`. The
    schedule never drifts above or below the target — it is self-consistent. -/
theorem interval_hits_retention (S r : Rat) (hS : S > 0) (_hr : 0 < r) (_hr1 : r < 1) :
    R (interval S r) S = r := by
  unfold R interval
  -- The factor `9·S` cancels: `(9·S·(1/r − 1)) / (9·S) = 1/r − 1`.
  have h9S : 9 * S ≠ 0 := Rat.ne_of_gt (Rat.mul_pos (by decide) hS)
  have hnum : 9 * S * (1 / r - 1) = (1 / r - 1) * (9 * S) := by rw [Rat.mul_comm]
  rw [hnum, @Rat.mul_div_cancel _ _ h9S]
  -- Now `(1 + (1/r − 1))⁻¹ = (1/r)⁻¹ = r`.
  have h2 : 1 + (1 / r - 1) = 1 / r := by rw [Rat.add_comm, Rat.sub_add_cancel]
  have h3 : (1 / r)⁻¹ = r := by
    rw [Rat.div_def, Rat.one_mul, @Rat.inv_inv r]
  rw [h2, h3]

/-- Retrievability is always positive: the forgetting curve never goes below
    zero. Holds for all time `t ≥ 0` and stability `S > 0`, since the
    denominator `1 + t/(9·S)` is then strictly positive. -/
theorem R_pos (t S : Rat) (ht : 0 ≤ t) (hS : S > 0) : 0 < R t S := by
  unfold R
  -- The denominator is `1 + t/(9·S)`. Since `1 > 0` and `t/(9·S) ≥ 0`, the sum
  -- is strictly positive; its inverse (the curve) is then positive.
  have h9S : 0 < 9 * S := Rat.mul_pos (by decide) hS
  have hdiv : 0 ≤ t / (9 * S) := by
    rw [Rat.div_def]
    -- `inv_pos.mpr`: `0 < 9·S` ⟹ `0 < (9·S)⁻¹`; then `mul_nonneg` gives `0 ≤ t·(9·S)⁻¹`.
    exact Rat.mul_nonneg ht (Rat.le_of_lt (Rat.inv_pos.mpr h9S))
  -- `0 < 1` on `Rat` (the literals default to `Nat`, so annotate explicitly).
  have h01 : (0 : Rat) < 1 := by decide
  -- `add_le_add_left` with `a:=0, b:=t/(9·S), c:=1` gives `1 + 0 ≤ 1 + t/(9·S) ↔ 0 ≤ t/(9·S)`.
  -- `.mpr hdiv` yields `1 + 0 ≤ 1 + t/(9·S)`; `add_zero` reduces the `1 + 0` to `1`.
  have hle : 1 ≤ 1 + t / (9 * S) := by
    have h : 1 + 0 ≤ 1 + t / (9 * S) := (@Rat.add_le_add_left 0 (t / (9 * S)) 1).mpr hdiv
    rw [Rat.add_zero] at h
    exact h
  -- Transitivity: `0 < 1` and `1 ≤ 1 + t/(9·S)` gives `0 < 1 + t/(9·S)`.
  have h1 : 0 < 1 + t / (9 * S) := Std.lt_of_lt_of_le h01 hle
  -- Finally `inv_pos.mpr`: `0 < 1 + t/(9·S)` ⟹ `0 < (1 + t/(9·S))⁻¹ = R t S`.
  exact Rat.inv_pos.mpr h1

end Fsrs
