package edu.jhu.cobra.framework

// Design: docs/design-worker-scope.md#iworkert-rworkintask-scope-commitif-r

/**
 * Runs this [Worker][IWorker] on [task] inside [scope], passing [commitIf] and the worker body `work(task)` to
 * [scope], and returns the result of [scope].
 *
 * Calls [scope] once, calls `work(task)` only from the body passed to [scope], once per call of that body, and
 * never calls [commitIf] directly. Any exception thrown by [scope] or `work(task)` propagates unchanged.
 *
 * @param T The [Task][ITask] type.
 * @param R The result type.
 * @param task The Task passed to `work`.
 * @param scope Executes the worker body under [commitIf] and returns a result.
 * @param commitIf Predicate forwarded unchanged to [scope].
 * @return The result returned by [scope].
 */
public inline fun <T : ITask, R> IWorker<T, R>.workIn(
    task: T,
    scope: (commitIf: (R) -> Boolean, body: () -> R) -> R,
    noinline commitIf: (R) -> Boolean,
): R = scope(commitIf) { work(task) }
