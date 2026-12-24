package edu.jhu.cobra.framework

// Design: docs/design-occurrence-memo.md#occurrencememos--any-l--any-r--any

/**
 * Keeps, for each occurrence (a site and a label), the first result recorded for it, and declines to give a
 * result for an occurrence whose results disagree or that was visited again. The caller decides when a result
 * is proved before it records it. The caller serializes access.
 *
 * @param S The site type.
 * @param L The label type.
 * @param R The result type.
 */
public class OccurrenceMemo<S : Any, L : Any, R : Any> {
    // A null value marks an occurrence that no longer selects a result.
    private val results = HashMap<Pair<S, L>, R?>()

    /** Returns the result selected for the occurrence, or null when none was recorded or it was invalidated. */
    public operator fun get(
        site: S,
        label: L,
    ): R? = results[site to label]

    /**
     * Records [result] for the occurrence. The first result stays; a different result later invalidates the
     * occurrence, and an equal one leaves it as it is. An invalidated occurrence stays invalid until [clear].
     */
    public fun record(
        site: S,
        label: L,
        result: R,
    ) {
        val key = site to label
        if (key !in results) {
            results[key] = result
        } else if (results[key] != result) {
            results[key] = null
        }
    }

    /** Invalidates the occurrence, whether or not a result was recorded. */
    public fun revisit(
        site: S,
        label: L,
    ) {
        results[site to label] = null
    }

    /** Forgets every occurrence. */
    public fun clear() {
        results.clear()
    }
}
