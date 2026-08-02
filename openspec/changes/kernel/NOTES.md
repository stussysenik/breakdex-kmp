# NOTES: kernel

Findings, constraints, and questions surfaced while implementing `kernel`.
Per the working agreement: ambiguity goes here, never improvised around in code.

---

## F1 — SKIE pins the entire Kotlin toolchain to 2.2.x (2026-07-28)

**Finding.** D10 makes SKIE load-bearing for the iOS shell. SKIE encodes its
supported Kotlin Gradle Plugin versions directly in its published artifact names
(`co.touchlab.skie:gradle-plugin-shim-impl-kgp_<version>`). As of SKIE `0.10.14`
(latest release) the highest published shim is **`kgp_2.2.0`** — there is no
`kgp_2.3` or `kgp_2.4` artifact.

Meanwhile the latest stable Kotlin is **2.4.10**.

**Consequence.** The toolchain is pinned to **Kotlin 2.2.20**, roughly two minor
versions behind stable, and every kotlinx/Ktor/SQLDelight dependency must be a
build compiled against Kotlin ≤ 2.2 (library metadata is not forward-readable by
an older compiler). That is why the version catalog does not use the newest
release of anything:

| Library | Latest released | Pinned here | Reason |
|---|---|---|---|
| Kotlin | 2.4.10 | 2.2.20 | SKIE max shim is `kgp_2.2.0` |
| kotlinx-coroutines | 1.11.0 | 1.10.2 | built for Kotlin ≤ 2.2 |
| kotlinx-serialization | 1.11.0 | 1.9.0 | built for Kotlin ≤ 2.2 |
| kotlinx-datetime | 0.8.0 | 0.7.1 | built for Kotlin ≤ 2.2 |
| Ktor | 3.5.1 | 3.2.3 | built for Kotlin ≤ 2.2 |
| SQLDelight | 2.3.2 | 2.1.0 | built for Kotlin ≤ 2.2 |

**Status.** Not a blocker — 2.2.20 is a fully supported release and nothing in
the kernel needs a 2.3+ language feature. Recorded because it is invisible from
the code and will look like carelessness to a future reader.

**Watch.** When SKIE publishes a `kgp_2.3`/`kgp_2.4` shim, the catalog can move
in one commit. If SKIE goes unmaintained, D10 reopens — the fallback is
hand-written Swift bridges per machine, which is materially more expensive and
would be worth re-litigating D2 over.

**Not proven.** That SKIE `0.10.14` actually works against Kotlin `2.2.20` — the
shim artifact names imply it, but this is only confirmed empirically in task 4.2
when SKIE is applied and the XCFramework assembles. Until then this pin is
inference, not evidence.

**Related.** AGP `8.13.1` is incompatible with the host's Gradle `9.6.1` (it uses
`InternalProblems`, removed in Gradle 9.6). The wrapper therefore pins Gradle
`8.14.3`; the wrapper itself had to be generated from an empty directory because
generating it in-repo evaluates `:shared` and hits the same failure.

---

## F2 — Task 1.1's "empty shells" deliberately not built (2026-07-28)

**Deviation from the task text.** Task 1.1 lists "empty shells" as a deliverable.
They were not created. Reasons:

1. `iosApp/` is not a Gradle module at all — it is an Xcode project consuming the
   XCFramework. Task 4.2 creates it as part of the Swift export seam, where it
   can be verified (it compiles Swift against the real framework). Creating a
   placeholder now would be overwritten by 4.2.
2. `androidApp/` and `webApp/` as empty modules build nothing, test nothing, and
   gate nothing. Task 1.1's own test only covers `:shared:allTests`, so an empty
   shell contributes no verification — it is scaffolding that rots until the
   `shell` change (M6) gives it real content.

`settings.gradle.kts` includes only `:shared` and says why.

**Consequence for the layout gate (task 4.3).** The gate greps shells for domain
imports. With no shells it has nothing to check, so it must print a
`NOT PROVEN:` line rather than passing silently — a gate that vacuously passes is
worse than no gate.

**Question for the user (non-blocking).** If you'd rather see the shell modules
stood up now as placeholders, say so and 1.1 gets amended. Default assumption:
shells arrive with the `shell` change, iOS earlier via 4.2.
