/*
 * evaluateNested count, new call stacks and failures, and withStackHandOff.
 * - `evaluations up to the nesting limit run on the call stack of the caller` checks the count and the result.
 * - `the evaluations of dependency tables and of other callers count together` checks one count for both callers.
 * - `a failed evaluation leaves the count of its call stack unchanged` checks the exit by a failure.
 * - `a StackOverflowError on a new call stack is thrown in the waiting thread` checks an error and the count after it.
 * - `a recursion deeper than one call stack ends with its result` checks a depth that overflows without the limit.
 * - `the hand-off prepares each evaluation that moves to a new call stack` checks the thread of each step and that a
 *   new call stack keeps the hand-off.
 * - `the innermost hand-off applies` checks nesting and that the enclosing hand-off applies again.
 * - `a failing hand-off starts no evaluation` checks a failure on the waiting thread.
 * - `a hand-off that drops the evaluation is rejected` checks the contract of the prepared function.
 * - `a nesting limit below one is rejected` checks the parameter.
 * `DependencyTablesTest` checks the interruption of either thread.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class NestedEvaluationTest {
    // The thread of each of [depth] evaluations nested under [limit], the outermost first.
    private fun threads(depth: Int, limit: Int = LIMIT): List<Thread> =
        if (depth == 0) emptyList()
        else evaluateNested(limit) { listOf(Thread.currentThread()) + threads(depth - 1, limit) }

    // The nested evaluations the current call stack still admits under [LIMIT].
    private fun admitted(): Int = threads(LIMIT + 1).count { it == Thread.currentThread() }

    @Test
    fun `evaluations up to the nesting limit run on the call stack of the caller`() {
        val caller = Thread.currentThread()
        val threads = threads(2 * LIMIT + 1)
        assertEquals(List(LIMIT) { caller }, threads.take(LIMIT))
        assertEquals(3, threads.distinct().size)
        assertEquals(listOf(LIMIT, LIMIT, 1), threads.groupBy { it }.values.map { it.size })
        assertTrue(threads.drop(LIMIT).all { it.isDaemon })
    }

    @Test
    fun `the evaluations of dependency tables and of other callers count together`() {
        val caller = Thread.currentThread()
        val tables = DependencyTables<String>(2)
        var last: Thread? = null
        val leaf =
            object : DependencyEntry() {
                override fun update(): Boolean {
                    last = Thread.currentThread()
                    return false
                }
            }
        val root =
            object : DependencyEntry() {
                override fun update(): Boolean = evaluateNested(2) {
                    assertSame(caller, Thread.currentThread())
                    tables.read(leaf)
                    false
                }
            }
        tables.solveRoot(root)
        assertNotSame(caller, last)
    }

    @Test
    fun `a failed evaluation leaves the count of its call stack unchanged`() {
        val failure = IllegalStateException("evaluation failed")
        val thrown = assertFailsWith<IllegalStateException> { evaluateNested(LIMIT) { throw failure } }
        assertSame(failure, thrown)
        assertEquals(LIMIT, admitted())
    }

    @Test
    fun `a StackOverflowError on a new call stack is thrown in the waiting thread`() {
        fun recurse(depth: Int): Int = 1 + recurse(depth + 1)
        assertFailsWith<StackOverflowError> { evaluateNested(1) { evaluateNested(1) { recurse(0) } } }
        assertEquals(LIMIT, admitted())
    }

    @Test
    fun `a recursion deeper than one call stack ends with its result`() {
        fun sum(level: Int, limit: Int): Long = if (level == 0) 0L else evaluateNested(limit) {
            level + sum(level - 1, limit)
        }
        assertFailsWith<StackOverflowError> { sum(100_000, limit = Int.MAX_VALUE) }
        assertEquals(5_000_050_000L, sum(100_000, limit = 1_000))
    }

    @Test
    fun `the hand-off prepares each evaluation that moves to a new call stack`() {
        val caller = Thread.currentThread()
        val prepared = mutableListOf<Thread>()
        val entered = mutableListOf<Thread>()
        val handOff =
            StackHandOff { evaluation ->
                prepared += Thread.currentThread()
                val enter = {
                    entered += Thread.currentThread()
                    evaluation()
                }
                enter
            }
        val threads = withStackHandOff(handOff) { threads(depth = 3, limit = 1) }
        assertEquals(listOf(caller, threads[1]), prepared)
        assertEquals(threads.drop(1), entered)
        threads(depth = 2, limit = 1)
        assertEquals(2, prepared.size)
    }

    @Test
    fun `the innermost hand-off applies`() {
        val applied = mutableListOf<String>()
        fun recording(name: String) = StackHandOff { evaluation -> evaluation.also { applied += name } }
        withStackHandOff(recording("outer")) {
            withStackHandOff(recording("inner")) { threads(depth = 2, limit = 1) }
            threads(depth = 2, limit = 1)
        }
        assertEquals(listOf("inner", "outer"), applied)
    }

    @Test
    fun `a failing hand-off starts no evaluation`() {
        val failure = IllegalStateException("not prepared")
        var evaluations = 0
        val thrown =
            assertFailsWith<IllegalStateException> {
                withStackHandOff({ throw failure }) {
                    evaluateNested(1) { evaluateNested(1) { evaluations++ } }
                }
            }
        assertSame(failure, thrown)
        assertEquals(0, evaluations)
        assertEquals(LIMIT, admitted())
    }

    @Test
    fun `a hand-off that drops the evaluation is rejected`() {
        assertFailsWith<IllegalStateException> {
            withStackHandOff({ {} }) { threads(depth = 2, limit = 1) }
        }
    }

    @Test
    fun `a nesting limit below one is rejected`() {
        assertFailsWith<IllegalArgumentException> { evaluateNested(0) {} }
    }

    private companion object {
        const val LIMIT = 4
    }
}
