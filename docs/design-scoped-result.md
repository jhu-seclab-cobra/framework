# Scoped result

## Design Overview

- **Classes**: `ScopedResult<K, R>` holds at most one visible pair of a key and a result, and the pairs it saved while nested steps run.
- **Relationships**: A caller creates one holder. It runs each synchronous step through `deliver`, and code inside the step asks `at` with a match function. [Scoped result execution](spec-scoped-result.md) defines the order.
- **Abstract**: None.
- **Exceptions**: None defined. The exception of a step continues unchanged after the previous pair is restored.
- **Dependency roles**: Holder: `ScopedResult`. The caller supplies the match function, the keys, the results and the steps, and decides what a key means.
- **Visibility**: Public (`explicitApi()`), package `edu.jhu.cobra.framework`, module `framework`. It is not thread safe: every call and every step runs on one thread, so it takes no lock.
- **Named values**: None introduced.

## Class / Type Specifications

### `ScopedResult<K, R>`

Code: `ScopedResult.kt`

**Responsibility:** Makes one result visible to a lookup only while one synchronous step runs, and restores the previously visible pair when the step ends.

**State:** The visible key and result, and whether a pair is visible. Nested steps keep the outer pair on the call stack of `deliver`.

**Methods:**

| Method | Behavior | Input | Output |
|--------|----------|-------|--------|
| `deliver(key: K, result: R, step: () -> Unit)` | Makes `key` and `result` visible, runs `step` on the calling thread, then restores the previous pair on a return or a throw. | `key`, `result`, `step` | `Unit` |
| `at(asked: A, matches: (visible: K, asked: A) -> Boolean): R?` | Returns the visible result when a pair is visible and `matches(visibleKey, asked)` holds; else null. | `asked`, `matches` | `R?` |

**Input:** `matches` is called once per lookup, only while a pair is visible; the asked key type `A` may differ from `K`. No constraint on keys.

**Errors:** None of its own. A failing `matches` throws to the caller of `at`. When the step exits, `deliver` restores the saved pair before returning or propagating a failure.

## Exception / Error Types

No custom exceptions.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.ScopedResult

val scoped = ScopedResult<String, Int>()
fun look(asked: String) = scoped.at(asked) { visible, key -> visible == key }
val seen = mutableListOf<Int?>()
scoped.deliver("a", 1) {
    seen += look("a")
    scoped.deliver("b", 2) { seen += look("b") }
    seen += look("b")
}
seen += look("a")
check(seen == listOf(1, 2, null, null))
```
