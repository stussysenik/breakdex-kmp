package com.breakdex.shared

import kotlinx.coroutines.flow.StateFlow

/**
 * A concrete counter machine exported to Swift for the 4.2 smoke test.
 *
 * [Machine] is generic (`Machine<S,E>`) and SKIE does not export generic
 * classes, so this wraps it and exposes only what Swift needs: the state as a
 * [StateFlow] (which SKIE maps to an AsyncSequence for `for await`) and a typed
 * [accept]. The state and event are sealed, so SKIE maps them to Swift enums —
 * an exhaustive `switch` over them compiles with no `default:` arm.
 *
 * The toy itself: Idle → Counting(0) on Start; Counting(n) → Counting(n+1) on
 * Increment; → Finished on Finish. Finished is terminal (every event inert).
 */
sealed interface CounterState {
    data object Idle : CounterState
    data class Counting(val value: Int) : CounterState
    data object Finished : CounterState
}

sealed interface CounterEvent {
    data object Start : CounterEvent
    data object Increment : CounterEvent
    data object Finish : CounterEvent
}

fun counterTransition(state: CounterState, event: CounterEvent): Step<CounterState> = when (state) {
    is CounterState.Idle -> when (event) {
        is CounterEvent.Start -> Step.Next(CounterState.Counting(0))
        else -> Step.Ignored
    }
    is CounterState.Counting -> when (event) {
        is CounterEvent.Increment -> Step.Next(CounterState.Counting(state.value + 1))
        is CounterEvent.Finish -> Step.Next(CounterState.Finished)
        is CounterEvent.Start -> Step.Ignored
    }
    is CounterState.Finished -> Step.Ignored
}

class CounterMachine(
    initialState: CounterState = CounterState.Idle,
) {
    private val machine = Machine(initialState, ::counterTransition)

    val state: StateFlow<CounterState> = machine.state

    fun accept(event: CounterEvent) = machine.accept(event)
}
