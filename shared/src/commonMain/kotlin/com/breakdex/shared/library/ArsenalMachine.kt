@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.breakdex.shared.library

import com.breakdex.shared.Effect
import com.breakdex.shared.Machine
import com.breakdex.shared.Outcome
import com.breakdex.shared.Prefs
import com.breakdex.shared.Step
import com.breakdex.shared.db.Combo
import com.breakdex.shared.db.Move
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * The library/arsenal screen as a pure state machine (library task 1.1).
 *
 * The machine owns *what the user has chosen* — the view mode, the segment, the
 * search query, the sort, and the raw feed of [Move]s/[Combo]s the store Flows
 * in. It owns none of the I/O: the feed arrives via [ArsenalEvent.FeedArrived] (the
 * shell collects the store's `watchMoves()`/`watchCombos()`), and changes to the
 * persisted settings ([ArsenalViewMode], [LibrarySort]) surface as [Effect]s the
 * shell wires to `Prefs` — so the transition stays a pure function a test can
 * drive without a database, network, or preferences backing.
 *
 * The *derived* view — filtered, sorted, month-grouped rows — is not state; it is
 * a pure projection [projectArsenal] of the state plus `now`. Keeping it out of
 * the state means two events that leave the choices unchanged also leave the
 * projection unchanged for free, and the projection is unit-testable on its own.
 *
 * Mirrors `openspec/changes/library/specs/arsenal/spec.md` (requirements 1–6).
 */

/** Which library feed is on screen. Transient UI state — never persisted. */
enum class LibrarySegment { Moves, Combos }

/** The resolved date dimension a row's caption reports (spec req 4, last para). */
enum class DateDimension { added, filmed, practiced }

/** What kind of row this is — the only thing the projection needs to tell them apart. */
enum class ArsenalKind { MOVE, COMBO }

/**
 * The three view modes, declared in cycle order: Glance → Scan → Study (spec
 * req 1). Persisted under `arsenal_view_mode`; legacy names (`grid`→glance,
 * `list`→scan) migrate on read, absent/unknown defaults to [Glance].
 */
enum class ArsenalViewMode {
    Glance,
    Scan,
    Study;

    /** The next mode in the cycle. The declaration order IS the cycle order. */
    fun next(): ArsenalViewMode = when (this) {
        Glance -> Scan
        Scan -> Study
        Study -> Glance
    }

    companion object {
        /** Read from prefs, migrating legacy names and defaulting unknown/absent → Glance. */
        fun load(prefs: Prefs): ArsenalViewMode {
            val stored = prefs.getString("arsenal_view_mode")
                .fold(onSuccess = { it }, onFailure = { null })
            return when (stored) {
                "grid", "glance" -> Glance
                "list", "scan" -> Scan
                "study" -> Study
                else -> Glance
            }
        }
    }
}

/** Persist under `arsenal_view_mode` using the lowercase enum name. */
fun ArsenalViewMode.writeTo(prefs: Prefs): Outcome<Unit> =
    prefs.putString("arsenal_view_mode", name.lowercase())

/** The sort options (spec req 4). Persisted under `library_sort`, default recentlyAdded. */
enum class LibrarySort {
    recentlyAdded,
    recentlyFilmed,
    recentlyPracticed,
    alphabetical;

    companion object {
        /** Read from prefs; absent/unknown → recentlyAdded. */
        fun load(prefs: Prefs): LibrarySort {
            val stored = prefs.getString("library_sort")
                .fold(onSuccess = { it }, onFailure = { null })
            return when (stored) {
                "recentlyAdded" -> recentlyAdded
                "recentlyFilmed" -> recentlyFilmed
                "recentlyPracticed" -> recentlyPracticed
                "alphabetical" -> alphabetical
                else -> recentlyAdded
            }
        }
    }
}

/** Persist under `library_sort` using the enum name. */
fun LibrarySort.writeTo(prefs: Prefs): Outcome<Unit> =
    prefs.putString("library_sort", name)

/** The common shape the projection sorts/filters/groups — a Move or a Combo flattened. */
data class ArsenalRow(
    val id: String,
    val name: String,
    val createdAt: Long,
    val videoCreationDate: Long?,
    val updatedAt: Long?,
    val kind: ArsenalKind,
)

/** A [Move] flattened to its arsenal dimensions. */
fun Move.toArsenalRow() = ArsenalRow(
    id = id,
    name = name,
    createdAt = createdAt,
    videoCreationDate = videoCreationDate,
    updatedAt = updatedAt,
    kind = ArsenalKind.MOVE,
)

/** A [Combo] flattened to its arsenal dimensions (a combo has no capture date). */
fun Combo.toArsenalRow() = ArsenalRow(
    id = id,
    name = name,
    createdAt = createdAt,
    videoCreationDate = null,
    updatedAt = updatedAt,
    kind = ArsenalKind.COMBO,
)

/** One line of the projected list — either a month header or an item (spec req 5). */
sealed interface ArsenalLine {
    data class Header(val label: String) : ArsenalLine
    data class Item(
        val row: ArsenalRow,
        val effectiveDate: Long,
        val dimension: DateDimension,
    ) : ArsenalLine
}

/** The derived view the surface renders — a pure projection of state + `now` (spec reqs 2–6). */
data class ArsenalView(
    val viewMode: ArsenalViewMode,
    val segment: LibrarySegment,
    val sort: LibrarySort,
    val query: String,
    val lines: List<ArsenalLine>,
    val isEmpty: Boolean,
)

/** What the user (or the store feed) has done. */
sealed interface ArsenalEvent {
    data object CycleViewMode : ArsenalEvent
    data class SetViewMode(val mode: ArsenalViewMode) : ArsenalEvent
    data class SelectSegment(val segment: LibrarySegment) : ArsenalEvent
    data class SetQuery(val query: String) : ArsenalEvent
    data class SetSort(val sort: LibrarySort) : ArsenalEvent
    data class FeedArrived(val moves: List<Move>, val combos: List<Combo>) : ArsenalEvent
}

/** The machine's raw input state. */
data class ArsenalState(
    val viewMode: ArsenalViewMode,
    val segment: LibrarySegment,
    val query: String,
    val sort: LibrarySort,
    val moves: List<Move>,
    val combos: List<Combo>,
)

// ── Pure projection (no machine needed — tested directly) ─────────────────────────

/**
 * The date this row sorts by under [sort], falling back through the chain that
 * always terminates at `createdAt` (spec req 4). A combo's `filmed` falls back to
 * its created date because it has no capture date.
 */
fun effectiveDate(row: ArsenalRow, sort: LibrarySort): Long = when (sort) {
    LibrarySort.recentlyAdded -> row.createdAt
    LibrarySort.recentlyFilmed -> row.videoCreationDate ?: row.createdAt
    LibrarySort.recentlyPracticed -> row.updatedAt ?: row.createdAt
    LibrarySort.alphabetical -> row.createdAt
}

/**
 * The date dimension this row's caption reports (spec req 4, last para): an
 * unfilmed move under `filmed` reports "added", never "filmed".
 */
fun resolvedDimension(row: ArsenalRow, sort: LibrarySort): DateDimension = when (sort) {
    LibrarySort.recentlyAdded -> DateDimension.added
    LibrarySort.recentlyFilmed ->
        if (row.videoCreationDate != null) DateDimension.filmed else DateDimension.added
    LibrarySort.recentlyPracticed ->
        if (row.updatedAt != null) DateDimension.practiced else DateDimension.added
    LibrarySort.alphabetical -> DateDimension.added
}

/** Date sorts run newest-first then name then id; A–Z runs name-first then id (spec req 4). */
fun comparatorFor(sort: LibrarySort): Comparator<ArsenalRow> = when (sort) {
    LibrarySort.alphabetical -> compareBy({ it.name.lowercase() }, { it.id })
    else -> compareByDescending<ArsenalRow> { effectiveDate(it, sort) }
        .thenBy { it.name.lowercase() }
        .thenBy { it.id }
}

/** Case-insensitive name substring; a blank query matches everything (spec req 3). */
fun matchesQuery(row: ArsenalRow, query: String): Boolean =
    query.isBlank() || row.name.contains(query, ignoreCase = true)

/** Month grouping is a projection of date sorts, and never applies to Study (spec req 5). */
fun shouldGroup(sort: LibrarySort, viewMode: ArsenalViewMode): Boolean =
    viewMode != ArsenalViewMode.Study && sort != LibrarySort.alphabetical

private data class Month(val year: Int, val month: Int) : Comparable<Month> {
    override fun compareTo(other: Month): Int =
        compareValuesBy(this, other, { it.year }, { it.month })
}

private fun Long.monthKey(): Month {
    val dt = Instant.fromEpochMilliseconds(this).toLocalDateTime(TimeZone.UTC)
    return Month(dt.year, dt.monthNumber)
}

private val MONTH_NAMES = arrayOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

/** "This month" / "Last month" for the near past, else "June 2026" (spec req 5). */
private fun monthLabel(row: Month, now: Month): String {
    val delta = (now.year - row.year) * 12 + (now.month - row.month)
    return when {
        delta == 0 -> "This month"
        delta == 1 -> "Last month"
        else -> "${MONTH_NAMES[row.month - 1]} ${row.year}"
    }
}

/**
 * The derived view for the current state at [now] (spec reqs 2–6). Pure: the
 * surface calls `projectArsenal(machine.state.value, clock.now())` and renders
 * the result. Filtering, sorting, and month grouping all live here so they are
 * testable without constructing a machine.
 */
fun projectArsenal(state: ArsenalState, now: Instant): ArsenalView {
    val rows = (when (state.segment) {
        LibrarySegment.Moves -> state.moves.map { it.toArsenalRow() }
        LibrarySegment.Combos -> state.combos.map { it.toArsenalRow() }
    })
        .filter { matchesQuery(it, state.query) }
        .sortedWith(comparatorFor(state.sort))

    val lines = if (shouldGroup(state.sort, state.viewMode)) {
        rows.groupBy { effectiveDate(it, state.sort).monthKey() }
            .entries
            .sortedByDescending { it.key }
            .flatMap { (month, groupRows) ->
                val header = ArsenalLine.Header(monthLabel(month, now.toEpochMilliseconds().monthKey()))
                val items = groupRows.map {
                    ArsenalLine.Item(it, effectiveDate(it, state.sort), resolvedDimension(it, state.sort))
                }
                listOf(header) + items
            }
    } else {
        rows.map {
            ArsenalLine.Item(it, effectiveDate(it, state.sort), resolvedDimension(it, state.sort))
        }
    }

    return ArsenalView(state.viewMode, state.segment, state.sort, state.query, lines, rows.isEmpty())
}

// ── Machine ───────────────────────────────────────────────────────────────────────

private fun arsenalTransition(
    state: ArsenalState,
    event: ArsenalEvent,
    onViewModeChanged: (ArsenalViewMode) -> Unit,
    onSortChanged: (LibrarySort) -> Unit,
): Step<ArsenalState> = when (event) {
    is ArsenalEvent.CycleViewMode -> {
        val next = state.viewMode.next()
        Step.Next(state.copy(viewMode = next), listOf(Effect { onViewModeChanged(next) }))
    }
    is ArsenalEvent.SetViewMode ->
        Step.Next(state.copy(viewMode = event.mode), listOf(Effect { onViewModeChanged(event.mode) }))
    is ArsenalEvent.SelectSegment -> Step.Next(state.copy(segment = event.segment))
    is ArsenalEvent.SetQuery -> Step.Next(state.copy(query = event.query))
    is ArsenalEvent.SetSort ->
        Step.Next(state.copy(sort = event.sort), listOf(Effect { onSortChanged(event.sort) }))
    is ArsenalEvent.FeedArrived -> Step.Next(state.copy(moves = event.moves, combos = event.combos))
}

/**
 * Wraps [Machine] and exposes only what the surface needs (cf. CounterMachine).
 *
 * [onViewModeChanged]/[onSortChanged] fire only when the value actually changes,
 * so the shell can persist without re-writing on every transition. The feed and
 * query never persist — they are re-derived from the store / text field on launch.
 */
class ArsenalMachine(
    initialState: ArsenalState,
    private val onViewModeChanged: (ArsenalViewMode) -> Unit = {},
    private val onSortChanged: (LibrarySort) -> Unit = {},
) {
    private val machine = Machine(initialState) { s: ArsenalState, e: ArsenalEvent ->
        arsenalTransition(s, e, onViewModeChanged, onSortChanged)
    }

    val state: StateFlow<ArsenalState> = machine.state

    fun accept(event: ArsenalEvent) = machine.accept(event)
}
