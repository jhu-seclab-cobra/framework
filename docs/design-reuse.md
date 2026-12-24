# Reuse table

## Design Overview

- **Classes**: `ReuseTable<K, P : Any, V>`
- **Relationships**: `ReuseTable` takes a [`NestedRollback`](design-rollback.md) and records one undo action for each first insertion, so a round that closes without keeping removes the entries it added.
- **Abstract**: None.
- **Exceptions**: None defined.
- **Dependency roles**: Data holder and orchestrator of its own entries: `ReuseTable`. The caller supplies the key, the inputs, the stored result and the relocation function.

The public class `edu.jhu.cobra.framework.ReuseTable` in module `framework` keeps the first completed result per key. A later computation with the same key reuses the stored result when its inputs correspond one to one to the stored inputs; the caller rewrites the stored result from the correspondence. The class holds no rule about what a key, an input or a result is.

## Class / Type Specifications

### `ReuseTable<K, P : Any, V>`

Code: `ReuseTable.kt`

**Responsibility:** Stores the first result per key with its indexed inputs, finds it for corresponding inputs, and removes insertions through the rollback.

**State:** A map from key to the stored inputs (`Map<Int, P>`, keyed by input index) and the stored result. It starts empty. The caller serializes access to an instance.

| Method | Behavior | Input | Output |
|---|---|---|---|
| `ReuseTable(rollback: NestedRollback)` | Creates an empty table whose insertions are undone through `rollback`. | `rollback` | table |
| `record(key, inputs, result)` | Stores the entry when `key` has none and records its removal in `rollback`. Otherwise changes nothing. | key, inputs by index, result | `Unit` |
| `find(key, inputs, relocate)` | Applies [reuse correspondence](spec-reuse.md) to the stored and given inputs; on success returns `relocate(stored, destinations)`. | key, inputs by index, `(V, Map<P, P>) -> R?` | `R?`; null when the key has no entry, the inputs do not correspond or `relocate` returns null |
| `clear()` | Removes every entry; the rollback keeps its recorded actions. | none | `Unit` |

## Exception / Error Types

None. A miss or a declined relocation returns null. Exceptions from `relocate` propagate.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.NestedRollback
import edu.jhu.cobra.framework.ReuseTable

val rollback = NestedRollback()
val table = ReuseTable<String, Int, List<Int>>(rollback)

table.record("sum", inputs = mapOf(0 to 10, 1 to 20), result = listOf(10, 20, 10))
val reused = table.find("sum", mapOf(0 to 7, 1 to 8)) { stored, destinations ->
    stored.map { destinations.getValue(it) }
}

check(reused == listOf(7, 8, 7))
check(table.find("sum", mapOf(0 to 7, 1 to 7)) { stored, _ -> stored } == null)
```
