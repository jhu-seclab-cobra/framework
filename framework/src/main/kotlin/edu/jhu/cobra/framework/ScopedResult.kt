package edu.jhu.cobra.framework

// Design: docs/design-scoped-result.md#scopedresultk-r

/**
 * One result that is visible to a lookup only while one synchronous step runs. [deliver] makes a key and its result
 * visible while its step runs and restores the previously visible pair when the step returns or throws. [at] answers
 * a lookup from the visible pair. The holder is not thread safe: every call, and every step, runs on one thread.
 *
 * @param K The type of the key a result is delivered under.
 * @param R The type of the result.
 */
public class ScopedResult<K, R> {
    private var visibleKey: K? = null
    private var visibleResult: R? = null
    private var isVisible = false

    /**
     * The visible result when [matches] accepts the visible key for [asked]; null with nothing visible or no match.
     * [matches] is called once, only while a pair is visible.
     *
     * @param A The type of the key a lookup asks with.
     * @param asked The key the lookup asks with.
     * @param matches Tells whether the visible key (first) satisfies [asked].
     */
    public fun <A> at(
        asked: A,
        matches: (visible: K, asked: A) -> Boolean,
    ): R? {
        if (!isVisible) return null
        @Suppress("UNCHECKED_CAST")
        return if (matches(visibleKey as K, asked)) visibleResult else null
    }

    /**
     * Makes [result] visible under [key] while [step] runs on the calling thread, then restores the previously
     * visible pair, also when [step] throws. Nested calls restore in reverse order.
     */
    public fun deliver(
        key: K,
        result: R,
        step: () -> Unit,
    ) {
        val previousKey = visibleKey
        val previousResult = visibleResult
        val wasVisible = isVisible
        visibleKey = key
        visibleResult = result
        isVisible = true
        try {
            step()
        } finally {
            visibleKey = previousKey
            visibleResult = previousResult
            isVisible = wasVisible
        }
    }
}
