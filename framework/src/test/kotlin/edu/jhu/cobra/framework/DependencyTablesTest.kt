/*
 * DependencyTables evaluation, staleness, solve, nesting limit and observer events.
 * - `an entry is evaluated at its first read only` checks first-read evaluation and that `start` records no dependence.
 * - `a growth after a read makes the reader stale` checks the stale rule and that an entry that read no grown entry stays fresh.
 * - `a repeated read keeps the clock value of the first read` checks that a later read does not hide a growth.
 * - `a loop closes within its component` checks that solve evaluates stale entries again until none is stale.
 * - `an independent entry is evaluated once` checks that a solve does not evaluate an entry that read no grown entry.
 * - `components group the registered entries by their dependences` checks components, entryCount and entryOf.
 * - `a table keeps its entries in the order they were added` checks the table order.
 * - `an evaluation at the nesting limit runs on a new call stack` checks the handoff.
 * - `a failure on the new call stack is thrown in the waiting thread` checks failure forwarding.
 * - `an interruption reaches the new call stack` and `an interruption on the new call stack reaches the waiting thread`
 *   check interruption forwarding in both directions.
 * - `the observer receives each event once` checks the events, a handoff counting one refresh.
 * - `a nesting limit below one is rejected` checks the parameter.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class DependencyTablesTest {
    // An entry that holds the integers of its seed and of the entries it reads.
    private class IntEntry(
        private val tables: DependencyTables<String>,
        var seed: Set<Int> = emptySet(),
    ) : DependencyEntry() {
        val reads = ArrayList<IntEntry>()
        var value: Set<Int> = emptySet()
            private set
        var beforeReads: () -> Unit = {}
        var thread: Thread? = null
            private set
        var interruptedAtStart = false
            private set

        override fun update(): Boolean {
            thread = Thread.currentThread()
            interruptedAtStart = Thread.currentThread().isInterrupted
            beforeReads()
            val next = reads.fold(value + seed) { acc, entry -> acc + tables.read(entry).value }
            val grew = next.size > value.size
            value = next
            return grew
        }
    }

    @Test
    fun `an entry is evaluated at its first read only`() {
        val tables = DependencyTables<String>(LIMIT)
        val read = IntEntry(tables)
        val started = IntEntry(tables)
        val reader = IntEntry(tables).apply { reads += read }
        reader.beforeReads = { tables.start(started) }
        tables.refresh(reader)
        tables.read(read)
        tables.read(read)
        assertEquals(listOf(1, 1, 1), listOf(reader, read, started).map { it.evaluations })
        assertEquals(setOf<DependencyEntry>(read), reader.dependencies)
    }

    @Test
    fun `a growth after a read makes the reader stale`() {
        val tables = DependencyTables<String>(LIMIT)
        val grown = IntEntry(tables, setOf(1))
        val untouched = IntEntry(tables, setOf(2))
        val reader = IntEntry(tables).apply { reads += listOf(grown, untouched) }
        val other = IntEntry(tables).apply { reads += untouched }
        tables.refresh(reader)
        tables.refresh(other)
        assertFalse(reader.isStale)
        grown.seed = setOf(1, 3)
        tables.refresh(grown)
        assertEquals(listOf(true, false), listOf(reader, other).map { it.isStale })
    }

    @Test
    fun `a repeated read keeps the clock value of the first read`() {
        val tables = DependencyTables<String>(LIMIT)
        val grown = IntEntry(tables, setOf(1))
        val reader = IntEntry(tables)
        reader.beforeReads = {
            tables.read(grown)
            grown.seed = setOf(1, 2)
            tables.refresh(grown)
            tables.read(grown)
        }
        tables.refresh(reader)
        assertTrue(reader.isStale)
    }

    @Test
    fun `a loop closes within its component`() {
        val tables = DependencyTables<String>(LIMIT)
        val entries = tables.table<String, IntEntry>()
        val a = IntEntry(tables, setOf(1))
        val b = IntEntry(tables, setOf(2))
        a.reads += b
        b.reads += a
        entries["a"] = a
        entries["b"] = b
        val root = IntEntry(tables).apply { reads += a }
        tables.solveRoot(root)
        assertEquals(listOf(setOf(1, 2), setOf(1, 2), setOf(1, 2)), listOf(a, b, root).map { it.value })
        assertFalse(listOf(a, b, root).any { it.isStale })
        assertEquals(listOf(2, 2, 1), listOf(a, b, root).map { it.evaluations })
    }

    @Test
    fun `an independent entry is evaluated once`() {
        val tables = DependencyTables<String>(LIMIT)
        val entries = tables.table<String, IntEntry>()
        val a = IntEntry(tables, setOf(1))
        val b = IntEntry(tables, setOf(2))
        a.reads += b
        b.reads += a
        val independent = IntEntry(tables, setOf(3))
        entries["a"] = a
        entries["b"] = b
        entries["independent"] = independent
        val root = IntEntry(tables).apply { reads += listOf(a, independent) }
        tables.solveRoot(root)
        assertEquals(listOf(1, 1), listOf(independent, root).map { it.evaluations })
    }

    @Test
    fun `components group the registered entries by their dependences`() {
        val tables = DependencyTables<String>(LIMIT)
        val entries = tables.table<String, IntEntry>()
        val a = IntEntry(tables, setOf(1))
        val b = IntEntry(tables, setOf(2))
        val c = IntEntry(tables, setOf(3))
        a.reads += b
        b.reads += a
        entries["a"] = a
        entries["b"] = b
        entries["c"] = c
        tables.solveRoot(IntEntry(tables).apply { reads += listOf(a, c) })
        assertEquals(setOf(setOf("a", "b"), setOf("c")), tables.components().toSet())
        assertEquals(3, tables.entryCount)
        assertSame(b, tables.entryOf("b"))
        assertEquals(null, tables.entryOf("d"))
    }

    @Test
    fun `a table keeps its entries in the order they were added`() {
        val tables = DependencyTables<String>(LIMIT)
        val entries = tables.table<String, IntEntry>()
        listOf("z", "a", "m").forEach { entries[it] = IntEntry(tables) }
        assertEquals(listOf("z", "a", "m"), entries.keys.toList())
    }

    @Test
    fun `an evaluation at the nesting limit runs on a new call stack`() {
        val tables = DependencyTables<String>(1)
        val leaf = IntEntry(tables, setOf(1))
        val middle = IntEntry(tables, setOf(2)).apply { reads += leaf }
        val root = IntEntry(tables, setOf(3)).apply { reads += middle }
        tables.solveRoot(root)
        val caller = Thread.currentThread()
        assertEquals(setOf(1, 2, 3), root.value)
        assertSame(caller, root.thread)
        assertNotSame(caller, middle.thread)
        assertNotSame(middle.thread, leaf.thread)
    }

    @Test
    fun `a failure on the new call stack is thrown in the waiting thread`() {
        val tables = DependencyTables<String>(1)
        val failure = IllegalStateException("evaluation failed")
        val leaf = IntEntry(tables).apply { beforeReads = { throw failure } }
        val root = IntEntry(tables).apply { reads += leaf }
        val thrown = assertFailsWith<IllegalStateException> { tables.solveRoot(root) }
        assertSame(failure, thrown)
    }

    @Test
    fun `an interruption reaches the new call stack`() {
        val tables = DependencyTables<String>(1)
        val leaf = IntEntry(tables)
        val root = IntEntry(tables).apply { reads += leaf }
        Thread.currentThread().interrupt()
        try {
            tables.solveRoot(root)
            assertTrue(leaf.interruptedAtStart)
        } finally {
            Thread.interrupted()
        }
    }

    @Test
    fun `an interruption on the new call stack reaches the waiting thread`() {
        val tables = DependencyTables<String>(1)
        val leaf = IntEntry(tables).apply { beforeReads = { Thread.currentThread().interrupt() } }
        val root = IntEntry(tables).apply { reads += leaf }
        tables.solveRoot(root)
        assertTrue(Thread.interrupted())
    }

    @Test
    fun `the observer receives each event once`() {
        val events = mutableListOf<String>()
        val observer =
            object : TableObserver {
                override fun onRead() {
                    events += "read"
                }

                override fun onRefresh() {
                    events += "refresh"
                }

                override fun onSolve() {
                    events += "solve"
                }

                override fun onSolved(entries: Int) {
                    events += "solved $entries"
                }
            }
        val tables = DependencyTables<String>(1, observer)
        val leaf = IntEntry(tables, setOf(1))
        tables.table<String, IntEntry>()["leaf"] = leaf
        tables.solveRoot(IntEntry(tables).apply { reads += leaf })
        assertEquals(listOf("solve", "refresh", "read", "refresh", "solved 2"), events)
    }

    @Test
    fun `a nesting limit below one is rejected`() {
        assertFailsWith<IllegalArgumentException> { DependencyTables<String>(0) }
    }

    private companion object {
        const val LIMIT = 32
    }
}
