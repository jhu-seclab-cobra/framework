package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.poset.IPoset
import edu.jhu.cobra.commons.graph.poset.Label

// Design: docs/design-label-record.md#label-functions-of-calllineagekt

/*
 * A label in a poset names its parents by key. A call label has a parent under [callerKey]; a label that
 * derives from another label of the same call has a parent under [forkKey]. The caller supplies both keys.
 */

/**
 * Starting at this label, follows [forkKey] parents and returns the first label that has a [callerKey] parent
 * or no [forkKey] parent. The latter can be a root label or a bound of the label order. One poset read per
 * label on the [forkKey] chain.
 */
context(poset: IPoset)
public fun Label.nearestCallAncestor(
    forkKey: String,
    callerKey: String,
): Label {
    var current: Label = this
    var parents = poset.getParents(current)
    while (parents.containsKey(forkKey) && !parents.containsKey(callerKey)) {
        current = parents[forkKey] ?: return current
        parents = poset.getParents(current)
    }
    return current
}

/** True when this label has a [callerKey] parent. */
context(poset: IPoset)
public fun Label.isCall(callerKey: String): Boolean = poset.getParents(this).containsKey(callerKey)

/**
 * The [callerKey] parent of this label when it is a call label; otherwise the [callerKey] parent of its first
 * ancestor that is a call label. [Label.INFIMUM] when no such ancestor exists.
 */
context(poset: IPoset)
public fun Label.callerOf(callerKey: String): Label =
    if (isCall(callerKey)) {
        poset.getParents(this)[callerKey] ?: Label.INFIMUM
    } else {
        val call = poset.getAncestors(this).firstOrNull { it.isCall(callerKey) }
        call?.let { poset.getParents(it)[callerKey] } ?: Label.INFIMUM
    }

/**
 * The nearest call ancestor of this label followed by the nearest call ancestors of its callers, from the
 * nearest call outward, until a label that is no call label.
 */
context(_: IPoset)
public fun Label.callAncestors(
    forkKey: String,
    callerKey: String,
): Sequence<Label> =
    generateSequence(nearestCallAncestor(forkKey, callerKey)) {
        if (it.isCall(callerKey)) it.callerOf(callerKey).nearestCallAncestor(forkKey, callerKey) else null
    }
