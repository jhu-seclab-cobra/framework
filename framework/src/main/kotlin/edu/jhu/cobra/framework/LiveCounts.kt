package edu.jhu.cobra.framework

// Design: docs/design-live-counts.md#livecountss--any-o--any

/**
 * Live counts of units of work per scope, and the owners whose scope count changed. A change marks the owner of its
 * scope as affected; [innermostReady] then picks the owner to complete. A scope whose count is zero and that has no
 * owner is dropped. The caller serializes access.
 *
 * @param S The scope key.
 * @param O The owner type; [affected] compares owners by `equals`.
 */
public class LiveCounts<S : Any, O : Any> {
    /** The count of each scope that is live or has an owner. A caller attaches or removes an owner here. */
    public val counts: MutableMap<S, LiveCount<O>> = mutableMapOf()

    /** The owners whose count changed since they were last found not ready, in the order they were marked. */
    public val affected: MutableSet<O> = LinkedHashSet()

    /** The number of calls of [update] so far. */
    public var updates: Long = 0
        private set

    /** The live count of [scope]; 0 for a scope without an entry. */
    public fun count(scope: S): Int = counts[scope]?.count ?: 0

    /**
     * Adds [delta] to the count of [scope], marks its owner as affected and drops an unowned zero count.
     *
     * @throws IllegalStateException if the count would become negative.
     */
    public fun update(
        scope: S,
        delta: Int,
    ) {
        updates++
        val live = counts.getOrPut(scope) { LiveCount() }
        val next = live.count + delta
        check(next >= 0) { "Negative live work count" }
        live.count = next
        live.owner?.let(affected::add)
        if (next == 0 && live.owner == null) counts.remove(scope)
    }

    /**
     * Calls [update] with [delta] for the scope `scopeOf(label)` and for the scope of each label above it, from
     * [label] up through [parent] until it returns null.
     */
    public inline fun <L : Any> updateAlong(
        label: L,
        delta: Int,
        parent: (L) -> L?,
        scopeOf: (L) -> S,
    ) {
        var at: L? = label
        while (at != null) {
            update(scopeOf(at), delta)
            at = parent(at)
        }
    }

    /**
     * Keeps in [affected] only the owners that [isReady] accepts, in their order, and returns the one with the
     * highest [priority]; the first of equal priorities wins. Calls [isReady] once for each affected owner.
     *
     * @return The ready owner, or null when none is ready.
     */
    public fun innermostReady(
        isReady: (O) -> Boolean,
        priority: (O) -> Int,
    ): O? {
        val ready = affected.filter(isReady)
        affected.clear()
        affected.addAll(ready)
        return ready.maxByOrNull(priority)
    }
}
