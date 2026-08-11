package com.breakdex.shared

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A declared side effect.
 *
 * Constructing an [Effect] is pure — it only *describes* work. The [Machine]
 * executes effects *after* a transition, which is what keeps the transition
 * itself a pure function that never performs I/O (see class note). Modules build
 * effects from lambdas that capture their dependencies at the composition root;
 * a transition merely declares them.
 */
fun interface Effect {
    fun run()
}

/**
 * The result of a pure transition.
 *
 * Sealed so handled-vs-ignored is exhaustive in a [when]: a transition either
 * produces the next state (and any effects to run) or declares the event inert.
 * The distinction lives in the type — it is never inferred from "state looks
 * unchanged", which would be ambiguous.
 */
sealed interface Step<out S> {
    data class Next<S>(val state: S, val effects: List<Effect> = emptyList()) : Step<S>
    data object Ignored : Step<Nothing>
}

/**
 * A pure state machine: `Machine<S, E>` where [S] and [E] are sealed types.
 *
 * The transition is a pure function `(S, E) -> Step<S>` — it never performs I/O.
 * It returns the next state plus any [Effect]s to run; the machine runs those
 * effects *after* applying the state, so a transition that declares an effect is
 * still pure. Current state is exposed as an immutable [StateFlow<S>].
 *
 * **Ignored events are inert and visible.** When a transition returns [Step.Ignored]
 * the state is left unchanged and the event is recorded in [ignoredEvents] for
 * diagnostics — there is no crash and no silent partial mutation. This is what
 * makes "impossible event in this state" observable instead of invisible.
 *
 * The transition is injected, so a machine is constructed by passing a function;
 * the function may close over dependencies (clock, repositories) without the
 * machine knowing about them. Tests pass a pure transition and assert the exact
 * state sequence a given event log produces.
 */
class Machine<S : Any, E : Any>(
    initialState: S,
    private val transition: (S, E) -> Step<S>,
) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<S> = _state.asStateFlow()

    private val _ignoredEvents = MutableStateFlow<List<E>>(emptyList())
    val ignoredEvents: StateFlow<List<E>> = _ignoredEvents.asStateFlow()

    /** Feed [event] through the transition; apply the result. */
    fun accept(event: E) {
        when (val step = transition(_state.value, event)) {
            is Step.Next -> {
                _state.value = step.state
                step.effects.forEach { it.run() }
            }
            is Step.Ignored -> {
                _ignoredEvents.value = _ignoredEvents.value + event
            }
        }
    }
}
