# Timed scope execution

## Problem

Input: a start step, a body and a completion step. Output: the result of the body, with the completion step called once for the body's exit, whatever the exit. The execution is correct when the completion step runs after the body ends, receives the exception the body threw or null, receives the time from before the start step to the end of the body, and a thrown exception reaches the caller unchanged.

## Steps

1. Take a monotonic time mark.
2. Call the start step. If it throws, stop: the exception propagates and no later step runs.
3. Call the body.
4. If the body returns a value `v`, call the completion step with null and the time since the mark, then return `v`.
5. If the body throws `t`, call the completion step with `t` and the time since the mark, then throw `t`.

## Invariants

- The completion step runs at most once, and exactly once when the start step returns.
- The completion step never runs before the body ends.
- `complete` receives the original exception from the body. The caller receives that exception if `complete` returns normally. A failure in `complete` replaces the body’s outcome.
- The elapsed time is read after the body ends and before the completion step starts, from one monotonic mark, so it never decreases.

## Termination

The scope calls each of its three steps at most once and has no loop. The scope ends if start throws or when completion returns or throws after the body exits.

## Complexity

One time mark and one elapsed read per scope, O(1) time and space beyond the three steps. The operation is `inline`: it allocates no lambda object and makes no call of its own.
