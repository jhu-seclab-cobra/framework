# Nested rollback

## Design Overview

- **Classes**: `NestedRollback`
- **Relationships**: A caller opens rounds on a `NestedRollback`, records undo actions while a round is open and closes each round. [`ReuseTable`](design-reuse.md) and [`SelectedTargets`](design-selection.md) take a `NestedRollback` to make their additions reversible.
- **Abstract**: None.
- **Exceptions**: `NoSuchElementException` from `close` when no round is open.
- **Dependency roles**: Data holder and orchestrator of its own state: `NestedRollback`.

The public class `edu.jhu.cobra.framework.NestedRollback` in module `framework` keeps undo actions in rounds. A round is the interval between one `open` and its matching `close`. An undo action is a function that reverses one change the caller made; the caller decides which changes need one.

## Class / Type Specifications

### `NestedRollback`

Code: `NestedRollback.kt`

**Responsibility:** Undoes the changes of a round in reverse order when the round closes without keeping them, and lets the enclosing round undo the changes of a kept inner round.

**State:** The list of recorded undo actions and the stack of list positions where each open round began. Both start empty. The caller serializes access to an instance.

| Method | Behavior | Input | Output |
|---|---|---|---|
| `open()` | Starts a round inside the innermost open round, or an outermost round when none is open. | none | `Unit` |
| `record(undo: () -> Unit)` | Appends `undo` to the innermost open round. Drops it when no round is open. | `undo` | `Unit` |
| `close(keep: Boolean)` | Ends the innermost open round. With `keep` false, runs the round's actions newest first and removes them. With `keep` true, leaves them to the enclosing round. Closing the outermost round removes every action. | `keep` | `Unit` |

[Nested rollback](spec-rollback.md) specifies the order and the retention of actions.

## Exception / Error Types

`close` with no open round throws `NoSuchElementException`.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.NestedRollback

val rollback = NestedRollback()
val applied = mutableListOf("base")

rollback.open()
applied += "outer"
rollback.record { applied.remove("outer") }
rollback.open()
applied += "inner"
rollback.record { applied.remove("inner") }
rollback.close(keep = true)
rollback.close(keep = false)

check(applied == listOf("base"))
```
