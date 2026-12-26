# Nested evaluation order

## Problem

Input: a nesting limit and an evaluation, started while other evaluations may run on the current call stack. Output: the result of the evaluation. The execution is correct when the operations, their order and the outcome are those of a call stack with no limit, and no call stack holds more running evaluations than the limit.

## Steps

`evaluateNested(nestingLimit, evaluation)`:

1. Read the number of evaluations that run on the current call stack, whichever caller started them. A new call stack starts at zero.
2. When the number is below the nesting limit, add one, run `evaluation`, and subtract one on every exit.
3. Otherwise run `evaluation` on a new call stack:
   1. Let the current hand-off of the call stack, when there is one, prepare the evaluation on this thread.
   2. Start a daemon thread with the same current hand-off, interrupted when this thread is, that runs the prepared evaluation by step 2.
   3. Wait for that thread to end, and pass each interruption of this thread on to it.
   4. Set the interrupt flag of this thread when either thread was interrupted. Then return the result, or throw the failure as it was thrown.

`withStackHandOff(handOff, action)`: make `handOff` the current one of the call stack, run `action`, and make the enclosing one current again on every exit.

## Invariants

- A call stack never holds more running evaluations than the nesting limit of the call that adds one.
- One thread of a chain of waiting threads runs at a time, so the evaluations nest in the order of the calls that start them, and the results equal those of a stack with no limit.
- The number of a call stack is the number before the call again when the call ends, whatever the exit. The exit writes a field and calls nothing, so a `StackOverflowError` cannot cut it.

## Termination

A call ends when its evaluation ends, and a new call stack ends with the evaluation it runs. A recursion of finite depth `d` starts at most `d` call stacks.

## Complexity

Below the limit, one read of a value bound to the thread and two field writes. A recursion of depth `d` under the nesting limit `n` starts one thread per `n` levels, and holds the call stacks of all waiting threads: O(d) stack memory in total, at most `n` evaluations of it on one call stack.
