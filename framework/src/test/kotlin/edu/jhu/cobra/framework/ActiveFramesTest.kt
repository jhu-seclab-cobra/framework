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
 * - `complete numbers a frame once` checks the start value, the order of the positions and a repeated call.
 * - `a changed frame without a position comes after the completed ones` checks the end of a pass and ties by index.
 * - `a supplier that opened after its reader is re-evaluated before it` checks one evaluation per frame.
 * - `a supplier that completed before its reader opened is re-evaluated before it` checks one evaluation per frame.
 * - `a cycle takes one more pass for each rise that closes it` checks the passes over a group of three frames.
 * - `a group that closes inside a re-evaluation leaves the outer pass in place` checks the position of each root.
 * - `a change after a stable close starts a new pass` checks that the position of the last pass is not used again.
 * - `re-evaluations after a rise grow with the group` checks frames that read all earlier or all later frames.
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
    ) : ActiveFrame<Frame, String>(index) {
        var changed = false
    }

    private val stack = ActiveFrames<Frame, String>()

    private fun openOne(): Frame = Frame(stack.nextIndex++).also(stack::add)

    private fun open(count: Int): List<Frame> = List(count) { openOne() }

    private fun indices(frames: Collection<Frame>): List<Int> = frames.map { it.index }

    private fun complete(vararg frames: Frame) = frames.forEach(stack::complete)

    private fun Frame.reads(vararg suppliers: Frame) = suppliers.forEach { stack.read(it, this) }

    private fun change(vararg frames: Frame) = frames.forEach { it.changed = true }

    // One close of the group of [root]; the frame it re-evaluates, null when the group is published.
    private fun closeOnce(root: Frame): Frame? =
        stack.closeGroup(
            root,
            hasChange = { it.changed },
            isWaiting = { false },
            reevaluate = { it.also { frame -> frame.changed = false } },
            park = { null },
            publish = { null },
        )

    // Closes the group of [root] until no member has a change; a frame that [rises] marks its readers as changed.
    private fun reevaluated(
        root: Frame,
        rises: (Frame) -> Boolean = { true },
    ): List<Int> =
        generateSequence { closeOnce(root) }
            .onEach { if (rises(it)) change(*it.readers.toTypedArray()) }
            .map { it.index }
            .toList()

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
        assertEquals(listOf("change 1", "change 2", "change 3", "reevaluate 2"), ran)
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

    @Test
    fun `complete numbers a frame once`() {
        val (zero, one, two) = open(3)
        assertEquals(Int.MAX_VALUE, zero.completion)
        complete(two, zero, two, one, zero)
        assertEquals(listOf(1, 2, 0), listOf(zero, one, two).map { it.completion })
    }

    @Test
    fun `a changed frame without a position comes after the completed ones`() {
        val (zero, one, two) = open(3)
        complete(two)
        change(zero, one, two)
        assertEquals(listOf(2, 0, 1), reevaluated(zero))
    }

    @Test
    fun `a supplier that opened after its reader is re-evaluated before it`() {
        val (zero, one, two) = open(3)
        zero.reads(one, two)
        one.reads(two)
        complete(two, one, zero)
        change(two)
        assertEquals(listOf(2, 1, 0), reevaluated(zero))
    }

    @Test
    fun `a supplier that completed before its reader opened is re-evaluated before it`() {
        val (zero, one, two) = open(3)
        val three = openOne()
        zero.reads(one, two, three)
        two.reads(one)
        three.reads(one, two)
        complete(one, two, three, zero)
        change(one)
        assertEquals(listOf(1, 2, 3, 0), reevaluated(zero))
    }

    @Test
    fun `a cycle takes one more pass for each rise that closes it`() {
        val (zero, one, two) = open(3)
        zero.reads(one)
        one.reads(two)
        two.reads(zero)
        complete(two, one, zero)
        change(two)
        var left = 2
        assertEquals(listOf(2, 1, 0, 2, 1, 0, 2, 1, 0), reevaluated(zero) { it !== zero || left-- > 0 })
    }

    @Test
    fun `a group that closes inside a re-evaluation leaves the outer pass in place`() {
        val (zero, one, two) = open(3)
        complete(one, two, zero)
        change(one, two)
        assertSame(one, closeOnce(zero))
        val (inner, member) = open(2)
        complete(member, inner)
        change(member)
        assertEquals(listOf(4), reevaluated(inner))
        stack.remove(member)
        stack.remove(inner)
        change(one)
        assertEquals(listOf(2, 1), reevaluated(zero))
    }

    @Test
    fun `a change after a stable close starts a new pass`() {
        val (zero, one, two) = open(3)
        val three = openOne()
        three.reads(one)
        complete(one, two, three, zero)
        change(two)
        assertEquals(listOf(2), reevaluated(zero))
        change(one, three)
        assertEquals(listOf(1, 3), reevaluated(zero))
    }

    @Test
    fun `re-evaluations after a rise grow with the group`() {
        // Every frame reads all frames that completed before it; the first of them changes and every frame rises.
        fun check(
            opened: List<Frame>,
            completed: List<Frame>,
        ) {
            completed.forEachIndexed { place, frame -> frame.reads(*completed.take(place).toTypedArray()) }
            complete(*completed.toTypedArray())
            change(completed.first())
            assertEquals(indices(completed), reevaluated(opened.first()))
            opened.forEach(stack::remove)
        }

        for (count in listOf(10, 20, 40, 80)) {
            open(count).let { check(opened = it, completed = it) }
            open(count).let { check(opened = it, completed = it.reversed()) }
        }
    }

    private companion object {
        const val DEEP = 3000
    }
}
