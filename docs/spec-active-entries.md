# Active entry lookup

## Problem

A caller traverses labels of a poset depth first and needs, while a traversal runs, the entry of the nearest enclosing traversal that has an equal key. Input: calls of `enter`, `get`, `any` and `ancestor`. Output: for `ancestor(caller, key)`, the entry that was entered under the first label, from the nearest call of `caller` outward, whose key equals `key`. Correctness: an entry is visible exactly while its traversal runs, a label never holds two entries, and the lookup returns the nearest match, never an entry of a label outside the lineage of `caller`.

## Steps

State: `active`, a map from label to the pair of its key and entry.

1. `enter(label, key, entry, traverse)`:
   1. Fail with `IllegalStateException` when `active` holds `label`.
   2. Store the pair under `label`.
   3. Run `traverse`. On a return or a throw, remove `label` from `active`, then return the result or rethrow.
2. `ancestor(caller, key)`: take `caller.callAncestors(forkKey, callerKey)` in order, keep the labels that `active` holds, and return the entry of the first whose key equals `key`; null when none does.
3. `get(label)` reads `active`. `any(predicate)` stops at the first match and returns false if there is none. `isEmpty()` tests `active`.

## Invariants

- `active` holds a label exactly while the `enter` of that label runs.
- Each label has at most one pair.
- `ancestor` reads `active` only; it adds and removes nothing.

## Termination

`callAncestors` ends at a label that is no call label, since each step moves to a caller. `enter` ends when `traverse` ends; the removal runs on every exit.

## Complexity

A successful `enter` performs one conditional insertion and one removal. `get` and `isEmpty` each take one map operation. `ancestor` costs one map read and at most one key comparison per call ancestor of `caller`, plus the poset reads of the walk (see [label record rules](spec-label-record.md)). `any` calls its predicate at most once per active entry and stops on the first match. The table copies nothing.

## Edge Cases

- An empty table gives null from `ancestor` and `get`.
- An exception thrown by `traverse` removes the entry and reaches the caller of `enter` unchanged.
- A failed second `enter` under one label leaves the first entry active and its removal to the first `enter`.
