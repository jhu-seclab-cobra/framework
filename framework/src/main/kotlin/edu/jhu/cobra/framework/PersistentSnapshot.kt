package edu.jhu.cobra.framework

// Design: docs/design-snapshot.md#persistentsnapshotk--any-e--any

// Every path has this many internal cells and one leaf, one cell per bit of an ordinal.
private const val ORDINAL_BITS = Int.SIZE_BITS

/**
 * An immutable map from keys to entries over one [OrdinalIndex], kept as a binary trie on the
 * 32 bits of the key's ordinal. A lookup visits at most one cell per bit and the leaf, a change
 * copies only the cells of its path, and every other cell stays shared with the older snapshot.
 *
 * @param K The key type of the index.
 * @param E The entry type. An absent key has no entry.
 */
public class PersistentSnapshot<K : Any, E : Any> private constructor(
    /** The index that assigns the ordinals of this snapshot and counts its cells. */
    public val index: OrdinalIndex<K>,
    private val sameEntry: (E, E) -> Boolean,
    private val root: Cell<K, E>?,
) {
    private class Cell<K, E>(
        val left: Cell<K, E>?,
        val right: Cell<K, E>?,
        val key: K?,
        val entry: E?,
    ) {
        val size: Int = (left?.size ?: 0) + (right?.size ?: 0) + if (entry == null) 0 else 1
    }

    /** The number of entries. */
    public val size: Int get() = root?.size ?: 0

    /** Returns the entry of [key], or null when it has none. Registers nothing. */
    public operator fun get(key: K): E? {
        val ordinal = index.ordinalOf(key) ?: return null
        var cell = root
        for (bit in ORDINAL_BITS - 1 downTo 0) {
            val at = cell ?: break
            index.countVisit()
            cell = if (ordinal ushr bit and 1 == 0) at.left else at.right
        }
        if (cell != null) index.countVisit()
        return cell?.entry
    }

    /**
     * Returns the snapshot that gives [key] the entry [entry]; this instance when the key already
     * has an entry equal to it. Registers [key] in the index when it is new.
     */
    public fun withEntry(
        key: K,
        entry: E,
    ): PersistentSnapshot<K, E> = replacing(index.register(key), key, entry)

    /**
     * Returns the snapshot without an entry for [key]; this instance when the key has none.
     * Registers nothing.
     */
    public fun withoutEntry(key: K): PersistentSnapshot<K, E> {
        val ordinal = index.ordinalOf(key) ?: return this
        return replacing(ordinal, key, entry = null)
    }

    /**
     * Returns the keys whose entry here and in [previous] are unequal, or present in only one of
     * them, in traversal order. A cell that both snapshots share is skipped without a visit of
     * its descendants. Entries are compared by the equality that this snapshot was created with.
     *
     * @throws IllegalArgumentException if [previous] belongs to another index.
     */
    public fun changedKeysSince(previous: PersistentSnapshot<K, E>): Set<K> {
        require(index === previous.index) { "Changed keys require snapshots of the same index" }
        val changed = LinkedHashSet<K>()

        // Shared paths stop immediately; at most 32 differing ancestors are visited per changed leaf.
        fun collectChanged(
            current: Cell<K, E>?,
            before: Cell<K, E>?,
        ) {
            if (current === before) return
            index.countVisit()
            val leaf = if (current?.entry != null) current else before
            if (leaf?.entry != null) {
                if (differs(current?.entry, before?.entry)) changed += checkNotNull(leaf.key)
            } else {
                collectChanged(current?.left, before?.left)
                collectChanged(current?.right, before?.right)
            }
        }
        collectChanged(root, previous.root)
        return changed
    }

    private fun replacing(
        ordinal: Int,
        key: K,
        entry: E?,
    ): PersistentSnapshot<K, E> {
        val next = replace(root, ordinal, ORDINAL_BITS - 1, key, entry)
        return if (next === root) this else PersistentSnapshot(index, sameEntry, next)
    }

    private fun differs(
        first: E?,
        second: E?,
    ): Boolean = if (first == null || second == null) first !== second else !sameEntry(first, second)

    // Recursion is bounded by the 32 ordinal bits. Only the changed path is replaced; all other cells stay shared.
    private fun replace(
        cell: Cell<K, E>?,
        ordinal: Int,
        bit: Int,
        key: K,
        entry: E?,
    ): Cell<K, E>? {
        index.countVisit()
        if (bit < 0) {
            return when {
                !differs(cell?.entry, entry) -> cell
                entry == null -> null
                else -> allocate(left = null, right = null, key = key, entry = entry)
            }
        }
        val right = ordinal ushr bit and 1 != 0
        val child = replace(if (right) cell?.right else cell?.left, ordinal, bit - 1, key, entry)
        val leftCell = if (right) cell?.left else child
        val rightCell = if (right) child else cell?.right
        return when {
            leftCell === cell?.left && rightCell === cell?.right -> cell
            leftCell == null && rightCell == null -> null
            else -> allocate(leftCell, rightCell, key = null, entry = null)
        }
    }

    private fun allocate(
        left: Cell<K, E>?,
        right: Cell<K, E>?,
        key: K?,
        entry: E?,
    ): Cell<K, E> {
        index.countAllocation()
        return Cell(left, right, key, entry)
    }

    public companion object {
        /**
         * Returns the snapshot with no entries over [index].
         *
         * @param sameEntry Decides whether two entries of one key are equal. A replacement with an
         *   equal entry returns the same instance, and a changed-key traversal reports a key
         *   exactly when this returns false. Every snapshot of one index uses the same function.
         */
        public fun <K : Any, E : Any> empty(
            index: OrdinalIndex<K>,
            sameEntry: (E, E) -> Boolean,
        ): PersistentSnapshot<K, E> = PersistentSnapshot(index, sameEntry, root = null)
    }
}
