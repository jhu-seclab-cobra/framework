# Live counts

## Design Overview

The public classes `edu.jhu.cobra.framework.LiveCounts<S, O>` and `LiveCount<O>` in module `framework` keep the number of live units of work per scope, mark the owner of a scope when its count changes and pick the innermost owner that is ready. [Live count update and ready owner](spec-live-counts.md) defines the steps. [Keyed worklist](design-keyed-worklist.md) holds the units that these counts count.

The caller supplies the scope key, the owner type, the chain of enclosing labels, the readiness test and the priority.

## Class / Type Specifications

### `LiveCount<O : Any>`

Code: `LiveCount.kt`

An open class with `var count: Int` (never negative) and `var owner: O?`. A caller extends it to name its count type.

### `LiveCounts<S : Any, O : Any>`

Code: `LiveCounts.kt`

| Member | Meaning |
|---|---|
| `counts: MutableMap<S, LiveCount<O>>` | The count of each scope that is live or has an owner. A caller attaches an owner by setting `owner` on the entry of a scope and removes the entry when the owner ends. |
| `affected: MutableSet<O>` | The owners marked since they were last found not ready, in the order they were marked. |
| `updates: Long` | The number of `update` calls so far, read-only. |
| `count(scope): Int` | The count of `scope`; 0 without an entry. |
| `update(scope, delta)` | Adds `delta` to the count of `scope`. |
| `updateAlong(label, delta, parent, scopeOf)` | Inline. Calls `update` for `scopeOf(label)` and for the scope of each label above it, following `parent` until it returns null. |
| `innermostReady(isReady, priority): O?` | Keeps in `affected` only the owners `isReady` accepts and returns the one with the highest `priority`. |

## Exception / Error Types

`update` throws `IllegalStateException` ("Negative live work count") when the count would become negative; the entry the call created stays in `counts`.

## Cost

`update` costs one map lookup, plus one map removal for a dropped count. `updateAlong` calls `update` once per visited label. Each update creates a `LiveCount` if the scope has no entry. `innermostReady` calls `isReady` once per affected owner and collects the ready owners in a list. It compares priorities only when at least two owners are ready.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.LiveCount
import edu.jhu.cobra.framework.LiveCounts

val counts = LiveCounts<String, String>()
counts.counts.getOrPut("top") { LiveCount() }.owner = "top owner"
val parents = mapOf("leaf" to "mid", "mid" to "top")
counts.updateAlong("leaf", 1, parents::get) { it }
check(counts.count("top") == 1 && counts.affected == setOf("top owner"))
check(counts.innermostReady({ true }, { 1 }) == "top owner")
```
