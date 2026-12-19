# Nested rollback algorithm

## Problem

A caller changes shared state in rounds that nest. Input: a sequence of `open`, `record` and `close` calls, where each `close` states whether to keep the round. Output: the undo actions that run, in order. Correctness: a round closed without keeping undoes every change recorded since it opened, including the changes of inner rounds that were kept, and runs the undo actions newest first. A kept inner round undoes nothing by itself.

## Steps

State: `actions`, a list of undo actions, and `starts`, a stack of positions in `actions`.

1. `open`: push the length of `actions` onto `starts`.
2. `record(undo)`: if `starts` is not empty, append `undo` to `actions`; otherwise drop it.
3. `close(keep)`:
   1. Pop `start` from `starts`; fail when `starts` is empty.
   2. If `keep` is false, run `actions[i]` for `i` from the last index down to `start`, then remove `actions[start..]`.
   3. If `starts` is empty, clear `actions`.

## Invariants

- The positions on `starts` do not decrease from bottom to top, and none exceeds the length of `actions`.
- `actions[starts.top ..]` holds exactly the undo actions of the innermost open round, with those of its kept inner rounds.
- `actions` is empty whenever `starts` is empty.

## Termination

Each call performs a finite loop over `actions` and removes what it runs. An undo action that calls `record` on the same instance while `close` runs is outside the contract.

## Complexity

`open`, `record` and a keeping `close` take O(1) amortized time. A non-keeping `close` takes O(k) time for the k actions it undoes, plus their own cost. Closing the outermost round takes O(m) time for the m actions it discards. Storage is O(a) for the a actions recorded in open rounds.
