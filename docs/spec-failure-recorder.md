# Failure recording

## Problem

A caller runs units of work and passes the exception of each failed unit to a recorder with a factory of the unit's failure. The recorder either rethrows the exception unchanged, so the run ends with the unit's own exception, or keeps the failure the factory builds and reports it, so the run continues. The result is correct when a rethrown exception is the object given, a kept failure is reported once, and [`all`](design-failure-recorder.md#class--type-specifications) lists the kept failures in the order the calls kept them.

## Steps

Input: an exception `error` and a factory `failure`.

1. If the recorder fails fast, or `error` is a cancellation or an interruption, go to step 5.
2. Call `failure()`. If it throws an exception `lookup`, attach `lookup` to `error` as suppressed and go to step 5.
3. Append the result to the queue of kept failures.
4. Call the reporting callback with the result and return. An exception of the callback leaves the recorder after the append.
5. If tracking is on, append `error` to the queue of rethrown exceptions. Throw `error`.

`didPropagate(error)` answers false when tracking is off. Otherwise it answers true when some rethrown exception `r` satisfies `r === error`, or `r === error.cause` and `r` and `error` have the same class.

## Invariants

- A rethrown exception is the object passed to `record`; its message, cause and class are unchanged.
- The factory runs at most once per call and only when step 2 is reached.
- A failure reaches the callback only after it is in the queue, so `all` holds every failure the callback has seen.
- Queue appends are atomic: concurrent calls neither lose nor duplicate a failure, and `all` lists the kept failures in append order.
- With tracking off the recorder holds no queue of rethrown exceptions.

## Termination

`record` calls the factory at most once and calls `recorded` only after appending the result. `didPropagate` scans the queue of rethrown exceptions once.

## Complexity

Let `p` be the number of rethrown exceptions and `k` the number of kept failures. `record` makes at most one O(1) queue append, plus any factory and callback work. Propagation with tracking disabled appends nothing. `all` copies the queue, O(k). `didPropagate` is O(p) with tracking on and O(1) with it off. Storage is O(k + p); the recorder frees nothing before it is dropped.
