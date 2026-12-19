# Scoped result execution

## Problem

Input: a sequence of `deliver` and `at` calls on one thread. Output: for each `at`, the result visible at that moment or null. The execution is correct when a result is visible exactly while the step it was delivered for runs, a nested step hides the outer pair and the outer pair is visible again when the nested step ends, and a step that throws leaves the holder as before its `deliver`.

## Steps

`deliver(key, result, step)`:

1. Save the visible pair, or the fact that none is visible.
2. Make `(key, result)` the visible pair.
3. Call `step`.
4. On a return or a throw, restore the saved pair. A thrown exception then continues unchanged.

`at(asked, matches)`:

1. If no pair is visible, return null.
2. If `matches(visibleKey, asked)` holds, return the visible result; else return null.

## Invariants

- The visible pair outside every `deliver` is none.
- After a `deliver` returns or throws, the visible pair equals the one before it.
- Inside a step, the visible pair is the innermost delivered one; an outer pair is not consulted.
- `matches` is called at most once per `at`, and never when no pair is visible.

## Termination

`deliver` calls `step` once and has no loop; `at` calls `matches` at most once. Both end when those calls end.

## Complexity

O(1) time per call beyond `step` and `matches`; one saved pair per active `deliver` on the call stack. The holder allocates nothing per call.
