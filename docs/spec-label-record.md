# Label record rules

## Problem

A [label record](design-label-record.md) keeps one value for each label of a poset. A value recorded twice must be recorded once, a label must never hold two different values, a caller must be able to drop what an analysis recorded without touching the record it read, and the record must tell when a recorded value repeats a declaration among the edges that lead to it.

## Steps

Recording `value` for `label` in a record R:

1. Read `label` in the parents of R. If a parent holds a value, that is `previous`. Otherwise store `value` in R unless R holds a value already, and let `previous` be R's earlier value, or null when R held none.
2. If `previous` is not null and differs from `value`, fail with `IllegalStateException`.
3. If `previous` is null, ask `repeatedIn(value)`; keep a non-null declaration in R.
4. Return `label`.

Reading `label` returns R's value, else the first value found in the parents, else null.

The repeated-declaration check for `subject` and `edges`:

1. With fewer than two edges, return null.
2. Take the declaration of `subject`.
3. Return it when the declaration of the target of some edge before the last equals it; otherwise null.

## Invariants

- A record checks its own entries and its ancestors, never descendants. To keep one value per label throughout a chain, prevent conflicting parent writes after a fork.
- A fork stores nothing in its parent, so dropping the fork drops every value and repeated declaration it recorded.
- A repeated declaration is kept once, when its value is first recorded; a value recorded again calls no `repeatedIn`.
- `isRepeated` and `hasRepeated` read the record and its parents.

## Termination

Each read walks the chain of parents, which ends at a record with no parent, since a record gets its parent when it is created.

## Complexity

`record` and `get` cost one map access per record on the parent chain. `repeatedDeclaration` makes at most one declaration lookup per edge. `nearestCallAncestor` costs one poset read per label on the fork chain, and `callAncestors` costs that walk again for each call it passes.

## Edge Cases

- A fork recording a label its parent holds with an equal value stores nothing and keeps no repeated declaration.
- A label recorded with another value in a parent fails in the fork as in the parent.
- A label with no `forkKey` parent is its own nearest call ancestor.
