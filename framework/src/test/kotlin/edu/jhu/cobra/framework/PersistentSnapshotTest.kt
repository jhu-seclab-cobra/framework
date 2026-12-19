/*
 * OrdinalIndex registration and PersistentSnapshot over it.
 * - `registration gives sequential ordinals and calls the hook once per key` checks ordinals, lookup without registration and the hook.
 * - `one insertion allocates one cell per level and a lookup visits its path` checks the cell counters.
 * - `a replacement copies only its path and leaves the older snapshot unchanged` checks sharing and a changed-key visit count.
 * - `an equal replacement returns the same instance` checks identity and the absence of allocation.
 * - `removal drops empty cells and ignores an absent key` checks size, emptied paths and identity.
 * - `changed keys follow the supplied entry equality` checks unequal, ignored-difference and one-sided entries.
 * - `changed keys refuse snapshots of different indexes` checks the rejection.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class PersistentSnapshotTest {
    private data class Entry(
        val value: Int,
        val note: String = "",
    )

    private fun empty(index: OrdinalIndex<String> = OrdinalIndex()) =
        PersistentSnapshot.empty<String, Entry>(index) { first, second -> first.value == second.value }

    @Test
    fun `registration gives sequential ordinals and calls the hook once per key`() {
        val seen = mutableListOf<String>()
        val index = OrdinalIndex<String> { seen += it }
        assertNull(index.ordinalOf("a"))
        assertEquals(0, index.register("a"))
        assertEquals(1, index.register("b"))
        assertEquals(0, index.register("a"))
        assertEquals(1, index.ordinalOf("b"))
        assertEquals(listOf("a", "b"), seen)
        assertEquals(2, index.size)
    }

    @Test
    fun `one insertion allocates one cell per level and a lookup visits its path`() {
        val index = OrdinalIndex<String>()
        val snapshot = empty(index).withEntry("a", Entry(1))
        assertEquals(33L, index.allocatedCells)
        val visitedBefore = index.visitedCells
        assertEquals(Entry(1), snapshot["a"])
        assertEquals(33L, index.visitedCells - visitedBefore)
        assertNull(snapshot["unregistered"])
        assertEquals(1, snapshot.size)
    }

    @Test
    fun `a replacement copies only its path and leaves the older snapshot unchanged`() {
        val index = OrdinalIndex<String>()
        val first = empty(index).withEntry("a", Entry(1)).withEntry("b", Entry(2)).withEntry("c", Entry(3))
        val allocatedBefore = index.allocatedCells
        val second = first.withEntry("a", Entry(10))
        assertEquals(33L, index.allocatedCells - allocatedBefore)
        assertEquals(Entry(1), first["a"])
        assertEquals(Entry(10), second["a"])
        assertEquals(Entry(2), second["b"])
        val visitedBefore = index.visitedCells
        assertEquals(setOf("a"), second.changedKeysSince(first))
        assertEquals(33L, index.visitedCells - visitedBefore)
    }

    @Test
    fun `an equal replacement returns the same instance`() {
        val index = OrdinalIndex<String>()
        val snapshot = empty(index).withEntry("a", Entry(1, "first"))
        val allocatedBefore = index.allocatedCells
        assertSame(snapshot, snapshot.withEntry("a", Entry(1, "other")))
        assertEquals(allocatedBefore, index.allocatedCells)
    }

    @Test
    fun `removal drops empty cells and ignores an absent key`() {
        val index = OrdinalIndex<String>()
        val full = empty(index).withEntry("a", Entry(1)).withEntry("b", Entry(2))
        val removed = full.withoutEntry("b")
        assertEquals(1, removed.size)
        assertNull(removed["b"])
        assertEquals(Entry(2), full["b"])
        assertSame(removed, removed.withoutEntry("b"))
        assertSame(removed, removed.withoutEntry("unregistered"))
        val emptied = removed.withoutEntry("a")
        assertEquals(0, emptied.size)
        assertEquals(setOf("a"), removed.changedKeysSince(emptied))
    }

    @Test
    fun `changed keys follow the supplied entry equality`() {
        val index = OrdinalIndex<String>()
        val before = empty(index).withEntry("a", Entry(1)).withEntry("b", Entry(2)).withEntry("c", Entry(3))
        val after = before.withEntry("a", Entry(1, "note")).withEntry("b", Entry(20)).withoutEntry("c")
            .withEntry("d", Entry(4))
        assertEquals(setOf("b", "c", "d"), after.changedKeysSince(before))
    }

    @Test
    fun `changed keys refuse snapshots of different indexes`() {
        val first = empty().withEntry("a", Entry(1))
        val second = empty().withEntry("a", Entry(1))
        assertFailsWith<IllegalArgumentException> { first.changedKeysSince(second) }
    }
}
