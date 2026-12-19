/*
 * ReuseTable first results and relocation.
 * - `first insertion stays` checks that a later record under the same key changes nothing.
 * - `closing a round without keeping removes its insertions` checks undo through the rollback and retention when kept.
 * - `corresponding inputs give their destinations` checks the one-to-one map handed to the relocation function.
 * - `inputs that do not correspond find nothing` checks missing, extra, merged and split inputs.
 * - `relocation that returns null finds nothing` checks that the null passes through.
 * - `unknown key finds nothing` checks the absent entry.
 * - `clear removes every entry` checks that the table forgets its entries and leaves the rollback alone.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class ReuseTableTest {
    private val rollback = NestedRollback()
    private val table = ReuseTable<String, Int, String>(rollback)

    private fun ReuseTable<String, Int, String>.result(
        key: String,
        inputs: Map<Int, Int>,
    ): String? = find(key, inputs) { stored, _ -> stored }

    @Test
    fun `first insertion stays`() {
        table.record("k", mapOf(0 to 1), "first")
        table.record("k", mapOf(0 to 2), "second")

        val found = table.find("k", mapOf(0 to 2)) { stored, destinations -> stored to destinations }
        assertEquals("first" to mapOf(1 to 2), found)
    }

    @Test
    fun `closing a round without keeping removes its insertions`() {
        table.record("outside", mapOf(0 to 1), "outside")
        rollback.open()
        table.record("inside", mapOf(0 to 1), "inside")
        rollback.open()
        table.record("kept", mapOf(0 to 1), "kept")
        rollback.close(keep = true)
        assertEquals("kept", table.result("kept", mapOf(0 to 1)))

        rollback.close(keep = false)

        assertEquals("outside", table.result("outside", mapOf(0 to 1)))
        assertNull(table.result("inside", mapOf(0 to 1)))
        assertNull(table.result("kept", mapOf(0 to 1)))
    }

    @Test
    fun `corresponding inputs give their destinations`() {
        table.record("k", mapOf(0 to 10, 1 to 20, 2 to 10), "stored")

        val found = table.find("k", mapOf(0 to 7, 1 to 8, 2 to 7)) { stored, destinations -> stored to destinations }

        assertEquals("stored" to mapOf(10 to 7, 20 to 8), found)
    }

    @Test
    fun `inputs that do not correspond find nothing`() {
        table.record("k", mapOf(0 to 10, 1 to 20), "stored")

        assertNull(table.result("k", mapOf(0 to 7)))
        assertNull(table.result("k", mapOf(0 to 7, 1 to 8, 2 to 9)))
        assertNull(table.result("k", mapOf(0 to 7, 2 to 8)))
        assertNull(table.result("k", mapOf(0 to 7, 1 to 7)))
        table.record("same", mapOf(0 to 10, 1 to 10), "stored")
        assertNull(table.result("same", mapOf(0 to 7, 1 to 8)))
    }

    @Test
    fun `relocation that returns null finds nothing`() {
        table.record("k", mapOf(0 to 1), "stored")

        assertNull(table.find("k", mapOf(0 to 2)) { _, _ -> null as String? })
    }

    @Test
    fun `unknown key finds nothing`() {
        assertNull(table.result("missing", emptyMap()))
    }

    @Test
    fun `clear removes every entry`() {
        rollback.open()
        table.record("k", mapOf(0 to 1), "stored")

        table.clear()

        assertNull(table.result("k", mapOf(0 to 1)))
        rollback.close(keep = false)
        table.record("k", mapOf(0 to 1), "again")
        assertEquals("again", table.result("k", mapOf(0 to 1)))
    }
}
