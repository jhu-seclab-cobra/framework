package edu.jhu.cobra.framework

// Design: docs/design-tables.md#dependencyentry

/**
 * One entry of a [DependencyTables]: what one key reached so far, which only grows, and the entries its last
 * evaluation read, each with the clock value of its first read there. An entry is stale when an entry it read grew
 * after that read.
 */
public abstract class DependencyEntry {
    /** How many times the entry has been evaluated. */
    public var evaluations: Int = 0
        private set

    private var readAt = LinkedHashMap<DependencyEntry, Long>()

    // The clock value of the last growth.
    private var grewAt = NEVER

    /** The entries the last evaluation of this entry read, in the order of their first read. */
    public val dependencies: Set<DependencyEntry> get() = readAt.keys

    /** True when an entry the last evaluation read grew after that evaluation first read it. */
    public val isStale: Boolean get() = readAt.any { (entry, at) -> entry.grewAfter(at) }

    /** True when what a reader took from this entry at clock [at] no longer holds: the entry grew after [at]. */
    protected open fun grewAfter(at: Long): Boolean = grewAt > at

    /**
     * Evaluates the entry from what the entries it reads hold now, and returns true when that grew it. The entries it
     * reads through [DependencyTables.read] during the call are its dependencies.
     */
    public abstract fun update(): Boolean

    /** Passes on what the last [update] added, once its growth is stamped. */
    protected open fun passOn(): Unit = Unit

    // Starts an evaluation: the entry forgets what it read before.
    internal fun begin() {
        evaluations++
        readAt = LinkedHashMap()
    }

    // Records that the running evaluation read [entry] at clock [at]; a later read in it keeps the first.
    internal fun reads(
        entry: DependencyEntry,
        at: Long,
    ) {
        readAt.putIfAbsent(entry, at)
    }

    // Stamps a growth at clock [at] and passes on what it added.
    internal fun grew(at: Long) {
        grewAt = at
        passOn()
    }

    private companion object {
        // The clock value of an entry that has not grown yet.
        const val NEVER = -1L
    }
}
