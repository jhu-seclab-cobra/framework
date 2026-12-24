package edu.jhu.cobra.framework

import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.cancellation.CancellationException

// Design: docs/design-failure-recorder.md#failurerecorderf--any

/**
 * Keeps the failures of the units of one run. With [shouldFailFast], and for a cancellation or an interruption in
 * either setting, [record] rethrows the unit's exception; otherwise it keeps the failure and reports it to [recorded]
 * at once. Concurrent callers may record at the same time. The class is open only so that a caller can name its
 * failure type and add constants; its members are final.
 *
 * @param F The failure type, built by the caller of [record].
 * @param shouldFailFast Whether every recorded exception is rethrown.
 * @param recorded Called once for each kept failure, after it is kept, in the thread that recorded it.
 * @param trackPropagation Whether [didPropagate] remembers the exceptions [record] rethrows.
 */
public open class FailureRecorder<F : Any>(
    private val shouldFailFast: Boolean,
    private val recorded: (F) -> Unit = {},
    trackPropagation: Boolean = false,
) {
    private val failures = ConcurrentLinkedQueue<F>()
    private val propagated = if (trackPropagation) ConcurrentLinkedQueue<Exception>() else null

    /**
     * False when propagation tracking is disabled. Otherwise true for an exception [record] rethrew and for a
     * same-class copy whose direct cause is that exception.
     */
    public fun didPropagate(error: Exception): Boolean =
        propagated?.any { original ->
            original === error || (original === error.cause && original.javaClass == error.javaClass)
        } == true

    /** The failures kept so far, in the order they were kept. */
    public val all: List<F> get() = failures.toList()

    /**
     * Keeps the failure that [failure] builds for [error], or rethrows [error] unchanged. When [failure] throws,
     * [error] is rethrown with that exception attached as suppressed, so the unit's exception stays the one
     * reported. [failure] runs only for a failure that is kept.
     *
     * @throws Exception [error] itself when this recorder fails fast, [error] is a cancellation or an interruption,
     *   or [failure] throws. A [recorded] exception escapes after the failure is kept.
     */
    @Suppress("TooGenericExceptionCaught") // the lookup's exception is kept on [error], never dropped
    public fun record(
        error: Exception,
        failure: () -> F,
    ) {
        if (shouldFailFast || error is CancellationException || error is InterruptedException) propagate(error)
        val kept =
            try {
                failure()
            } catch (lookup: Exception) {
                error.addSuppressed(lookup)
                propagate(error)
            }
        failures += kept
        recorded(kept)
    }

    private fun propagate(error: Exception): Nothing {
        propagated?.add(error)
        throw error
    }
}
