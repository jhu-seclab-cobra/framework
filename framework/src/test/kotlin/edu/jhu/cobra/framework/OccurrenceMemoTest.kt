/*
 * OccurrenceMemo selection and invalidation.
 * - `the first result stays for its site and label` checks recording, equal repeats and separate occurrences.
 * - `a different result invalidates the occurrence for good` checks the conflict and that a later record cannot select.
 * - `a revisit invalidates the occurrence even before a record` checks both orders.
 * - `clear forgets every occurrence` checks that a cleared occurrence selects again.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class OccurrenceMemoTest {
    @Test
    fun `the first result stays for its site and label`() {
        val memo = OccurrenceMemo<String, Int, String>()
        assertNull(memo["s", 1])
        memo.record("s", 1, "r")
        memo.record("s", 1, "r")
        assertEquals("r", memo["s", 1])
        assertNull(memo["s", 2])
        assertNull(memo["t", 1])
    }

    @Test
    fun `a different result invalidates the occurrence for good`() {
        val memo = OccurrenceMemo<String, Int, String>()
        memo.record("s", 1, "r")
        memo.record("s", 1, "other")
        assertNull(memo["s", 1])
        memo.record("s", 1, "r")
        assertNull(memo["s", 1])
    }

    @Test
    fun `a revisit invalidates the occurrence even before a record`() {
        val memo = OccurrenceMemo<String, Int, String>()
        memo.record("s", 1, "r")
        memo.revisit("s", 1)
        assertNull(memo["s", 1])
        memo.revisit("t", 1)
        memo.record("t", 1, "r")
        assertNull(memo["t", 1])
    }

    @Test
    fun `clear forgets every occurrence`() {
        val memo = OccurrenceMemo<String, Int, String>()
        memo.record("s", 1, "r")
        memo.revisit("t", 1)
        memo.clear()
        memo.record("s", 1, "again")
        memo.record("t", 1, "again")
        assertEquals("again", memo["s", 1])
        assertEquals("again", memo["t", 1])
    }
}
