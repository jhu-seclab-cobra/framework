# Label record

## Design Overview

The public class `edu.jhu.cobra.framework.LabelRecord<V, D>`, the function `repeatedDeclaration` and the label functions of `CallLineage.kt` in module `framework` record a value once per label of a poset and read the lineage of call labels. The caller supplies the value type, the declaration type, the declaration lookup and the parent keys. [Label record rules](spec-label-record.md) define recording, forks and the repeated-declaration check. `Label` and `IPoset` come from commons-graph, which framework re-exports.

## Class / Type Specifications

### `LabelRecord<V : Any, D : Any>`

Code: `LabelRecord.kt`

`LabelRecord()` creates an empty record. The caller serializes access to each instance.

| Member | Behavior | Output |
|---|---|---|
| `record(label, value, repeatedIn)` | Records `value` for `label` unless the record or a parent holds it. A new value is passed to `repeatedIn`; a non-null declaration it returns is kept as repeated. | `label` |
| `get(label)` | The value recorded for `label` here or in a parent; null when none. | `V?` |
| `size` | The number of labels recorded here, the parents' excluded. | `Int` |
| `fork()` | A record that reads this one and keeps its own records apart. | `LabelRecord<V, D>` |
| `isRepeated(declaration)` | True when a value recorded here or in a parent repeated `declaration`. | `Boolean` |
| `hasRepeated` | True when this record or a parent holds a repeated declaration. | `Boolean` |

### Label functions of `CallLineage.kt`

Code: `CallLineage.kt`

Each function takes the poset as a context parameter and the parent keys as arguments, since a poset names its parents by key.

| Function | Behavior |
|---|---|
| `Label.nearestCallAncestor(forkKey, callerKey)` | Follows `forkKey` parents from the label and returns the first label with a `callerKey` parent or without a `forkKey` parent. |
| `Label.isCall(callerKey)` | True when the label has a `callerKey` parent. |
| `Label.callerOf(callerKey)` | The `callerKey` parent of the label when it is a call label, else of its first ancestor that is a call label; `Label.INFIMUM` when none. |
| `Label.callAncestors(forkKey, callerKey)` | The nearest call ancestor, then the nearest call ancestor of each caller, outward. |

## Function Specifications

### `repeatedDeclaration(subject, edges, targetOf, declarationOf): D?`

Returns the declaration of `subject` when it equals the declaration of the target of an edge before the last one; null for fewer than two edges or no such edge. `targetOf` gives the element an edge leads to and `declarationOf` the declaration of an element. The caller memoizes `declarationOf` when its lookup is costly.

## Exception / Error Types

`LabelRecord.record` throws `IllegalStateException` when `label` is already recorded, here or in a parent, with a value that is not equal to the new one.

## Caller Examples

```kotlin
import edu.jhu.cobra.commons.graph.poset.Label
import edu.jhu.cobra.framework.LabelRecord
import edu.jhu.cobra.framework.repeatedDeclaration

data class Entry(val function: String, val calls: List<String>)

val record = LabelRecord<Entry, String>()
val repeats = { entry: Entry -> repeatedDeclaration(entry.function, entry.calls, { it }, { it }) }
record.record(Label("l1"), Entry("f", listOf("f", "f")), repeats)
check(record.isRepeated("f"))
val fork = record.fork()
fork.record(Label("l2"), Entry("h", listOf("h")), repeats)
check(fork[Label("l1")] != null)
check(fork[Label("l2")] != null)
check(record[Label("l2")] == null)
```
