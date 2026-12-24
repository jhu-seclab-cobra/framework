# SARIF log

## Design Overview

The file `SarifLog.kt` in module `framework` (package `edu.jhu.cobra.framework`) builds a SARIF 2.1.0 log from results that the caller has already reduced to rule IDs, texts and locations. It knows no analysis, rule or output type. The log is an ordered tree of maps from string to value, lists, strings and integers, so the module adds no JSON dependency: the caller writes the tree with its own JSON library.

- **Types**: `SarifLocation`, `SarifStep`, `SarifResult` (all `data class`, public).
- **Function**: `sarifLog(toolName, results)`.
- **Relationships**: a `SarifResult` holds an optional `SarifLocation` and a list of `SarifStep`; a `SarifStep` holds a `SarifLocation` and a message.

## Class / Type Specifications

### `SarifLocation(file: Path, line: Int?)`

A position in a file. `line` is `null` when unavailable. A line of 0 or below is written as unavailable.

### `SarifStep(location: SarifLocation, message: String)`

One step of a code flow with the text shown beside it.

### `SarifResult(ruleId: String, message: String, kind: String? = null, location: SarifLocation? = null, steps: List<SarifStep> = emptyList())`

One result of the run. `kind` is omitted from the log when `null`. `location` with an empty file path counts as absent. `steps` is the code flow; an empty list writes none.

## Function Specifications

### `sarifLog(toolName: String, results: List<SarifResult>): Map<String, Any>`

Code: `SarifLog.kt`

Returns a new tree that the caller owns. Calls may run concurrently on stable results. The tree has this shape; keys appear in the order shown, and a field marked optional is absent when its condition fails.

| Node | Fields |
|---|---|
| log | `version` (`"2.1.0"`), `runs` (a list of one run) |
| run | `tool.driver.name` (`toolName`), `results` (one node per result, in list order) |
| result | `ruleId`; `kind` (optional: `kind` not `null`); `codeFlows` (optional: `steps` not empty); `message.text`; `locations` (optional: `location` not `null` and its file path text not empty) |
| `codeFlows` | one code flow with one thread flow whose `locations` hold one node per step, in step order |
| step node | `location` with the location fields below and `message.text` |
| location fields | `physicalLocation.artifactLocation.uri`; `physicalLocation.region.startLine` (optional: line above 0) |

The URI of a path is its text split at the file system separator, each segment encoded as the UTF-8 form-urlencoded text of that segment with `+` replaced by `%20`, and the segments joined with `/`. An empty path has an empty URI.

## Exception / Error Types

None defined. The builder copies `kind` when supplied and does not validate it against the SARIF schema.

## Caller Example

```kotlin
import edu.jhu.cobra.framework.SarifLocation
import edu.jhu.cobra.framework.SarifResult
import edu.jhu.cobra.framework.SarifStep
import edu.jhu.cobra.framework.sarifLog
import java.nio.file.Path

val flow = listOf(SarifStep(SarifLocation(Path.of("a.php"), 2), "x = input()"))
val location = SarifLocation(Path.of("b.php"), 9)
val result = SarifResult("injection", "injection at query", location = location, steps = flow)
val tree = sarifLog("scanner", listOf(result))
check(tree["version"] == "2.1.0")
```
