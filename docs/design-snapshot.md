# Persistent snapshot

## Design Overview

The public classes `edu.jhu.cobra.framework.OrdinalIndex<K : Any>` and `edu.jhu.cobra.framework.PersistentSnapshot<K : Any, E : Any>` in module `framework` keep an immutable map from keys to entries. An `OrdinalIndex` gives each key a 32-bit ordinal; a `PersistentSnapshot` stores its entries in a binary trie on the bits of those ordinals, so a change copies one path and every other cell stays shared with the older snapshot. [Snapshot lookup and change](spec-snapshot.md) defines the steps, the invariants and the cost. The classes name no domain: the caller chooses the key type, the entry type and the entry equality.

## Class / Type Specifications

### `OrdinalIndex<K : Any>`

Code: `OrdinalIndex.kt`

`OrdinalIndex(onFirstRegistration: (K) -> Unit = {})` creates an empty index. The caller serializes access. One index serves every snapshot of one family, and the snapshots of that family share its ordinals and its counters. The callback runs once per key, at the key's first registration and before the key receives its ordinal; a caller fills tables that depend on the key alone there.

| Member | Behavior | Output |
|---|---|---|
| `register(key: K)` | Returns the ordinal of `key`; a new key takes the next ordinal, counted from 0. For a new key, throws `IllegalStateException` when the size reaches `Int.MAX_VALUE`. The last assignable ordinal is `Int.MAX_VALUE - 1`. | `Int` |
| `ordinalOf(key: K)` | Returns the ordinal of `key` and registers nothing. | `Int?`, null for an unregistered key |
| `size` | The number of registered keys. | `Int` |
| `allocatedCells` | The number of cells that snapshots over this index created. | `Long` |
| `visitedCells` | The number of cell visits made by lookups, replacements and changed-key traversals. | `Long` |

### `PersistentSnapshot<K : Any, E : Any>`

Code: `PersistentSnapshot.kt`

`PersistentSnapshot.empty(index: OrdinalIndex<K>, sameEntry: (E, E) -> Boolean)` returns a snapshot without entries over `index`. `sameEntry` decides whether two entries of one key are equal. Every snapshot of one index uses the same function, and the library does not check this. Every change returns a new snapshot over the same index, with the same `sameEntry`.

| Member | Behavior | Output |
|---|---|---|
| `index` | The index of this snapshot. | `OrdinalIndex<K>` |
| `size` | The number of entries. | `Int` |
| `get(key: K)` | The entry of `key`. Registers nothing. | `E?`, null for a key without an entry |
| `withEntry(key: K, entry: E)` | Registers `key` when it is new and gives it `entry`. Returns this instance when `key` already has an entry equal to `entry`. | `PersistentSnapshot<K, E>` |
| `withoutEntry(key: K)` | Removes the entry of `key`. Returns this instance when `key` has none. Registers nothing. | `PersistentSnapshot<K, E>` |
| `changedKeysSince(previous)` | The keys whose entry here and in `previous` are unequal under `sameEntry`, or present in only one of them. | `Set<K>`, in traversal order |

## Exception / Error Types

`changedKeysSince` throws `IllegalArgumentException` when `previous` belongs to another index. `OrdinalIndex.register` throws `IllegalStateException` when the ordinals are exhausted.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.OrdinalIndex
import edu.jhu.cobra.framework.PersistentSnapshot

val index = OrdinalIndex<String>()
val empty = PersistentSnapshot.empty<String, Int>(index) { first, second -> first == second }
val one = empty.withEntry("a", 1)
val two = one.withEntry("b", 2)
check(two["a"] == 1 && one["b"] == null)
check(one.withEntry("a", 1) === one)
check(two.changedKeysSince(one) == setOf("b"))
check(index.allocatedCells == 33L + 33L)
```
