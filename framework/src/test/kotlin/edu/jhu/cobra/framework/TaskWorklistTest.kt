/*
 * TaskWorklist scheduling and reuse.
 * - `children finish before later steps and siblings` checks batch order at each depth and work queued by a step.
 * - `nested drain leaves the active drain intact` checks rejection without losing pending or newly queued work.
 * - `task failure discards both pending and newly queued work` checks propagation and reuse after failure.
 * - `step failure clears the worklist` checks that a failed step also permits a fresh drain.
 * - `empty drain runs no callback` checks empty and repeated drains.
 * - `deep task chains use constant call depth` checks that child scheduling avoids recursive calls.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

internal class TaskWorklistTest {
    private fun task(name: String) = TestTask(ITask.ID(name, emptySet()))

    @Test
    fun `children finish before later steps and siblings`() {
        val visits = mutableListOf<String>()
        val worklist =
            TaskWorklist<TestTask> { current ->
                visits += current.uid.license
                when (current.uid.license) {
                    "parent" -> {
                        push(task("left"))
                        push(task("right"))
                        resume(current) { visits += "finish parent" }
                    }
                    "left" -> {
                        push(task("leaf"))
                        resume(current) { push(task("after leaf")) }
                    }
                }
            }
        worklist.push(task("parent"))
        worklist.push(task("next"))

        worklist.drain()

        assertEquals(listOf("parent", "left", "leaf", "after leaf", "right", "finish parent", "next"), visits)
    }

    @Test
    fun `nested drain leaves the active drain intact`() {
        val visits = mutableListOf<String>()
        val worklist =
            TaskWorklist<TestTask> { current ->
                visits += current.uid.license
                if (current.uid.license == "parent") {
                    push(task("child"))
                    assertFailsWith<IllegalStateException> { drain() }
                }
            }
        worklist.push(task("parent"))
        worklist.push(task("next"))

        worklist.drain()

        assertEquals(listOf("parent", "child", "next"), visits)
    }

    @Test
    fun `task failure discards both pending and newly queued work`() {
        val visits = mutableListOf<String>()
        val failure = IllegalArgumentException("task failed")
        val worklist =
            TaskWorklist<TestTask> { current ->
                visits += current.uid.license
                if (current.uid.license == "parent") {
                    push(task("child"))
                    throw failure
                }
            }
        worklist.push(task("parent"))
        worklist.push(task("pending"))

        assertSame(failure, assertFailsWith<IllegalArgumentException> { worklist.drain() })
        worklist.push(task("fresh"))
        worklist.drain()

        assertEquals(listOf("parent", "fresh"), visits)
    }

    @Test
    fun `step failure clears the worklist`() {
        val visits = mutableListOf<TestTask>()
        val worklist = TaskWorklist<TestTask> { visits += it }
        val failure = IllegalArgumentException("step failed")
        worklist.resume(task("parent")) { throw failure }
        worklist.push(task("pending"))

        assertSame(failure, assertFailsWith<IllegalArgumentException> { worklist.drain() })
        worklist.push(task("fresh"))
        worklist.drain()

        assertEquals(listOf(task("fresh")), visits)
    }

    @Test
    fun `empty drain runs no callback`() {
        val visits = mutableListOf<TestTask>()
        val worklist = TaskWorklist<TestTask> { visits += it }
        worklist.drain()
        worklist.push(task("once"))
        worklist.drain()
        worklist.drain()

        assertEquals(listOf(task("once")), visits)
    }

    @Test
    fun `deep task chains use constant call depth`() {
        val depth = 50_000
        var visited = 0
        val worklist =
            TaskWorklist<TestTask> { current ->
                visited++
                if (visited < depth) push(current)
            }
        worklist.push(task("child"))

        worklist.drain()

        assertEquals(depth, visited)
    }
}
