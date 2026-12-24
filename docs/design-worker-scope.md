# Worker scope

## Design Overview

- **Classes**: None. `WorkerScope.kt` in module `framework` (package `edu.jhu.cobra.framework`) declares the top-level inline extension `IWorker<T, R>.workIn`.
- **Relationships**: Callers execute one [Worker](glossary/glossary-dispatch.md#worker) on a [Task](glossary/glossary-dispatch.md#task) inside a caller-supplied scope that receives a commit predicate and a zero-argument body. [Worker scope execution](spec-worker-scope.md) specifies the call order and invariants.
- **Abstract**: None.
- **Exceptions**: None defined. Any exception thrown by the Worker or by `scope` propagates unchanged.
- **Dependency roles**: Scoped Worker execution: `IWorker.workIn`. The caller supplies both `scope` and `commitIf`; the library introduces no scope type or result wrapper.
- **Visibility**: Public (`explicitApi()`), package `edu.jhu.cobra.framework`, module `framework`.
- **Named values**: None introduced.

## Function Specifications

### `IWorker<T, R>.workIn(task, scope, commitIf): R`

Code: `WorkerScope.kt`

**Signature:** `inline fun <T : ITask, R> IWorker<T, R>.workIn(task: T, scope: (commitIf: (R) -> Boolean, body: () -> R) -> R, noinline commitIf: (R) -> Boolean): R`

**Responsibility:** Runs `work(task)` inside `scope`, forwarding `commitIf` unchanged, and returns the result of `scope`.

**Behavior:**
- Calls `scope` once with `commitIf` unchanged and a body `() -> R` that invokes `work(task)` once.
- Never calls `commitIf` directly; only `scope` invokes `commitIf`.
- Does not invoke `work(task)` if `scope` never invokes its `body`.
- Adds no catch or finally block around `scope` or `work(task)`; exceptions propagate unchanged.

## Exception / Error Types

No custom exceptions. The caller’s `scope` decides how often to invoke the body and whether to catch Worker failures. `workIn` propagates exceptions escaping `scope`.

## Cost

`workIn` is `inline` with `scope` inlined at the call site and `commitIf` marked `noinline` so it passes unchanged to `scope`. Per call, it introduces no scope wrapper object, no collection, and no second Worker invocation; passing the body `work(task)` to `scope` as a function value allocates at most one body object capturing the Worker and `task`, and a stateless `commitIf` lambda requires no per-call allocation.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.ITask
import edu.jhu.cobra.framework.IWorker
import edu.jhu.cobra.framework.workIn

data class ScopeTask(override val uid: ITask.ID) : ITask

val worker = IWorker<ScopeTask, Int> { 42 }
val task = ScopeTask(ITask.ID("scope", emptySet()))
var committed = false

val result = worker.workIn(
    task = task,
    scope = { commitIf, body ->
        val value = body()
        committed = commitIf(value)
        value
    },
    commitIf = { it > 0 },
)
check(result == 42 && committed)
```
