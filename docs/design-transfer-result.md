# Transfer results

## Design Overview

- Module `framework` exports `TransferResult<K>` and `TransferResult.Factory<K>` in package `edu.jhu.cobra.framework`.
- A [Worker](glossary/glossary-dispatch.md#worker) can return a result from a factory shared by its callers. The callers supply the kinds and route successors.
- The factory owns [construction and validation](spec-transfer-result.md). Invalid arguments raise `IllegalArgumentException`.

## Class / Type Specifications

### `TransferResult<K : Any>`

Code: `TransferResult.kt`

A result exposes the read-only set `continuations: Set<K>` and the flag `completesWithoutSuccessor: Boolean`. The constructor is private. Kinds must have stable equality and hash codes.

`equals` and `hashCode` use both properties. `toString()` returns `APPLIED`, `BOTTOM` or `NO_CONTINUATION` for the corresponding fixed result. Other results print `completed` followed immediately by the set in iteration order.

### `TransferResult.Factory<K : Any>(normal: K, exceptional: K)`

The factory fixes the normal and exceptional kinds once. Each factory supplies four fixed results of type `TransferResult<K>`.

| Property | Continuations | Completes without a successor |
|---|---|---|
| `applied` | Normal only | false |
| `bottom` | None | false |
| `noContinuation` | None | true |
| `mayRaise` | Normal then exceptional | false |

`noNormal(continuations: Set<K>): TransferResult<K>` accepts a nonempty set excluding the normal kind. It returns a snapshot with the flag clear. Other kinds need no registration.

## Exception / Error Types

The factory constructor throws `IllegalArgumentException` for equal kinds. `noNormal` throws it for an empty set or a set containing the normal kind.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.TransferResult

val results = TransferResult.Factory(normal = "next", exceptional = "raise")
val result = results.noNormal(setOf("stop"))
check("stop" in result.continuations)
check(results.noContinuation.completesWithoutSuccessor)
check(results.bottom != results.noContinuation)
```
