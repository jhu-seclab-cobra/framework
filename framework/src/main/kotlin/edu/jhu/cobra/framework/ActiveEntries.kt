package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.poset.IPoset
import edu.jhu.cobra.commons.graph.poset.Label

// Design: docs/design-active-entries.md#activeentriesk--any-e--any

/**
 * The entries whose traversal is running, one per label of a poset, each with the key it was entered under.
 * An entry is active from [enter] until its traversal returns or throws. A lookup walks the call ancestors of a
 * label (`callAncestors`) and finds the first active entry whose key equals a given key. The caller supplies the
 * key and entry types and the two parent keys the poset names its parents by, and serializes access.
 *
 * @param K The type of an entry's key, compared by `equals`.
 * @param E The type of an entry.
 * @param poset The poset whose labels the entries are active under.
 * @param forkKey The parent key of a label that derives from another label of the same call.
 * @param callerKey The parent key of a call label.
 */
public class ActiveEntries<K : Any, E : Any>(
    private val poset: IPoset,
    private val forkKey: String,
    private val callerKey: String,
) {
    private class Active<K, E>(
        val key: K,
        val entry: E,
    )

    private val active = HashMap<Label, Active<K, E>>()

    /** True when no entry is active. */
    public fun isEmpty(): Boolean = active.isEmpty()

    /** The entry active under [label]; null when none is. */
    public operator fun get(label: Label): E? = active[label]?.entry

    /** True when some active entry satisfies [predicate]. */
    public fun any(predicate: (E) -> Boolean): Boolean = active.values.any { predicate(it.entry) }

    /**
     * The first active entry, from the nearest call of [caller] outward, whose key equals [key]; null when none.
     * One map read per call ancestor of [caller].
     */
    public fun ancestor(
        caller: Label,
        key: K,
    ): E? =
        with(poset) {
            caller
                .callAncestors(forkKey, callerKey)
                .mapNotNull(active::get)
                .firstOrNull { it.key == key }
                ?.entry
        }

    /**
     * Makes [entry] the active entry of [label] under [key], runs [traverse] and returns its result. The entry
     * stops being active when [traverse] returns or throws.
     *
     * @throws IllegalStateException if [label] already has an active entry.
     */
    public fun <T> enter(
        label: Label,
        key: K,
        entry: E,
        traverse: () -> T,
    ): T {
        check(active.putIfAbsent(label, Active(key, entry)) == null)
        return try {
            traverse()
        } finally {
            active.remove(label)
        }
    }
}
