import Breakdex
import Breakdex.Swift

// 4.2 smoke test — the two load-bearing claims:
//   (a) StateFlow → AsyncSequence: the toy machine's state is iterable via
//       `for await` (SKIE maps StateFlow to an AsyncSequence).
//   (b) Sealed Failure → closed Swift enum: SKIE generates `Failure.__Sealed`,
//       an exhaustive enum. A switch over all 7 cases compiles with NO `default:`.

// (a) for-await over the machine's state. A StateFlow never completes — it yields
// its current value first, then suspends — so collect one value and break.
let machine = CounterMachine(initialState: CounterStateIdle())
machine.accept(event: CounterEventStart())

var seen = ""
for await state in machine.state {
    seen = "\(state)"
    break // stream never completes; one value proves iteration works.
}
print("for-await saw: \(seen)")

// (b) Exhaustive switch over Failure.__Sealed — no `default:` arm. The cases wrap
// the concrete Failure subclasses (the data-object case .unsupported wraps
// Failure.Unsupported). This compiles only because the enum is closed.
func describe(_ f: Breakdex.Skie.Shared.Failure.__Sealed) -> String {
    switch f {
    case .unsupported: return "unsupported"
    case .network:     return "network"
    case .storage:     return "storage"
    case .media:       return "media"
    case .auth:        return "auth"
    case .validation:  return "validation"
    case .notFound:    return "notFound"
    }
}

// Construct a __Sealed value from its wrapped class and run the switch.
let sealed: Breakdex.Skie.Shared.Failure.__Sealed = .unsupported(Failure.Unsupported())
print("describe: \(describe(sealed))")
