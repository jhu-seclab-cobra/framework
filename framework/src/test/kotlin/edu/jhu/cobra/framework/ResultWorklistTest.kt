/*
 * ResultWorklist evaluation, operand reduction, error handling and reuse.
 * - `single leaf task returns its result` checks basic evaluation of one leaf Task.
 * - `missing operand supplies the missing value in operand order` checks absent operands and nullable results.
 * - `two operands are popped in reverse and combined in operand order` checks reverse pop and operand-order handoff.
 * - `nested operands reduce before their parent` checks nested reductions isolate each operation's results.
 * - `empty operand list combines an empty list` checks zero-operand reduction.
 * - `task failure clears the result stack and permits reuse` checks stack cleanup and reuse after a Task throws.
 * - `step failure clears the result stack and permits reuse` checks stack cleanup and reuse after a step throws.
 * - `result count other than one throws with described message and clears stack` checks zero and multiple results.
 * - `popResult on an empty stack throws NoSuchElementException` checks empty stack pop.
 * - `nested evaluate throws without disturbing the active evaluation` checks reentrant evaluation rejection.
 * - `left-deep chain of operands uses constant call depth` checks deep reductions avoid recursive calls.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class ResultWorklistTest {
    private fun task(name: String) = TestTask(ITask.ID(name, emptySet()))

    @Test
    fun `single leaf task returns its result`() {
        val worklist =
            ResultWorklist<TestTask, Int> { current ->
                pushResult(current.uid.license.toInt())
            }

        val result = worklist.evaluate(task("42")) { left -> "left $left" }

        assertEquals(42, result)
    }

    @Test
    fun `missing operand supplies the missing value in operand order`() {
        var observed: List<Int?>? = null
        val worklist =
            ResultWorklist<TestTask, Int?> { current ->
                when (current.uid.license) {
                    "op" -> {
                        reduce(current, listOf(null, task("7")), missing = null) { values ->
                            observed = values
                            if (values.any { it == null }) null else values.filterNotNull().sum()
                        }
                    }

                    else -> {
                        pushResult(current.uid.license.toInt())
                    }
                }
            }

        val result = worklist.evaluate(task("op")) { left -> "left $left" }

        assertEquals(listOf(null, 7), observed)
        assertNull(result)
    }

    @Test
    fun `two operands are popped in reverse and combined in operand order`() {
        val worklist =
            ResultWorklist<TestTask, Int> { current ->
                when (current.uid.license) {
                    "sub" -> {
                        reduce(current, listOf(task("10"), task("3")), missing = 0) { (left, right) ->
                            left - right
                        }
                    }

                    else -> {
                        pushResult(current.uid.license.toInt())
                    }
                }
            }

        val result = worklist.evaluate(task("sub")) { left -> "left $left" }

        assertEquals(7, result)
    }

    @Test
    fun `nested operands reduce before their parent`() {
        val worklist =
            ResultWorklist<TestTask, Int> { current ->
                when (current.uid.license) {
                    "mul" -> {
                        reduce(current, listOf(task("addLeft"), task("addRight")), missing = 0) { (left, right) ->
                            left * right
                        }
                    }

                    "addLeft" -> {
                        reduce(current, listOf(task("2"), task("3")), missing = 0) { (left, right) ->
                            left + right
                        }
                    }

                    "addRight" -> {
                        reduce(current, listOf(task("4"), task("5")), missing = 0) { (left, right) ->
                            left + right
                        }
                    }

                    else -> {
                        pushResult(current.uid.license.toInt())
                    }
                }
            }

        val result = worklist.evaluate(task("mul")) { left -> "left $left" }

        assertEquals(45, result)
    }

    @Test
    fun `empty operand list combines an empty list`() {
        var observed: List<String>? = null
        val worklist =
            ResultWorklist<TestTask, String> { current ->
                reduce(current, emptyList(), missing = "unused") { values ->
                    observed = values
                    "empty:${values.size}"
                }
            }

        val result = worklist.evaluate(task("zero")) { left -> "left $left" }

        assertEquals(emptyList(), observed)
        assertEquals("empty:0", result)
    }

    @Test
    fun `task failure clears the result stack and permits reuse`() {
        val failure = IllegalArgumentException("task failed")
        val worklist =
            ResultWorklist<TestTask, String> { current ->
                when (current.uid.license) {
                    "root" -> {
                        push(task("first"))
                        push(task("boom"))
                    }

                    "first" -> {
                        pushResult("stale")
                    }

                    "boom" -> {
                        throw failure
                    }

                    else -> {
                        pushResult(current.uid.license)
                    }
                }
            }

        assertSame(failure, assertFailsWith<IllegalArgumentException> { worklist.evaluate(task("root")) { "left $it" } })
        assertFailsWith<NoSuchElementException> { worklist.popResult() }
        assertEquals("fresh", worklist.evaluate(task("fresh")) { "left $it" })
    }

    @Test
    fun `step failure clears the result stack and permits reuse`() {
        val failure = IllegalArgumentException("step failed")
        val worklist =
            ResultWorklist<TestTask, String> { current ->
                when (current.uid.license) {
                    "root" -> {
                        pushResult("stale")
                        resume(current) { throw failure }
                    }

                    else -> {
                        pushResult(current.uid.license)
                    }
                }
            }

        assertSame(failure, assertFailsWith<IllegalArgumentException> { worklist.evaluate(task("root")) { "left $it" } })
        assertFailsWith<NoSuchElementException> { worklist.popResult() }
        assertEquals("fresh", worklist.evaluate(task("fresh")) { "left $it" })
    }

    @Test
    fun `result count other than one throws with described message and clears stack`() {
        val worklist =
            ResultWorklist<TestTask, Int> { current ->
                when (current.uid.license) {
                    "none" -> {
                        // Leaves the result stack empty.
                    }

                    "two" -> {
                        pushResult(1)
                        pushResult(2)
                    }

                    else -> {
                        pushResult(9)
                    }
                }
            }

        val zeroError = assertFailsWith<IllegalStateException> { worklist.evaluate(task("none")) { "count=$it" } }
        assertEquals("count=0", zeroError.message)
        assertFailsWith<NoSuchElementException> { worklist.popResult() }

        val twoError = assertFailsWith<IllegalStateException> { worklist.evaluate(task("two")) { "count=$it" } }
        assertEquals("count=2", twoError.message)
        assertFailsWith<NoSuchElementException> { worklist.popResult() }

        assertEquals(9, worklist.evaluate(task("ok")) { "count=$it" })
    }

    @Test
    fun `popResult on an empty stack throws NoSuchElementException`() {
        val worklist = ResultWorklist<TestTask, Int> { pushResult(1) }

        assertFailsWith<NoSuchElementException> { worklist.popResult() }
    }

    @Test
    fun `nested evaluate throws without disturbing the active evaluation`() {
        val visits = mutableListOf<String>()
        val worklist =
            ResultWorklist<TestTask, Int> { current ->
                visits += current.uid.license
                when (current.uid.license) {
                    "outer" -> {
                        push(task("first"))
                        push(task("second"))
                        resume(current) {
                            val right = popResult()
                            val left = popResult()
                            pushResult(left + right)
                        }
                    }

                    "first" -> {
                        pushResult(3)
                    }

                    "second" -> {
                        assertFailsWith<IllegalStateException> { evaluate(task("inner")) { "left $it" } }
                        pushResult(4)
                    }

                    else -> {
                        pushResult(0)
                    }
                }
            }

        val result = worklist.evaluate(task("outer")) { left -> "left $left" }

        assertEquals(7, result)
        assertEquals(listOf("outer", "first", "second"), visits)
    }

    @Test
    fun `left-deep chain of operands uses constant call depth`() {
        val depth = 5_000
        val worklist =
            ResultWorklist<TestTask, Int> { current ->
                val remaining = current.uid.license.toInt()
                if (remaining == 0) {
                    pushResult(0)
                } else {
                    reduce(current, listOf(task((remaining - 1).toString()), task("0")), missing = 0) { (left, right) ->
                        left + right + 1
                    }
                }
            }

        val result = worklist.evaluate(task(depth.toString())) { left -> "left $left" }

        assertEquals(depth, result)
    }
}
