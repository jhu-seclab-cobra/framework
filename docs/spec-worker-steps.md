# Worker step execution

## Problem

Input: either one position, two ordered positions, or a sequence of positions with a `read` step and a `finish` step, or a [Worker](glossary/glossary-dispatch.md#worker) with a `test` predicate and an `after` continuation. Output: the result of `finish` over the ordered reads, or a Worker returning `after(result)` when `test(result)` holds and `result` otherwise. Execution is correct when reads happen in the supplied order, `finish` runs only after all reads complete, and `test` and `after` run at most once after the Worker completes.

## Steps

1. `readOne(position, read, finish)`:
   1. Call `read(position)` to obtain `value`.
   2. Return `finish(value)`.
2. `readTwo(first, second, read, finish)`:
   1. Call `read(first)` to obtain `firstResult`.
   2. Call `read(second)` to obtain `secondResult`.
   3. Return `finish(firstResult, secondResult)`.
3. `readAll(positions, read, finish)`:
   1. Obtain one iterator from `positions`.
   2. If the iterator has no element, return `finish(emptyList())`.
   3. Allocate an empty list `results`; while the iterator has a next element `p`, append `read(p)` to `results`.
   4. Return `finish(results)`.
4. `worker.continueIf(test, after).work(task)`:
   1. Call `worker.work(task)` to obtain `result`.
   2. Call `test(result)` once.
   3. If true, return `after(result)`; otherwise return `result`.

## Invariants

- In `readTwo`, `read(first)` completes before `read(second)` starts, even when `firstResult` is null.
- In `readAll`, `positions` is iterated at most once, in iterator order, and `results` preserves that order.
- `finish` never runs if any `read` call throws.
- In `continueIf`, `test` runs once per [Task](glossary/glossary-dispatch.md#task) after `worker.work` returns, `after` runs only when `test` returns true, and an exception from `worker.work` skips both `test` and `after`.

## Termination

`readOne`, `readTwo`, and `continueIf` execute a fixed straight-line sequence of calls and terminate when their callbacks return. `readAll` terminates when `positions` yields finitely many elements and each `read` and `finish` call returns.

## Complexity

`readOne` and `readTwo` take O(1) time and O(1) space beyond their callbacks. `readAll` over `n` positions takes O(n) time and O(n) space for the collected list (O(1) space when empty). `continueIf` takes O(1) time and space per Task beyond `worker`, `test`, and `after`.
