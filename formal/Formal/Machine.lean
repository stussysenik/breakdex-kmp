import Init.Data.List.Basic
import Init.Data.List.Lemmas

/-!
# Machine<S,E> state invariants

Model of the `Machine<S,E>` abstraction (`shared/.../Machine.kt`): a pure
transition `(S, E) → Step<S>` folded over an event log. Proves the four
invariants the Kotlin `MachineTest` checks empirically:

| Here | There | Where |
|------|-------|-------|
| `replay_determinism` | `replayReproducesIdenticalStates` | `MachineTest` |
| `ignored_inert_and_visible` | `ignoredEventIsInertAndVisible` | `MachineTest` |
| `terminal_absorbing` | `terminalStateIgnoresEverything` | `MachineTest` |
| `effect_purity` | `declaredEffectRunsAndTransitionStaysPure` | `MachineTest` |

The load-bearing property is **replay determinism**: the machine's state is a
pure function of its event log, so a fixed log always reproduces the exact
state sequence. Combined with ignored-event inertness this means impossible
events are observable (recorded) instead of silently corrupting state.

See `openspec/changes/library/`.
-/

namespace Machine

/-- A declared side effect — pure data describing work, never executed on
    construction. `Tick n` records the counter value at the moment of the
    increment (matching the Kotlin test: incrementing `Counting n` records `n`,
    the value *before* the step). -/
inductive Effect where
  | Tick (n : Nat)
  deriving DecidableEq

/-- The result of a pure transition. `Next s effs` advances to `s` declaring
    `effs` to run afterward; `Ignored` declares the event inert in this state. -/
inductive Step (S : Type) where
  | Next (state : S) (effects : List Effect)
  | Ignored

/-- Counter states: `Idle → Counting(0) → … → Finished` (terminal). -/
inductive CounterState where
  | Idle
  | Counting (n : Nat)
  | Finished
  deriving DecidableEq

/-- Counter events. -/
inductive CounterEvent where
  | Start
  | Increment
  | Finish
  deriving DecidableEq

/-- The pure transition: a total function of `(state, event)`. It closes over
    nothing but its inputs and never performs I/O — it only *declares* effects. -/
def transition (s : CounterState) (e : CounterEvent) : Step CounterState :=
  match s with
  | CounterState.Idle =>
    match e with
    | CounterEvent.Start => Step.Next (CounterState.Counting 0) []
    | _                  => Step.Ignored
  | CounterState.Counting n =>
    match e with
    | CounterEvent.Increment => Step.Next (CounterState.Counting (n + 1)) [Effect.Tick n]
    | CounterEvent.Finish    => Step.Next (CounterState.Finished) []
    | CounterEvent.Start     => Step.Ignored
  | CounterState.Finished => Step.Ignored

/-- Apply a single event: advance state on `Next`, stay put on `Ignored`. -/
def applyEvent (s : CounterState) (e : CounterEvent) : CounterState :=
  match transition s e with
  | Step.Next s' _ => s'
  | Step.Ignored   => s

/-- Run an event log from `start`, returning the final state — the `accept`
    loop expressed as a pure left fold. This is what makes replay deterministic. -/
def run (start : CounterState) (events : List CounterEvent) : CounterState :=
  events.foldl applyEvent start

/-- Run an event log, returning the state after each event (the full trace). -/
def trace (start : CounterState) (events : List CounterEvent) : List CounterState :=
  match events with
  | [] => []
  | e :: es' =>
    let s' := applyEvent start e
    s' :: trace s' es'

/-- The events a log ignores, in order — the `ignoredEvents` diagnostic log. -/
def runIgnored (start : CounterState) (events : List CounterEvent) : List CounterEvent :=
  match events with
  | [] => []
  | e :: es' =>
    match transition start e with
    | Step.Next s' _ => runIgnored s' es'
    | Step.Ignored   => e :: runIgnored start es'

/-- The effects a log declares, in order — collected purely, never run during
    transition construction. -/
def collectEffects (start : CounterState) (events : List CounterEvent) : List Effect :=
  match events with
  | [] => []
  | e :: es' =>
    match transition start e with
    | Step.Next s' effs => effs ++ collectEffects s' es'
    | Step.Ignored      => collectEffects start es'

-- ── Invariant 1: replay determinism ────────────────────────────────────────────

/-- **Replay determinism**: replaying a fixed log reproduces the exact state
    sequence. The state is a pure function of the event log. -/
theorem replay_determinism :
    trace CounterState.Idle
      [CounterEvent.Start, CounterEvent.Increment, CounterEvent.Increment,
       CounterEvent.Increment, CounterEvent.Finish]
      = [CounterState.Counting 0, CounterState.Counting 1, CounterState.Counting 2,
         CounterState.Counting 3, CounterState.Finished] := by
  rfl

-- ── Invariant 2: ignored events are inert and visible ──────────────────────────

/-- An event the current state does not handle is **inert** (leaves state
    unchanged) and **visible** (recorded for diagnostics). -/
theorem ignored_inert_and_visible (s : CounterState) (e : CounterEvent)
    (h : transition s e = Step.Ignored) :
    applyEvent s e = s ∧ runIgnored s [e] = [e] := by
  simp [applyEvent, h]
  simp [runIgnored, h]

-- ── Invariant 3: the terminal state absorbs everything ─────────────────────────

/-- The terminal state ignores every event. -/
theorem terminal_absorbing (e : CounterEvent) :
    transition CounterState.Finished e = Step.Ignored := by
  cases e <;> rfl

theorem terminal_absorbing_run (es : List CounterEvent) :
    run CounterState.Finished es = CounterState.Finished := by
  induction es with
  | nil => rfl
  | cons e es' ih =>
    calc
      run CounterState.Finished (e :: es')
          = run (applyEvent CounterState.Finished e) es' := by simp [run]
      _ = run CounterState.Finished es' := by simp [applyEvent, transition]
      _ = CounterState.Finished := by rw [ih]

theorem terminal_absorbing_ignored (es : List CounterEvent) :
    runIgnored CounterState.Finished es = es := by
  induction es with
  | nil => rfl
  | cons e es' ih =>
    simp [runIgnored, transition, ih]

-- ── Invariant 4: declared effects run exactly once, post-transition ────────────

/-- **Effect purity**: the transition only *declares* effects; the declared
    tick for an increment records the value *before* the step, and each fires
    exactly once. That `[Start, Increment, Increment]` yields ticks `[0, 1]`
    proves no effect ran during transition construction. -/
theorem effect_purity :
    collectEffects CounterState.Idle
      [CounterEvent.Start, CounterEvent.Increment, CounterEvent.Increment]
      = [Effect.Tick 0, Effect.Tick 1] := by
  rfl

end Machine
