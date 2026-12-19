/*
 * Unit tests for [itemsMissingFrom].
 *
 * - `items keep this list's order`: order of the result follows the receiver
 * - `items with a duplicate key stay together`: a key on either side acts once
 * - `empty sides`: an empty receiver gives nothing and an empty other list keeps every item
 * - `swapped inputs give the other difference`: each direction lists its own items
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals

internal class KeyedDifferenceTest {
    private data class Item(
        val id: String,
        val note: String = "",
    )

    @Test
    fun `items keep this list's order`() {
        val first = listOf(Item("c"), Item("a"), Item("b"))
        val second = listOf(Item("a", "changed"))

        assertEquals(listOf(Item("c"), Item("b")), first.itemsMissingFrom(second, Item::id))
    }

    @Test
    fun `items with a duplicate key stay together`() {
        val first = listOf(Item("x", "1"), Item("y"), Item("x", "2"))

        assertEquals(listOf(Item("x", "1"), Item("x", "2")), first.itemsMissingFrom(listOf(Item("y")), Item::id))
        assertEquals(listOf(Item("y")), first.itemsMissingFrom(listOf(Item("x"), Item("x")), Item::id))
    }

    @Test
    fun `empty sides`() {
        val items = listOf(Item("a"), Item("b"))

        assertEquals(emptyList(), emptyList<Item>().itemsMissingFrom(items, Item::id))
        assertEquals(items, items.itemsMissingFrom(emptyList(), Item::id))
    }

    @Test
    fun `swapped inputs give the other difference`() {
        val before = listOf(Item("a"), Item("b"))
        val after = listOf(Item("c"), Item("b"))

        assertEquals(listOf(Item("c")), after.itemsMissingFrom(before, Item::id))
        assertEquals(listOf(Item("a")), before.itemsMissingFrom(after, Item::id))
    }
}
