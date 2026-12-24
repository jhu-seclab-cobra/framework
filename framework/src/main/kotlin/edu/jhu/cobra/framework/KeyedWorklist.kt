package edu.jhu.cobra.framework

// Design: docs/design-keyed-worklist.md#keyedworklistk--any-w--any-s--workslotwkeyof-w---k-newslot-w---s

/**
 * Pending units of work under keys, in FIFO queues of [WorkSlot]s. At most one unit is pending under a key: a
 * second arrival under the key is coalesced into the first and adds no unit. A unit stays pending from its
 * enqueue until it is taken. The caller owns the queues, one per scope, and passes the one a call works on; the
 * caller serializes access.
 *
 * @param K The key under which units coalesce.
 * @param W The type of a unit of work.
 * @param S The slot type; it extends [WorkSlot] so that a caller can name it.
 * @param keyOf The key a unit is pending under, read when the unit is taken.
 * @param newSlot Builds the slot for a unit that is enqueued.
 */
public class KeyedWorklist<K : Any, W : Any, S : WorkSlot<W>>(
    private val keyOf: (W) -> K,
    @PublishedApi internal val newSlot: (W) -> S,
) {
    /** The pending unit of each key. A caller that moves a unit out of its queue by other means updates it here. */
    public val pending: MutableMap<K, W> = mutableMapOf()

    /**
     * Enqueues the unit that [admit] returns under [key] at the end of [queue]. When a unit is pending under [key],
     * [onDuplicate] receives it, [admit] does not run and nothing is added. When [admit] returns null nothing is
     * added.
     *
     * @return True if a unit was added; false for a duplicate and for a refusal.
     */
    public inline fun enqueue(
        key: K,
        queue: ArrayDeque<S>,
        onDuplicate: (W) -> Unit,
        admit: () -> W?,
    ): Boolean {
        pending[key]?.let {
            onDuplicate(it)
            return false
        }
        val work = admit() ?: return false
        pending[key] = work
        queue.addLast(newSlot(work))
        return true
    }

    /**
     * Takes the first unit of [queue] whose slot is not retired, retires its slot and ends its pending state under
     * [keyOf]. Each retired slot ahead of it is dropped.
     *
     * @return The unit, or null when [queue] holds no unit.
     * @throws IllegalStateException if the unit is not the pending unit of its key.
     */
    public fun take(queue: ArrayDeque<S>): W? {
        while (true) {
            val slot = queue.removeFirstOrNull() ?: return null
            val work = slot.work ?: continue
            slot.work = null
            check(pending.remove(keyOf(work)) === work) { "Taken work is not pending under its key" }
            return work
        }
    }
}
