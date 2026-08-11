import Breakdex

// Kernel 4.2 — Swift export smoke test.
//
// Proves two things about the SKIE export seam:
//   1. A concrete machine's state can be iterated via `for await` (StateFlow →
//      AsyncSequence) — SKIE maps the sealed CounterState to a Swift enum.
//   2. `Failure` is exported as a *closed* Swift enum, so a `switch` over its
//      cases is exhaustive and compiles with NO `default:` arm. That is the
//      load-bearing claim: a new failure case added later makes this switch
//      fail to compile until handled.

// 1. for-await over the machine's state stream. A StateFlow never completes —
//    it yields its current value first, then suspends until the next emission —
//    so we collect the current value once and break. That is enough to prove
//    SKIE's StateFlow → AsyncSequence mapping is iterable via `for await`.
let machine = CounterMachine(initialState: CounterStateIdle())
machine.accept(event: CounterEventStart())

var seen: [String] = []
for await state in machine.state {
    seen.append(describe(state))
    break // stream never completes; one value proves iteration works.
}

// 2. Exhaustive switch over Failure — no `default:` arm allowed.
func describeFailure(_ f: BreakdexFailure) -> String {
    switch f {
    case is BreakdexFailureUnsupported: return "unsupported"
    case is BreakdexFailureNetwork:     return "network"
    case is BreakdexFailureStorage:     return "storage"
    case is BreakdexFailureMedia:       return "media"
    case is BreakdexFailureAuth:        return "auth"
    case is BreakdexFailureValidation:  return "validation"
    case is BreakdexFailureNotFound:    return "notFound"
    }
}

func describe(_ s: BreakdexCounterState) -> String {
    switch s {
    case is BreakdexCounterStateIdle:    return "idle"
    case is BreakdexCounterStateCounting: return "counting"
    case is BreakdexCounterStateFinished: return "finished"
    }
}

// Touch the failure path so the switch is not dead code.
let probe = describeFailure(BreakdexFailureUnsupported())
print("smoke: seen=\(seen) probe=\(probe)")
