# Worker scope execution

## Problem

Input: a [Worker](glossary/glossary-dispatch.md#worker), a [Task](glossary/glossary-dispatch.md#task), a `scope` taking a commit predicate and a zero-argument body, and a commit predicate `commitIf`. Output: the result returned by `scope`. `workIn` calls `scope` once with the original `commitIf` and never invokes the predicate itself. Each invocation of the body calls `work(task)` once. Only exceptions escaping `scope` reach the caller.

## Steps

1. Call `scope(commitIf, body)` where `body` evaluates `work(task)`.
2. Inside `body`, when `scope` invokes it, call `work(task)` once and return its result to `scope`.
3. Return the result of `scope` directly to the caller.

## Invariants

- `scope` is invoked once per call to `workIn`.
- `commitIf` is forwarded to `scope` by identity and is never called directly by `workIn`.
- `work(task)` runs only when `scope` invokes `body`, and once per invocation of `body`.
- No catch or finally wrapper alters the exception or return path of `scope` or `work(task)`.

## Termination

`workIn` performs a single direct call to `scope` with no loop and terminates when `scope` returns or throws.

## Complexity

`workIn` takes O(1) time and O(1) space beyond `scope`, `commitIf`, and `work(task)`. Because `workIn` is `inline` with `scope` inlined at the call site, it allocates no wrapper for `scope` and at most one body function object capturing the Worker and `task`.
