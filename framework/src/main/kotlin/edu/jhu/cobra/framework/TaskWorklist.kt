package edu.jhu.cobra.framework

// Design: docs/design-worklist.md#taskworklistt--itask

/**
 * Runs Tasks and steps synchronously without growing the call stack with the number of descendants.
 * Each callback's items run in the order queued, ahead of older pending items. A child and its
 * descendants therefore finish before a step queued after that child. The caller serializes access.
 *
 * @param T The type of Task to schedule.
 * @param runTask Runs one pushed Task with this worklist as receiver.
 */
public class TaskWorklist<T : ITask>(
    private val runTask: TaskWorklist<T>.(T) -> Unit,
) {
    private val items = ArrayDeque<Item<T>>()
    private val queued = mutableListOf<Item<T>>()
    private var isDraining = false

    /** Queues [task] for [runTask]. */
    public fun push(task: T): Unit {
        queued += Item(task, step = null)
    }

    /** Queues [step] to continue [task] without invoking [runTask] again. */
    public fun resume(
        task: T,
        step: () -> Unit,
    ): Unit {
        queued += Item(task, step)
    }

    /**
     * Runs all queued Tasks and steps, including those they queue. If a callback fails,
     * discards pending work and propagates the failure. The worklist can then be reused.
     *
     * @throws IllegalStateException if a drain of this worklist is already running.
     */
    public fun drain(): Unit {
        check(!isDraining) { "TaskWorklist drain called while a drain runs" }
        isDraining = true
        try {
            stackQueued()
            while (items.isNotEmpty()) {
                val item = items.removeLast()
                val step = item.step
                if (step != null) step() else runTask(item.task)
                stackQueued()
            }
        } finally {
            items.clear()
            queued.clear()
            isDraining = false
        }
    }

    // Reverse each batch so the first item queued is the next one popped.
    private fun stackQueued() {
        for (index in queued.indices.reversed()) items.addLast(queued[index])
        queued.clear()
    }

    private class Item<T>(
        val task: T,
        val step: (() -> Unit)?,
    )
}
