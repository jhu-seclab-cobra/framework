package edu.jhu.cobra.framework

// Design: docs/design-rollback.md#nestedrollback

/**
 * Collects undo actions in nested rounds. A round that closes without keeping runs the actions recorded
 * since it opened, newest first. A round that closes with keeping leaves its actions to the enclosing
 * round, so the enclosing round can still undo them after the inner round has ended. The actions of the
 * outermost round are discarded when it closes. The caller serializes access.
 */
public class NestedRollback {
    private val undoActions = ArrayList<() -> Unit>()
    private val starts = ArrayDeque<Int>()

    /** Opens a round nested in the innermost open round, if any. */
    public fun open() {
        starts.addLast(undoActions.size)
    }

    /** Queues [undo] in the innermost open round; with no open round the action is dropped. */
    public fun record(undo: () -> Unit) {
        if (starts.isNotEmpty()) undoActions += undo
    }

    /**
     * Closes the innermost open round. With [keep] false it first runs the round's actions, newest first,
     * and removes them; with [keep] true they stay for the enclosing round.
     *
     * @throws NoSuchElementException if no round is open.
     */
    public fun close(keep: Boolean) {
        val start = starts.removeLast()
        if (!keep) {
            for (index in undoActions.lastIndex downTo start) undoActions[index]()
            undoActions.subList(start, undoActions.size).clear()
        }
        if (starts.isEmpty()) undoActions.clear()
    }
}
