# Rounds

## Design Overview

- **Classes**: None. The operation is the top-level extension function `InterpretationStorage.runRounds` in `Rounds.kt`.
- **Relationships**: `runRounds` opens write buffers on an `InterpretationStorage` of commons-graph, which framework re-exports, and opens and closes each [`NestedRollback`](design-rollback.md) its caller passes, once per round. [Rounds execution](spec-rounds.md) defines the order.
- **Abstract**: None.
- **Exceptions**: None defined. An exception of a caller step ends the run after the cleanup and continues unchanged.
- **Dependency roles**: Orchestrator: `runRounds`. The caller supplies the traversal, the growth test, the step before each round and the retirement, and decides what each reads and writes.
- **Visibility**: Public (`explicitApi()`), package `edu.jhu.cobra.framework`, module `framework`.
- **Named values**: None introduced.

## Function Specifications

### `InterpretationStorage.runRounds(references, records, beforeRound, traverse, grow, retire): T`

Code: `Rounds.kt`

**Responsibility:** Repeats one traversal on a storage until its result is stable, keeping every round's writes in one outer buffer that publishes only when the run succeeds.

| Parameter | Meaning |
|---|---|
| `references: ReferenceEnumeration?` | When not null, the outer buffer is opened with it, as `InterpretationStorage.openBuffer(references)` does; when null, a plain buffer. |
| `records: List<NestedRollback>` | Each rollback opens a round when a round starts and closes it when the round ends. |
| `beforeRound: () -> Unit` | Runs at the start of every round, before the round buffer opens. A caller checks cancellation and resets its per-round inputs here. |
| `traverse: () -> T` | One traversal. |
| `grow: (T) -> Boolean` | True when the result of the round makes another round necessary. |
| `retire: (WriteBuffer) -> Unit` | Receives the committed round buffer of a round that is not stable. |

**Behavior:**
- Opens the outer buffer, runs rounds until `grow` returns false, commits the outer buffer and returns the result of the last round.
- Each round commits its buffer before `grow` runs.
- A round closes its `records` with `keep` true only when its result is stable. An exception of `traverse` or `grow` closes them with `keep` false.
- A failure before `retire` skips that call. A failure in `retire` propagates after the call has begun. In either case, cleanup discards the outer buffer if it is still open.

**Input:** `traverse` and `grow` may be called any number of times; `beforeRound` and `retire` are called once per round and once per unstable round.

**Output:** The result of the stable round.

## Exception / Error Types

No custom exceptions. The exceptions of the caller's steps and of the storage propagate unchanged.

## Caller Examples

```kotlin
import edu.jhu.cobra.commons.graph.GraphMergeLaws
import edu.jhu.cobra.commons.graph.storage.InterpretationStorage
import edu.jhu.cobra.commons.graph.storage.LayeredStorageImpl
import edu.jhu.cobra.commons.graph.storage.StorageAccess
import edu.jhu.cobra.commons.graph.storage.StorageSchema
import edu.jhu.cobra.commons.graph.storage.WriteMerge
import edu.jhu.cobra.framework.runRounds

val storage = InterpretationStorage(StorageAccess(LayeredStorageImpl(StorageSchema(emptyList())))) {
    WriteMerge(object : GraphMergeLaws {})
}
var count = 0
val result = storage.runRounds(
    references = null,
    records = emptyList(),
    beforeRound = {},
    traverse = { storage.addNode(); ++count },
    grow = { it < 3 },
    retire = {},
)
check(result == 3)
```
