# Post-order task walk

## Problem

Input: a root [Task](glossary/glossary-dispatch.md#task) `root`, a child-mapping function `children: (T) -> Sequence<T>` and a visit function `visit: (T) -> Unit`. Output: an undrained [Task worklist](glossary/glossary-dispatch.md#task-worklist) holding `root` such that draining it visits every reachable Task in post-order. On a successful drain, `children` and `visit` each run once per queued occurrence, including each occurrence of a shared child. Each visit follows all descendants in sibling order. No callback runs before `drain` or for an unreached Task. Separate calls share no traversal state. Exceptions follow [Task scheduling](spec.md).

## Steps

1. Construct an empty `TaskWorklist<T>` whose Task callback iterates `children(task)` in sequence order, calls `push(child)` for each child, and then calls `resume(task) { visit(task) }`.
2. Call `push(root)` on that worklist.
3. Return the worklist without calling `drain()`.
4. When the caller drains the worklist, [Task scheduling](spec.md) runs each batch in queued order ahead of older pending items: each Task's `children(task)` and their descendants finish before the step running `visit(task)`.

## Invariants

- Before the caller calls `drain()`, neither `children` nor `visit` has run, and `root` is the sole pending item on the returned worklist.
- For any reached Task `t`, `children(t)` runs once when `t` is popped, before any child of `t` is pushed; `visit(t)` runs once after every child of `t` (and its descendants) has run `visit`.
- Two calls return independent `TaskWorklist<T>` instances with no shared mutable state, so a `visit` or concurrent thread may create and drain another instance.
- Any exception thrown by `children` or `visit` propagates out of `drain()`, clears pending work and leaves the worklist idle and reusable.

## Termination

For [Task scheduling](spec.md#termination) to finish, the expansion must contain finitely many child occurrences, each child sequence must be finite and all callbacks must terminate. A reachable cycle can generate new occurrences indefinitely.

## Complexity

One `TaskWorklist<T>` and one callback closure per call, plus one `resume` step per reached Task. Time is O(n) for n reached Tasks beyond the caller's `children` and `visit` calls, and call depth stays O(1) regardless of tree depth.
