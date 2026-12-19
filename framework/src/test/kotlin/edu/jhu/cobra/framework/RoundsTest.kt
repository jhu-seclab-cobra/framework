/*
 * Rounds of a traversal on an interpretation storage.
 * - `rounds repeat until the growth test is false` checks the result, the hook order and the retirement of each
 *   unstable round.
 * - `a round commits before the growth test` checks that a write of the growth test lands outside the round buffer.
 * - `rollbacks keep the stable round and undo the others` checks the close of each round of the records.
 * - `an exception of a traversal undoes the round and discards the outer buffer` checks the failure exit.
 * - `an exception before a round discards the outer buffer` checks the cancellation exit between rounds.
 */
package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.GraphMergeLaws
import edu.jhu.cobra.commons.graph.storage.InterpretationStorage
import edu.jhu.cobra.commons.graph.storage.LayeredStorageImpl
import edu.jhu.cobra.commons.graph.storage.StorageAccess
import edu.jhu.cobra.commons.graph.storage.StorageSchema
import edu.jhu.cobra.commons.graph.storage.WriteBuffer
import edu.jhu.cobra.commons.graph.storage.WriteMerge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class RoundsTest {
    private val storage =
        InterpretationStorage(StorageAccess(LayeredStorageImpl(StorageSchema(emptyList())))) {
            WriteMerge(object : GraphMergeLaws {})
        }

    @Test
    fun `rounds repeat until the growth test is false`() {
        val events = mutableListOf<String>()
        val retired = mutableListOf<WriteBuffer.State>()
        var round = 0
        val nodes = mutableListOf<Int>()

        val result =
            storage.runRounds(
                references = null,
                records = emptyList(),
                beforeRound = { events += "before" },
                traverse = {
                    events += "traverse"
                    nodes += storage.addNode()
                    ++round
                },
                grow = {
                    events += "grow $it"
                    it < 3
                },
                retire = {
                    events += "retire"
                    retired += it.state
                },
            )

        assertEquals(3, result)
        val unstable = listOf("before", "traverse", "grow 1", "retire", "before", "traverse", "grow 2", "retire")
        assertEquals(unstable + listOf("before", "traverse", "grow 3"), events)
        assertEquals(listOf(WriteBuffer.State.COMMITTED, WriteBuffer.State.COMMITTED), retired)
        assertTrue(nodes.all(storage::containsNode))
        assertEquals(0, storage.bufferedCounts().segments)
    }

    @Test
    fun `a round commits before the growth test`() {
        storage.runRounds(
            references = null,
            records = emptyList(),
            beforeRound = {},
            traverse = { storage.addNode() },
            grow = {
                storage.addNode()
                assertEquals(2, storage.bufferedCounts().segments)
                false
            },
            retire = {},
        )
    }

    @Test
    fun `rollbacks keep the stable round and undo the others`() {
        val rollback = NestedRollback()
        val undone = mutableListOf<Int>()
        var round = 0

        storage.runRounds(
            references = null,
            records = listOf(rollback),
            beforeRound = {},
            traverse = {
                val current = ++round
                rollback.record { undone += current }
            },
            grow = { round < 3 },
            retire = {},
        )

        assertEquals(listOf(1, 2), undone)
    }

    @Test
    fun `an exception of a traversal undoes the round and discards the outer buffer`() {
        val rollback = NestedRollback()
        val undone = mutableListOf<String>()
        val nodes = mutableListOf<Int>()
        var retired = false

        assertFailsWith<IllegalArgumentException> {
            storage.runRounds(
                references = null,
                records = listOf(rollback),
                beforeRound = {},
                traverse = {
                    nodes += storage.addNode()
                    rollback.record { undone += "round" }
                    throw IllegalArgumentException()
                },
                grow = { true },
                retire = { retired = true },
            )
        }

        assertEquals(listOf("round"), undone)
        assertFalse(retired)
        assertFalse(storage.containsNode(nodes.single()))
    }

    @Test
    fun `an exception before a round discards the outer buffer`() {
        val nodes = mutableListOf<Int>()
        var rounds = 0

        assertFailsWith<IllegalStateException> {
            storage.runRounds(
                references = null,
                records = emptyList(),
                beforeRound = { check(rounds < 1) },
                traverse = {
                    rounds++
                    nodes += storage.addNode()
                },
                grow = { true },
                retire = {},
            )
        }

        assertEquals(1, rounds)
        assertFalse(storage.containsNode(nodes.single()))
    }
}
