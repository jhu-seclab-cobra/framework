package edu.jhu.cobra.framework

// Design: docs/design.md#abcdispatchert--itask-r

/**
 * Default implementation of [IDispatcher] with ATTACH/REPLACE registration semantics.
 *
 * Workers attached to one task ID via [RegisterMode.ATTACH] (default) execute in registration order.
 *
 * @param T The type of task handled by this dispatcher's workers.
 * @param R The type of result produced by this dispatcher's workers.
 */
public open class AbcDispatcher<T : ITask, R> : IDispatcher<IWorker<T, R>> {
    private val workers = mutableMapOf<ITask.ID, IWorker<T, R>>()

    override fun dispatch(forTask: ITask.ID): IWorker<T, R>? = workers[forTask]

    override fun register(
        forTask: ITask.ID,
        toWorker: IWorker<T, R>,
        mode: RegisterMode,
    ) {
        if (mode == RegisterMode.REPLACE) {
            workers[forTask] = toWorker
            return
        }
        val existing = workers[forTask]
        workers[forTask] = if (existing == null) toWorker else chain(existing, toWorker)
    }

    private fun chain(
        existing: IWorker<T, R>,
        toWorker: IWorker<T, R>,
    ): IWorker<T, R> =
        IWorker { task ->
            existing.work(task)
            toWorker.work(task)
        }
}
