@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.breakdex.shared.library

import com.breakdex.shared.Outcome
import com.breakdex.shared.Prefs
import com.breakdex.shared.db.Combo
import com.breakdex.shared.db.Move
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Arsenal machine + projection (library task 1.1, spec reqs 1–6). Pure commonMain
 * logic — no DB, network, or prefs backing — so it proves the choices and the
 * derived view directly. Persistence round-trips are exercised against a fake
 * [Prefs]; a real SharedPreferences round-trip is NOT PROVEN until a shell backs
 * [Prefs].
 */
class ArsenalMachineTest {

    // ── fixtures ─────────────────────────────────────────────────────────────────

    private fun move(
        id: String,
        name: String,
        createdAt: Long,
        videoCreationDate: Long? = null,
        updatedAt: Long? = null,
    ) = Move(id = id, name = name, createdAt = createdAt, videoCreationDate = videoCreationDate, updatedAt = updatedAt)

    private fun combo(id: String, name: String, createdAt: Long, updatedAt: Long? = null) =
        Combo(id = id, name = name, createdAt = createdAt, updatedAt = updatedAt)

    private fun state(
        viewMode: ArsenalViewMode = ArsenalViewMode.Glance,
        segment: LibrarySegment = LibrarySegment.Moves,
        query: String = "",
        sort: LibrarySort = LibrarySort.recentlyAdded,
        moves: List<Move> = emptyList(),
        combos: List<Combo> = emptyList(),
    ) = ArsenalState(viewMode, segment, query, sort, moves, combos)

    /** A fake [Prefs] backed by a mutable map; misses return [miss]. */
    private fun fakePrefs(store: MutableMap<String, String>, miss: Outcome.Failed): Prefs =
        object : Prefs() {
            override fun getString(key: String): Outcome<String> =
                store[key]?.let { Outcome.success(it) } ?: miss
            override fun putString(key: String, value: String): Outcome<Unit> {
                store[key] = value; return Outcome.success(Unit)
            }
            override fun getInt(key: String): Outcome<Int> = miss
            override fun putInt(key: String, value: Int): Outcome<Unit> = miss
            override fun getBool(key: String): Outcome<Boolean> = miss
            override fun putBool(key: String, value: Boolean): Outcome<Unit> = miss
            override fun getDouble(key: String): Outcome<Double> = miss
            override fun putDouble(key: String, value: Double): Outcome<Unit> = miss
            override fun getStringList(key: String): Outcome<List<String>> = miss
            override fun putStringList(key: String, value: List<String>): Outcome<Unit> = miss
            override fun remove(key: String): Outcome<Unit> = miss
        }

    private val notFound = Outcome.Failed(com.breakdex.shared.Failure.NotFound("absent"))

    // ── req 1: three view modes, persisted ────────────────────────────────────────

    @Test
    fun cycleTwiceFromGlance_reachesStudy() {
        val viewModes = mutableListOf<ArsenalViewMode>()
        val machine = ArsenalMachine(state(), onViewModeChanged = { viewModes.add(it) })

        machine.accept(ArsenalEvent.CycleViewMode) // Glance → Scan
        machine.accept(ArsenalEvent.CycleViewMode) // Scan → Study

        assertEquals(ArsenalViewMode.Study, machine.state.value.viewMode, "two cycles land on Study")
        assertEquals(
            listOf(ArsenalViewMode.Scan, ArsenalViewMode.Study),
            viewModes,
            "an effect fires for each change, in order",
        )
    }

    @Test
    fun viewMode_persistsThroughRoundTrip() {
        val store = mutableMapOf<String, String>()
        val prefs = fakePrefs(store, notFound)
        val start = ArsenalViewMode.Scan
        start.writeTo(prefs)
        assertEquals(ArsenalViewMode.Scan, ArsenalViewMode.load(prefs), "stored value round-trips")
        assertEquals("scan", store["arsenal_view_mode"])
    }

    @Test
    fun legacyGrid_migratesToGlance() {
        val store = mutableMapOf("arsenal_view_mode" to "grid")
        assertEquals(ArsenalViewMode.Glance, ArsenalViewMode.load(fakePrefs(store, notFound)))
    }

    @Test
    fun legacyList_migratesToScan() {
        val store = mutableMapOf("arsenal_view_mode" to "list")
        assertEquals(ArsenalViewMode.Scan, ArsenalViewMode.load(fakePrefs(store, notFound)))
    }

    @Test
    fun unknownStoredValue_defaultsToGlance() {
        val store = mutableMapOf("arsenal_view_mode" to "banana")
        assertEquals(ArsenalViewMode.Glance, ArsenalViewMode.load(fakePrefs(store, notFound)))
    }

