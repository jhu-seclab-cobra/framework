# Occurrence memo

## Design Overview

The public class `edu.jhu.cobra.framework.OccurrenceMemo<S : Any, L : Any, R : Any>` in module `framework` keeps, for each occurrence, the first result recorded for it. An occurrence is a site and a label together. A caller that visits the same occurrence more than once, and may share one result between the visits only when every visit agrees, uses it to ask "which result is selected here, if any". The memo declines to select when two visits record different results and when the caller marks a visit that can change the result. [Occurrence selection](spec-occurrence-memo.md) defines the states.

The class holds no domain type: the site, the label and the result are parameters. Whether a result is proved, and when to record it, stay with the caller.

## Class / Type Specifications

### `OccurrenceMemo<S : Any, L : Any, R : Any>`

Code: `OccurrenceMemo.kt`

`OccurrenceMemo()` creates an empty memo. The caller serializes access to each instance. Sites, labels and results need value equality and a stable hash code.

| Method | Input and behavior | Output |
|---|---|---|
| `get(site: S, label: L)` | Reads the selected result of the occurrence. | `R?`, null when none was recorded or the occurrence was invalidated |
| `record(site: S, label: L, result: R)` | Keeps `result` when the occurrence has no entry. An equal result leaves the entry as it is. A different result invalidates the occurrence. An invalidated occurrence stays invalid. | `Unit` |
| `revisit(site: S, label: L)` | Invalidates the occurrence, also when nothing was recorded for it. | `Unit` |
| `clear()` | Forgets every occurrence. | `Unit` |

## Exception / Error Types

None.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.OccurrenceMemo

val memo = OccurrenceMemo<String, Int, String>()
memo.record("call", 1, "value")
check(memo["call", 1] == "value")
memo.record("call", 1, "other")
check(memo["call", 1] == null)
```
