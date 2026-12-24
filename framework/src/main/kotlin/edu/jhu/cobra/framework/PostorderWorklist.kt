package edu.jhu.cobra.framework

// Design: docs/design-postorder.md#postorderworklistroot-children-visit-taskworklistt

/**
 * Builds a fresh [TaskWorklist] for a post-order walk over [T] and queues [root] without draining.
 *
 * When drained, each Task schedules its [children] in sequence order and then queues one step that runs [visit] on it,
 * so every descendant finishes before its parent and earlier siblings finish before later ones. Each call creates an
 * independent worklist with no shared state; the caller drains it, which lets the caller wrap the drain or nest walks.
 *
 * @param T The type of Task to schedule.
 * @param root The initial Task queued on the returned worklist.
 * @param children Supplies the direct child Tasks of a Task in visit order.
 * @param visit Runs on a Task after all of its descendants have been visited.
 * @return An undrained [TaskWorklist] seeded with [root].
 */
public inline fun <T : ITask> postorderWorklist(
    root: T,
    crossinline children: (T) -> Sequence<T>,
    crossinline visit: (T) -> Unit,
): TaskWorklist<T> {
    val worklist =
        TaskWorklist<T> { task ->
            for (child in children(task)) push(child)
            resume(task) { visit(task) }
        }
    worklist.push(root)
    return worklist
}
