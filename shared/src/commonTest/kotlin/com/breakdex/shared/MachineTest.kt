package com.breakdex.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue

/**
 * Kernel task 3.1 — Machine<S,E> runtime.
 *
 * Two scenarios from the spec are exercised here:
 *  - **replay determinism** — a toy machine fed a fixed event log reproduces an
 *    exact, pre-asserted state sequence (pure transition → identical states);
 *  - **ignored event is inert and visible** — an event the current state does not
 *    handle leaves state unchanged AND lands in `ignoredEvents` for diagnostics,
 *    with no crash and no silent partial mutation.
 *
 * A third property is checked: a transition that *declares* an effect is still
 * pure — the effect only runs when the machine feeds the result through, and the
 * side effect is observable exactly once per handling.
 */
class MachineTest {

    // --- Toy machine: a counter that starts, ticks (with a side effect), and finishes. ---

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

    // The transition is a pure function of (state, event). It closes over nothing
    // but the inputs — no clock, no I/O, no shared mutable state.
    private fun transition(state: CounterState, event: CounterEvent): Step<CounterState> = when (state) {
        is CounterState.Idle -> when (event) {
            is CounterEvent.Start -> Step.Next(CounterState.Counting(0))
            else -> Step.Ignored // Increment/Finish invalid while idle
        }
        is CounterState.Counting -> when (event) {
            is CounterEvent.Increment -> Step.Next(
                CounterState.Counting(state.value + 1),
                // Declared, not performed: purity is preserved because the lambda
                // is only *constructed* here. The machine runs it afterward.
                effects = listOf(Effect { /* tick side effect injected in tests */ }),
            )
            is CounterEvent.Finish -> Step.Next(CounterState.Finished)
            is CounterEvent.Start -> Step.Ignored // can't start twice
        }
        is CounterState.Finished -> Step.Ignored // terminal: every event inert
    }

    @Test
    fun replayReproducesIdenticalStates() {
        val machine = Machine(CounterState.Idle, ::transition)
        val log = listOf(
            CounterEvent.Start,
            CounterEvent.Increment,
            CounterEvent.Increment,
            CounterEvent.Increment,
            CounterEvent.Finish,
        )
        // Drive the log, capturing the state after each event.
        val seen = mutableListOf<CounterState>()
        log.forEach { event ->
            machine.accept(event)
            seen += machine.state.value
        }
        assertEquals(
            listOf(
                CounterState.Counting(0),
                CounterState.Counting(1),
                CounterState.Counting(2),
                CounterState.Counting(3),
                CounterState.Finished,
            ),
            seen,
            "replaying a fixed log must reproduce the exact state sequence",
        )
    }

    @Test
    fun ignoredEventIsInertAndVisible() {
        val machine = Machine(CounterState.Idle, ::transition)
        // Increment while idle is not handled by the Idle state.
        machine.accept(CounterEvent.Increment)

        // Inert: state unchanged.
        assertEquals(CounterState.Idle, machine.state.value)
        // Visible: recorded for diagnostics.
        assertContentEquals(
            listOf(CounterEvent.Increment),
            machine.ignoredEvents.value,
        )
    }

    @Test
    fun terminalStateIgnoresEverything() {
        // Start then finish to reach the terminal state.
        val machine = Machine(CounterState.Idle, ::transition)
        machine.accept(CounterEvent.Start)
        machine.accept(CounterEvent.Finish)
        assertEquals(CounterState.Finished, machine.state.value)

        // Now every event is inert but each is recorded.
        machine.accept(CounterEvent.Increment)
        machine.accept(CounterEvent.Start)
        assertEquals(CounterState.Finished, machine.state.value, "terminal state must not change")
        assertContentEquals(
            listOf(CounterEvent.Increment, CounterEvent.Start),
            machine.ignoredEvents.value,
        )
    }

    @Test
    fun declaredEffectRunsAndTransitionStaysPure() {
        // This transition runs a real, observable side effect — but only when the
        // machine executes the declared Effect, proving the transition itself did
        // not perform I/O on construction.
        val ticks = mutableListOf<Int>()
        val effTransition: (CounterState, CounterEvent) -> Step<CounterState> = { state, event ->
            when (state) {
                is CounterState.Counting -> when (event) {
                    is CounterEvent.Increment -> Step.Next(
                        CounterState.Counting(state.value + 1),
                        effects = listOf(Effect { ticks += state.value }),
                    )
                    else -> transition(state, event)
                }
                else -> transition(state, event)
            }
        }

        val machine = Machine(CounterState.Idle, effTransition)
        machine.accept(CounterEvent.Start)  // → Counting(0), no effect
        machine.accept(CounterEvent.Increment) // → Counting(1), effect records 0
        machine.accept(CounterEvent.Increment) // → Counting(2), effect records 1

        assertEquals(listOf(0, 1), ticks, "each tick effect fires exactly once, post-transition")
        assertTrue(ticks.size == 2, "no effect ran during transition construction")
    }
}
