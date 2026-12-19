# Keyed difference

## Design Overview

The file `KeyedDifference.kt` in module `framework` (package `edu.jhu.cobra.framework`) declares one function, `List<T>.itemsMissingFrom(other, key)`. It lists the items of one list whose key occurs in no item of another list of the same type. The caller supplies the key, so the function knows no item type.

## Function Specifications

### `List<T>.itemsMissingFrom(other: List<T>, key: (T) -> K): List<T>`

| Aspect | Behavior |
|---|---|
| Result | The items `x` of the receiver with `key(x)` equal to no `key(y)` of `other`, in the receiver's order. A new list that the caller owns. |
| Equal keys | Keys compare by `equals` and `hashCode`. Items of the receiver that share a key are all kept or all dropped, and items of `other` that share a key act as one key. |
| Other fields | Items whose keys are equal are the same item for this function, whatever else differs between them. |
| Empty lists | An empty receiver gives an empty list. An empty `other` gives a copy of the receiver. |
| Cost | One pass over `other` builds a hash set of its keys and one pass over the receiver filters it: `key` runs once per item, in time linear in both sizes. |
| Concurrency | Calls may run concurrently on stable lists and a stateless `key`. |

The difference is not symmetric: the two directions list different items, so a comparison of an earlier and a later list calls it twice with the arguments swapped.

## Exception / Error Types

None defined. An exception thrown by `key` propagates and no partial result is returned.

## Caller Example

```kotlin
import edu.jhu.cobra.framework.itemsMissingFrom

data class Entry(val id: String, val note: String)

val before = listOf(Entry("a", "old"), Entry("b", "old"))
val after = listOf(Entry("b", "new"), Entry("c", "new"))
check(after.itemsMissingFrom(before, Entry::id) == listOf(Entry("c", "new")))
check(before.itemsMissingFrom(after, Entry::id) == listOf(Entry("a", "old")))
```
