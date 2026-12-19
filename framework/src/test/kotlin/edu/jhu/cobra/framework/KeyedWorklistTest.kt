/*
 * KeyedWorklist enqueue and take over a queue the test owns.
 * - `a duplicate under one key adds no unit and is reported` checks coalescing and the false result.
 * - `a refused unit adds no unit` checks that a null admission leaves the queue and the pending map unchanged.
 * - `units are taken in FIFO order` checks the order of two keys.
 * - `a retired slot is skipped once` checks that taking skips and drops a slot whose work is null.
 * - `taking ends the pending state of the key` checks that the key can be enqueued again after its unit is taken.
 * - `taking from an empty queue gives null` checks the empty case.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class KeyedWorklistTest {
    private class Job(
        val key: String,
    )

    private class Slot(
        work: Job?,
    ) : WorkSlot<Job>(work)

    private val worklist = KeyedWorklist<String, Job, Slot>({ it.key }, ::Slot)
    private val queue = ArrayDeque<Slot>()

    private fun add(key: String): Boolean = worklist.enqueue(key, queue, onDuplicate = {}, admit = { Job(key) })

    @Test
    fun `a duplicate under one key adds no unit and is reported`() {
        add("a")
        val first = worklist.pending.getValue("a")
        val seen = mutableListOf<Job>()
        val added = worklist.enqueue("a", queue, onDuplicate = { seen += it }, admit = { error("not admitted") })
        assertFalse(added)
        assertEquals(1, queue.size)
        assertSame(first, seen.single())
    }

    @Test
    fun `a refused unit adds no unit`() {
        assertFalse(worklist.enqueue("a", queue, onDuplicate = {}, admit = { null }))
        assertTrue(queue.isEmpty())
        assertTrue(worklist.pending.isEmpty())
    }

    @Test
    fun `units are taken in FIFO order`() {
        add("a")
        add("b")
        assertEquals("a", worklist.take(queue)?.key)
        assertEquals("b", worklist.take(queue)?.key)
    }

    @Test
    fun `a retired slot is skipped once`() {
        add("a")
        add("b")
        queue.first().work = null
        assertEquals("b", worklist.take(queue)?.key)
        assertTrue(queue.isEmpty())
    }

    @Test
    fun `taking ends the pending state of the key`() {
        add("a")
        worklist.take(queue)
        assertTrue(worklist.pending.isEmpty())
        assertTrue(add("a"))
    }

    @Test
    fun `taking from an empty queue gives null`() {
        assertNull(worklist.take(queue))
    }

    @Test
    fun `a taken unit that is not pending fails`() {
        add("a")
        worklist.pending.clear()
        assertFailsWith<IllegalStateException> { worklist.take(queue) }
    }
}
