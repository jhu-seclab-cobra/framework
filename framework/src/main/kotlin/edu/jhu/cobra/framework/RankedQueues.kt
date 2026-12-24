package edu.jhu.cobra.framework

import java.util.PriorityQueue

// Design: docs/design-ranked-queues.md#rankedqueuest--any-k--any

/**
 * One first-in-first-out queue of distinct items per key, with one choice across the nonempty queues: the queue
 * whose key has the smallest rank comes first, and equal ranks go by the admission order of the queues.
 * A key absent from the rank map ranks last. A queue is admitted when its first item arrives and leaves
 * when it empties, so a later item for that key admits it again at the end of the admission order.
 *
 * The caller serializes access. Items need value equality and a stable hash, because each queue is a set.
 *
 * @param T The item type.
 * @param K The key type; [keyOf] gives the key of an item.
 * @param keyOf Gives the key of an item. It runs on each [enqueue] and [remove].
 */
public class RankedQueues<T : Any, K : Any>(
    private val keyOf: (T) -> K,
) {
    private val queues = LinkedHashMap<K, KeyQueue<T, K>>()
    private var ranks: Map<K, Int> = emptyMap()
    private var nextAdmission = 0L
    private val byRank =
        PriorityQueue(
            compareBy<KeyQueue<T, K>> { ranks[it.key] ?: Int.MAX_VALUE }.thenBy { it.admission },
        )

    /** The number of pending items over all keys. */
    public var size: Int = 0
        private set

    /** The number of keys with at least one pending item. */
    public val keyCount: Int get() = queues.size

    /** Returns true when no item is pending. */
    public fun isEmpty(): Boolean = size == 0

    /** Returns true when an item is pending. */
    public fun isNotEmpty(): Boolean = size != 0

    /**
     * Adds [item] at the end of the queue of its key; an item already pending keeps its place.
     * An item whose key has no queue admits that queue.
     */
    public fun enqueue(item: T) {
        val key = keyOf(item)
        val queue =
            queues.getOrPut(key) {
                KeyQueue<T, K>(key, nextAdmission++).also(byRank::add)
            }
        if (queue.items.add(item)) size++
    }

    /**
     * Ranks the keys by [order] from now on, and orders the nonempty queues again.
     * The map is read, not copied: the caller leaves it unchanged until the next call.
     */
    public fun rankBy(order: Map<K, Int>) {
        ranks = order
        byRank.clear()
        byRank.addAll(queues.values)
    }

    /** Removes and returns the first item of the first queue by rank, or null when nothing is pending. */
    public fun dequeue(): T? {
        val head = byRank.peek() ?: return null
        val item = head.items.first()
        take(head, item)
        return item
    }

    /** Removes [item] wherever it stands and returns true, or returns false when it is not pending. */
    public fun remove(item: T): Boolean {
        val queue = queues[keyOf(item)] ?: return false
        if (item !in queue.items) return false
        take(queue, item)
        return true
    }

    /** Returns the pending items in queue admission order, then in queue order, as a new set. */
    public fun pendingItems(): Set<T> = queues.values.flatMapTo(LinkedHashSet()) { it.items }

    private fun take(
        queue: KeyQueue<T, K>,
        item: T,
    ) {
        queue.items.remove(item)
        size--
        if (queue.items.isEmpty()) {
            queues.remove(queue.key)
            // Only a removal by [remove] can empty a queue other than the head.
            if (byRank.peek() === queue) byRank.poll() else byRank.remove(queue)
        }
    }

    private class KeyQueue<T, K>(
        val key: K,
        val admission: Long,
    ) {
        val items = LinkedHashSet<T>()
    }
}
