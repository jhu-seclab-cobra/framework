# Result worklist

## Design Overview

The public class `edu.jhu.cobra.framework.ResultWorklist<T : ITask, V>` in module `framework` pairs a [Task worklist](design-worklist.md) with a stack of operand results. A caller evaluates a root [Task](glossary/glossary-dispatch.md#task) to a single result of type `V` (which may be nullable) and reduces operand Tasks to one result without recursive calls. [Result worklist evaluation and reduction](spec-result-worklist.md) defines the execution order and stack invariants.

## Class / Type Specifications

### `ResultWorklist<T : ITask, V>`

Code: `ResultWorklist.kt`

`ResultWorklist(runTask: ResultWorklist<T, V>.(T) -> Unit)` creates an empty result worklist. The callback receives each pushed Task with the result worklist as its receiver. The caller serializes access to each instance.

The instance composes a `TaskWorklist<T>`, holds a mutable stack of `V` results and tracks whether an evaluation is active.

| Method | Input and behavior | Output |
|---|---|---|
| `push(task: T)` | Queue a Task of type `T` for `runTask`. | `Unit` |
| `resume(task: T, step: () -> Unit)` | Queue a step of `task` to run after items queued ahead of it in the same callback. | `Unit` |
| `pushResult(value: V)` | Push one result onto the result stack. | `Unit` |
| `popResult()` | Remove and return the most recent result from the result stack. | `V` |
| `evaluate(root: T, describe: (left: Int) -> String)` | Push `root`, drain the worklist, verify that exactly one result remains and return it. Clear the result stack on every exit. | `V` |
| `reduce(task: T, operands: List<T?>, missing: V, combine: (List<V>) -> V)` | Queue each entry of `operands` in list order (pushing a present Task, or scheduling a step of `task` that pushes `missing` for null), then schedule a step of `task` that pops `operands.size` results, passes them to `combine` in operand order and pushes the combined result. | `Unit` |

## Exception / Error Types

- `popResult()` on an empty stack throws `NoSuchElementException`.
- `evaluate(...)` throws `IllegalStateException` if an evaluation is already active on the same instance, without disturbing the active evaluation.
- `evaluate(...)` throws `IllegalStateException` with `describe(count)` when draining leaves any count of results other than one.
- If a Task or step throws, `evaluate(...)` discards pending work, clears the result stack, marks the instance idle so it can be reused and propagates the original failure.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.ITask
import edu.jhu.cobra.framework.ResultWorklist

data class ExprTask(val label: String, val children: List<ExprTask?> = emptyList()) : ITask {
    override val uid = ITask.ID(label, emptySet())
}

val worklist = ResultWorklist<ExprTask, Int?> { task ->
    when (task.label) {
        "sub" -> reduce(task, task.children, missing = null) { (left, right) ->
            if (left == null || right == null) null else left - right
        }
        else -> pushResult(task.label.toInt())
    }
}
val root = ExprTask("sub", listOf(ExprTask("10"), ExprTask("3")))
val value = worklist.evaluate(root) { left -> "evaluation left $left results" }
check(value == 7)
```
