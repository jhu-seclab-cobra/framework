/*
 * LiveCounts updates, propagation and ready-owner selection over string scopes and owners.
 * - `a negative count fails` checks the precondition of update.
 * - `an unowned zero count is dropped` checks that an owned zero count stays and an unowned one leaves the map.
 * - `a changed count marks its owner as affected` checks the mark and that an unowned scope marks nothing.
 * - `an update along labels reaches each enclosing label` checks the propagation to the parents.
 * - `the innermost ready owner is chosen` checks the priority and that owners not ready leave the affected set.
 * - `equal priorities keep the order of the affected owners` checks that the first marked owner wins a tie.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class LiveCountsTest {
    private val counts = LiveCounts<String, String>()

    private fun own(
        scope: String,
        owner: String,
    ) {
        counts.counts.getOrPut(scope) { LiveCount() }.owner = owner
    }

    @Test
    fun `a negative count fails`() {
        assertFailsWith<IllegalStateException> { counts.update("s", -1) }
    }

    @Test
    fun `an unowned zero count is dropped`() {
        own("owned", "o")
        counts.update("owned", 1)
        counts.update("owned", -1)
        counts.update("plain", 1)
        counts.update("plain", -1)
        assertEquals(setOf("owned"), counts.counts.keys)
        assertEquals(0, counts.count("owned"))
    }

    @Test
    fun `a changed count marks its owner as affected`() {
        own("s", "o")
        counts.update("other", 1)
        assertTrue(counts.affected.isEmpty())
        counts.update("s", 1)
        assertEquals(setOf("o"), counts.affected)
    }

    @Test
    fun `an update along labels reaches each enclosing label`() {
        val parents = mapOf("leaf" to "mid", "mid" to "top")
        counts.updateAlong("leaf", 2, parents::get) { "<$it>" }
        assertEquals(listOf("<leaf>", "<mid>", "<top>"), counts.counts.keys.toList())
        assertEquals(2, counts.count("<top>"))
        assertEquals(3L, counts.updates)
    }

    @Test
    fun `the innermost ready owner is chosen`() {
        own("a", "outer")
        own("b", "inner")
        own("c", "waiting")
        listOf("a", "b", "c").forEach { counts.update(it, 1) }
        val ready = counts.innermostReady({ it != "waiting" }, { if (it == "inner") 2 else 1 })
        assertEquals("inner", ready)
        assertEquals(setOf("outer", "inner"), counts.affected)
    }

    @Test
    fun `equal priorities keep the order of the affected owners`() {
        own("a", "first")
        own("b", "second")
        counts.update("b", 1)
        counts.update("a", 1)
        assertEquals("second", counts.innermostReady({ true }, { 1 }))
        assertEquals(listOf("second", "first"), counts.affected.toList())
        assertNull(LiveCounts<String, String>().innermostReady({ true }, { 1 }))
    }
}
