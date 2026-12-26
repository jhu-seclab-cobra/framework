package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.algorithm.tarjanScc

// Design: docs/design-tables.md#dependencytablesk--any

/**
 * Receives the events of a [DependencyTables]; each method does nothing until overridden. The tables call it on the
 * thread that runs the event.
 */
public interface TableObserver {
    /** An entry is read through [DependencyTables.read]. */
    public fun onRead(): Unit = Unit

    /** An evaluation of an entry starts. A refresh that moves to a new call stack reports once, on the new stack. */
    public fun onRefresh(): Unit = Unit

    /** [DependencyTables.solveRoot] starts. */
    public fun onSolve(): Unit = Unit

    /** [DependencyTables.solveRoot] ends with no entry stale; [entries] is the registered entries plus the root. */
    public fun onSolved(entries: Int): Unit = Unit
}

/**
 * Tables of [DependencyEntry] over the opaque key type [K]. An entry is evaluated when it is first read, and the
 * entry that reads it records the dependence. [solveRoot] evaluates a root entry, then evaluates the stale entries again
 * one strongly connected component of the dependences at a time (Tarjan 1972), the components an entry reads before
 * the entry, until no entry is stale: a loop closes within its component, and an entry that read no grown entry is
 * not evaluated again.
 *
 * The evaluations nest on the call stack, one per entry a path of reads goes through, and each runs through
 * [evaluateNested], so the evaluations and the answers are those of a call stack with no limit.
 *
 * One instance is used by one thread at a time: the caller serializes access.
 *
 * @param K The key type of the tables.
 * @param nestingLimit The most evaluations that run nested on one call stack, those of every caller of
 *   [evaluateNested] counted; at least 1.
 * @param observer Receives the events of the tables, or null.
 */
public open class DependencyTables<K : Any>(
    private val nestingLimit: Int,
    private val observer: TableObserver? = null,
) {
    private val tables = ArrayList<Map<out K, DependencyEntry>>()

    // The entry whose update runs, the innermost one when updates nest.
    private var running: DependencyEntry? = null

    // Advances at each read and each growth, so a growth after a read has the later value.
    private var clock = 0L

    /** How many times an entry of the tables has grown; while it stands, no entry that was not stale becomes stale. */
    public var growths: Long = 0L
        private set

    /** The number of entries registered in all tables. */
    public val entryCount: Int get() = tables.sumOf { it.size }

    init {
        require(nestingLimit >= 1) { "nestingLimit must be at least 1, got $nestingLimit" }
    }

    /**
     * A new table of the tables. It keeps its entries in the order they were first read, so the stale entries are
     * evaluated again in the same order in every run and the tables list their entries in the same order.
     */
    public fun <T : K, E : DependencyEntry> table(): MutableMap<T, E> = LinkedHashMap<T, E>().also { tables += it }

    /** [entry], evaluated first when it never was; the running entry records that it read it. */
    public fun <E : DependencyEntry> read(entry: E): E {
        observer?.onRead()
        if (entry.evaluations == 0) refresh(entry)
        running?.reads(entry, clock++)
        return entry
    }

    /** Evaluates [entry] when it never was, with no dependence recorded. */
    public fun start(entry: DependencyEntry) {
        if (entry.evaluations == 0) refresh(entry)
    }

    /**
     * Evaluates [entry] now, the first time or again after it became stale; at the nesting limit of the current call
     * stack it runs on a new call stack.
     */
    public fun refresh(entry: DependencyEntry): Unit = evaluateNested(nestingLimit) {
        observer?.onRefresh()
        entry.begin()
        val reader = running
        running = entry
        val grew =
            try {
                entry.update()
            } finally {
                running = reader
            }
        if (grew) {
            growths++
            entry.grew(clock++)
        }
    }

    /**
     * Evaluates [root], an entry outside the tables, and then every stale entry of the tables and [root] until none
     * is stale. The dependences of [root] and the registered entries share the same fixed point.
     */
    public fun solveRoot(root: DependencyEntry) {
        observer?.onSolve()
        refresh(root)
        var entries: List<DependencyEntry> = tables.flatMap { it.values } + root
        while (entries.any { it.isStale }) {
            tarjanScc(entries.associateWith { it.dependencies }).forEach(::stabilize)
            entries = tables.flatMap { it.values } + root
        }
        observer?.onSolved(entryCount + 1)
    }

    /** The keys of the registered entries, grouped into the strongly connected components of their dependences. */
    public fun components(): List<Set<K>> {
        val keys = LinkedHashMap<DependencyEntry, K>()
        tables.forEach { table -> table.forEach { (key, entry) -> keys[entry] = key } }
        return tarjanScc(keys.keys.associateWith { it.dependencies })
            .map { component -> component.mapNotNullTo(LinkedHashSet(), keys::get) }
            .filter { it.isNotEmpty() }
    }

    /** The entry for [key] in the first table that holds it, or null when no table does. */
    public fun entryOf(key: K): DependencyEntry? = tables.firstNotNullOfOrNull { it[key] }

    // Evaluates the stale entries of one component until none is stale.
    private fun stabilize(component: Set<DependencyEntry>) {
        var stale = component.filter { it.isStale }
        while (stale.isNotEmpty()) {
            stale.forEach(::refresh)
            stale = component.filter { it.isStale }
        }
    }
}
