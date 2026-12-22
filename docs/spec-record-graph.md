# Record graph rules

## Problem

A [record graph](design-record-graph.md) has records that refer to operand records, and records may share operands. Input: start records. Output: each reachable record once, the union of record parts, and the storage IDs to keep for the nodes and relations of the reachable records. The visit is correct when every reachable record is yielded exactly once, whatever shares it. The union is correct when a missing part gives no union and no member of a part is lost. The collection is correct when the IDs it returns are the resolved IDs of exactly the nodes and relations the reachable records name.

## Steps

Visiting from the start records S:

1. Let `pending` hold S in order and `visited` be an empty identity set.
2. While `pending` is not empty, take its last record r.
3. If r is in `visited`, go on. Otherwise add r to `visited`, yield r and append the operands of r to `pending` in list order.

Uniting the parts P:

1. If a part of P is null, return null.
2. Let D be P without repeated parts by identity, in first-seen order.
3. If D has one part, return it.
4. Let M be an empty map in insertion order. For each part of D in order and each key of its member map, set `M[key]` to the elements already in `M[key]` followed by the elements of the part.
5. Return `combine(M, D)`.

Collecting from the start records S with set N:

1. Visit S. For each record r:
2. Add the resolved ID of each value node of r to N.
3. For each use u of r, add the resolved ID of the operation node of u to N, then the resolved ID of the use node of u when it differs from the operation node.
4. For each relation e of r, add its storage ID to E, then handle its source use and its destination use as in step 3.
5. Return E. An ID that `resolve` maps to null is not added.

## Invariants

- A record is yielded at most once, and every record reachable from S is yielded.
- The visiting order is the order of the steps above for the same input.
- The union returns null if and only if a part is null.
- The union of parts that all have empty member maps is a record with an empty member map, not null.
- A union with one distinct part is that part, not a copy.
- The merged sets of a key hold every element of every part for that key, and the key order is first-seen order.
- `nodes` only gains IDs; `retainedIds` removes none the caller put there.

## Termination

Each record enters `visited` at most once and adds its operands once, so the visit ends after the records reachable from S, including a graph with a cycle. The union walks each distinct part once. The collection ends with the visit.

## Complexity

For s start positions, V distinct reachable records and A operand references, a full visit takes O(s + V + A) expected time and space. Union scans part positions until a missing part or the end. Each merge copies the accumulated set for its key, so merging disjoint singleton sets at one key can take quadratic time. Collection: the visit plus one `resolve` call for each node read, with the use node skipped when it equals the operation node. None of them copies a record or a member map beyond the merged map of the union.
