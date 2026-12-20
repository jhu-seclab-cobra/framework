/*
 * Unit tests for [IWorker.workIn].
 *
 * - `workIn passes commit predicate and runs worker once inside scope`: scope receives commitIf and body calling work once
 * - `workIn returns scope result`: caller receives the value returned by scope
 * - `workIn propagates worker exception unchanged`: exception from work reaches caller without retry or commitIf call
 * - `workIn does not call worker when scope skips body`: work is not invoked if scope does not run body
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

internal class WorkerScopeTest {
    @Test
    fun `workIn passes commit predicate and runs worker once inside scope`() {
        val task = TestTask(ITask.ID("scope", emptySet()))
        val delegate = TestWorker()
        var workerCalls = 0
        var receivedTask: TestTask? = null
        val worker =
            IWorker<TestTask, TestResult> { input ->
                workerCalls++
                receivedTask = input
                delegate.work(input)
            }
        val commitIf: (TestResult) -> Boolean = { it.value.startsWith("Processed") }
        var receivedCommitIf: ((TestResult) -> Boolean)? = null
        var scopeCalls = 0

        val result =
            worker.workIn(
                task = task,
                scope = { predicate, body ->
                    scopeCalls++
                    receivedCommitIf = predicate
                    assertEquals(0, workerCalls)
                    val value = body()
                    assertEquals(1, workerCalls)
                    value
                },
                commitIf = commitIf,
            )

        assertEquals(1, scopeCalls)
        assertEquals(1, workerCalls)
        assertSame(task, receivedTask)
        assertSame(commitIf, receivedCommitIf)
        assertEquals(TestResult("Processed: scope"), result)
    }

    @Test
    fun `workIn returns scope result`() {
        val task = TestTask(ITask.ID("scope", emptySet()))
        val worker = TestWorker()
        val scopedResult = TestResult("scoped")
        val commitIf: (TestResult) -> Boolean = { false }

        val result =
            worker.workIn(
                task = task,
                scope = { predicate, body ->
                    body()
                    predicate(scopedResult)
                    scopedResult
                },
                commitIf = commitIf,
            )

        assertSame(scopedResult, result)
    }

    @Test
    fun `workIn propagates worker exception unchanged`() {
        val task = TestTask(ITask.ID("scope", emptySet()))
        val failure = IllegalStateException("boom")
        var workerCalls = 0
        var commitCalls = 0
        val worker =
            IWorker<TestTask, TestResult> {
                workerCalls++
                throw failure
            }
        val commitIf: (TestResult) -> Boolean = {
            commitCalls++
            true
        }

        val thrown =
            assertFailsWith<IllegalStateException> {
                worker.workIn(
                    task = task,
                    scope = { _, body -> body() },
                    commitIf = commitIf,
                )
            }

        assertSame(failure, thrown)
        assertEquals(1, workerCalls)
        assertEquals(0, commitCalls)
    }

    @Test
    fun `workIn does not call worker when scope skips body`() {
        val task = TestTask(ITask.ID("scope", emptySet()))
        var workerCalls = 0
        val worker =
            IWorker<TestTask, TestResult> {
                workerCalls++
                TestResult("unused")
            }
        val skipped = TestResult("skipped")
        val commitIf: (TestResult) -> Boolean = { true }

        val result =
            worker.workIn(
                task = task,
                scope = { _, _ -> skipped },
                commitIf = commitIf,
            )

        assertSame(skipped, result)
        assertEquals(0, workerCalls)
    }
}
