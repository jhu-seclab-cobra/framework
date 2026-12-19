/*
 * Unit tests for ordered input reads and [IWorker.continueIf].
 *
 * - `readOne reads position before finish`: single read before finish and throw skips finish
 * - `readTwo reads both inputs in order before finish`: left-to-right order even on null, throw skips right and finish
 * - `readAll consumes sequence once in order and handles empty sequence`: single pass, ordered list and empty sequence
 * - `continueIf passes true result to continuation once`: test runs once and true result reaches continuation
 * - `continueIf returns false result unchanged without calling continuation`: false skips after and throw skips both
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame

internal class WorkerStepsTest {
    @Test
    fun `readOne reads position before finish`() {
        val events = mutableListOf<String>()
        val result =
            readOne(
                position = "pos",
                read = { pos ->
                    events += "read:$pos"
                    TestResult(pos)
                },
                finish = { value ->
                    events += "finish:${value.value}"
                    TestResult("done:${value.value}")
                },
            )
        assertEquals(TestResult("done:pos"), result)
        assertEquals(listOf("read:pos", "finish:pos"), events)

        var finished = false
        assertFailsWith<IllegalStateException> {
            readOne(
                position = "err",
                read = { error("boom") },
                finish = { _: TestResult -> finished = true },
            )
        }
        assertFalse(finished)
    }

    @Test
    fun `readTwo reads both inputs in order before finish`() {
        val events = mutableListOf<String>()
        val result =
            readTwo(
                first = "left",
                second = "right",
                read = { pos ->
                    events += "read:$pos"
                    if (pos == "left") null else TestResult(pos)
                },
                finish = { a, b ->
                    events += "finish:${a?.value}:${b?.value}"
                    TestResult("${a?.value}-${b?.value}")
                },
            )
        assertEquals(TestResult("null-right"), result)
        assertEquals(listOf("read:left", "read:right", "finish:null:right"), events)

        val afterThrow = mutableListOf<String>()
        assertFailsWith<IllegalStateException> {
            readTwo<String, TestResult, TestResult>(
                first = "left",
                second = "right",
                read = { pos ->
                    afterThrow += "read:$pos"
                    error("boom")
                },
                finish = { _, _ ->
                    afterThrow += "finish"
                    TestResult("unreachable")
                },
            )
        }
        assertEquals(listOf("read:left"), afterThrow)
    }

    @Test
    fun `readAll consumes sequence once in order and handles empty sequence`() {
        val events = mutableListOf<String>()
        var iterations = 0
        val once =
            Sequence {
                check(iterations++ == 0) { "sequence consumed more than once" }
                listOf("a", "b", "c").iterator()
            }
        val result =
            readAll(
                positions = once,
                read = { pos ->
                    events += "read:$pos"
                    TestResult(pos)
                },
                finish = { values ->
                    events += "finish:${values.size}"
                    values.map { it.value }
                },
            )
        assertEquals(listOf("a", "b", "c"), result)
        assertEquals(listOf("read:a", "read:b", "read:c", "finish:3"), events)

        var readCalled = false
        val empty =
            readAll(
                positions = emptySequence<String>(),
                read = {
                    readCalled = true
                    TestResult(it)
                },
                finish = { it },
            )
        assertEquals(emptyList(), empty)
        assertFalse(readCalled)
    }

    @Test
    fun `continueIf passes true result to continuation once`() {
        val worker = TestWorker()
        val task = TestTask(ITask.ID("step", emptySet()))
        var tests = 0
        var continuations = 0
        val wrapped =
            worker.continueIf(
                test = {
                    tests++
                    it.value.startsWith("Processed")
                },
                after = {
                    continuations++
                    TestResult("${it.value}:continued")
                },
            )
        val result = wrapped.work(task)
        assertEquals(TestResult("Processed: step:continued"), result)
        assertEquals(1, tests)
        assertEquals(1, continuations)
    }

    @Test
    fun `continueIf returns false result unchanged without calling continuation`() {
        val expected = TestResult("kept")
        val worker = IWorker<TestTask, TestResult> { expected }
        val task = TestTask(ITask.ID("step", emptySet()))
        var tests = 0
        var afterCalled = false
        val wrapped =
            worker.continueIf(
                test = {
                    tests++
                    false
                },
                after = {
                    afterCalled = true
                    TestResult("replaced")
                },
            )
        val result = wrapped.work(task)
        assertSame(expected, result)
        assertEquals(1, tests)
        assertFalse(afterCalled)

        var testedOnThrow = false
        val failing =
            IWorker<TestTask, TestResult> { error("fail") }
                .continueIf(
                    test = {
                        testedOnThrow = true
                        true
                    },
                    after = {
                        afterCalled = true
                        it
                    },
                )
        assertFailsWith<IllegalStateException> { failing.work(task) }
        assertFalse(testedOnThrow)
        assertFalse(afterCalled)
    }
}
