import Breakdex
import Breakdex.Swift

// NEGATIVE TEST for 4.2: an incomplete switch over Failure.__Sealed must FAIL to
// compile if the enum is genuinely closed. Omit .notFound. If this compiles, the
// positive switch was NOT proven exhaustive.
func describe(_ f: Breakdex.Skie.Shared.Failure.__Sealed) -> String {
    switch f {
    case .unsupported: return "unsupported"
    case .network:     return "network"
    case .storage:     return "storage"
    case .media:       return "media"
    case .auth:        return "auth"
    case .validation:  return "validation"
    }
}
