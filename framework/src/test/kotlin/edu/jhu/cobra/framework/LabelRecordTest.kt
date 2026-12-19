/*
 * LabelRecord registration and repeatedDeclaration.
 * - `a label records its value once` checks that a repeated record of one value adds nothing.
 * - `a label recorded with another value fails` checks the conflict check.
 * - `a fork reads its parent and discards its own records` checks reads through the parent and isolation.
 * - `a fork rejects a label its parent holds with another value` checks the conflict check across the fork.
 * - `a value that repeats a declaration is kept as repeated` checks the repeated declaration of a record and its fork.
 * - `repeatedDeclaration names the declaration an earlier edge target shares` checks the repeated declaration.
 * - `repeatedDeclaration is null below two edges and without a shared declaration` checks the non-repeating cases.
 */
package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.poset.Label
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class LabelRecordTest {
    private val none: (String) -> String? = { null }
    private val sameUpToDigit: (String) -> String = { it.trimEnd { char -> char.isDigit() } }

    @Test
    fun `a label records its value once`() {
        val record = LabelRecord<String, String>()
        assertEquals(Label("a"), record.record(Label("a"), "f", none))
        record.record(Label("a"), "f") { error("a value already recorded is not checked again") }
        assertEquals(1, record.size)
        assertEquals("f", record[Label("a")])
        assertNull(record[Label("b")])
    }

    @Test
    fun `a label recorded with another value fails`() {
        val record = LabelRecord<String, String>()
        record.record(Label("a"), "f", none)
        assertFailsWith<IllegalStateException> { record.record(Label("a"), "g", none) }
    }

    @Test
    fun `a fork reads its parent and discards its own records`() {
        val parent = LabelRecord<String, String>()
        parent.record(Label("a"), "f", none)
        val fork = parent.fork()
        fork.record(Label("b"), "g", none)
        assertEquals("f", fork[Label("a")])
        assertNull(parent[Label("b")])
        assertEquals(1, fork.size)
        assertEquals(1, parent.size)
    }

    @Test
    fun `a fork rejects a label its parent holds with another value`() {
        val parent = LabelRecord<String, String>()
        parent.record(Label("a"), "f", none)
        assertFailsWith<IllegalStateException> { parent.fork().record(Label("a"), "g", none) }
    }

    @Test
    fun `a value that repeats a declaration is kept as repeated`() {
        val parent = LabelRecord<String, String>()
        assertFalse(parent.hasRepeated)
        parent.record(Label("a"), "f1") { "f" }
        val fork = parent.fork()
        assertTrue(fork.hasRepeated)
        assertTrue(fork.isRepeated("f"))
        assertFalse(fork.isRepeated("g"))
        fork.record(Label("b"), "g1") { "g" }
        assertTrue(fork.isRepeated("g"))
        assertFalse(parent.isRepeated("g"))
    }

    @Test
    fun `repeatedDeclaration names the declaration an earlier edge target shares`() {
        assertEquals("f", repeatedDeclaration("f2", listOf("f1", "g", "f2"), { it }, sameUpToDigit))
    }

    @Test
    fun `repeatedDeclaration is null below two edges and without a shared declaration`() {
        assertNull(repeatedDeclaration("f1", listOf("f1"), { it }, sameUpToDigit))
        assertNull(repeatedDeclaration("g", listOf("f1", "g"), { it }, sameUpToDigit))
        assertNull(repeatedDeclaration("f2", listOf("f1", "g1", "f2"), { it }, { it }))
    }
}
