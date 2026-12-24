# Worker steps

## Design Overview

- **Classes**: None. `WorkerSteps.kt` in module `framework` (package `edu.jhu.cobra.framework`) declares three top-level inline functions (`readOne`, `readTwo`, `readAll`) and one `IWorker` extension function (`continueIf`).
- **Relationships**: Callers read one, two, or a sequence of supplied positions in order before invoking a finish function via `readOne`, `readTwo`, or `readAll`, or wrap a [Worker](glossary/glossary-dispatch.md#worker) in a conditional continuation via `IWorker.continueIf`. [Worker step execution](spec-worker-steps.md) specifies the evaluation order and invariants.
- **Abstract**: None.
- **Exceptions**: None defined. Any exception thrown by `read`, `finish`, the wrapped Worker, `test`, or `after` propagates unchanged.
- **Dependency roles**: Ordered input steps: `readOne`, `readTwo`, `readAll`. Worker continuation: `IWorker.continueIf`. Each receives its position, predicate, and finish operations as parameters from the caller.
- **Visibility**: Public (`explicitApi()`), package `edu.jhu.cobra.framework`, module `framework`.
- **Named values**: None introduced.

## Function Specifications

### `readOne(position, read, finish): R`

Code: `WorkerSteps.kt`

**Signature:** `inline fun <P, N, R> readOne(position: P, read: (P) -> N, finish: (N) -> R): R`

**Responsibility:** Reads one input at `position` with `read` and returns `finish` of its result.

**Behavior:**
- Calls `read(position)` once, then passes its result to `finish` and returns `finish`'s result.
- If `read` throws, `finish` does not run.

### `readTwo(first, second, read, finish): R`

**Signature:** `inline fun <P, N, R> readTwo(first: P, second: P, read: (P) -> N, finish: (N, N) -> R): R`

**Responsibility:** Reads `first` then `second` in order with `read` and returns `finish` of both results.

**Behavior:**
- Calls `read(first)` once, then `read(second)` once, even when the first result is null.
- Calls `finish(firstResult, secondResult)` only after both reads return.
- If `read(first)` throws, `read(second)` and `finish` do not run; if `read(second)` throws, `finish` does not run.

### `readAll(positions, read, finish): R`

**Signature:** `inline fun <P, N, R> readAll(positions: Sequence<P>, read: (P) -> N, finish: (List<N>) -> R): R`

**Responsibility:** Consumes `positions` once in order, reads each position with `read`, collects the results into a new list in the same order, and returns `finish` of that list.

**Behavior:**
- Iterates `positions` once from start to end, calling `read` once per position in sequence order.
- An empty sequence passes `emptyList()` to `finish` without calling `read`.
- Calls `finish` once after the last read returns.

### `IWorker<T, R>.continueIf(test, after): IWorker<T, R>`

**Signature:** `fun <T : ITask, R> IWorker<T, R>.continueIf(test: (R) -> Boolean, after: (R) -> R): IWorker<T, R>`

**Responsibility:** Returns a Worker that invokes this Worker on a [Task](glossary/glossary-dispatch.md#task) and passes the result to `after` only when `test(result)` returns true.

**Behavior:**
- Runs `work(task)` to obtain `result`.
- Calls `test(result)` once; if true, returns `after(result)`, otherwise returns `result` unchanged without calling `after`.
- If `work(task)` throws, neither `test` nor `after` runs.

## Exception / Error Types

No custom exceptions. Callback exceptions propagate unchanged. Earlier callback side effects remain.

## Cost

`readOne`, `readTwo`, and `readAll` are `inline` and introduce no wrapper object or indirect call; `readAll` allocates one list only when `positions` is non-empty. `continueIf` allocates one `IWorker` wrapper per call and adds one `test` call and at most one `after` call per Task execution.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.ITask
import edu.jhu.cobra.framework.IWorker
import edu.jhu.cobra.framework.continueIf
import edu.jhu.cobra.framework.readAll
import edu.jhu.cobra.framework.readOne
import edu.jhu.cobra.framework.readTwo

data class StepTask(override val uid: ITask.ID) : ITask

val sumTwo = readTwo(1, 2, { it * 10 }) { a, b -> a + b }
check(sumTwo == 30)
check(readOne(4, { it + 1 }) { it * 2 } == 10)
check(readAll(sequenceOf(1, 2, 3), { it + 1 }) { it.sum() } == 9)

val base = IWorker<StepTask, Int> { 3 }.continueIf({ it > 0 }) { it * 2 }
check(base.work(StepTask(ITask.ID("step", emptySet()))) == 6)
```