    @Test
    fun absentKey_defaultsToGlance() {
        assertEquals(ArsenalViewMode.Glance, ArsenalViewMode.load(fakePrefs(mutableMapOf(), notFound)))
    }

    // ── req 2: segment toggle keeps sort ──────────────────────────────────────────

    @Test
    fun segmentSwitch_keepsSortAndQuery() {
        val machine = ArsenalMachine(state(sort = LibrarySort.recentlyPracticed, query = "wind"))
        machine.accept(ArsenalEvent.SelectSegment(LibrarySegment.Combos))
        assertEquals(LibrarySegment.Combos, machine.state.value.segment)
        assertEquals(LibrarySort.recentlyPracticed, machine.state.value.sort, "sort survives a segment switch")
        assertEquals("wind", machine.state.value.query, "query survives a segment switch")
    }

    // ── req 3: search narrows then clears ─────────────────────────────────────────

    @Test
    fun query_filtersThenClears() {
        val s = state(
            moves = listOf(
                move("m1", "Windmill", 1000L),
                move("m2", "Headspin", 2000L),
                move("m3", "Windmill to flare", 3000L),
            ),
        )
        // Count *items* (not lines): with a date sort in Glance, month headers
        // are interleaved, so the item count is what "every move" means.
        val items = { v: ArsenalView -> v.lines.filterIsInstance<ArsenalLine.Item>() }
        val all = projectArsenal(s, Instant.fromEpochMilliseconds(1_000_000L))
        assertEquals(3, items(all).size, "no query → every move")

        val narrowed = projectArsenal(s.copy(query = "wind"), Instant.fromEpochMilliseconds(1_000_000L))
        assertEquals(2, items(narrowed).size, "query narrows to matches")
        assertTrue(items(narrowed).all { it.row.name.contains("wind", ignoreCase = true) })

        val cleared = projectArsenal(s.copy(query = ""), Instant.fromEpochMilliseconds(1_000_000L))
        assertEquals(3, items(cleared).size, "clearing the query restores the full list")
    }

    // ── req 4: sort fallback chains ───────────────────────────────────────────────

    @Test
    fun unfilmedMove_underFilmedSort_ordersByAdded_andReportsAddedDimension() {
        val filmed = move("m1", "No video yet", createdAt = 5000L, videoCreationDate = null)
        val s = state(sort = LibrarySort.recentlyFilmed, moves = listOf(filmed))
        val view = projectArsenal(s, Instant.fromEpochMilliseconds(1_000_000L))

        val item = view.lines.filterIsInstance<ArsenalLine.Item>().single()
        assertEquals(5000L, item.effectiveDate, "no video → falls back to createdAt")
        assertEquals(DateDimension.added, item.dimension, "caption reports added, not filmed")
    }

    @Test
    fun filmedMove_ordersByCaptureDate_andReportsFilmed() {
        val filmed = move("m1", "Has video", createdAt = 1000L, videoCreationDate = 9000L)
        val s = state(sort = LibrarySort.recentlyFilmed, moves = listOf(filmed))
        val item = projectArsenal(s, Instant.fromEpochMilliseconds(1_000_000L))
            .lines.filterIsInstance<ArsenalLine.Item>().single()
        assertEquals(9000L, item.effectiveDate)
        assertEquals(DateDimension.filmed, item.dimension)
    }

    @Test
    fun dateSorts_runNewestFirst_withTieBreak() {
        val s = state(
            sort = LibrarySort.recentlyAdded,
            moves = listOf(
                move("m2", "Beta", 2000L),
                move("m1", "Alpha", 2000L), // same date → name breaks the tie
                move("m3", "Gamma", 1000L),
            ),
        )
        val order = projectArsenal(s, Instant.fromEpochMilliseconds(1_000_000L))
            .lines.filterIsInstance<ArsenalLine.Item>().map { it.row.id }
        assertEquals(listOf("m1", "m2", "m3"), order, "newest first, ties broken by name")
    }

    @Test
    fun alphabetical_runsNameFirst() {
        val s = state(
            sort = LibrarySort.alphabetical,
            moves = listOf(
                move("m2", "Charlie", 3000L),
                move("m1", "Alpha", 1000L),
                move("m3", "Bravo", 2000L),
            ),
        )
        val order = projectArsenal(s, Instant.fromEpochMilliseconds(1_000_000L))
            .lines.filterIsInstance<ArsenalLine.Item>().map { it.row.id }
        assertEquals(listOf("m1", "m3", "m2"), order, "A–Z ignores the dates")
    }

    @Test
    fun sort_persistsThroughRoundTrip() {
        val store = mutableMapOf<String, String>()
        val prefs = fakePrefs(store, notFound)
        LibrarySort.recentlyFilmed.writeTo(prefs)
        assertEquals(LibrarySort.recentlyFilmed, LibrarySort.load(prefs))
    }

