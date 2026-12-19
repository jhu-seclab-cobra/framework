/*
 * RankedQueues order, membership and removal.
 * - `keys come by rank and each key queue is first in first out` checks rank order, per-key order and the rerank.
 * - `a repeated item keeps its place` checks deduplication and the size.
 * - `equal ranks and absent ranks go by admission order` checks ties and the last place of an unranked key.
 * - `remove takes one chosen item and drops an emptied key` checks removal inside and at the head, and a missing item.
 * - `pendingItems lists the items without changing the queues` checks the snapshot.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class RankedQueuesTest {
    private fun queues() = RankedQueues<String, Char> { it.first() }

    private fun RankedQueues<String, Char>.drain() = generateSequence { dequeue() }.toList()

    @Test
    fun `keys come by rank and each key queue is first in first out`() {
        val queues = queues()
        queues.rankBy(mapOf('a' to 1, 'b' to 0))
        listOf("a1", "b1", "a2", "b2").forEach(queues::enqueue)
        assertEquals("b1", queues.dequeue())

        queues.rankBy(mapOf('a' to 0, 'b' to 1))
        assertEquals(listOf("a1", "a2", "b2"), queues.drain())
        assertNull(queues.dequeue())
    }

    @Test
    fun `a repeated item keeps its place`() {
        val queues = queues()
        listOf("a1", "a2", "a1").forEach(queues::enqueue)
        assertEquals(2, queues.size)
        assertEquals(1, queues.keyCount)
        assertEquals(listOf("a1", "a2"), queues.drain())
        assertTrue(queues.isEmpty())
    }

    @Test
    fun `equal ranks and absent ranks go by admission order`() {
        val queues = queues()
        queues.rankBy(mapOf('a' to 0, 'b' to 0))
        listOf("c1", "b1", "a1").forEach(queues::enqueue)
        assertEquals(listOf("b1", "a1", "c1"), queues.drain())

        // A key whose queue emptied is admitted again after the queues that remain.
        listOf("a1", "b1").forEach(queues::enqueue)
        assertEquals("a1", queues.dequeue())
        queues.enqueue("a2")
        assertEquals(listOf("b1", "a2"), queues.drain())
    }

    @Test
    fun `remove takes one chosen item and drops an emptied key`() {
        val queues = queues()
        queues.rankBy(mapOf('a' to 0, 'b' to 1, 'c' to 2))
        listOf("a1", "b1", "c1", "c2").forEach(queues::enqueue)

        assertTrue(queues.remove("c2"))
        assertTrue(queues.remove("b1"))
        assertEquals(2, queues.keyCount)
        assertFalse(queues.remove("b1"))
        assertFalse(queues.remove("z1"))
        assertTrue(queues.remove("a1"))
        assertEquals(1, queues.size)
        assertEquals(1, queues.keyCount)
        assertEquals(listOf("c1"), queues.drain())
    }

    @Test
    fun `pendingItems lists the items without changing the queues`() {
        val queues = queues()
        listOf("b1", "a1", "b2").forEach(queues::enqueue)
        assertEquals(listOf("b1", "b2", "a1"), queues.pendingItems().toList())
        assertEquals(3, queues.size)
        assertEquals(listOf("b1", "b2", "a1"), queues.drain())
    }
}
