package edu.jhu.cobra.framework

// Design: docs/design-reuse.md#reusetablek-p--any-v

/**
 * Keeps the first completed result per key together with the indexed inputs it was computed from, and
 * finds it again for later inputs that correspond to the earlier ones one to one. A key identifies the
 * computation, `P` is the type of one input, and `V` is the stored result. The caller serializes access.
 *
 * @param K The key type; equal keys name the same computation.
 * @param P The input type; inputs are compared by equality.
 * @param V The stored result type.
 * @param rollback Receives the undo action of each first insertion, so closing a round without keeping
 *   it removes the entries added in that round.
 */
public class ReuseTable<K, P : Any, V>(
    private val rollback: NestedRollback,
) {
    private class Entry<P, V>(
        val inputs: Map<Int, P>,
        val result: V,
    )

    private val entries = HashMap<K, Entry<P, V>>()

    /** Stores [result] and [inputs] under [key] unless the key already has an entry; the first entry stays. */
    public fun record(
        key: K,
        inputs: Map<Int, P>,
        result: V,
    ) {
        if (entries.putIfAbsent(key, Entry(inputs, result)) == null) {
            rollback.record { entries.remove(key) }
        }
    }

    /**
     * Finds the entry of [key] and hands its result to [relocate] together with the destinations that map
     * each stored input to the input at the same index of [inputs]. The stored and given inputs correspond
     * when both have the same indices, equal stored inputs meet equal given inputs and different stored
     * inputs meet different given inputs. Returns null when the key has no entry, when they do not
     * correspond, or when [relocate] returns null.
     *
     * @param relocate Rewrites the stored result for the given inputs from the destination of each stored input.
     */
    public fun <R : Any> find(
        key: K,
        inputs: Map<Int, P>,
        relocate: (stored: V, destinations: Map<P, P>) -> R?,
    ): R? {
        val entry = entries[key] ?: return null
        val destinations = destinations(entry.inputs, inputs) ?: return null
        return relocate(entry.result, destinations)
    }

    /** Removes every entry; open rounds of the rollback are left unchanged. */
    public fun clear() {
        entries.clear()
    }

    private fun destinations(
        previous: Map<Int, P>,
        current: Map<Int, P>,
    ): Map<P, P>? {
        val destinations = HashMap<P, P>()
        for ((index, source) in previous) {
            val target = current[index]
            if (target == null || destinations.putIfAbsent(source, target)?.let { it != target } == true) return null
        }
        return destinations.takeIf { previous.size == current.size && it.values.toSet().size == it.size }
    }
}
