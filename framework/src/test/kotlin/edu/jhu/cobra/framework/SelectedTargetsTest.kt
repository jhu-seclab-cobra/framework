/*
 * SelectedTargets selection and reversible additions.
 * - `target is selected only from the source that selected it` checks the three answers of isSelected.
 * - `first target with an alternative makes the source partial` checks partial selection and its end by a second target.
 * - `selection without an alternative test never changes partial state` checks the absent test.
 * - `alternative test runs only for a first target` checks that repeated and later targets skip the test.
 * - `addTo adds each selected target and undoes only those it added` checks reverse through the rollback.
 * - `addTo without a rollback records nothing` checks the null rollback.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SelectedTargetsTest {
    private val selection = SelectedTargets<Int>()

    @Test
    fun `target is selected only from the source that selected it`() {
        selection.select(1, 2)

        assertEquals(true, selection.isSelected(1, 2))
        assertEquals(false, selection.isSelected(1, 3))
        assertNull(selection.isSelected(9, 2))
    }

    @Test
    fun `first target with an alternative makes the source partial`() {
        selection.select(1, 2) { true }

        assertTrue(selection.isPartial(1))
        assertTrue(selection.hasPartial)

        selection.select(1, 3) { true }

        assertFalse(selection.isPartial(1))
        assertFalse(selection.hasPartial)
    }

    @Test
    fun `selection without an alternative test never changes partial state`() {
        selection.select(1, 2) { true }
        selection.select(1, 3)
        assertTrue(selection.isPartial(1))

        selection.select(4, 5)
        selection.select(4, 6)

        assertFalse(selection.isPartial(4))
        assertTrue(selection.hasPartial)
    }

    @Test
    fun `alternative test runs only for a first target`() {
        val tested = mutableListOf<Int>()

        selection.select(1, 2) { tested.add(2) && false }
        selection.select(1, 2) { tested.add(-2) }
        selection.select(1, 3) { tested.add(3) }

        assertEquals(listOf(2), tested)
        assertFalse(selection.isPartial(1))
    }

    @Test
    fun `addTo adds each selected target and undoes only those it added`() {
        val rollback = NestedRollback()
        val sink = mutableMapOf(1 to mutableSetOf(2))
        selection.select(1, 2)
        selection.select(1, 3)
        selection.select(4, 5)

        rollback.open()
        selection.addTo(sink, rollback)
        assertEquals(mapOf(1 to setOf(2, 3), 4 to setOf(5)), sink)
        rollback.close(keep = false)

        assertEquals(mapOf(1 to setOf(2)), sink)
    }

    @Test
    fun `addTo without a rollback records nothing`() {
        val sink = mutableMapOf<Int, MutableSet<Int>>()
        selection.select(1, 2)

        selection.addTo(sink, rollback = null)

        assertEquals(mapOf(1 to setOf(2)), sink)
    }
}
