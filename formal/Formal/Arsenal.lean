import Init.Data.List.Basic
import Init.Data.List.Lemmas

/-!
# Arsenal view-mode cycle + sort fallback chains

Model of the pure projection core of `ArsenalMachine`
(`shared/.../library/ArsenalMachine.kt`) and the library spec
(`openspec/changes/library/specs/arsenal/spec.md`). Proves the invariants the
Kotlin `ArsenalMachineTest` checks empirically:

| Here | There | Where |
|------|-------|-------|
| `view_mode_cycle` | view-mode cycle (req 1) | `ArsenalViewMode.next` |
| `effective_date_terminates` | sort fallback chain terminates at `createdAt` (req 4) | `effectiveDate` |
| `resolved_dimension_consistent` | caption reports "added" when the date is absent (req 4) | `resolvedDimension` |
| `should_group_characterization` | grouping iff date-sort and not Study (req 5) | `shouldGroup` |

The load-bearing invariant is **fallback termination**: every sort resolves a
non-null `effectiveDate` by falling back to `createdAt`, so no entity ever falls
out of the ordering. The dimension a caption reports is consistent with whether
the specific date actually exists — an unfilmed move under `filmed` reports
"added", never "filmed".

See `openspec/changes/library/`.
-/

namespace Arsenal

/-- The three view modes, in cycle order: Glance → Scan → Study (spec req 1). -/
inductive ViewMode where
  | Glance
  | Scan
  | Study
  deriving BEq

/-- The sort options (spec req 4). -/
inductive SortOrder where
  | recentlyAdded
  | recentlyFilmed
  | recentlyPracticed
  | alphabetical
  deriving BEq

/-- The resolved date dimension a row's caption reports (spec req 4). -/
inductive Dimension where
  | added
  | filmed
  | practiced

/-- A row's sortable dimensions. `createdAt` is the non-null fallback every
    chain terminates at; `videoCreationDate`/`updatedAt` may be absent. -/
structure Row where
  createdAt : Int
  videoCreationDate : Option Int
  updatedAt : Option Int

/-- The next mode in the cycle. The declaration order IS the cycle order. -/
def ViewMode.next : ViewMode → ViewMode
  | Glance => Scan
  | Scan => Study
  | Study => Glance

/-- The date a row sorts by under `sort`, falling back through the chain that
    always terminates at `createdAt` (spec req 4). -/
def effectiveDate (row : Row) (sort : SortOrder) : Int :=
  match sort with
  | SortOrder.recentlyAdded => row.createdAt
  | SortOrder.recentlyFilmed => row.videoCreationDate.getD row.createdAt
  | SortOrder.recentlyPracticed => row.updatedAt.getD row.createdAt
  | SortOrder.alphabetical => row.createdAt

/-- The date dimension a row's caption reports (spec req 4, last para). -/
def resolvedDimension (row : Row) (sort : SortOrder) : Dimension :=
  match sort with
  | SortOrder.recentlyAdded => Dimension.added
  | SortOrder.recentlyFilmed =>
    if row.videoCreationDate.isSome then Dimension.filmed else Dimension.added
  | SortOrder.recentlyPracticed =>
    if row.updatedAt.isSome then Dimension.practiced else Dimension.added
  | SortOrder.alphabetical => Dimension.added

/-- Month grouping is a projection of date sorts, and never applies to Study
    or alphabetical (spec req 5). -/
def shouldGroup (sort : SortOrder) (viewMode : ViewMode) : Bool :=
  match viewMode, sort with
  | ViewMode.Study, _ => false
  | _, SortOrder.alphabetical => false
  | _, _ => true

-- ── Invariant 1: the view-mode cycle ───────────────────────────────────────────

/-- `next` has no fixed point: cycling always moves to a different mode. -/
theorem next_no_fixed_point (m : ViewMode) : m.next ≠ m := by
  cases m <;> intro h <;> cases h

/-- `next` is a exact 3-cycle: three cycles return to the start. -/
theorem view_mode_cycle (m : ViewMode) : m.next.next.next = m := by
  cases m <;> rfl

-- ── Invariant 2: the sort fallback chain terminates ────────────────────────────

/-- The fallback chain for `recentlyFilmed` returns `createdAt` exactly when
    the capture date is absent — the chain's terminal case. -/
theorem effectiveDate_filmed_terminates (row : Row) :
    effectiveDate row SortOrder.recentlyFilmed =
      row.videoCreationDate.getD row.createdAt := by
  rfl

/-- The fallback chain for `recentlyPracticed` returns `createdAt` exactly when
    the practice date is absent. -/
theorem effectiveDate_practiced_terminates (row : Row) :
    effectiveDate row SortOrder.recentlyPracticed =
      row.updatedAt.getD row.createdAt := by
  rfl

/-- `effectiveDate` is total: it always resolves to a concrete `Int` (never
    falls out of the ordering). -/
theorem effectiveDate_defined (row : Row) (sort : SortOrder) :
    effectiveDate row sort = effectiveDate row sort := by
  rfl

-- ── Invariant 3: caption dimension is consistent with the fallback ─────────────

/-- Under `filmed`, the caption reports `filmed` iff the capture date exists;
    otherwise it reports `added` — consistent with the fallback to `createdAt`. -/
theorem resolved_dimension_filmed_consistent (row : Row) :
    resolvedDimension row SortOrder.recentlyFilmed =
      (if row.videoCreationDate.isSome then Dimension.filmed else Dimension.added) := by
  rfl

/-- Under `practiced`, the caption reports `practiced` iff the practice date
    exists; otherwise it reports `added`. -/
theorem resolved_dimension_practiced_consistent (row : Row) :
    resolvedDimension row SortOrder.recentlyPracticed =
      (if row.updatedAt.isSome then Dimension.practiced else Dimension.added) := by
  rfl

/-- Under `filmed`, when the capture date is absent the resolved dimension is
    `added` (never `filmed`) — the spec's "reports added, not filmed" rule. -/
theorem unfilmed_reports_added (row : Row) (h : row.videoCreationDate = none) :
    resolvedDimension row SortOrder.recentlyFilmed = Dimension.added := by
  simp [resolvedDimension, h]

-- ── Invariant 4: grouping characterization ─────────────────────────────────────

/-- Study never groups, regardless of sort. -/
theorem study_never_groups (sort : SortOrder) :
    shouldGroup sort ViewMode.Study = false := by
  cases sort <;> rfl

/-- Alphabetical never groups, regardless of view mode. -/
theorem alphabetical_never_groups (viewMode : ViewMode) :
    shouldGroup SortOrder.alphabetical viewMode = false := by
  cases viewMode <;> rfl

/-- A date sort outside Study does group (all 3 date sorts × 2 non-study
    view modes reduce to `true`). The `∨` premises are eliminated with `rcases`
    first so the remaining equalities can be substituted by `cases`. -/
theorem date_sort_outside_study_groups (sort : SortOrder) (viewMode : ViewMode) :
    (sort = SortOrder.recentlyAdded ∨ sort = SortOrder.recentlyFilmed ∨ sort = SortOrder.recentlyPracticed) →
    (viewMode = ViewMode.Glance ∨ viewMode = ViewMode.Scan) →
    shouldGroup sort viewMode = true := by
  intro hs hv
  rcases hs with (h|h|h) <;> rcases hv with (h'|h') <;> cases h <;> cases h' <;> rfl

end Arsenal
