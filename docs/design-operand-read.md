# Operand read results

## Design Overview

- The public sealed interface `OperandRead<out T>` and its five public cases belong to module `framework`, package `edu.jhu.cobra.framework`.
- A [Worker](glossary/glossary-dispatch.md#worker) can return a read result. The caller decides which input to query and what a delivered payload means.
- Four public functions transform results or [combine reads](spec-operand-read.md). They introduce no exception type or configuration.

## Class / Type Specifications

Code: `OperandRead.kt`

| Case | State and meaning |
|---|---|
| `OperandRead.Value<T>(value: T)` | Holds one delivered payload, including null when the type permits it. |
| `OperandRead.Missing` | The optional input was omitted. |
| `OperandRead.Absent` | The requested binding is absent. |
| `OperandRead.Bottom` | The completed read has no result. |
| `OperandRead.Pending` | The query has yet to complete. |

The four cases without a payload are fixed singleton objects of type `OperandRead<Nothing>`. Covariance lets them stand for a read of any payload type.

## Function Specifications

All four functions accept every case. A callback can return any value of its declared result type.

| Signature | Behavior and result |
|---|---|
| `inline fun <T, R> OperandRead<T>.mapRead(transform: (T) -> R): OperandRead<R>` | Wraps the transformed payload in `Value`. Other cases pass through without calling `transform`. |
| `inline fun <T, R> OperandRead<T>.thenRead(next: (T?) -> OperandRead<R>): OperandRead<R>` | Returns the dependent read of the payload or of null for `Missing`. Returns `Pending` for incomplete input and `Bottom` for `Absent` or `Bottom` without calling `next`. |
| `inline fun <A, B, R> combineReads(left: OperandRead<A>, right: OperandRead<B>, finish: (A?, B?) -> R): OperandRead<R>` | Combines two evaluated inputs. Calls `finish` once and wraps its return value only when both inputs supply arguments. Otherwise returns `Pending` or `Bottom` by the pair rule. |
| `fun <T> Sequence<OperandRead<T>>.collectReads(): OperandRead<List<T?>>` | Consumes a finite sequence once and returns the ordered list or the aggregate case. |

## Exception / Error Types

Exceptions from a callback or from sequence traversal propagate unchanged.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.OperandRead
import edu.jhu.cobra.framework.collectReads
import edu.jhu.cobra.framework.combineReads
import edu.jhu.cobra.framework.mapRead
import edu.jhu.cobra.framework.thenRead

val first = OperandRead.Value("abc").mapRead { it.length }
val second: OperandRead<Int> = OperandRead.Missing
val pair = combineReads(first, second) { left, right -> left to right }
check(pair == OperandRead.Value(3 to null))
check(second.thenRead { OperandRead.Value(it ?: 0) } == OperandRead.Value(0))
check(sequenceOf(first, second).collectReads() == OperandRead.Value(listOf(3, null)))
```
