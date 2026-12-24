# Ranked queues

## Design Overview

The public class `edu.jhu.cobra.framework.RankedQueues<T : Any, K : Any>` in module `framework` keeps one first-in-first-out queue of distinct items for each key, and chooses the next item from the nonempty queue whose key has the smallest rank. A caller that schedules work by group, and wants one group to finish its pending items before another starts, uses it in place of a priority queue over single items. The caller supplies the key of an item and the rank of each key. [Ranked queue ordering](spec-ranked-queues.md) defines the order.

The class holds no domain type: the item type and the key type are parameters, and the caller owns what a key and a rank mean.

## Class / Type Specifications

### `RankedQueues<T : Any, K : Any>`

Code: `RankedQueues.kt`

`RankedQueues(keyOf: (T) -> K)` creates an empty instance. `keyOf` gives the key of an item; it returns the same key for an item while the item is pending. The caller serializes access to each instance. Items need value equality and a stable hash code.

| Member | Input and behavior | Output |
|---|---|---|
| `enqueue(item: T)` | Adds `item` at the end of the queue of its key. An item already pending keeps its place and the size does not grow. An item whose key has no queue admits that queue. | `Unit` |
| `rankBy(order: Map<K, Int>)` | Uses `order` as the rank of each key from now on, and orders the nonempty queues again. A key absent from `order` ties with keys ranked `Int.MAX_VALUE`. See [Ranked queue ordering](spec-ranked-queues.md). The map is read on demand, so the caller leaves it unchanged until the next call. | `Unit` |
| `dequeue()` | Removes the first item of the first queue by rank. | `T?`, null when nothing is pending |
| `remove(item: T)` | Removes `item` wherever it stands in its queue. | `Boolean`, false when `item` is not pending |
| `pendingItems()` | Lists the pending items in queue admission order, then in queue order. | `Set<T>`, a new set |
| `size` | The number of pending items. | `Int` |
| `keyCount` | The number of keys with a pending item. | `Int` |
| `isEmpty()`, `isNotEmpty()` | `isEmpty()` tests whether size is zero. `isNotEmpty()` tests whether size is positive. | `Boolean` |

`dequeue` takes the head by rank without reading the rank map; it reads the map only when the taken item empties its queue, to restore the order of the other queues. `remove` is the way for a caller to take an item other than the head, for example to force an order in a test: the caller reads `pendingItems()`, chooses one, and passes it to `remove`.

## Exception / Error Types

None. A missing item is the result `false` of `remove`, and an empty instance gives `null` from `dequeue`.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.RankedQueues

val queues = RankedQueues<String, Char> { it.first() }
queues.rankBy(mapOf('a' to 1, 'b' to 0))
listOf("a1", "b1", "a2", "a1", "b2").forEach(queues::enqueue)
val order = generateSequence { queues.dequeue() }.toList()
check(order == listOf("b1", "b2", "a1", "a2"))
```
