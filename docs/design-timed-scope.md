# Timed scope

## Design Overview

- **Classes**: None. The operation is the top-level function `timedScope`.
- **Relationships**: A caller opens a scope around one body of work. `timedScope` calls the start step, runs the body and calls the completion step on every exit of the body. [Timed scope execution](spec-timed-scope.md) defines the order.
- **Abstract**: None.
- **Exceptions**: None defined. The body’s exception propagates unchanged only if completion returns normally.
- **Dependency roles**: Orchestrator: `timedScope`. The caller supplies the start step, the completion step and the body, and decides what each records.
- **Visibility**: Public and `inline` (`explicitApi()`), package `edu.jhu.cobra.framework`, module `framework`. It adds no call beyond the three lambdas, which the compiler inlines into the caller.
- **Named values**: None introduced.

## Function Specifications

### `timedScope(start, complete, body): T`

Code: `TimedScope.kt`

**Signature:** `inline fun <T> timedScope(start: () -> Unit, complete: (thrown: Throwable?, elapsed: Duration) -> Unit, body: () -> T): T`

**Responsibility:** Runs `body` between a start step and a completion step, and tells the completion step how the body ended and how long it ran.

**Behavior:**
- Takes a monotonic time mark, then calls `start`.
- Calls `body` and returns its result.
- On every exit of `body`, a return or a throw of any `Throwable`, calls `complete` with the thrown exception (null on a return) and the time since the mark. If `body` threw and `complete` returns normally, the original failure propagates.
- If `start` throws, the exception propagates; `body` and `complete` do not run.
- If `complete` throws, its exception replaces the result or the exception of `body`.

**Input:** `start` -- opens the scope. `complete` -- closes it; the caller derives its own outcome from `thrown` and from state the body set. `body` -- the work.

**Output:** The result of `body`.

**Errors:** None of its own. The body's `Throwable` is passed to `complete` and rethrown, so a caller that treats an `Error` differently from an `Exception` decides that in `complete`.

The scope fixes no record format, log, outcome type or clock reading other than the elapsed `Duration`. A caller keeps the body's outcome in its own object, which `body` and `complete` both capture.

## Exception / Error Types

No custom exceptions.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.timedScope

class Summary(var outcome: String = "success")

val summary = Summary()
val lines = mutableListOf<String>()
val result = timedScope(
    start = { lines += "start" },
    complete = { thrown, elapsed ->
        val outcome = if (thrown == null) summary.outcome else "failed"
        lines += "$outcome after ${elapsed.inWholeMilliseconds} ms"
    },
) {
    summary.outcome = "partial"
    21 * 2
}
check(result == 42 && lines.first() == "start" && lines.last().startsWith("partial"))
```
