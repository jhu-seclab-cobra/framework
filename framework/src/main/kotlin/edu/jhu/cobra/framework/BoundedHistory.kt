package edu.jhu.cobra.framework

// Design: docs/design-history.md#boundedhistorye

/**
 * The edges an element was entered through, up to a depth the caller fixes. A caller implements it with
 * one type for the history that holds no edge, one for a history whose edges all fit the depth and one for
 * a history that dropped older edges, and extends a history with [enter].
 *
 * @param E The type of one edge.
 */
public interface BoundedHistory<E> {
    /** The edges in the order they were entered; a history never holds more than the depth given to [enter]. */
    public val edges: List<E>

    /** True once older edges were dropped, so [edges] holds only the last ones. */
    public val isTruncated: Boolean get() = false
}

/**
 * Extends this history by [edge] at [depth]. While every entered edge fits [depth], the result is
 * `whole(edges + edge)`. Once this history is truncated, or the entered edges exceed [depth], the result is
 * `truncated` of the last [depth] entered edges. One call copies the input edges once, and a truncated result
 * copies at most [depth] edges again.
 *
 * @param edge The edge the new history is entered through.
 * @param depth The most edges a history keeps.
 * @param whole Builds the result from all entered edges.
 * @param truncated Builds the result from the last [depth] entered edges.
 * @throws IllegalArgumentException if [depth] is below 1.
 */
public fun <E, H : BoundedHistory<E>> H.enter(
    edge: E,
    depth: Int,
    whole: (List<E>) -> H,
    truncated: (List<E>) -> H,
): H {
    require(depth >= 1) { "History depth $depth is below 1" }
    val entered = edges + edge
    return if (isTruncated || entered.size > depth) truncated(entered.takeLast(depth)) else whole(entered)
}
