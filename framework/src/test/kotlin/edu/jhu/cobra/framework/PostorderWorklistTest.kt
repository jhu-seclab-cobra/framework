/*
 * Post-order task worklist construction, ordering, independence and failure reuse.
 * - `postorder visits grandchild then siblings then parent` checks child queueing order, descendant-first visits and unreached skips.
 * - `root with no children is visited alone` checks single-node walks and undrained initial state.
 * - `two worklists are independent and nest inside visit` checks concurrent/nested worklists keep separate state.
 * - `exception from visit discards pending work and leaves worklist reusable` checks failure propagation and reuse.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

internal class PostorderWorklistTest {
    private fun task(name: String): TestTask = TestTask(ITask.ID(name, emptySet()))

    private fun childrenFrom(tree: Map<String, List<String>>): (TestTask) -> Sequence<TestTask> =
        { current -> tree[current.uid.license].orEmpty().asSequence().map(::task) }

    @Test
    fun `postorder visits grandchild then siblings then parent`() {
        val tree =
            mapOf(
                "parent" to listOf("left", "right"),
                "left" to listOf("grandchild"),
                "unreached" to listOf("never"),
            )
        val expanded = mutableListOf<String>()
        val visited = mutableListOf<String>()
        val childrenOf = childrenFrom(tree)
        val worklist =
            postorderWorklist(
                root = task("parent"),
                children = { current ->
                    expanded += current.uid.license
                    childrenOf(current)
                },
                visit = { current -> visited += current.uid.license },
            )

        assertEquals(emptyList(), expanded)
        assertEquals(emptyList(), visited)

        worklist.drain()

        assertEquals(listOf("parent", "left", "grandchild", "right"), expanded)
        assertEquals(listOf("grandchild", "left", "right", "parent"), visited)
    }

    @Test
    fun `root with no children is visited alone`() {
        val visited = mutableListOf<String>()
        val worklist =
            postorderWorklist(
                root = task("leaf"),
                children = { emptySequence() },
                visit = { current -> visited += current.uid.license },
            )

        assertEquals(emptyList(), visited)
        worklist.drain()

        assertEquals(listOf("leaf"), visited)
    }

    @Test
    fun `two worklists are independent and nest inside visit`() {
        val outerTree = mapOf("outer" to listOf("first", "second"))
        val innerTree = mapOf("innerRoot" to listOf("innerChild"))
        val outerChildren = childrenFrom(outerTree)
        val innerChildren = childrenFrom(innerTree)
        val visited = mutableListOf<String>()

        val outerWorklist =
            postorderWorklist(
                root = task("outer"),
                children = outerChildren,
                visit = { current ->
                    if (current.uid.license == "first") {
                        val innerWorklist =
                            postorderWorklist(
                                root = task("innerRoot"),
                                children = innerChildren,
                                visit = { inner -> visited += inner.uid.license },
                            )
                        innerWorklist.drain()
                    }
                    visited += current.uid.license
                },
            )

        outerWorklist.drain()

        assertEquals(listOf("innerChild", "innerRoot", "first", "second", "outer"), visited)
    }

    @Test
    fun `exception from visit discards pending work and leaves worklist reusable`() {
        val tree = mapOf("parent" to listOf("left", "right"))
        val childrenOf = childrenFrom(tree)
        val failure = IllegalStateException("visit failed")
        val visited = mutableListOf<String>()

        val worklist =
            postorderWorklist(
                root = task("parent"),
                children = childrenOf,
                visit = { current ->
                    if (current.uid.license == "left") throw failure
                    visited += current.uid.license
                },
            )

        assertSame(failure, assertFailsWith<IllegalStateException> { worklist.drain() })
        assertEquals(emptyList(), visited)

        worklist.push(task("fresh"))
        worklist.drain()

        assertEquals(listOf("fresh"), visited)
    }
}
