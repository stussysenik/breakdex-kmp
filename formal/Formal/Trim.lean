import Init.Grind.Ordered.Rat
import Init.Data.Rat.Lemmas
import Init.Data.List.Basic
import Init.Data.List.Lemmas

/-!
# Drift-free trim accumulation

Model of the video editor's trim-handle drag accumulator. Proves the invariant
the Kotlin property test in `video-editor` task 1.2 checks empirically: that the
accumulator is **drift-free** — the final handle position depends only on the
*total* displacement, never on how the drag is split into sub-pixel steps. The
ancestor snapped each delta to a per-frame quantum, which biased the handle
leftward (downward) more the finer the user scrubbed; the KMP version accumulates
exact deltas and clamps only at the bounds, so 200 sub-pixel drifts equal one
coarse drag of the same total.

## The two implementations

| Here | There | Where |
|------|-------|-------|
| `applyRawDrag` | exact-FP drag accumulator | `video-editor` task 1.2 `applyRawDrag` |
| `snap` | per-delta quantum snap (the ancestor's bug) | ancestor `applyTrimHandleDrag` |
| `applySnapDrag` | the drifting ancestor accumulator | ancestor |
| `rawDrag_depends_on_sum` | 200 sub-pixel drifts = analytic value | task 1.2 regression test |
| `snapDrag_le_rawDrag` | old behavior drifts leftward | task 1.2 regression proof |

## Why this is the load-bearing invariant

A trim handle that creeps left the more finely a user scrubs is a real UX defect
(the ancestor's `video_editor_test.dart` "Drift regression" group proves it exists).
The fix is not a tweak — it is a *structural* property: the accumulator must be a
function of the total displacement only. That is exactly what makes it provable:
`applyRawDrag start deltas = clamp(start + Σ deltas)`, so the number and size of
intermediate steps is irrelevant. The snap accumulator does not satisfy this, and
the inequality `snapDrag ≤ rawDrag` quantifies the leftward bias.

See `openspec/changes/video-editor/`.
-/

namespace Trim

/-- Clamp `x` to the closed interval `[lo, hi]`. Defined directly as nested `ite`
    so monotonicity is provable by case analysis without unfolding the `instance_reducible`
    `min`/`max` instances. -/
def clamp (x lo hi : Rat) : Rat :=
  if x < lo then lo else if x > hi then hi else x

/-- Snap `x` down to the nearest multiple of the quantum `q` (round toward −∞).

    This is the ancestor's per-delta quantization — the source of leftward drift.
    For non-negative `x` the snap never overshoots: `snap q x ≤ x`, with strict
    inequality whenever `x` is not an exact multiple of `q`. -/
def snap (q x : Rat) : Rat :=
  (Rat.floor (x / q) : Rat) * q

/-- Drift-free accumulator: exact sum of deltas, clamped once at the bounds.

    The result is a pure function of the total displacement `Σ deltas` — the
    handle position does not depend on how the drag is partitioned into steps.
    This is what makes 200 sub-pixel drifts land on the same frame as one coarse
    drag of the same total. -/
def applyRawDrag (start : Rat) (deltas : List Rat) (lo hi : Rat) : Rat :=
  clamp (start + deltas.sum) lo hi

/-- The ancestor's drifting accumulator: snap each delta to the quantum before
    adding, then clamp. Each snap rounds down, so the running total lags the true
    displacement — and the lag grows with the number of steps. -/
def applySnapDrag (start : Rat) (deltas : List Rat) (q lo hi : Rat) : Rat :=
  clamp (start + (deltas.map (snap q)).sum) lo hi

-- ── Order infrastructure ───────────────────────────────────────────────────────

/-- A clamped value is always at least the lower bound. -/
theorem clamp_ge_lo (x lo hi : Rat) (hlohi : lo ≤ hi) : lo ≤ clamp x lo hi := by
  unfold clamp
  by_cases h : x < lo
  · rw [if_pos h]
    exact @Rat.le_refl lo
  · rw [if_neg h]
    by_cases h2 : x > hi
    · rw [if_pos h2]
      exact hlohi
    · rw [if_neg h2]
      exact Rat.not_lt.mp h

/-- A clamped value is always at most the upper bound. -/
theorem clamp_le_hi (x lo hi : Rat) (hlohi : lo ≤ hi) : clamp x lo hi ≤ hi := by
  unfold clamp
  by_cases h : x < lo
  · rw [if_pos h]
    exact hlohi
  · rw [if_neg h]
    by_cases h2 : x > hi
    · rw [if_pos h2]
      exact @Rat.le_refl hi
    · rw [if_neg h2]
      exact Rat.not_lt.mp h2

/-- Clamp is monotone in the value being clamped: a larger input clamps to a
    larger (or equal) output. Proved by case analysis on where `x` sits relative
    to the bounds, then using the bound lemmas for `y`. -/
theorem clamp_monotone (x y lo hi : Rat) (hlohi : lo ≤ hi) (h : x ≤ y) :
    clamp x lo hi ≤ clamp y lo hi := by
  unfold clamp
  by_cases hx_lo : x < lo
  · -- clamp x = lo; lo ≤ clamp y always.
    rw [if_pos hx_lo]
    exact clamp_ge_lo y lo hi hlohi
  · rw [if_neg hx_lo]
    by_cases hx_hi : x > hi
    · -- clamp x = hi; x > hi and x ≤ y forces y > hi, so clamp y = hi too.
      rw [if_pos hx_hi]
      have hly : lo ≤ y := Rat.le_trans (Rat.not_lt.mp hx_lo) h
      have hy_hi : y > hi := Std.lt_of_lt_of_le hx_hi h
      rw [if_neg (Rat.not_lt.mpr hly), if_pos hy_hi]
      exact @Rat.le_refl hi
    · -- clamp x = x (within bounds); need x ≤ clamp y.
      rw [if_neg hx_hi]
      by_cases hy_hi : y > hi
      · -- clamp y = hi; need x ≤ hi, which holds since x is within bounds.
        have hly : lo ≤ y := Rat.le_trans (Rat.not_lt.mp hx_lo) h
        rw [if_neg (Rat.not_lt.mpr hly), if_pos hy_hi]
        exact Rat.not_lt.mp hx_hi
      · -- clamp y = y; need x ≤ y, which is the premise.
        have hly : lo ≤ y := Rat.le_trans (Rat.not_lt.mp hx_lo) h
        rw [if_neg (Rat.not_lt.mpr hly), if_neg hy_hi]
        exact h

-- ── Snap lemmas ────────────────────────────────────────────────────────────────

/-- Snapping a non-negative value to a positive quantum never overshoots: the
    rounded-down result is at most the input. This is the single-step source of
    leftward drift. -/
theorem snap_le (q x : Rat) (hq : 0 < q) (_hx : 0 ≤ x) : snap q x ≤ x := by
  unfold snap
  have hfx : (Rat.floor (x / q) : Rat) ≤ x / q := Rat.floor_le (x / q)
  have hq' : 0 ≤ q := Rat.le_of_lt hq
  have h1 : (Rat.floor (x / q) : Rat) * q ≤ (x / q) * q :=
    (@Rat.mul_le_mul_of_nonneg_right _ _ _ hfx) hq'
  have h2 : (x / q) * q = x := @Rat.div_mul_cancel x q (Rat.ne_of_gt hq)
  rw [h2] at h1
  exact h1

-- ── Sum monotonicity ───────────────────────────────────────────────────────────

/-- If each element of one list is ≤ the corresponding element of another, the
    sums are ordered the same way. Proved by induction on the list. -/
theorem sum_map_monotone (f g : Rat → Rat) (l : List Rat)
    (h : ∀ d, d ∈ l → f d ≤ g d) : (l.map f).sum ≤ (l.map g).sum := by
  induction l with
  | nil =>
    rw [List.map_nil, List.map_nil]
    exact Rat.le_refl
  | cons d ds ih =>
    rw [List.map_cons, List.map_cons, List.sum_cons, List.sum_cons]
    have hd : f d ≤ g d := h d (List.mem_cons_self (l := ds))
    have hin : ∀ d', d' ∈ ds → f d' ≤ g d' := by
      intro d' hm
      exact h d' (List.mem_cons_of_mem d hm)
    have hi := ih hin
    -- `f d + sum_f ≤ g d + sum_f` (add the same sum to both sides of `hd`) ...
    have h1 : f d + (ds.map f).sum ≤ g d + (ds.map f).sum :=
      (@Rat.add_le_add_right (f d) (g d) (ds.map f).sum).mpr hd
    -- ... then `g d + sum_f ≤ g d + sum_g` (add `g d` to both sides of `hi`).
    have h2 : g d + (ds.map f).sum ≤ g d + (ds.map g).sum :=
      (@Rat.add_le_add_left (ds.map f).sum (ds.map g).sum (g d)).mpr hi
    exact Rat.le_trans h1 h2

-- ── The drift theorems ────────────────────────────────────────────────────────

/-- **Drift-free theorem**: the raw accumulator depends only on the total
    displacement. Two delta sequences with the same sum land the handle on the
    same frame — so 200 sub-pixel drifts equal one coarse drag. This is the
    structural property the ancestor lacked. -/
theorem rawDrag_depends_on_sum (start : Rat) (deltas₁ deltas₂ : List Rat) (lo hi : Rat)
    (h : deltas₁.sum = deltas₂.sum) :
    applyRawDrag start deltas₁ lo hi = applyRawDrag start deltas₂ lo hi := by
  unfold applyRawDrag
  rw [h]

/-- **Regression theorem**: the ancestor's snap accumulator never overshoots the
    drift-free one. For non-negative deltas and a positive quantum the snapped
    result is ≤ the exact result — the old behavior drifts leftward (downward),
    and the bias grows with the number of steps. This is the formal statement of
    the "drifts leftward" regression proof in task 1.2. -/
theorem snapDrag_le_rawDrag (start : Rat) (deltas : List Rat) (q lo hi : Rat)
    (hlohi : lo ≤ hi) (hq : 0 < q) (hneg : ∀ d, d ∈ deltas → 0 ≤ d) :
    applySnapDrag start deltas q lo hi ≤ applyRawDrag start deltas lo hi := by
  unfold applySnapDrag applyRawDrag
  -- Step 1: each snapped delta ≤ the exact delta (snap_le).
  have hsnap : ∀ d, d ∈ deltas → snap q d ≤ d := by
    intro d hm
    exact snap_le q d hq (hneg d hm)
  -- Step 2: the sum of snapped deltas ≤ the sum of exact deltas.
  have hsum_raw := sum_map_monotone (snap q) (fun d => d) deltas hsnap
  have hsum : (deltas.map (snap q)).sum ≤ deltas.sum := by
    have hident : (deltas.map (fun d => d)).sum = deltas.sum := by rw [List.map_id']
    rw [hident] at hsum_raw
    exact hsum_raw
  -- Step 3: adding `start` preserves the order (add_le_add_left).
  have hstart : start + (deltas.map (snap q)).sum ≤ start + deltas.sum :=
    (@Rat.add_le_add_left (deltas.map (snap q)).sum (deltas.sum) start).mpr hsum
  -- Step 4: clamping preserves the order (clamp_monotone).
  exact clamp_monotone _ _ lo hi hlohi hstart

end Trim
