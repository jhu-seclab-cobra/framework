/*
 * Active entries of a call lineage.
 * - `an entry is active during its traversal and leaves it on a return or a throw` checks get, any, isEmpty and removal.
 * - `a label holds one active entry` checks the failure of a second entry and that the first stays active.
 * - `ancestor finds the nearest active entry with an equal key` checks the walk order and the key comparison.
 * - `ancestor ignores entries outside the call ancestors` checks that a sibling lineage is not searched.
 */
package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.poset.Label
import edu.jhu.cobra.commons.graph.poset.PosetDftImpl
import edu.jhu.cobra.commons.graph.storage.NativeStorageImpl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ActiveEntriesTest {
    private val poset = PosetDftImpl(NativeStorageImpl())

    // root <- outer (caller root) <- inner (caller outer); other (caller root) is a sibling of outer.
    private val root = Label("root")
    private val outer = Label("outer")
    private val inner = Label("inner")
    private val other = Label("other")
    private val entries = ActiveEntries<String, String>(poset, forkKey = "derived", callerKey = "by")

    init {
        poset.setParents(root, mapOf("start" to Label.INFIMUM))
        poset.setParents(outer, mapOf("by" to root))
        poset.setParents(inner, mapOf("by" to outer))
        poset.setParents(other, mapOf("by" to root))
    }

    @Test
    fun `an entry is active during its traversal and leaves it on a return or a throw`() {
        assertTrue(entries.isEmpty())
        val result =
            entries.enter(outer, "key", "entry") {
                assertEquals("entry", entries[outer])
                assertTrue(entries.any { it == "entry" })
                assertFalse(entries.isEmpty())
                "result"
            }
        assertEquals("result", result)
        assertTrue(entries.isEmpty())

        assertFailsWith<IllegalArgumentException> { entries.enter(outer, "key", "entry") { throw IllegalArgumentException() } }
        assertNull(entries[outer])
        assertFalse(entries.any { true })
    }

    @Test
    fun `a label holds one active entry`() {
        entries.enter(outer, "key", "first") {
            assertFailsWith<IllegalStateException> { entries.enter(outer, "key", "second") { } }
            assertEquals("first", entries[outer])
        }
    }

    @Test
    fun `ancestor finds the nearest active entry with an equal key`() {
        entries.enter(outer, "same", "outer entry") {
            entries.enter(inner, "same", "inner entry") {
                assertEquals("inner entry", entries.ancestor(inner, "same"))
                assertEquals("outer entry", entries.ancestor(outer, "same"))
                assertNull(entries.ancestor(inner, "different"))
            }
        }
    }

    @Test
    fun `ancestor ignores entries outside the call ancestors`() {
        entries.enter(other, "key", "sibling entry") {
            assertNull(entries.ancestor(inner, "key"))
        }
    }
}
