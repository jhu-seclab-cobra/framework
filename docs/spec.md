# Task scheduling

## Problem

A [Task worklist](glossary/glossary-dispatch.md#task-worklist) accepts [Tasks](glossary/glossary-dispatch.md#task) and steps from its caller. Each callback can queue more work. Run that work in the order queued, ahead of older pending work, so a child completes before a later step resumes its parent.

## Steps

1. Reject a drain if this Task worklist is already draining. Otherwise mark it active.
2. Push the initial batch onto an empty stack in reverse order and clear the batch.
3. While the stack has items, pop one. For a Task, call the supplied function with that Task. For a step, run the step directly.
4. After each callback, push the batch it queued onto the stack in reverse order, clear the batch and repeat from step 3.
5. On completion or failure, discard both the stack and the batch and mark the Task worklist idle. Propagate any failure.

## Invariants

- The first item of each batch becomes the top of the stack.
- Until the batch and its descendants finish, older items remain below them.
- Only the drain that marked the Task worklist active may clear it. An empty drain runs no callback.

## Termination

If each callback returns and the caller generates finitely many items, each iteration consumes one of those items. A callback that throws ends the drain immediately.

## Complexity

For n queued items the scheduler takes O(n) time excluding callbacks. Each item enters the stack at most once and leaves it at most once. Storage grows with the peak number of pending items, and the scheduler uses constant call depth.
