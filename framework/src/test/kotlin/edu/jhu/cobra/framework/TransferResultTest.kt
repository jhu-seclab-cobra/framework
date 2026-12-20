/*
 * Transfer completions.
 * - `normal results use the supplied kinds` checks the two results that continue normally.
 * - `empty results distinguish completed work` checks both empty sets and their flags.
 * - `noNormal retains the supplied kinds in order` checks a snapshot and value equality.
 * - `noNormal rejects empty or normal continuations` checks both invalid sets.
 * - `the two fixed kinds must differ` checks the factory boundary.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal class TransferResultTest {
    private val results = TransferResult.Factory(normal = "next", exceptional = "raise")

    @Test
    internal fun `normal results use the supplied kinds`() {
        assertEquals(setOf("next"), results.applied.continuations)
        assertEquals("APPLIED", results.applied.toString())
        assertFalse(results.applied.completesWithoutSuccessor)
        assertEquals(setOf("next", "raise"), results.mayRaise.continuations)
        assertEquals("completed[next, raise]", results.mayRaise.toString())
        assertFalse(results.mayRaise.completesWithoutSuccessor)
    }

    @Test
    internal fun `empty results distinguish completed work`() {
        assertEquals(emptySet(), results.bottom.continuations)
        assertEquals(emptySet(), results.noContinuation.continuations)
        assertFalse(results.bottom.completesWithoutSuccessor)
        assertTrue(results.noContinuation.completesWithoutSuccessor)
        assertNotEquals(results.bottom, results.noContinuation)
        assertEquals("BOTTOM", results.bottom.toString())
        assertEquals("NO_CONTINUATION", results.noContinuation.toString())
    }

    @Test
    internal fun `noNormal retains the supplied kinds in order`() {
        val kinds = mutableSetOf("stop", "raise")
        val result = results.noNormal(kinds)
        kinds.clear()
        val reversed = results.noNormal(setOf("raise", "stop"))
        assertEquals(reversed, result)
        assertEquals(reversed.hashCode(), result.hashCode())
        assertNotEquals(results.noNormal(setOf("stop")), result)
        assertFalse(result.completesWithoutSuccessor)
        assertEquals("completed[stop, raise]", result.toString())
    }

    @Test
    internal fun `noNormal rejects empty or normal continuations`() {
        assertFailsWith<IllegalArgumentException> { results.noNormal(emptySet()) }
        assertFailsWith<IllegalArgumentException> { results.noNormal(setOf("raise", "next")) }
    }

    @Test
    internal fun `the two fixed kinds must differ`() {
        assertFailsWith<IllegalArgumentException> { TransferResult.Factory(normal = "next", exceptional = "next") }
    }
}
