/*
 * ImmutableStack operations and equality.
 * - `the empty stack has no top and size zero` checks the empty value.
 * - `push and pop return new stacks and leave the receiver unchanged` checks order and the receiver.
 * - `stacks of equal elements in order are equal` checks equality, hash code and order sensitivity.
 * - `pop on the empty stack fails` checks the failure.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ImmutableStackTest {
    private fun stackOf(vararg elements: String) =
        elements.fold(ImmutableStack.empty<String>()) { stack, element -> stack.push(element) }

    @Test
    fun `the empty stack has no top and size zero`() {
        val empty = ImmutableStack.empty<String>()
        assertTrue(empty.isEmpty)
        assertEquals(0, empty.size)
        assertNull(empty.top)
    }

    @Test
    fun `push and pop return new stacks and leave the receiver unchanged`() {
        val one = stackOf("a")
        val two = one.push("b")
        assertEquals("b", two.top)
        assertEquals(2, two.size)
        assertEquals("a", one.top)
        assertEquals(1, one.size)
        assertEquals(one, two.pop())
        assertTrue(one.pop().isEmpty)
    }

    @Test
    fun `stacks of equal elements in order are equal`() {
        assertEquals(stackOf("a", "b"), stackOf("a", "b"))
        assertEquals(stackOf("a", "b").hashCode(), stackOf("a", "b").hashCode())
        assertNotEquals(stackOf("a", "b"), stackOf("b", "a"))
        assertNotEquals(stackOf("a"), stackOf("a", "a"))
    }

    @Test
    fun `pop on the empty stack fails`() {
        assertFailsWith<IllegalStateException> { ImmutableStack.empty<String>().pop() }
    }
}
