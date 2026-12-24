package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.NodeID
import java.util.Collections
import java.util.IdentityHashMap

// Design: docs/design-record-graph.md#recordenumeratorr--any-u-d

/*
 * A record graph holds records that refer to operand records, and records may share operands. The caller
 * decides what a record, a use and a relation mean and passes the access to them as functions.
 */

/**
 * The records reachable from this collection of start records through [operands], each yielded once. A record
 * counts as visited by identity, so equal records that are different objects are both yielded. The record
 * pending last is taken first; the operands of a yielded record become pending in list order, so its last
 * operand is yielded next unless it was visited before.
 *
 * One identity set and one pending stack for the whole traversal; [operands] is called once per yielded record.
 *
 * @param R The record type.
 * @param operands The records a record refers to.
 */
public fun <R : Any> Collection<R>.reachableRecords(operands: (R) -> Iterable<R>): Sequence<R> =
    sequence {
        val visited = Collections.newSetFromMap(IdentityHashMap<R, Boolean>())
        val pending = ArrayDeque(this@reachableRecords)
        while (pending.isNotEmpty()) {
            val next = pending.removeLast()
            if (!visited.add(next)) continue
            yield(next)
            operands(next).forEach(pending::addLast)
        }
    }

/**
 * The union of record [parts]: null when any part is null, so a missing part stays different from a part with no
 * members. Parts are made distinct by identity in their first-seen order. One distinct part is returned itself.
 * Otherwise the member maps of the distinct parts are merged per key in first-seen order, the sets of one key
 * adding up, and [combine] creates the result from the merged members and the distinct parts.
 *
 * One identity set for the parts and one merged set per key, to which each distinct part adds its elements once.
 *
 * @param R The record type.
 * @param K The key type of the member maps.
 * @param U The element type of the member sets.
 * @param parts The records to unite; null marks a missing part.
 * @param members The member map of a record.
 * @param combine Creates the union from the merged member map and the distinct parts, of which there are none or at least two.
 */
public fun <R : Any, K, U> unionRecords(
    parts: List<R?>,
    members: (R) -> Map<K, Set<U>>,
    combine: (merged: Map<K, Set<U>>, distinct: List<R>) -> R,
): R? {
    val seen = Collections.newSetFromMap(IdentityHashMap<R, Boolean>())
    val distinct = parts.map { it ?: return null }.filter(seen::add)
    distinct.singleOrNull()?.let { return it }
    val merged = LinkedHashMap<K, MutableSet<U>>()
    for (part in distinct) {
        members(part).forEach { (key, elements) -> merged.getOrPut(key) { LinkedHashSet() }.addAll(elements) }
    }
    return combine(merged, distinct)
}

/**
 * How [retainedIds] reads a record graph.
 *
 * @param R The record type.
 * @param U The use type: an operation node and a use node.
 * @param D The relation type: a source use, a destination use and a storage ID.
 */
public interface RecordEnumerator<R : Any, U, D> {
    /** The records [record] refers to. */
    public fun operands(record: R): Iterable<R>

    /** The value nodes of [record]. */
    public fun valueIds(record: R): Iterable<NodeID>

    /** The uses of [record], once for each time [record] holds one. */
    public fun uses(record: R): Iterable<U>

    /** The relations of [record]. */
    public fun relations(record: R): Iterable<D>

    /** The operation node of [use]. */
    public fun operation(use: U): NodeID

    /** The use node of [use]. */
    public fun node(use: U): NodeID

    /** The use that [relation] consumes. */
    public fun source(relation: D): U

    /** The use that [relation] produces. */
    public fun destination(relation: D): U

    /** The storage ID of [relation]. */
    public fun storageId(relation: D): Int
}

/**
 * The storage IDs to keep for the records reachable from this collection of start records. For each reachable
 * record, [resolve] maps the value nodes, the operation node and the use node of each use, and the uses at both
 * ends of each relation to storage IDs, and the IDs are added to [nodes]; a node [resolve] maps to null adds no
 * ID. The use node is not resolved when it is the operation node. The storage IDs of the relations are returned.
 *
 * One identity set and one pending stack for the traversal, one [resolve] call for each node read.
 *
 * @param R The record type.
 * @param U The use type.
 * @param D The relation type.
 * @param enumerator How to read a record, a use and a relation.
 * @param resolve Maps a node to its storage ID, or null when it has none.
 * @param nodes The set that receives the resolved node IDs.
 * @return The storage IDs of the relations of the reachable records.
 */
public fun <R : Any, U, D> Collection<R>.retainedIds(
    enumerator: RecordEnumerator<R, U, D>,
    resolve: (NodeID) -> Int?,
    nodes: MutableSet<Int>,
): Set<Int> {
    val edges = HashSet<Int>()

    fun addUse(use: U) {
        val operation = enumerator.operation(use)
        resolve(operation)?.let(nodes::add)
        val node = enumerator.node(use)
        if (node != operation) resolve(node)?.let(nodes::add)
    }
    for (record in reachableRecords(enumerator::operands)) {
        enumerator.valueIds(record).mapNotNullTo(nodes, resolve)
        enumerator.uses(record).forEach(::addUse)
        for (relation in enumerator.relations(record)) {
            edges += enumerator.storageId(relation)
            addUse(enumerator.source(relation))
            addUse(enumerator.destination(relation))
        }
    }
    return edges
}
