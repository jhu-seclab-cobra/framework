# Task worklist

## Design Overview

The public class `edu.jhu.cobra.framework.TaskWorklist<T : ITask>` in module `framework` schedules [Tasks](glossary/glossary-dispatch.md#task) and steps. Its caller chooses the children of each Task and may use a [Dispatcher](design.md) to select a Worker.

## Class / Type Specifications

### `TaskWorklist<T : ITask>`

Code: `TaskWorklist.kt`

`TaskWorklist(runTask: TaskWorklist<T>.(T) -> Unit)` creates an empty [Task worklist](glossary/glossary-dispatch.md#task-worklist). The callback receives the current Task and uses the worklist as its receiver. The caller serializes access to each instance.

The instance holds a stack of pending items, the batch queued since the last callback began and a flag indicating an active drain. Before a drain, the batch holds the initial items. [Task scheduling](spec.md) defines their execution order.

| Method | Input and behavior | Output |
|---|---|---|
| `push(task: T)` | Queue any Task of type `T` for `runTask`. | `Unit` |
| `resume(task: T, step: () -> Unit)` | Queue the given step of `task` to run directly. Both methods can queue work before a drain or during a callback. | `Unit` |
| `drain()` | Run all pending Tasks and steps synchronously, including work queued by callbacks. An empty instance accepts a drain. | `Unit` |

## Exception / Error Types

A nested `drain()` on the same instance throws `IllegalStateException` without disturbing the active drain. If a Task or step throws out of its callback, the active drain clears all pending work, permits reuse and propagates the original failure.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.ITask
import edu.jhu.cobra.framework.TaskWorklist

data class Visit(val name: String, val children: List<Visit> = emptyList()) : ITask {
    override val uid = ITask.ID("visit", emptySet())
}

val completed = mutableListOf<String>()
val worklist = TaskWorklist<Visit> { task ->
    for (child in task.children) push(child)
    resume(task) { completed += task.name }
}
worklist.push(Visit("parent", listOf(Visit("left"), Visit("right"))))
worklist.drain()
check(completed == listOf("left", "right", "parent"))
```
