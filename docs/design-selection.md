# Selected targets

## Design Overview

- **Classes**: `SelectedTargets<N : Any>`
- **Relationships**: `SelectedTargets.addTo` takes an optional [`NestedRollback`](design-rollback.md) and records one undo action for each source that gained targets.
- **Abstract**: None.
- **Exceptions**: None defined.
- **Dependency roles**: Data holder and orchestrator of its own selection: `SelectedTargets`. The caller supplies the endpoints and the alternative test.

The public class `edu.jhu.cobra.framework.SelectedTargets` in module `framework` maps each source to the targets selected from it. A source is partial while it has one selected target and the caller reports that it can have another. The class holds no rule about what a source, a target or an alternative is.

## Class / Type Specifications

### `SelectedTargets<N : Any>`

Code: `SelectedTargets.kt`

**Responsibility:** Keeps the selected targets per source in selection order, tracks the partial sources, and copies the selection into a caller's map with undo.

**State:** A map from source to its selected targets and the set of partial sources. Both start empty. The caller serializes access to an instance.

| Member | Behavior | Input | Output |
|---|---|---|---|
| `select(source, target, admitsAlternative)` | Adds `target` to the targets of `source`; a target already selected changes nothing. With `admitsAlternative` given, applies [partial selection](spec-selection.md). | endpoints; `(() -> Boolean)?`, default null | `Unit` |
| `isSelected(source, target)` | Whether `target` is selected from `source`. | endpoints | `Boolean?`; null when nothing is selected from `source` |
| `isPartial(source)` | Whether `source` is partial. | `source` | `Boolean` |
| `hasPartial` | Whether any source is partial. | none | `Boolean` |
| `addTo(sink, rollback)` | Adds each selected target to `sink[source]`, creating the set when absent. For each source that gained a target, records in `rollback` (when not null) an action that removes those targets and removes `sink[source]` once empty. | `MutableMap<N, MutableSet<N>>`, `NestedRollback?` | `Unit` |

## Exception / Error Types

None.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.NestedRollback
import edu.jhu.cobra.framework.SelectedTargets

val selection = SelectedTargets<String>()
selection.select("if", "then") { true }
check(selection.isPartial("if") && selection.isSelected("if", "else") == false)

selection.select("if", "else") { true }
check(!selection.isPartial("if"))

val rollback = NestedRollback()
val branches = mutableMapOf<String, MutableSet<String>>()
rollback.open()
selection.addTo(branches, rollback)
rollback.close(keep = false)
check(branches.isEmpty())
```
