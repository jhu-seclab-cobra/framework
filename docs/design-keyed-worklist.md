# Keyed worklist

## Design Overview

The public classes `edu.jhu.cobra.framework.KeyedWorklist<K, W, S>` and `WorkSlot<W>` in module `framework` keep pending units of work under keys, in FIFO queues the caller owns. A second arrival under a key adds no unit. [Keyed enqueue and take](spec-keyed-worklist.md) defines the steps. [Live counts](design-live-counts.md) tracks how many units are live per scope.

The caller supplies the key type, the unit type, the slot type, the admission decision and the queues. The class holds no queue, makes no admission decision and names no domain.

## Class / Type Specifications

### `WorkSlot<W : Any>(work: W?)`

Code: `WorkSlot.kt`

An open class with one member, `var work: W?`. A slot holds one unit in a queue. Setting `work` to null retires the slot. A caller extends it to name its slot type.

### `KeyedWorklist<K : Any, W : Any, S : WorkSlot<W>>(keyOf: (W) -> K, newSlot: (W) -> S)`

Code: `KeyedWorklist.kt`

| Member | Meaning |
|---|---|
| `pending: MutableMap<K, W>` | The pending unit of each key. A unit is pending from its enqueue until it is taken. A caller that moves a unit out of its queue by other means updates the map itself. |
| `enqueue(key, queue, onDuplicate, admit): Boolean` | Inline. For a pending key, calls `onDuplicate` with the pending unit and returns false. For a new key, calls `admit` once. A null result returns false without adding a slot. Otherwise marks the unit pending, appends its slot to `queue` and returns true. |
| `take(queue): W?` | Returns the first unit of `queue` whose slot is not retired and retires that slot. Ends the pending state of the unit under `keyOf(unit)`. |

`keyOf` is read when a unit is taken. `newSlot` builds the slot of each added unit; its caller may keep the slot in a field of the unit, which lets the caller retire the slot later.

## Exception / Error Types

`take` throws `IllegalStateException` when the unit it takes is not the pending unit of its key.

## Cost

One map lookup per `enqueue`, plus one map write, one slot and one queue append for an added unit. `take` costs one queue removal per slot it passes and one map removal. `enqueue` is inline, so the two function parameters allocate nothing.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.KeyedWorklist
import edu.jhu.cobra.framework.WorkSlot

class Job(val key: String)

class JobSlot(work: Job?) : WorkSlot<Job>(work)

val worklist = KeyedWorklist<String, Job, JobSlot>({ it.key }, ::JobSlot)
val queue = ArrayDeque<JobSlot>()
worklist.enqueue("a", queue, onDuplicate = {}, admit = { Job("a") })
val duplicate = worklist.enqueue("a", queue, onDuplicate = {}, admit = { Job("a") })
check(!duplicate && queue.size == 1)
check(worklist.take(queue)?.key == "a")
```
