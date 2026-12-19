/*
 * The stack of active frames and the group close, over a frame class with string output keys.
 * - `a frame starts at its index with no readers` checks the start state and that the stack never moves nextIndex.
 * - `add replaces by index and remove removes by index` checks both operations on two frames with one index.
 * - `values are in index order and a group is a snapshot` checks the order, the tail of a group and its isolation.
 * - `a replaced index is no longer registered for the replaced frame` checks isRegistered by identity.
 * - `root follows lowlinks and fails on an unregistered lowlink` checks two steps and NoSuchElementException.
 * - `root and group scale over a deep stack` checks a chain of lowlinks through thousands of frames.
 * - `read lowers the reader and records it by output` checks the minimum, both reader sets and a repeated read.
 * - `a removed or replaced reader is not live` checks hasLiveReaderBefore.
 * - `dropReadersFrom prunes registered frames and drops an emptied output` checks the pruning and the visit.
 * - `closeGroup chooses one callback after trying every change before any wait` checks the three choices and order.
 * - `closeGroup hands the callbacks the group of one read` checks that a change of the stack in a test is not seen.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class ActiveFramesTest {
    private class Frame(
        index: Int,
    ) : ActiveFrame<Frame, String>(index)

    private val stack = ActiveFrames<Frame, String>()

    private fun openOne(): Frame = Frame(stack.nextIndex++).also(stack::add)

    private fun open(count: Int): List<Frame> = List(count) { openOne() }

    private fun indices(frames: Collection<Frame>): List<Int> = frames.map { it.index }

    @Test
    fun `a frame starts at its index with no readers`() {
        val frame = Frame(3)
        assertEquals(3, frame.index)
        assertEquals(3, frame.lowlink)
        assertTrue(frame.readers.isEmpty() && frame.outputReaders.isEmpty())
        stack.add(frame)
        assertEquals(0, stack.nextIndex)
    }

    @Test
    fun `add replaces by index and remove removes by index`() {
        val first = Frame(0)
        val second = Frame(0)
        stack.add(first)
        stack.add(second)
        assertEquals(listOf(second), stack.values().toList())
        stack.remove(Frame(5))
        assertEquals(1, stack.values().size)
        stack.remove(first)
        assertTrue(stack.values().isEmpty())
    }

    @Test
    fun `values are in index order and a group is a snapshot`() {
        val (zero, one, two) = open(3)
        assertEquals(listOf(0, 1, 2), indices(stack.values()))
        val group = stack.group(Frame(1))
        assertEquals(listOf(one, two), group)
        stack.remove(two)
        assertEquals(listOf(one, two), group)
        assertEquals(listOf(zero, one), stack.values().toList())
    }

    @Test
    fun `a replaced index is no longer registered for the replaced frame`() {
        val (frame) = open(1)
        assertTrue(stack.isRegistered(frame))
        val replacement = Frame(0)
        stack.add(replacement)
        assertFalse(stack.isRegistered(frame))
        assertTrue(stack.isRegistered(replacement))
    }

    @Test
    fun `root follows lowlinks and fails on an unregistered lowlink`() {
        val (zero, one, two) = open(3)
        val three = openOne()
        one.lowlink = 0
        two.lowlink = 1
        assertSame(zero, stack.root(two))
        assertSame(zero, stack.root(zero))
        three.lowlink = 7
        assertFailsWith<NoSuchElementException> { stack.root(three) }
    }

    @Test
    fun `root and group scale over a deep stack`() {
        val frames = open(DEEP)
        frames.drop(1).forEach { it.lowlink = it.index - 1 }
        assertSame(frames.first(), stack.root(frames.last()))
        assertEquals(DEEP / 2, stack.group(frames[DEEP / 2]).size)
    }

    @Test
    fun `read lowers the reader and records it by output`() {
        val (zero, one, two) = open(3)
        stack.read(zero, two)
        assertEquals(0, two.lowlink)
        assertEquals(0, zero.lowlink)
        stack.read(two, one, "k")
        assertEquals(0, one.lowlink)
        assertEquals(setOf(two), zero.readers)
        assertEquals(mapOf("k" to setOf(one)), two.outputReaders)
        stack.read(zero, two)
        stack.read(two, one, "k")
        assertEquals(1, zero.readers.size)
        assertEquals(1, two.outputReaders.getValue("k").size)
        assertTrue(one.readers.isEmpty())
    }

    @Test
    fun `a removed or replaced reader is not live`() {
        val (zero, one, two) = open(3)
        stack.read(zero, one)
        stack.read(zero, two, "k")
        assertTrue(stack.hasLiveReaderBefore(zero, 2))
        assertFalse(stack.hasLiveReaderBefore(zero, 1))
        stack.remove(one)
        assertFalse(stack.hasLiveReaderBefore(zero, 2))
        assertTrue(stack.hasLiveReaderBefore(zero, 3))
        stack.add(Frame(2))
        assertFalse(stack.hasLiveReaderBefore(zero, 3))
    }

    @Test
    fun `dropReadersFrom prunes registered frames and drops an emptied output`() {
        val (zero, one, two) = open(3)
        val three = openOne()
        val outside = Frame(9)
        stack.read(zero, one)
        stack.read(zero, three)
        stack.read(zero, three, "k")
        stack.read(zero, one, "j")
        stack.read(zero, three, "j")
        stack.read(outside, three)
        stack.remove(three)
        stack.dropReadersFrom(2)
        assertEquals(setOf(one), zero.readers)
        assertEquals(mapOf("j" to setOf(one)), zero.outputReaders)
        assertEquals(setOf(three), outside.readers)
        assertTrue(two.readers.isEmpty())
    }

    @Test
    fun `closeGroup chooses one callback after trying every change before any wait`() {
        val (_, one, two) = open(3)
        val three = openOne()
        val ran = mutableListOf<String>()

        fun close(
            changed: Set<Frame>,
            waiting: Set<Frame>,
        ) = stack.closeGroup(
            one,
            hasChange = {
                ran += "change ${it.index}"
                it in changed
            },
            isWaiting = {
                ran += "wait ${it.index}"
                it in waiting
            },
            reevaluate = { "reevaluate ${it.index}".also(ran::add) },
            park = { "park ${indices(it)}".also(ran::add) },
            publish = { "publish ${indices(it)}".also(ran::add) },
        )

        assertEquals("reevaluate 2", close(setOf(three, two), setOf(one)))
        assertEquals(listOf("change 1", "change 2", "reevaluate 2"), ran)
        ran.clear()
        assertEquals("park [1, 2, 3]", close(emptySet(), setOf(two, three)))
        assertEquals(listOf("change 1", "change 2", "change 3", "wait 1", "wait 2", "park [1, 2, 3]"), ran)
        ran.clear()
        assertEquals("publish [1, 2, 3]", close(emptySet(), emptySet()))
        assertEquals(7, ran.size)
    }

    @Test
    fun `closeGroup hands the callbacks the group of one read`() {
        val (_, one) = open(2)
        val three = open(2).last()
        val published =
            stack.closeGroup(
                one,
                hasChange = {
                    stack.remove(three)
                    false
                },
                isWaiting = { false },
                reevaluate = { emptyList() },
                park = { emptyList() },
                publish = { indices(it) },
            )
        assertEquals(listOf(1, 2, 3), published)
        assertEquals(listOf(0, 1, 2), indices(stack.values()))
    }

    private companion object {
        const val DEEP = 3000
    }
}
