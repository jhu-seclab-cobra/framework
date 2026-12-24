package edu.jhu.cobra.framework

// Design: docs/design-snapshot.md#ordinalindexk--any

/**
 * Registers keys to 32-bit ordinals, in registration order from 0, and counts the cells that the
 * [PersistentSnapshot]s over this index allocate and visit. One index serves every snapshot of
 * its family; snapshots of different indexes are never compared. The caller serializes access.
 *
 * @param K The key type; equality and hashing of keys decide which keys are one key.
 * @param onFirstRegistration Called once per key, at its first registration and before the key
 *   receives its ordinal, so that a caller can fill tables that depend on the key alone.
 */
public class OrdinalIndex<K : Any>(
    private val onFirstRegistration: (K) -> Unit = {},
) {
    private val ordinals = HashMap<K, Int>()

    /** The number of registered keys. */
    public val size: Int get() = ordinals.size

    /** The number of cells that snapshots over this index created. */
    public var allocatedCells: Long = 0L
        private set

    /** The number of cell visits that lookups, replacements and changed-key traversals made. */
    public var visitedCells: Long = 0L
        private set

    /**
     * Returns the ordinal of [key], registering it as the next ordinal when it is new.
     *
     * @throws IllegalStateException if every non-negative `Int` ordinal is taken.
     */
    public fun register(key: K): Int {
        ordinals[key]?.let { return it }
        onFirstRegistration(key)
        check(ordinals.size < Int.MAX_VALUE) { "Ordinal index exhausted" }
        val ordinal = ordinals.size
        ordinals[key] = ordinal
        return ordinal
    }

    /** Returns the ordinal of [key], or null when it is not registered. Registers nothing. */
    public fun ordinalOf(key: K): Int? = ordinals[key]

    internal fun countVisit() {
        visitedCells++
    }

    internal fun countAllocation() {
        allocatedCells++
    }
}
