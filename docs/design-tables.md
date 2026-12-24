# Dependency tables

## Design Overview

The public classes `DependencyEntry` and `DependencyTables<K>` and the interface `TableObserver` in package `edu.jhu.cobra.framework`, module `framework`, evaluate entries that read each other until no entry is out of date. The caller defines the entry content, the key type and the nesting limit; the library knows no domain type. [Table evaluation](spec-tables.md) defines the order of evaluations.

- **Roles:** `DependencyEntry` is a value that only grows and records what its last evaluation read. `DependencyTables` registers entries by key, evaluates them on a first read, and re-evaluates the stale ones. `TableObserver` receives the events a caller counts.
- **Dependency:** `tarjanScc` of commons-graph groups the dependences into strongly connected components; framework re-exports that API.
- **Visibility:** All types public (`explicitApi()`).

## Class / Type Specifications

### `DependencyEntry`

Code: `DependencyEntry.kt`

**Responsibility:** One value of the tables: what one key reached so far, which only grows.

**State:**
- `evaluations: Int` -- Starts of its evaluation, counting a re-evaluation.
- `dependencies: Set<DependencyEntry>` -- The entries its last evaluation read, in the order of their first read.
- `isStale: Boolean` -- True when an entry it read grew after the evaluation first read that entry.

| Member | Behavior |
|---|---|
| `update(): Boolean` | Abstract. Evaluates the entry from what the entries it reads hold now, reading them through `DependencyTables.read`, and returns true when that grew the entry. |
| `grewAfter(at: Long): Boolean` | Protected, open. True when what a reader took at clock value `at` no longer holds; the default is a growth after `at`. A subclass may state its own rule. |
| `passOn()` | Protected, open. Runs after a growth is stamped, so the entry passes on what the last `update` added. The default does nothing. |

### `DependencyTables<K : Any>`

Code: `DependencyTables.kt`

`DependencyTables(nestingLimit: Int, observer: TableObserver? = null)`; `nestingLimit` is at least 1, otherwise `IllegalArgumentException`. The class is open. The caller serializes access to each instance.

| Member | Behavior | Output |
|---|---|---|
| `table<T : K, E : DependencyEntry>()` | A new table of the tables, a mutable map in insertion order. The caller adds entries in the order of their first read. | `MutableMap<T, E>` |
| `read(entry: E)` | Evaluates `entry` when it never was; the running entry records that it read `entry`. | `entry` |
| `start(entry)` | Evaluates `entry` when it never was and records no dependence. | `Unit` |
| `refresh(entry)` | Evaluates `entry` now; at the nesting limit it runs on a new call stack. | `Unit` |
| `solveRoot(root)` | Evaluates `root`, then every stale entry until none is stale. | `Unit` |
| `growths: Long` | How many times an entry grew. | `Long` |
| `entryCount: Int` | Entries registered in all tables. | `Int` |
| `components()` | Keys of the registered entries by strongly connected component of their dependences. | `List<Set<K>>` |
| `entryOf(key: K)` | The entry of `key` in the first table that holds it, or null. | `DependencyEntry?` |

### `TableObserver`

Each method does nothing until overridden. `onRead()` runs at each `read`. `onRefresh()` runs when an evaluation starts; a refresh that moves to a new call stack reports once, on the new stack. `onSolve()` runs when `solveRoot` starts. `onSolved(entries: Int)` runs when `solveRoot` ends with no stale entry; `entries` is the registered entries plus the root.

## Exception / Error Types

A failure of `update`, a `StackOverflowError` or an `OutOfMemoryError` included, leaves `refresh` as it was thrown, also from a new call stack. An interruption of the waiting thread reaches the new thread, and an interruption of the new thread sets the interrupt flag of the waiting thread.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.DependencyEntry
import edu.jhu.cobra.framework.DependencyTables

class Reach(private val tables: DependencyTables<String>, private val own: Int) : DependencyEntry() {
    val next = ArrayList<Reach>()
    var values: Set<Int> = emptySet()
        private set

    override fun update(): Boolean {
        val reached = next.fold(values + own) { all, entry -> all + tables.read(entry).values }
        return (reached.size > values.size).also { values = reached }
    }
}

val tables = DependencyTables<String>(nestingLimit = 32)
val entries = tables.table<String, Reach>()
val a = Reach(tables, 1).also { entries["a"] = it }
val b = Reach(tables, 2).also { entries["b"] = it }
a.next += b
b.next += a
tables.solveRoot(Reach(tables, 0).apply { next += a })
check(a.values == setOf(1, 2) && b.values == setOf(1, 2))
```
