/*
 * NestedRollback rounds.
 * - `closing without keeping undoes the round newest first` checks the order and removal of the actions.
 * - `kept inner round stays until the outer round closes` checks retention and later undo by the outer round.
 * - `kept outermost round discards its actions` checks that no later round runs them.
 * - `record outside a round is dropped` checks that an action without a round never runs.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals

internal class NestedRollbackTest {
    @Test
    fun `closing without keeping undoes the round newest first`() {
        val rollback = NestedRollback()
        val undone = mutableListOf<String>()
        rollback.open()
        rollback.record { undone += "first" }
        rollback.record { undone += "second" }

        rollback.close(keep = false)
        rollback.open()
        rollback.close(keep = false)

        assertEquals(listOf("second", "first"), undone)
    }

    @Test
    fun `kept inner round stays until the outer round closes`() {
        val rollback = NestedRollback()
        val undone = mutableListOf<String>()
        rollback.open()
        rollback.record { undone += "outer" }
        rollback.open()
        rollback.record { undone += "inner" }
        rollback.close(keep = true)
        assertEquals(emptyList(), undone)

        rollback.close(keep = false)

        assertEquals(listOf("inner", "outer"), undone)
    }

    @Test
    fun `kept outermost round discards its actions`() {
        val rollback = NestedRollback()
        val undone = mutableListOf<String>()
        rollback.open()
        rollback.record { undone += "kept" }
        rollback.close(keep = true)

        rollback.open()
        rollback.close(keep = false)

        assertEquals(emptyList(), undone)
    }

    @Test
    fun `record outside a round is dropped`() {
        val rollback = NestedRollback()
        val undone = mutableListOf<String>()
        rollback.record { undone += "dropped" }

        rollback.open()
        rollback.close(keep = false)

        assertEquals(emptyList(), undone)
    }
}
