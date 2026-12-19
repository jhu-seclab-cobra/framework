/*
 * reachableRecords, unionRecords and retainedIds over a small record graph.
 * - `shared operand is yielded once and the last pending record comes first` checks identity visiting and order.
 * - `equal records that are different objects are both yielded` checks that visiting is by identity.
 * - `union is null when any part is null` checks that a missing part gives no union.
 * - `union of parts with empty member maps is a record with an empty map` checks missing versus empty.
 * - `union returns one distinct part itself` checks the single-part case, also for a repeated part.
 * - `union adds the sets of a shared key in first-seen order` checks the merge and its order.
 * - `retained ids resolve each node read and keep a null result out` checks the collected IDs and the resolver calls.
 */
package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.NodeID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class RecordGraphTest {
    private class Rec(
        val name: String,
        val members: Map<String, Set<String>> = emptyMap(),
        val operands: List<Rec> = emptyList(),
        val uses: List<NodeID> = emptyList(),
        val relations: List<Triple<NodeID, NodeID, Int>> = emptyList(),
    )

    private fun names(records: Sequence<Rec>) = records.map { it.name }.toList()

    private fun union(vararg parts: Rec?): Rec? =
        unionRecords(parts.toList(), Rec::members) { merged, distinct ->
            Rec("union", merged, distinct)
        }

    @Test
    fun `shared operand is yielded once and the last pending record comes first`() {
        val shared = Rec("shared")
        val left = Rec("left", operands = listOf(shared))
        val right = Rec("right", operands = listOf(shared, Rec("leaf")))
        val result = names(listOf(left, right).reachableRecords { it.operands })
        assertEquals(listOf("right", "leaf", "shared", "left"), result)
    }

    @Test
    fun `equal records that are different objects are both yielded`() {
        val result = names(listOf(Rec("same"), Rec("same")).reachableRecords { it.operands })
        assertEquals(listOf("same", "same"), result)
    }

    @Test
    fun `union is null when any part is null`() {
        assertNull(union(Rec("a"), null, Rec("b")))
    }

    @Test
    fun `union of parts with empty member maps is a record with an empty map`() {
        val result = assertNotNull(union(Rec("a"), Rec("b")))
        assertEquals(emptyMap(), result.members)
        assertEquals(listOf("a", "b"), result.operands.map { it.name })
    }

    @Test
    fun `union returns one distinct part itself`() {
        val part = Rec("a", mapOf("v" to setOf("x")))
        assertSame(part, union(part))
        assertSame(part, union(part, part))
    }

    @Test
    fun `union adds the sets of a shared key in first-seen order`() {
        val first = Rec("a", mapOf("v" to setOf("x"), "w" to setOf("y")))
        val second = Rec("b", mapOf("u" to setOf("z"), "v" to setOf("x", "q")))
        val result = assertNotNull(union(first, second, first))
        assertEquals(listOf("v", "w", "u"), result.members.keys.toList())
        assertEquals(listOf("x", "q"), result.members.getValue("v").toList())
        assertEquals(listOf("a", "b"), result.operands.map { it.name })
    }

    @Test
    fun `retained ids resolve each node read and keep a null result out`() {
        val value: NodeID = "value"
        val operation: NodeID = "operation"
        val other: NodeID = "other"
        val missing: NodeID = "missing"
        val inner = Rec("inner", uses = listOf(operation))
        val outer = Rec("outer", uses = listOf(other), relations = listOf(Triple(missing, operation, 7)), operands = listOf(inner, inner))
        val ids = mapOf(value to 1, operation to 2, other to 3)
        val calls = mutableListOf<NodeID>()
        val enumerator =
            object : RecordEnumerator<Rec, NodeID, Triple<NodeID, NodeID, Int>> {
                override fun operands(record: Rec) = record.operands

                override fun valueIds(record: Rec) = if (record === outer) listOf(value) else emptyList()

                override fun uses(record: Rec) = record.uses

                override fun relations(record: Rec) = record.relations

                override fun operation(use: NodeID) = use

                override fun node(use: NodeID) = use

                override fun source(relation: Triple<NodeID, NodeID, Int>) = relation.first

                override fun destination(relation: Triple<NodeID, NodeID, Int>) = relation.second

                override fun storageId(relation: Triple<NodeID, NodeID, Int>) = relation.third
            }
        val nodes = mutableSetOf(99)
        val resolve = { id: NodeID ->
            calls += id
            ids[id]
        }
        val edges = listOf(outer).retainedIds(enumerator, resolve, nodes)
        assertEquals(setOf(7), edges)
        assertEquals(setOf(99, 1, 2, 3), nodes)
        assertEquals(1, calls.count { it == value })
        assertEquals(2, calls.count { it == operation })
    }
}
