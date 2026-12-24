package edu.jhu.cobra.framework

// Design: docs/design-keyed-difference.md#listtitemsmissingfromother-listt-key-t---k-listt

/**
 * Lists the items of this list whose key occurs in no item of [other].
 *
 * One pass over [other] builds the key set and one pass over this list filters it. Items with the same key stay
 * together: all of them are kept or all dropped. The result is a new list that the caller owns. Calls may run
 * concurrently on stable lists and a stateless [key].
 *
 * @param other The list whose keys exclude items.
 * @param key The key of an item. Keys compare by `equals` and `hashCode`.
 * @return The items with an absent key, in this list's order.
 */
public fun <T, K> List<T>.itemsMissingFrom(
    other: List<T>,
    key: (T) -> K,
): List<T> {
    val otherKeys = other.mapTo(HashSet(), key)
    return filter { key(it) !in otherKeys }
}
