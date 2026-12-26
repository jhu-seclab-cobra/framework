# Nested evaluation

## Design Overview

- **Classes**: The functional interface `StackHandOff`. The operations are the top-level functions `evaluateNested` and `withStackHandOff`.
- **Relationships**: A recursion whose depth grows with its input runs each level through `evaluateNested`. The function counts the evaluations that run nested on the current call stack, those of every caller together, and moves an evaluation past the nesting limit to the call stack of a new thread. [`DependencyTables`](design-tables.md) evaluates its entries through it. [Nested evaluation order](spec-nested-evaluation.md) defines the steps.
- **Abstract**: None.
- **Exceptions**: None defined. A failure of an evaluation or of a hand-off reaches the caller as it was thrown.
- **Dependency roles**: Orchestrator: `evaluateNested`. The caller supplies the nesting limit and the evaluation. A `StackHandOff` supplies what the evaluation needs of state bound to a thread.
- **Visibility**: Public (`explicitApi()`), package `edu.jhu.cobra.framework`, module `framework`.
- **Named values**: None introduced. The caller chooses the nesting limit.

## Function Specifications

### `evaluateNested(nestingLimit, evaluation): T`

Code: `NestedEvaluation.kt`

**Signature:** `fun <T> evaluateNested(nestingLimit: Int, evaluation: () -> T): T`

**Responsibility:** Runs `evaluation` with at most `nestingLimit` evaluations nested on one call stack.

**Behavior:**
- Runs `evaluation` on the current call stack while fewer than `nestingLimit` evaluations run on it.
- At the limit, runs `evaluation` on the call stack of a new daemon thread, as the first evaluation of that stack, while the current thread waits. The two threads never run at once.
- An interruption of the waiting thread reaches the new thread, and an interruption of the new thread sets the interrupt flag of the waiting thread.

**Input:** `nestingLimit` -- the most evaluations that run nested on one call stack, at least 1. `evaluation` -- the work; it runs once.

**Output:** The result of `evaluation`.

**Errors:** `IllegalArgumentException` for a `nestingLimit` below 1. A failure of `evaluation`, a `StackOverflowError` or an `OutOfMemoryError` included, leaves the function as it was thrown, also from a new call stack.

### `withStackHandOff(handOff, action): T`

**Signature:** `fun <T> withStackHandOff(handOff: StackHandOff, action: () -> T): T`

**Responsibility:** Makes `handOff` the current one of the call stack while `action` runs.

**Behavior:** The innermost call applies, and it also applies on each new call stack that an evaluation inside `action` moves to. The enclosing hand-off applies again when `action` ends, whatever the exit.

**Input:** `handOff` -- prepares each evaluation that moves to a new call stack. `action` -- the work.

**Output:** The result of `action`.

**Errors:** None of its own.

### `StackHandOff.prepare(evaluation): () -> Unit`

Code: `StackHandOff.kt`

**Signature:** `fun prepare(evaluation: () -> Unit): () -> Unit`

**Responsibility:** Carries state bound to the waiting thread, such as a `ThreadScopedValue` of commons-graph, to the new call stack, and checks what the waiting thread may hold.

**Behavior:** `evaluateNested` calls it on the waiting thread and runs the returned function on the new call stack. The returned function runs `evaluation` once, inside the state it carries, and cleans up what the new thread holds.

**Errors:** A failure of `prepare` leaves `evaluateNested` before a new call stack starts.

## Exception / Error Types

No custom exceptions.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.evaluateNested

class Expression(val value: Int, val operand: Expression? = null)

fun sum(expression: Expression): Long = evaluateNested(nestingLimit = 32) {
    expression.value + (expression.operand?.let(::sum) ?: 0L)
}

val chain = (1..2_000).fold(Expression(0)) { operand, value -> Expression(value, operand) }
check(sum(chain) == 2_001_000L)
```
