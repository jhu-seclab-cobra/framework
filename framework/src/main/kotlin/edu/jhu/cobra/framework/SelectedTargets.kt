package edu.jhu.cobra.framework

// Design: docs/design-selection.md#selectedtargetsn--any

/**
 * Maps each source to the targets selected from it. A source becomes partial when its first target is selected
 * and [select]'s alternative test returns true, and stops being partial when a later call with a test selects a
 * second target. The caller decides which target an edge selects and which edges have alternatives. The caller
 * serializes access.
 *
 * @param N The endpoint type; endpoints are compared by equality.
 */
public class SelectedTargets<N : Any> {
    private val selected = HashMap<N, MutableSet<N>>()
    private val partial = HashSet<N>()

    /** True while at least one source is partial. */
    public val hasPartial: Boolean get() = partial.isNotEmpty()

    /**
     * Selects [target] from [source]. A target already selected from the source changes nothing.
     * With [admitsAlternative] absent the selection never changes whether the source is partial.
     * Otherwise, when [target] is the first target of the source and [admitsAlternative] returns true,
     * the source becomes partial; when the source has a second target it stops being partial.
     * [admitsAlternative] runs only for a first target.
     */
    public fun select(
        source: N,
        target: N,
        admitsAlternative: (() -> Boolean)? = null,
    ) {
        val targets = selected.getOrPut(source) { LinkedHashSet() }
        if (!targets.add(target) || admitsAlternative == null) return
        if (targets.size == 1 && admitsAlternative()) partial += source
        if (targets.size > 1) partial -= source
    }

    /** True when [source] is partial. */
    public fun isPartial(source: N): Boolean = source in partial

    /** Returns whether [target] is selected from [source], or null when nothing is selected from [source]. */
    public fun isSelected(
        source: N,
        target: N,
    ): Boolean? = selected[source]?.contains(target)

    /**
     * Adds each selected target to the set `sink[source]`, creating the set when it is absent. When
     * [rollback] is not null, each source that gained targets records an undo action that removes
     * exactly the targets this call added and removes the source's set from [sink] once it is empty.
     */
    public fun addTo(
        sink: MutableMap<N, MutableSet<N>>,
        rollback: NestedRollback?,
    ) {
        for ((source, targets) in selected) {
            val recorded = sink.getOrPut(source, ::LinkedHashSet)
            val added = targets.filter(recorded::add)
            if (added.isEmpty()) continue
            rollback?.record {
                recorded.removeAll(added.toSet())
                if (recorded.isEmpty()) sink.remove(source)
            }
        }
    }
}
