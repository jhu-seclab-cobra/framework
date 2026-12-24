package edu.jhu.cobra.framework

// Design: docs/design-worker-steps.md#readoneposition-read-finish-r

/**
 * Reads one input at [position] with [read] and returns [finish] of the result.
 *
 * If [read] throws, [finish] does not run.
 *
 * @param P The position type.
 * @param N The read result type.
 * @param R The final result type.
 * @param position The input position to read.
 * @param read Reads the value at [position].
 * @param finish Consumes the read result.
 * @return The value returned by [finish].
 */
public inline fun <P, N, R> readOne(
    position: P,
    read: (P) -> N,
    finish: (N) -> R,
): R = finish(read(position))

/**
 * Reads [first] and then [second] in order with [read], and returns [finish] of both results.
 *
 * Both reads run even when the first result is null; an exception from the first read skips the second read and
 * [finish].
 *
 * @param P The position type.
 * @param N The read result type.
 * @param R The final result type.
 * @param first The first input position to read.
 * @param second The second input position to read.
 * @param read Reads the value at a position.
 * @param finish Consumes the first and second read results in order.
 * @return The value returned by [finish].
 */
public inline fun <P, N, R> readTwo(
    first: P,
    second: P,
    read: (P) -> N,
    finish: (N, N) -> R,
): R {
    val firstResult = read(first)
    val secondResult = read(second)
    return finish(firstResult, secondResult)
}

/**
 * Consumes [positions] once in order, reads each position with [read], collects the results in a new list in the same
 * order, and returns [finish] of that list.
 *
 * An empty [positions] sequence passes an empty list to [finish] without calling [read].
 *
 * @param P The position type.
 * @param N The read result type.
 * @param R The final result type.
 * @param positions The ordered sequence of input positions.
 * @param read Reads the value at a position.
 * @param finish Consumes the ordered list of read results.
 * @return The value returned by [finish].
 */
public inline fun <P, N, R> readAll(
    positions: Sequence<P>,
    read: (P) -> N,
    finish: (List<N>) -> R,
): R {
    val iterator = positions.iterator()
    if (!iterator.hasNext()) return finish(emptyList())
    val results = ArrayList<N>()
    while (iterator.hasNext()) {
        results.add(read(iterator.next()))
    }
    return finish(results)
}

/**
 * Returns a [Worker][IWorker] that runs this Worker on a [Task][ITask], tests the result with [test], and returns
 * `after(result)` when [test] returns true or the original result otherwise.
 *
 * [test] runs once per Task after this Worker returns; [after] runs at most once. An exception from this Worker skips
 * both [test] and [after].
 *
 * @param T The Task type.
 * @param R The result type.
 * @param test Tests whether the result should pass to [after].
 * @param after Transforms a result accepted by [test].
 * @return A Worker wrapping this Worker with the conditional continuation.
 */
public fun <T : ITask, R> IWorker<T, R>.continueIf(
    test: (R) -> Boolean,
    after: (R) -> R,
): IWorker<T, R> =
    IWorker { task ->
        val result = work(task)
        if (test(result)) after(result) else result
    }
