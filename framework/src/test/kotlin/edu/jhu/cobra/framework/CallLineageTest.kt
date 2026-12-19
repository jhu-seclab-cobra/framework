/*
 * Call label lineage over a poset whose parent keys the caller names.
 * - `the nearest call ancestor follows fork parents to a call label` checks the walk and its two stops.
 * - `a label with no call ancestor is its own nearest call ancestor` checks the stop at a label with no fork parent.
 * - `isCall tells a call label by its caller parent` checks the caller key test.
 * - `callerOf reads the caller of a call label or of its nearest call ancestor` checks both reads and the default.
 * - `callAncestors lists the nearest call and then each caller's` checks the walk outward over callers.
 */
package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.poset.Label
import edu.jhu.cobra.commons.graph.poset.PosetDftImpl
import edu.jhu.cobra.commons.graph.storage.NativeStorageImpl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class CallLineageTest {
    private val poset = PosetDftImpl(NativeStorageImpl())

    // root <- first call (caller root) <- fork <- second fork <- second call (caller: second fork)
    private val root = Label("root")
    private val firstCall = Label("firstCall")
    private val fork = Label("fork")
    private val secondFork = Label("secondFork")
    private val secondCall = Label("secondCall")

    init {
        poset.setParents(root, mapOf("start" to Label.INFIMUM))
        poset.setParents(firstCall, mapOf("by" to root))
        poset.setParents(fork, mapOf("derived" to firstCall))
        poset.setParents(secondFork, mapOf("derived" to fork))
        poset.setParents(secondCall, mapOf("by" to secondFork))
    }

    @Test
    fun `the nearest call ancestor follows fork parents to a call label`() {
        with(poset) {
            assertEquals(firstCall, secondFork.nearestCallAncestor("derived", "by"))
            assertEquals(secondCall, secondCall.nearestCallAncestor("derived", "by"))
        }
    }

    @Test
    fun `a label with no call ancestor is its own nearest call ancestor`() {
        with(poset) { assertEquals(root, root.nearestCallAncestor("derived", "by")) }
    }

    @Test
    fun `isCall tells a call label by its caller parent`() {
        with(poset) {
            assertTrue(firstCall.isCall("by"))
            assertFalse(fork.isCall("by"))
            assertFalse(firstCall.isCall("derived"))
        }
    }

    @Test
    fun `callerOf reads the caller of a call label or of its nearest call ancestor`() {
        with(poset) {
            assertEquals(root, firstCall.callerOf("by"))
            assertEquals(root, secondFork.callerOf("by"))
            assertEquals(Label.INFIMUM, root.callerOf("by"))
        }
    }

    @Test
    fun `callAncestors lists the nearest call and then each caller's`() {
        with(poset) {
            assertEquals(listOf(secondCall, firstCall, root), secondCall.callAncestors("derived", "by").toList())
        }
    }
}
