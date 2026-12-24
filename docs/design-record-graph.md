# Record graph

## Design Overview

- **Classes**: `RecordEnumerator<R, U, D>`.
- **Relationships**: A record graph holds records that refer to operand records, and records may share operands. `reachableRecords` visits the graph from start records. `unionRecords` unites record parts. `retainedIds` visits the graph and collects the storage IDs of the nodes and relations its records name. [Record graph rules](spec-record-graph.md) define the order, the union and the collection.
- **Abstract**: `RecordEnumerator`, implemented by the caller.
- **Exceptions**: None defined.
- **Dependency roles**: Orchestrators: `reachableRecords`, `unionRecords`, `retainedIds`. Reader: `RecordEnumerator`. The caller supplies the record, use and relation types, what each means, and the node resolver.
- **Visibility**: Public (`explicitApi()`), file `RecordGraph.kt`, package `edu.jhu.cobra.framework`, module `framework`. `NodeID` comes from commons-graph, which framework re-exports.
- **Named values**: None introduced.

## Class / Type Specifications

### `RecordEnumerator<R : Any, U, D>`

Code: `RecordGraph.kt`

The caller implements it to say how a record graph is read. `U` is a use with an operation node and a use node. `D` is a relation between a source use and a destination use, with a storage ID.

| Member | Gives |
|---|---|
| `operands(record)` | The records `record` refers to. |
| `valueIds(record)` | The value nodes of `record`. |
| `uses(record)` | The uses of `record`, once for each time it holds one. |
| `relations(record)` | The relations of `record`. |
| `operation(use)`, `node(use)` | The operation node and the use node of a use. |
| `source(relation)`, `destination(relation)` | The uses at the two ends of a relation. |
| `storageId(relation)` | The storage ID of a relation. |

## Function Specifications

### `Collection<R>.reachableRecords(operands): Sequence<R>`

**Signature:** `fun <R : Any> Collection<R>.reachableRecords(operands: (R) -> Iterable<R>): Sequence<R>`

**Responsibility:** Yields each record reachable from the start records once, whatever number of start records and shared operands.

**Behavior:** Identity decides whether a record was visited. The record pending last is taken first, and the operands of a yielded record become pending in list order. The sequence is lazy; each iteration starts a new traversal.

**Input:** The receiver holds the start records, in any number. `operands` gives the records a record refers to.

**Output:** The records in visiting order.

### `unionRecords(parts, members, combine): R?`

**Signature:** `fun <R : Any, K, U> unionRecords(parts: List<R?>, members: (R) -> Map<K, Set<U>>, combine: (merged: Map<K, Set<U>>, distinct: List<R>) -> R): R?`

**Responsibility:** Unites the member maps of record parts while keeping a missing part different from a part with no members.

**Behavior:**
- Returns null when any part is null.
- Keeps each part once by identity, in first-seen order.
- Returns the part itself when one distinct part remains.
- Otherwise merges the member maps of the distinct parts per key in first-seen order; the sets of one key add up, and the later set does not replace the earlier one. `combine` creates the result from the merged map and the distinct parts.

**Input:** `parts` may be empty; the union of no part is the result of `combine` with an empty map and no part. `members` reads the member map of a part.

**Output:** The union, or null.

### `Collection<R>.retainedIds(enumerator, resolve, nodes): Set<Int>`

**Signature:** `fun <R : Any, U, D> Collection<R>.retainedIds(enumerator: RecordEnumerator<R, U, D>, resolve: (NodeID) -> Int?, nodes: MutableSet<Int>): Set<Int>`

**Responsibility:** Collects the storage IDs to keep for the records reachable from the start records.

**Behavior:** For each reachable record, adds to `nodes` the resolved IDs of its value nodes, of the operation node and use node of each of its uses, and of both uses of each relation. The use node is not resolved again when it equals the operation node. A node `resolve` maps to null adds nothing. Returns the storage IDs of the relations of the reachable records.

**Input:** The receiver holds the start records. `resolve` maps a node to its storage ID or null. `nodes` is the caller's set and keeps what it held.

**Output:** The relation storage IDs.

## Exception / Error Types

No custom exceptions. An exception of a caller function propagates unchanged.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.reachableRecords
import edu.jhu.cobra.framework.unionRecords

class Part(val members: Map<String, Set<String>>, val operands: List<Part> = emptyList())

val a = Part(mapOf("v" to setOf("x")))
val b = Part(mapOf("v" to setOf("y"), "w" to setOf("z")))
val both = checkNotNull(unionRecords(listOf(a, b), { it.members }) { merged, distinct -> Part(merged, distinct) })
check(both.members["v"] == setOf("x", "y"))
check(listOf(both).reachableRecords { it.operands }.count() == 3)
check(unionRecords(listOf(a, null), { it.members }) { merged, distinct -> Part(merged, distinct) } == null)
```
