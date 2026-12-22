# Active frame stack

## Problem

A caller runs a depth-first search whose evaluations may read each other while they are open, and must close the evaluations that depend on each other together. Input: calls of `add`, `remove`, `read`, `group`, `root`, `hasLiveReaderBefore`, `dropReadersFrom` and `closeGroup` on frames the caller numbers with `nextIndex`. Output: the registered frames by index, the lowlink chain of a frame, and, for `closeGroup`, the choice among re-evaluating, parking and publishing. Correctness: a frame is found by its index while it is registered, the group of a root is exactly the registered frames at or above its index, a read lowers only the reader's lowlink, and `closeGroup` decides every choice on one list of the group.

## Steps

State: `indices`, a sorted map from index to frame; `nextIndex`, an integer that starts at 0.

1. `add(frame)`: set `indices[frame.index]` to `frame`. `remove(frame)`: remove the entry of `frame.index`, whichever frame it holds.
2. `isRegistered(frame)`: `indices[frame.index]` is `frame` by identity. `values()`: the values of `indices` in increasing key order.
3. `group(root)`: the values of `indices` with a key of at least `root.index`, in increasing key order, copied to a new list.
4. `root(frame)`: while `frame.lowlink != frame.index`, set `frame` to `indices[frame.lowlink]`; fail with `NoSuchElementException` when that key has no entry. Return `frame`.
5. `read(supplier, reader, output)`:
   1. Set `reader.lowlink` to the smaller of `reader.lowlink` and `supplier.lowlink`.
   2. With no `output`, add `reader` to `supplier.readers`. With `output`, add `reader` to the set that `supplier.outputReaders` holds under `output`, creating an empty insertion-ordered set when there is none.
6. `hasLiveReaderBefore(frame, index)`: true when some reader in `frame.readers`, or in a set of `frame.outputReaders`, has `reader.index < index` and `isRegistered(reader)`.
7. `dropReadersFrom(index)`: for each frame of `indices` in increasing key order, remove from `frame.readers` every reader with an index of at least `index`; for each set of `frame.outputReaders`, remove the same readers, and remove the entry when the set is empty afterwards.
8. `closeGroup(root, hasChange, isWaiting, reevaluate, park, publish)`:
   1. Let `group` be `group(root)`.
   2. When some member satisfies `hasChange`, return `reevaluate(m)` for the first such member `m` in group order.
   3. Otherwise, when some member satisfies `isWaiting`, return `park(group)`.
   4. Otherwise return `publish(group)`.

## Invariants

- `indices` holds at most one frame per index, and a frame registered by `add` stays until `remove` or a replacement.
- The stack changes a lowlink only in `read`, which assigns the smaller of the two lowlinks to the reader.
- `read` changes the lowlink of `reader` only, and adds to the reader sets of `supplier` only.
- Of the three callbacks of `closeGroup`, one runs. Each test of step 8 stops at its first member that passes, and every `hasChange` test of the group runs before the first `isWaiting` test.

## Termination

Step 4 ends when the chain reaches a frame whose lowlink is its index, or fails at a missing key; a lowlink chain the caller builds from `read` alone moves to a smaller index at each step, since `read` takes a minimum. The other steps visit a finite collection once.

## Complexity

With `n` registered frames, `add`, `remove`, `isRegistered` and one lookup of step 4 cost `O(log n)`. Step 3 costs `O(log n + g)` for a group of `g` frames, and step 4 costs `O(s log n)` for a chain of `s` steps. `read` costs `O(1)`. Step 6 costs `O(r log n)` for `r` readers. Step 7 costs `O(n + r)`; a caller runs it only when a group is abandoned. Step 8 costs one step 3 plus at most two passes over the group and runs once per close of a group.

## Edge Cases

- `group(root)` of an unregistered `root` returns the registered frames at or above its index; the list is empty when none is.
- `add` of a frame under a taken index replaces the earlier frame; the replaced frame is no longer registered, and its readers entries stay in other frames until `dropReadersFrom` removes them.
- `read` of a frame onto itself lowers nothing and records the frame as its own reader.
- A repeated read with the same supplier, reader and output leaves an existing reader membership unchanged. A different output can add a membership.
- An exception of a callback of `closeGroup` reaches the caller; the stack is unchanged by the close itself.
