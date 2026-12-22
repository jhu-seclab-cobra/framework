# Keyed enqueue and take

## Problem

A [keyed worklist](design-keyed-worklist.md) holds units of work that wait to be processed in arrival order. A second arrival of a key already waiting must not add a unit, and a unit the caller withdrew from its queue must not be processed.

## Steps

Enqueue under `key` into `queue`:

1. If a unit is pending under `key`, call `onDuplicate` with it and return false.
2. Call `admit`. If it returns null, return false.
3. Make the unit pending under `key`, append `newSlot(unit)` to `queue` and return true.

Take from `queue`:

1. Remove the first slot of `queue`. If `queue` is empty, return null.
2. If the slot is retired (its `work` is null), repeat from step 1.
3. Retire the slot and remove the mapping for `keyOf(unit)`. If the removed value is not the same instance, fail with `IllegalStateException`. Otherwise return the unit.

## Invariants

- At most one unit is pending under a key.
- Units of one queue are taken in the order they were added.
- A retired slot is dropped when taking reaches it, once.
- A unit is taken at most once.

## Termination

Each pass of take removes one slot, so take stops after at most the number of slots of the queue.

## Complexity

Enqueue is O(1). Take is O(1) plus one step for each retired slot it drops; each slot is dropped once, so a run of n enqueues and takes costs O(n).

## Edge Cases

- A refused admission leaves `pending` and `queue` unchanged.
- A caller that retires the slot of a pending unit keeps the unit in `pending`, so a later arrival under the key still coalesces into it; `take` drops the slot and does not return the unit.
- Taking a unit that is not the pending unit of its key throws `IllegalStateException`.
