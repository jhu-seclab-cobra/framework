# Post-order task worklist

## Design Overview

- **Classes**: None. The operation is the top-level function `postorderWorklist`.
- **Relationships**: Builds a fresh [Task worklist](design-worklist.md) (`TaskWorklist<T>`) for a post-order walk starting at one root [Task](glossary/glossary-dispatch.md#task) and queues that root without draining. [Post-order task walk](spec-postorder.md) defines the visit order and guarantees.
- **Abstract**: None.
- **Exceptions**: None defined. Exceptions thrown by `children` or `visit` propagate out of `TaskWorklist.drain`, discard pending work and leave the worklist reusable; a nested `drain` on the same instance throws `IllegalStateException`.
- **Dependency roles**: Helper: `postorderWorklist`. Scheduler: `TaskWorklist<T>`. The caller supplies `root`, `children` and `visit` and calls `drain()` to start traversal.
- **Visibility**: Public and `inline` (`explicitApi()`), package `edu.jhu.cobra.framework`, module `framework`. Inlines `children` and `visit` into the `TaskWorklist` callback without allocating separate lambda wrappers at the call site.
- **Named values**: None introduced.

## Function Specifications

### `postorderWorklist(root, children, visit): TaskWorklist<T>`

Code: `PostorderWorklist.kt`

**Signature:** `inline fun <T : ITask> postorderWorklist(root: T, crossinline children: (T) -> Sequence<T>, crossinline visit: (T) -> Unit): TaskWorklist<T>`

**Responsibility:** Creates an undrained `TaskWorklist<T>` seeded with `root` whose callback queues each Task's `children` in sequence order before resuming the Task to run `visit`.

**Behavior:**
- Constructs a fresh `TaskWorklist<T>` with no shared state across calls.
- Pushes `root` onto the worklist and returns the worklist without calling `drain()`, `children` or `visit`.
- When the caller calls `drain()`, each popped Task invokes `children(task)` once, pushes every returned child in sequence order, and calls `resume(task)` with a step that invokes `visit(task)`.
- Every descendant of a Task runs `visit` before that Task, and earlier siblings (with their descendants) finish before later siblings.

**Input:** `root` -- the starting Task. `children` -- supplies direct child Tasks in visit order. `visit` -- runs on each Task after its descendants.

**Output:** An undrained `TaskWorklist<T>` holding `root`.

**Errors:** None of its own. Inherits `TaskWorklist.drain` error semantics directly.

## Exception / Error Types

No custom exceptions. See [Task worklist](design-worklist.md#exception--error-types).

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.ITask
import edu.jhu.cobra.framework.postorderWorklist

data class NodeTask(val name: String, val children: List<NodeTask> = emptyList()) : ITask {
    override val uid = ITask.ID(name, emptySet())
}

val visited = mutableListOf<String>()
val root = NodeTask("parent", listOf(NodeTask("left", listOf(NodeTask("leaf"))), NodeTask("right")))
val worklist = postorderWorklist(
    root = root,
    children = { task -> task.children.asSequence() },
    visit = { task -> visited += task.name },
)
worklist.drain()
check(visited == listOf("leaf", "left", "right", "parent"))
```
