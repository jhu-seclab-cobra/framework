/*
 * Operand read results.
 * - `mapRead transforms only delivered values` checks all five cases.
 * - `thenRead supplies missing input and skips incomplete or empty reads` checks dependent evaluation.
 * - `combineReads observes precedence in both orders` checks all pairs and argument order.
 * - `collectReads consumes every query once` checks evaluation beyond bottom and pending.
 * - `collectReads keeps missing positions` checks ordered payloads and empty input.
 */
package edu.jhu.cobra.framework

import edu.jhu.cobra.framework.OperandRead.Absent
import edu.jhu.cobra.framework.OperandRead.Bottom
import edu.jhu.cobra.framework.OperandRead.Missing
import edu.jhu.cobra.framework.OperandRead.Pending
import edu.jhu.cobra.framework.OperandRead.Value
import kotlin.test.Test
import kotlin.test.assertEquals

internal class OperandReadTest {
    @Test
    internal fun `mapRead transforms only delivered values`() {
        assertEquals(Value(3), Value("abc").mapRead { it.length })
        for (read in listOf(Missing, Absent, Bottom, Pending)) {
            assertEquals(read, read.mapRead { error("No payload for $read") })
        }
    }

    @Test
    internal fun `thenRead supplies missing input and skips incomplete or empty reads`() {
        val next = { value: Int? -> Value(value ?: 0) }
        assertEquals(Value(7), Value(7).thenRead(next))
        assertEquals(Value(0), Missing.thenRead(next))
        assertEquals(Pending, Pending.thenRead { error("Incomplete") })
        for (read in listOf(Absent, Bottom)) {
            assertEquals(Bottom, read.thenRead { error("No result for $read") })
        }
    }

    @Test
    internal fun `combineReads observes precedence in both orders`() {
        val inputs = listOf(Value(7), Missing, Absent, Bottom, Pending)
        for (left in inputs) for (right in inputs) {
            val expected = when {
                left == Pending || right == Pending -> Pending
                left == Absent || right == Absent || left == Bottom || right == Bottom -> Bottom
                else -> Value((left as? Value)?.value to (right as? Value)?.value)
            }
            assertEquals(expected, combineReads(left, right) { first, second -> first to second }, "$left + $right")
        }
    }

    @Test
    internal fun `collectReads consumes every query once`() {
        val inputs = listOf(Absent, Bottom, Pending, Value(1))
        val seen = mutableListOf<OperandRead<Int>>()
        val result = inputs.asSequence().constrainOnce().onEach { seen.add(it) }.collectReads()
        assertEquals(Pending, result)
        assertEquals(inputs, seen)
        assertEquals(Bottom, sequenceOf(Absent).collectReads())
    }

    @Test
    internal fun `collectReads keeps missing positions`() {
        assertEquals(Value(listOf(1, null, 2)), sequenceOf(Value(1), Missing, Value(2)).collectReads())
        assertEquals(Value(emptyList()), emptySequence<OperandRead<Int>>().collectReads())
    }
}
