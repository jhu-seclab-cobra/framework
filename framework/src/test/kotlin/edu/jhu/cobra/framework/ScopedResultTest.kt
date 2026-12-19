/*
 * ScopedResult visibility during one step.
 * - `a matching key sees the result during the step` checks a lookup under a matching key inside the step.
 * - `a key that does not match sees nothing` checks that the match decides.
 * - `nothing delivered answers null` checks a lookup with no step running, before and after a delivery.
 * - `a nested delivery restores the outer pair` checks restoration in reverse order.
 * - `a throwing step restores the previous pair` checks restoration on an exception.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

internal class ScopedResultTest {
    private fun ScopedResult<Int, String>.look(asked: Int): String? = at(asked) { visible, key -> visible == key }

    @Test
    fun `a matching key sees the result during the step`() {
        val scoped = ScopedResult<Int, String>()
        var seen: String? = null
        scoped.deliver(1, "one") { seen = scoped.look(1) }
        assertEquals("one", seen)
    }

    @Test
    fun `a key that does not match sees nothing`() {
        val scoped = ScopedResult<Int, String>()
        var seen: String? = "unset"
        scoped.deliver(1, "one") { seen = scoped.look(2) }
        assertNull(seen)
    }

    @Test
    fun `nothing delivered answers null`() {
        val scoped = ScopedResult<Int, String>()
        assertNull(scoped.look(1))
        scoped.deliver(1, "one") {}
        assertNull(scoped.look(1))
    }

    @Test
    fun `a nested delivery restores the outer pair`() {
        val scoped = ScopedResult<Int, String>()
        val seen = mutableListOf<String?>()
        scoped.deliver(1, "outer") {
            scoped.deliver(2, "inner") { seen += scoped.look(2) }
            seen += scoped.look(1)
            seen += scoped.look(2)
        }
        assertEquals(listOf("inner", "outer", null), seen)
    }

    @Test
    fun `a throwing step restores the previous pair`() {
        val scoped = ScopedResult<Int, String>()
        var after: String? = null
        scoped.deliver(1, "outer") {
            assertFailsWith<IllegalStateException> { scoped.deliver(2, "inner") { error("stop") } }
            after = scoped.look(1)
        }
        assertEquals("outer", after)
        assertNull(scoped.look(1))
    }
}
