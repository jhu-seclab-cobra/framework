# Failure recorder

## Design Overview

- **Classes**: `FailureRecorder<F : Any>`
- **Relationships**: A caller runs units of work and hands each unit's exception to one `FailureRecorder`. The recorder decides between rethrowing the exception and keeping a failure the caller builds. [Failure recording](spec-failure-recorder.md) defines the decision.
- **Abstract**: None. The class is `open` so that a caller can name its failure type and add constants to the subclass; every member is final.
- **Exceptions**: None defined. `record` rethrows the exception it is given.
- **Dependency roles**: Orchestrator: `FailureRecorder`. The caller supplies the failure type `F`, the factory of each failure and the reporting callback. The recorder reads no property of `F`.
- **Visibility**: Public (`explicitApi()`), package `edu.jhu.cobra.framework`, module `framework`.
- **Named values**: None introduced.

## Class / Type Specifications

### `FailureRecorder<F : Any>`

**Responsibility:** Keeps the failures of the units of one run, or rethrows a unit's exception unchanged. It accepts concurrent calls.

**Constructor:** `FailureRecorder(shouldFailFast: Boolean, recorded: (F) -> Unit = {}, trackPropagation: Boolean = false)`

| Parameter | Meaning |
|---|---|
| `shouldFailFast` | When true, `record` rethrows every exception it is given. |
| `recorded` | Called once for each kept failure, after the failure is kept, in the thread that recorded it. |
| `trackPropagation` | When true, the recorder remembers each exception it rethrows, for `didPropagate`. |

**State:**
- `failures` (private) -- Queue of kept failures in the order they were kept.
- `propagated` (private) -- Queue of rethrown exceptions; absent when `trackPropagation` is false.

**Methods:**

| Method | Behavior | Input | Output |
|---|---|---|---|
| `record(error, failure)` | Rethrows `error` unchanged when the recorder fails fast, or `error` is a `CancellationException` or an `InterruptedException`. Otherwise calls `failure()` once, keeps its result, then calls `recorded` with it. When `failure()` throws, rethrows `error` with that exception attached as suppressed and keeps nothing. | `error: Exception`, `failure: () -> F` | `Unit` |
| `all` | A snapshot of the kept failures in the order they were kept. | None | `List<F>` |
| `didPropagate(error)` | False when tracking is off. Otherwise true for an exception `record` rethrew, and for an exception of the same class whose direct cause is a rethrown exception. | `error: Exception` | `Boolean` |

`failure` runs only for a failure that is kept, so a caller pays for locating the failing unit only then. A rethrown exception is the one object the caller passed in, never a wrapper, so a caller's own `catch` of its class still matches.

## Exception / Error Types

No custom exceptions. `record` throws:
- `error` itself when the recorder fails fast, when `error` is a cancellation or an interruption, or when `failure()` throws. In the last case the exception of `failure()` is in `error.suppressed`.
- The exception of `recorded`, after the failure is kept and listed by `all`.

An `Error` is not an `Exception` and never reaches `record`.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.FailureRecorder

class UnitFailure(val unit: String, val error: Exception)

val recorder = FailureRecorder<UnitFailure>(
    shouldFailFast = false,
    recorded = { println("failed: ${it.unit}") },
    trackPropagation = true,
)
for (unit in listOf("a", "b")) {
    try {
        check(unit != "b") { "unit $unit failed" }
    } catch (error: Exception) {
        recorder.record(error) { UnitFailure(unit, error) }
    }
}
check(recorder.all.map { it.unit } == listOf("b"))
```

A caller that adds constants names its failure type once:

```kotlin
class UnitFailures(shouldFailFast: Boolean) : FailureRecorder<UnitFailure>(shouldFailFast) {
    companion object {
        val FAIL_FAST = UnitFailures(shouldFailFast = true)
    }
}
```
