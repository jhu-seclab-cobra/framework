package edu.jhu.cobra.framework

// Design: docs/design-nested-evaluation.md#evaluatenestednestinglimit-evaluation-t

/**
 * Runs [evaluation] with at most [nestingLimit] evaluations nested on one call stack and returns its result. The
 * evaluations of every caller on a call stack count together. At the limit [evaluation] runs on the call stack of a
 * new daemon thread, as its first evaluation, while this thread waits, so the operations, their order and the result
 * are those of a call stack with no limit. An interruption of either thread reaches the other, and a failure of
 * [evaluation], a `StackOverflowError` or an `OutOfMemoryError` included, is thrown here as it was thrown.
 *
 * @param T The result type of [evaluation].
 * @param nestingLimit The most evaluations that run nested on one call stack; at least 1.
 * @param evaluation The work; it runs once.
 */
public fun <T> evaluateNested(
    nestingLimit: Int,
    evaluation: () -> T,
): T {
    require(nestingLimit >= 1) { "nestingLimit must be at least 1, got $nestingLimit" }
    val stack = callStack.get()
    if (stack.evaluations >= nestingLimit) return onNewStack(stack.handOff) { evaluateNested(nestingLimit, evaluation) }
    stack.evaluations++
    try {
        return evaluation()
    } finally {
        stack.evaluations--
    }
}

/**
 * Runs [action] and returns its result; each evaluation inside it that [evaluateNested] moves to a new call stack is
 * prepared by [handOff], on this call stack and on every new one. The innermost call applies, and the enclosing one
 * applies again when [action] ends.
 */
public fun <T> withStackHandOff(
    handOff: StackHandOff,
    action: () -> T,
): T {
    val stack = callStack.get()
    val enclosing = stack.handOff
    stack.handOff = handOff
    try {
        return action()
    } finally {
        stack.handOff = enclosing
    }
}

// Runs [evaluation], prepared by [handOff], on a new daemon thread while this thread waits for it, so the two never
// run at once.
@Suppress("TooGenericExceptionCaught") // every failure of the new stack is thrown again in this thread
private fun <T> onNewStack(
    handOff: StackHandOff?,
    evaluation: () -> T,
): T {
    var result: Result<T>? = null
    val action = { result = Result.success(evaluation()) }
    val prepared = handOff?.prepare(action) ?: action
    val waiting = Thread.currentThread()
    val interruptedHere = waiting.isInterrupted
    var interruptedThere = false
    val stack =
        Thread({
            if (interruptedHere) Thread.currentThread().interrupt()
            callStack.get().handOff = handOff
            try {
                prepared()
            } catch (thrown: Throwable) {
                result = Result.failure(thrown)
            }
            interruptedThere = Thread.currentThread().isInterrupted
        }, "nested evaluation stack")
    stack.isDaemon = true
    stack.start()
    val interrupted = joinForwardingInterruption(stack)
    if (interrupted || interruptedThere) waiting.interrupt()
    return checkNotNull(result) { "The hand-off did not run the evaluation" }.getOrThrow()
}

// Waits for [stack] to end, passing each interruption of this thread on to it; true when this thread was interrupted.
private fun joinForwardingInterruption(stack: Thread): Boolean {
    var interrupted = false
    var ended = false
    while (!ended) {
        try {
            stack.join()
            ended = true
        } catch (_: InterruptedException) {
            interrupted = true
            stack.interrupt()
        }
    }
    return interrupted
}

// The running evaluations and the current hand-off of one thread's call stack. They are fields without accessors, so
// the `finally` blocks above call nothing and a StackOverflowError cannot cut them.
private class CallStack {
    @JvmField var evaluations = 0

    @JvmField var handOff: StackHandOff? = null
}

private val callStack: ThreadLocal<CallStack> = ThreadLocal.withInitial(::CallStack)
