package edu.jhu.cobra.framework

// Design: docs/design-nested-evaluation.md#stackhandoffprepareevaluation----unit

/**
 * Prepares an evaluation that [evaluateNested] moves to a new call stack, so that state bound to the waiting thread
 * reaches it.
 */
public fun interface StackHandOff {
    /**
     * The function that the new call stack runs in place of [evaluation]: it runs [evaluation] once, inside the state
     * it carries. This method runs on the waiting thread before the new call stack starts, and a failure of it
     * leaves [evaluateNested].
     */
    public fun prepare(evaluation: () -> Unit): () -> Unit
}
