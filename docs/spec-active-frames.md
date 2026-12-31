# Active frame stack

## Problem

A caller runs a depth-first search whose evaluations may read each other while they are open, and must close the evaluations that depend on each other together. Input: calls of `add`, `remove`, `complete`, `read`, `group`, `root`, `hasLiveReaderBefore`, `dropReadersFrom` and `closeGroup` on frames the caller numbers with `nextIndex`. Output: the registered frames by index, the lowlink chain of a frame, and, for `closeGroup`, the choice among re-evaluating, parking and publishing. Correctness: a frame is found by its index while it is registered, the group of a root is exactly the registered frames at or above its index, a read lowers only the reader's lowlink, `closeGroup` decides every choice on one list of the group, and it re-evaluates the changed members of a group in passes that follow the order in which their first evaluations ended.

## Steps

State: `indices`, a sorted map from index to frame; `nextIndex`, an integer that starts at 0; `completed`, the number of frames completed so far, which starts at 0; per frame, `completion`, its position in the order in which the frames completed, which starts at the largest integer, and `chosen`, the completion position of the member that a close of its group re-evaluated last, which starts at −1.

1. `add(frame)`: set `indices[frame.index]` to `frame`. `remove(frame)`: remove the entry of `frame.index`, whichever frame it holds. `complete(frame)`, which the caller runs when an evaluation of `frame` ends: when `frame.completion` still has its start value, set it to `completed` and add 1 to `completed`.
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
   2. Let `changed` be the members that satisfy `hasChange`, in group order. When it is not empty, let `m` be the member of `changed` with the smallest `completion` greater than `root.chosen`; when there is none, the member of `changed` with the smallest `completion`, which starts a new pass over the group. Among equal positions the first in group order is taken. Set `root.chosen` to `m.completion` and return `reevaluate(m)`.
   3. Otherwise set `root.chosen` to −1, so that the next change starts with a new pass. When some member satisfies `isWaiting`, return `park(group)`.
   4. Otherwise return `publish(group)`.

A frame completes after every frame that its first evaluation opened and waited for or found completed, so the frames it reads there have smaller positions and a pass re-evaluates them before it. Two kinds of reads go to a frame with a greater position: a read of a frame that is still open, which closes a cycle, and a read that a later evaluation makes for the first time. Only a change along such a read marks a member that the pass has gone by.

## Invariants

- `indices` holds at most one frame per index, and a frame registered by `add` stays until `remove` or a replacement.
- The stack changes a lowlink only in `read`, which assigns the smaller of the two lowlinks to the reader.
- `read` changes the lowlink of `reader` only, and adds to the reader sets of `supplier` only.
- A completion position is set once, and no two completed frames of one stack share one.
- `closeGroup` changes `chosen` of `root` only, so the close of one group leaves the pass of another group where it was.
- Of the three callbacks of `closeGroup`, one runs. `hasChange` runs once on every member before the first `isWaiting` test, and the `isWaiting` tests stop at the first member that passes.

## Termination

Step 4 ends when the chain reaches a frame whose lowlink is its index, or fails at a missing key; a lowlink chain the caller builds from `read` alone moves to a smaller index at each step, since `read` takes a minimum. The other steps visit a finite collection once.

## Complexity

With `n` registered frames, `add`, `remove`, `isRegistered` and one lookup of step 4 cost `O(log n)`. Step 3 costs `O(log n + g)` for a group of `g` frames, and step 4 costs `O(s log n)` for a chain of `s` steps. `complete` and `read` cost `O(1)`. Step 6 costs `O(r log n)` for `r` readers. Step 7 costs `O(n + r)`; a caller runs it only when a group is abandoned. Step 8 costs one step 3 plus at most four visits of each member. The stack keeps two integers per frame for it.

Take a group with some changed members, whose caller closes it until no member has a change and marks a member in between only when a frame the member has read rises. One pass re-evaluates each member at most once. A second pass starts only after a rise along a read that goes to a greater position, so these closes take at most `1 + b` passes, `b` the number of such rises, and at most `(1 + b) × g` re-evaluations. A group whose reads all go to smaller positions takes one pass and at most `g` re-evaluations, whatever the number of rises.

## Edge Cases

- `group(root)` of an unregistered `root` returns the registered frames at or above its index; the list is empty when none is.
- `add` of a frame under a taken index replaces the earlier frame; the replaced frame is no longer registered, and its readers entries stay in other frames until `dropReadersFrom` removes them.
- `read` of a frame onto itself lowers nothing and records the frame as its own reader.
- A repeated read with the same supplier, reader and output leaves an existing reader membership unchanged. A different output can add a membership.
- A frame whose evaluation has not ended keeps the largest integer as its position, so it comes after the completed members of a pass. A caller that never runs `complete` gets the first changed member in group order at every close.
- An exception of a callback of `closeGroup` reaches the caller; the registry and the readers are unchanged by the close itself.
