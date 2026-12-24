# Active entries

## Design Overview

- **Classes**: `ActiveEntries<K : Any, E : Any>`
- **Relationships**: `ActiveEntries` reads the call lineage of a poset through `callAncestors` of [`CallLineage.kt`](design-label-record.md), so the label functions and the table share the two parent keys. It takes the entry and key types from its caller.
- **Abstract**: None.
- **Exceptions**: `IllegalStateException` from `enter` when the label already has an active entry.
- **Dependency roles**: Data holder and orchestrator of its own entries: `ActiveEntries`. The caller supplies the poset, the parent keys, each key and each entry, and serializes access.

The public class `edu.jhu.cobra.framework.ActiveEntries` in module `framework` keeps the entries whose traversal is running, one per label of a poset, and finds the first active entry among the call ancestors of a label whose key equals a given key. The class holds no rule about what a key or an entry is. `Label` and `IPoset` come from commons-graph, which framework re-exports. [Active entry lookup](spec-active-entries.md) specifies the lookup order and the removal.

## Class / Type Specifications

### `ActiveEntries<K : Any, E : Any>`

Code: `ActiveEntries.kt`

**Responsibility:** Holds the active entry of each label with its key, removes the entry when its traversal ends, and finds the nearest active entry with an equal key along a lineage.

**State:** A map from label to the entry and its key. It starts empty. The caller serializes access to an instance.

| Member | Behavior | Output |
|---|---|---|
| `ActiveEntries(poset, forkKey, callerKey)` | Creates an empty table over `poset`, whose labels name their parents by `forkKey` and `callerKey`. | table |
| `isEmpty()` | True when no entry is active. | `Boolean` |
| `get(label)` | The entry active under `label`. | `E?`; null when none |
| `any(predicate)` | True when some active entry satisfies `predicate`. | `Boolean` |
| `ancestor(caller, key)` | Walks `caller.callAncestors(forkKey, callerKey)` and returns the entry of the first label that has an active entry whose key equals `key`. | `E?`; null when none |
| `enter(label, key, entry, traverse)` | Makes `entry` active under `label` with `key`, runs `traverse`, removes the entry when `traverse` returns or throws and returns its result. | `T` |

## Exception / Error Types

`enter` throws `IllegalStateException` when `label` already has an active entry; the existing entry stays active. An exception of `traverse` propagates unchanged after the entry is removed.

## Caller Examples

```kotlin
import edu.jhu.cobra.commons.graph.poset.Label
import edu.jhu.cobra.commons.graph.poset.PosetDftImpl
import edu.jhu.cobra.commons.graph.storage.NativeStorageImpl
import edu.jhu.cobra.framework.ActiveEntries

val poset = PosetDftImpl(NativeStorageImpl())
val root = Label("root")
val outer = Label("outer")
val inner = Label("inner")
poset.setParents(root, mapOf("start" to Label.INFIMUM))
poset.setParents(outer, mapOf("by" to root))
poset.setParents(inner, mapOf("by" to outer))

val entries = ActiveEntries<String, String>(poset, forkKey = "derived", callerKey = "by")
entries.enter(outer, key = "f", entry = "outer call") {
    check(entries.ancestor(inner, "f") == "outer call")
    check(entries.ancestor(inner, "g") == null)
}
check(entries.isEmpty())
```
