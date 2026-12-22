# Rounds execution

## Problem

A caller traverses a structure whose result may change what the next traversal must take as input, and repeats the traversal until the result stops changing. Input: a traversal, a growth test, a step before each round, a retirement step and nested rollbacks. Output: the result of the last traversal. Correctness: the changes an unstable round recorded in the rollbacks are undone and those of the stable round are kept; the writes of an unstable round stay in the outer buffer until `retire` drops what the caller does not need; the growth test sees the committed writes of its round; and a failed run leaves no write in the storage.

## Steps

1. Open the outer buffer, with `references` when given.
2. Repeat:
   1. Call `beforeRound`.
   2. Open the round buffer, then `open` each rollback of `records`.
   3. Call `traverse`, commit the round buffer, then set `stable` to the negation of `grow(result)`. A throw in any of these leaves `stable` false.
   4. Close each rollback with `keep = stable`; discard the round buffer when it is still open.
   5. When `stable`, leave the loop with `result`. Otherwise call `retire` with the round buffer.
3. Commit the outer buffer and return `result`.
4. On every exit, discard the outer buffer when it is still open.

## Invariants

- At most one round buffer is open at a time, nested in the outer buffer.
- The round buffer is committed or discarded before `retire` and before the next `beforeRound`.
- Once `beforeRound` returns and the buffer opens, each rollback opens in list order. Cleanup closes them in that order provided each close returns.
- The outer buffer is committed only after a stable round; every other exit discards it.

## Termination

Each round calls each caller step a bounded number of times. The loop ends in the first round whose `grow` returns false. The function adds no bound; a caller whose `grow` is true without end needs its own bound in `grow` or `beforeRound`.

## Complexity

One buffer open and one commit per round, plus one open and one close per rollback. The function copies no write and makes no call beyond the steps above.

## Edge Cases

- A first round whose `grow` is false makes no `retire` call.
- An exception of `beforeRound` in a later round leaves the earlier rounds committed in the outer buffer, and the outer discard drops them; the rollbacks of those rounds were closed already.
- A round whose `grow` throws has committed its buffer; the outer discard drops it.