    // ── req 5: month grouping is a projection of date sorts ────────────────────────

    @Test
    fun alphabetical_neverGroups() {
        val s = state(
            viewMode = ArsenalViewMode.Glance,
            sort = LibrarySort.alphabetical,
            moves = listOf(
                move("m1", "A", Instant.parse("2026-01-15T00:00:00Z").toEpochMilliseconds()),
                move("m2", "B", Instant.parse("2026-03-15T00:00:00Z").toEpochMilliseconds()),
            ),
        )
        val view = projectArsenal(s, Instant.parse("2026-06-01T00:00:00Z"))
        assertTrue(view.lines.filterIsInstance<ArsenalLine.Header>().isEmpty(), "A–Z never emits headers")
    }

    @Test
    fun studyMode_neverGroups_evenOnDateSort() {
        val s = state(
            viewMode = ArsenalViewMode.Study,
            sort = LibrarySort.recentlyAdded,
            moves = listOf(
                move("m1", "A", Instant.parse("2026-01-15T00:00:00Z").toEpochMilliseconds()),
                move("m2", "B", Instant.parse("2026-03-15T00:00:00Z").toEpochMilliseconds()),
            ),
        )
        val view = projectArsenal(s, Instant.parse("2026-06-01T00:00:00Z"))
        assertTrue(view.lines.filterIsInstance<ArsenalLine.Header>().isEmpty(), "Study never groups")
    }

    @Test
    fun dateSort_groupsByMonth_withRelativeLabels() {
        val now = Instant.parse("2026-06-10T00:00:00Z")
        val s = state(
            viewMode = ArsenalViewMode.Glance,
            sort = LibrarySort.recentlyAdded,
            moves = listOf(
                move("mar", "M", Instant.parse("2026-03-20T00:00:00Z").toEpochMilliseconds()),
                move("jun", "J", Instant.parse("2026-06-01T00:00:00Z").toEpochMilliseconds()),
                move("may", "Y", Instant.parse("2026-05-15T00:00:00Z").toEpochMilliseconds()),
            ),
        )
        val view = projectArsenal(s, now)
        val headers = view.lines.filterIsInstance<ArsenalLine.Header>().map { it.label }
        assertEquals(listOf("This month", "Last month", "March 2026"), headers, "newest-first months, near-past relative")

        // Items appear under their headers, newest month first.
        val itemsInOrder = view.lines.filterIsInstance<ArsenalLine.Item>().map { it.row.id }
        assertEquals(listOf("jun", "may", "mar"), itemsInOrder)
    }

    // ── req 6: empty state is explicit ────────────────────────────────────────────

    @Test
    fun emptySegment_reportsEmpty() {
        val view = projectArsenal(state(), Instant.fromEpochMilliseconds(1_000_000L))
        assertTrue(view.isEmpty)
    }

    @Test
    fun queryMatchingNothing_reportsEmpty() {
        val s = state(moves = listOf(move("m1", "Windmill", 1000L)), query = "zzz")
        assertTrue(projectArsenal(s, Instant.fromEpochMilliseconds(1_000_000L)).isEmpty)
    }

    // ── effects only fire on real changes ─────────────────────────────────────────

    @Test
    fun setSameViewMode_stillEmits_soShellMayPersist() {
        // The machine does not suppress a SetViewMode equal to the current mode;
        // idempotency of persistence is the shell's concern. It does emit an effect.
        val modes = mutableListOf<ArsenalViewMode>()
        val machine = ArsenalMachine(state(viewMode = ArsenalViewMode.Glance), onViewModeChanged = { modes.add(it) })
        machine.accept(ArsenalEvent.SetViewMode(ArsenalViewMode.Glance))
        assertEquals(listOf(ArsenalViewMode.Glance), modes)
    }

    @Test
    fun feedArrived_replacesRows() {
        val machine = ArsenalMachine(state())
        machine.accept(ArsenalEvent.FeedArrived(moves = listOf(move("m1", "New", 1000L)), combos = emptyList()))
        assertEquals(1, machine.state.value.moves.size)
        assertEquals("New", machine.state.value.moves.first().name)
    }

    @Test
    fun comboRow_hasNoCaptureDate() {
        val s = state(
            segment = LibrarySegment.Combos,
            sort = LibrarySort.recentlyFilmed,
            combos = listOf(combo("c1", "My combo", 4000L)),
        )
        val item = projectArsenal(s, Instant.fromEpochMilliseconds(1_000_000L))
            .lines.filterIsInstance<ArsenalLine.Item>().single()
        assertEquals(4000L, item.effectiveDate, "combo filmed falls back to createdAt")
        assertEquals(DateDimension.added, item.dimension)
        assertIs<ArsenalKind>(ArsenalKind.COMBO)
    }
}
