# Result worklist evaluation and reduction

## Problem

A caller evaluates a root [Task](glossary/glossary-dispatch.md#task) whose callbacks produce operand results and combine them into parent results. Schedule operand Tasks on a [Task worklist](glossary/glossary-dispatch.md#task-worklist), match each reduction step to the results of its own operands in operand order, return the single root result and leave the result stack empty after every exit.

## Steps

### Evaluation

1. Reject `evaluate(root, describe)` with `IllegalStateException` if an evaluation is already active on this instance. Otherwise mark it active.
2. Push `root` onto the underlying Task worklist and drain it per [Task scheduling](spec.md).
3. After the drain returns, verify that the result stack holds exactly one entry; otherwise throw `IllegalStateException` with `describe(count)`.
4. Remove and return that single result.
5. On every exit (normal return, count failure or callback failure), clear the result stack and mark the instance idle. Propagate any failure.

### Operand reduction

1. Given `task`, `operands`, `missing` and `combine`, record `count = operands.size`.
2. For each entry in `operands` in list order: if the entry is non-null, call `push(entry)`; if the entry is null, call `resume(task) { pushResult(missing) }`.
3. Call `resume(task)` with a step that pops `count` results from the result stack (last operand first), reverses them into operand order (passing an empty list when `count == 0`) and pushes `combine(values)`.

## Invariants

- Each present operand must leave exactly one result. A missing operand contributes one placeholder. Under this condition the reduction pops its own operands in reverse order.
- An evaluation that starts clears the result stack on exit. Call `pushResult` only during evaluation to keep the idle stack empty.
- Only the active evaluation clears the stack and resets the active flag; a rejected nested `evaluate` leaves both pending work and stacked results undisturbed.

## Termination

Evaluation terminates when the underlying Task worklist drain terminates ([Task scheduling](spec.md#termination)). Each `reduce` queues `operands.size + 1` finite work items and its combining step performs `operands.size` pops and one push.

## Complexity

Evaluation adds O(1) work per Task dispatch and per result push or pop beyond the underlying Task worklist. A reduction queues one item per operand and one combining step. Missing operands queue a step capturing the placeholder. Combining n operands uses O(n) time and space beyond the callback. Call depth stays O(1) regardless of operand nesting depth.
