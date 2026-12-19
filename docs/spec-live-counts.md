# Live count update and ready owner

## Problem

[Live counts](design-live-counts.md) tell an owner when no unit of work is live in its scope. A change of a count must reach the scope and every enclosing label, must never hide a negative count, and must let the caller complete the innermost ready owner first.

## Steps

Update `scope` by `delta`:

1. Count the call in `updates`.
2. Take the entry of `scope` from `counts`, creating a zero entry when there is none.
3. Let `next` be its count plus `delta`. If `next` is negative, throw `IllegalStateException`.
4. Store `next`. If the entry has an owner, add the owner to `affected`.
5. If `next` is 0 and the entry has no owner, remove the entry.

Update along labels from `label`:

1. Set `at` to `label`.
2. Update `scopeOf(at)` by `delta`.
3. Set `at` to `parent(at)` and repeat from step 2 until `at` is null.

Select the innermost ready owner:

1. Keep the owners of `affected` that `isReady` accepts, in their order, calling `isReady` once for each.
2. Replace `affected` by the kept owners.
3. Return the kept owner with the highest `priority`; of equal priorities return the first. Return null when none is kept.

## Invariants

- A count never becomes negative.
- An unowned scope with count 0 has no entry.
- An owner stays in `affected` until a selection finds it not ready, so it is considered again after it becomes ready.
- `updates` grows by one for each scope an update reaches.

## Termination

An update along labels ends when `parent` returns null, so a caller's `parent` has no cycle. Selection visits each affected owner once.

## Complexity

An update is O(1). An update along labels is O(h) for a chain of h labels. A selection is O(a) for a affected owners.

## Edge Cases

- A failed update still counts in `updates` and leaves a zero entry it created.
- A caller removes an owned entry from `counts` only at count 0; removing a nonzero entry loses its count.
- A selection with no affected owner returns null.
