# Ranked queue ordering

## Problem

A [ranked queues](design-ranked-queues.md) instance receives items, each with a key, and a rank for each key. It returns the pending items one at a time. The item returned is the first pending item of the queue whose key has the smallest rank; queues of equal rank go in the order their keys were admitted. Within one key, items go in the order they were added, and an item added twice is pending once.

## Steps

State: a map from key to queue (a set of items in insertion order and the admission number of the queue), a rank map, a counter of admissions, and a heap of the nonempty queues ordered by rank, then by admission number. An absent key has rank `Int.MAX_VALUE` and ties with keys explicitly assigned that rank. Admission order breaks ties.

1. `enqueue(item)`: let key be the key of the item. If no queue exists for key, create it with the next admission number and insert it in the heap. Add the item to the queue; if it was not yet in the queue, increase the size.
2. `rankBy(order)`: store `order` as the rank map, empty the heap and insert every queue again.
3. `dequeue()`: if the heap is empty, return null. Take the heap head and its first item, and take the item as in step 4. Return it.
4. Taking an item from a queue: delete the item from the queue and decrease the size. If the queue is now empty, delete it from the map and from the heap, and a later item of that key creates a new queue with a new admission number.
5. `remove(item)`: if the queue of the key of the item holds the item, take it as in step 4 and return true; otherwise return false.

## Invariants

- The heap holds exactly the queues of the map, and each of them is nonempty.
- The size equals the sum of the queue sizes.
- A queue holds an item at most once, and its order is the order of first addition.
- The heap order uses the rank map stored by the last `rankBy`; a rank map changed by the caller without a new `rankBy` leaves the heap order as it was.

## Termination

Each step is a finite sequence of map, set and heap operations; none loops.

## Complexity

Let k be the number of keys with a pending item and n the number of pending items.

- `enqueue`: O(1) when the key has a queue, O(log k) when the item admits a queue.
- `dequeue`: O(1) when the taken item leaves its queue nonempty, O(log k) when it empties the queue.
- `remove`: O(1) when the queue stays nonempty, O(k) when it empties a queue that is not the head, O(log k) when it empties the head queue.
- `rankBy`: O(k log k).
- `pendingItems`: O(n).
- Storage: O(n).

Each heap comparison reads two ranks. A `dequeue` that leaves its queue nonempty reads none.
