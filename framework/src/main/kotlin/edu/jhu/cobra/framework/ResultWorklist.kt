package edu.jhu.cobra.framework

// Design: docs/design-result-worklist.md#resultworklistt--itask-v

/**
 * Pairs a [TaskWorklist] with a stack of operand results so a caller can evaluate a root Task to one
 * result and reduce operand Tasks without growing the call stack. The caller serializes access.
 *
 * @param T The type of Task to schedule.
 * @param V The type of each pushed result; may be nullable.
 * @param runTask Runs one pushed Task with this result worklist as receiver.
 */
public class ResultWorklist<T : ITask, V>(
    private val runTask: ResultWorklist<T, V>.(T) -> Unit,
) {
    private val worklist = TaskWorklist<T> { task -> runTask(task) }
    private val results = ArrayDeque<V>()
    private var isEvaluating = false

    /** Queues [task] for [runTask]. */
    public fun push(task: T) {
        worklist.push(task)
    }

    /** Queues [step] to continue [task] without invoking [runTask] again. */
    public fun resume(
        task: T,
        step: () -> Unit,
    ) {
        worklist.resume(task, step)
    }

    /** Pushes one operand [value] onto the result stack. */
    public fun pushResult(value: V) {
        results.addLast(value)
    }

    /**
     * Removes and returns the most recent result on the result stack.
     *
     * @throws NoSuchElementException if the result stack is empty.
     */
    public fun popResult(): V = results.removeLast()

    /**
     * Pushes [root], drains the worklist and returns the single remaining result. Clears the result
     * stack on every exit so the instance can be reused after any failure.
     *
     * @param root The root Task to evaluate.
     * @param describe Produces the failure message from the count of remaining results when that count is not one.
     * @throws IllegalStateException if an evaluation is already running on this instance, or if draining leaves a
     *   result count other than one.
     */
    public fun evaluate(
        root: T,
        describe: (left: Int) -> String,
    ): V {
        check(!isEvaluating) { "ResultWorklist evaluate called while an evaluation runs" }
        isEvaluating = true
        try {
            worklist.push(root)
            worklist.drain()
            check(results.size == 1) { describe(results.size) }
            return results.removeLast()
        } finally {
            results.clear()
            isEvaluating = false
        }
    }

    /**
     * Queues each entry of [operands] in list order, pushing a present Task or scheduling a step of
     * [task] that pushes [missing] for an absent entry, then schedules a step of [task] that pops one
     * result per operand, passes them to [combine] in operand order and pushes the combined result.
     */
    public fun reduce(
        task: T,
        operands: List<T?>,
        missing: V,
        combine: (List<V>) -> V,
    ) {
        val count = operands.size
        for (operand in operands) {
            if (operand == null) {
                resume(task) { pushResult(missing) }
            } else {
                push(operand)
            }
        }
        resume(task) {
            val values =
                if (count == 0) {
                    emptyList()
                } else {
                    MutableList(count) { popResult() }.apply { reverse() }
                }
            pushResult(combine(values))
        }
    }
}
