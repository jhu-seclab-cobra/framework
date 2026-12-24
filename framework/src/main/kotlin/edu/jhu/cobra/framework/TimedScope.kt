package edu.jhu.cobra.framework

import kotlin.time.Duration
import kotlin.time.TimeSource

// Design: docs/design-timed-scope.md#timedscopestart-complete-body-t

/**
 * Runs [body] between a start step and a completion step and returns its result. [start] runs first, after the time
 * mark is taken. [complete] runs on every exit of [body], with the exception [body] threw (null on a return) and the
 * time since the mark; a thrown exception then continues unchanged. If [start] throws, [body] and [complete] do not
 * run.
 *
 * @param T The result type of [body].
 * @param start The step that opens the scope.
 * @param complete The step that closes the scope; it is given the thrown exception, or null, and the elapsed time.
 * @param body The work of the scope.
 */
@Suppress("TooGenericExceptionCaught") // the thrown exception goes to [complete] and is rethrown unchanged
public inline fun <T> timedScope(
    start: () -> Unit,
    complete: (thrown: Throwable?, elapsed: Duration) -> Unit,
    body: () -> T,
): T {
    val mark = TimeSource.Monotonic.markNow()
    start()
    var thrown: Throwable? = null
    try {
        return body()
    } catch (failure: Throwable) {
        thrown = failure
        throw failure
    } finally {
        complete(thrown, mark.elapsedNow())
    }
}
