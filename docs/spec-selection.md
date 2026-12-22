# Partial selection

## Problem

Input: a sequence of `select(source, target, test)` calls, where `test` is absent or a function that returns true when the source can have an alternative target not yet selected. Output: for each source, its selected targets and whether it is partial. Correctness: a source is partial exactly when a call with a `test` gave it its first target, that `test` returned true, and no later call has selected a second target.

## Steps

State: `selected`, a map from source to an ordered set of targets, and `partial`, a set of sources.

1. Let `targets` be `selected[source]`, created empty when absent.
2. Add `target` to `targets`. If it was already there, or `test` is absent, stop.
3. If `targets` has one element and `test()` returns true, add `source` to `partial`.
4. If `targets` has more than one element, remove `source` from `partial`.

## Invariants

- `partial` holds only sources whose `selected` set has exactly one target.
- Selecting a second target to a source removes it from `partial`, and a source never becomes partial again.
- `test` runs at most once per source.

## Termination

Each call takes a constant number of steps besides `test`.

## Complexity

`select` takes O(1) expected time besides `test`. For t selected targets across all sources, `addTo` takes O(t) expected time. Undo actions retain O(a) space for the `a` targets newly added to `sink`.

## Reversible addition

`addTo` adds the targets of each source in selection order. The undo action of a source removes exactly the targets that `addTo` added to `sink[source]`, so targets that were already in `sink` stay, and removes `sink[source]` when it is then empty. Undo actions run in the reverse order of [nested rollback](spec-rollback.md).
