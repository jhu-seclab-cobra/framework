package edu.jhu.cobra.framework

// Design: docs/design.md#idispatcherw--iworker-

/**
 * Registration mode for worker dispatch.
 */
public enum class RegisterMode {
    /** Replaces any existing worker for the same task ID. */
    REPLACE,

    /** Chains with existing worker — both execute in registration order. */
    ATTACH,
}

/**
 * Dispatcher for mapping tasks to workers and allocating them dynamically.
 *
 * Manages registration and lookup of workers ([IWorker]) by task identifier ([ITask.ID]).
 *
 * @param W The type of worker managed by this dispatcher; must extend [IWorker].
 */
public interface IDispatcher<W : IWorker<*, *>> {
    /**
     * Returns a worker capable of handling the specified task.
     *
     * @param forTask The [ITask.ID] of the task to dispatch.
     * @return The [W] registered for the task, or null if none is available.
     */
    public fun dispatch(forTask: ITask.ID): W?

    /**
     * Returns the worker registered for [forTask], or, when none is registered, for [fallback].
     *
     * @param forTask The [ITask.ID] of the task to dispatch.
     * @param fallback The fallback [ITask.ID] tried when [forTask] has no registered worker.
     * @return The [W] registered for [forTask], else for [fallback], or null if neither is registered.
     */
    public fun dispatch(
        forTask: ITask.ID,
        fallback: ITask.ID,
    ): W? = dispatch(forTask) ?: dispatch(fallback)

    /**
     * Registers a worker for a specific task identifier.
     * Default mode is [RegisterMode.ATTACH].
     *
     * @param forTask The [ITask.ID] to associate with the worker.
     * @param toWorker The [W] to register.
     * @param mode [RegisterMode.REPLACE] overwrites existing; [RegisterMode.ATTACH] chains with existing.
     */
    public fun register(
        forTask: ITask.ID,
        toWorker: W,
        mode: RegisterMode = RegisterMode.ATTACH,
    )
}
