# Active frames

## Design Overview

- **Classes**: `ActiveFrame<F : ActiveFrame<F, K>, K : Any>`, `ActiveFrames<F : ActiveFrame<F, K>, K : Any>`
- **Relationships**: A caller extends `ActiveFrame` with the data of one open evaluation and extends `ActiveFrames` with the data of the whole stack, passing its frame class as `F` and its output key class as `K`. `ActiveFrames` registers the frames of its stack under their indices. [Dependency tables](design-tables.md) re-evaluate entries that read each other until none is stale; `ActiveFrames` tracks the evaluations that are still open while a depth-first search runs, and decides when a group of them is closed.
- **Abstract**: None; both classes are open and carry no abstract member.
- **Exceptions**: `NoSuchElementException` from `root` when no frame is registered under a lowlink the chain reaches.
- **Dependency roles**: Data holder: `ActiveFrame`. Data holder and orchestrator of the group close: `ActiveFrames`. The caller supplies the frame data, the output keys, the three actions of the close and serializes access.

The public classes `edu.jhu.cobra.framework.ActiveFrame` and `edu.jhu.cobra.framework.ActiveFrames` in module `framework` keep the open evaluations of a depth-first search that numbers its evaluations in the order they open, in the way of Tarjan's search for strongly connected components. A frame has an index and a lowlink; a read of another open frame lowers the reader's lowlink and records the reader; the frames at or above the index of a root are its group. `closeGroup` decides whether a group is re-evaluated, parked or published. The classes hold no rule about what an evaluation, a key or a publication is. [Active frame stack](spec-active-frames.md) specifies the steps.

## Class / Type Specifications

### `ActiveFrame<F, K>`

Code: `ActiveFrame.kt`

**Responsibility:** Holds the index, the lowlink and the readers of one open evaluation.

**State:** `index`, fixed at construction. `lowlink`, equal to `index` at the start. `readers`, an insertion-ordered set of the frames that read this frame as a whole. `outputReaders`, a map from an output key to an insertion-ordered set of the frames that read that output. Both start empty. The class does not override `equals` or `hashCode`, so frames compare by identity.

### `ActiveFrames<F, K>`

Code: `ActiveFrames.kt`

**Responsibility:** Registers the open frames under their indices, finds the group and the root of a frame, records reads and closes a group.

**State:** `nextIndex`, a mutable integer that starts at 0 and that the class never changes. The registry, a sorted map from index to frame; it starts empty.

| Member | Behavior | Output |
|---|---|---|
| `nextIndex` | The index of the next frame; the caller takes `nextIndex++` when it creates a frame. | `Int` |
| `add(frame)` | Open. Registers `frame` under `frame.index`, replacing the frame there. | none |
| `remove(frame)` | Open. Removes the frame registered under `frame.index`, whichever instance it is; does nothing when none is. | none |
| `isRegistered(frame)` | True when the frame registered under `frame.index` is `frame` itself. | `Boolean` |
| `values()` | The registered frames in increasing index order, as a view that follows the stack. | `Collection<F>` |
| `group(root)` | The registered frames with an index of at least `root.index`, in increasing index order, as a new list. | `List<F>` |
| `root(frame)` | The frame at the end of the lowlink chain of `frame`. | `F` |
| `read(supplier, reader, output)` | Lowers `reader.lowlink` to the smaller of the two lowlinks and records `reader` in `supplier.readers`, or in the set of `output` in `supplier.outputReaders` when `output` is not null. | none |
| `hasLiveReaderBefore(frame, index)` | True when a registered reader of `frame`, whole or of one output, has an index below `index`. | `Boolean` |
| `dropReadersFrom(index)` | Removes every reader with an index of at least `index` from each registered frame, and each output entry left empty. | none |
| `closeGroup(root, hasChange, isWaiting, reevaluate, park, publish)` | Inline. Reads `group(root)` once and returns `reevaluate` of the first member with a change, else `park` of the group when a member is waiting, else `publish` of the group. | `R` |

A subclass overrides `add` and `remove` to keep its own indexes beside the registry and calls the library function for the registration.

## Exception / Error Types

`root` throws `NoSuchElementException` when a lowlink it reaches names no registered frame. `closeGroup` propagates callback failures. `read` accepts unregistered frames and `remove` ignores an absent index.

## Cost

`add`, `remove`, `isRegistered` and the lookup inside `root` cost time logarithmic in the number of registered frames. `group` costs that time plus the size of the group, and `root` costs that time for each step of the chain. `read` costs constant time. `hasLiveReaderBefore` costs one registry lookup per reader. `dropReadersFrom` visits each registered frame and each reader entry once. `closeGroup` reads the group once and keeps no other collection. The classes add no wrapper object per frame, per reader or per call.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.ActiveFrame
import edu.jhu.cobra.framework.ActiveFrames

class Call(index: Int, val name: String) : ActiveFrame<Call, String>(index) {
    var changed = false
}

val stack = ActiveFrames<Call, String>()
val frames = listOf("a", "b", "c").map { Call(stack.nextIndex++, it).also(stack::add) }
stack.read(supplier = frames[0], reader = frames[2])
check(stack.root(frames[2]) === frames[0])
frames[1].changed = true
val next = stack.closeGroup(
    frames[0],
    hasChange = { it.changed },
    isWaiting = { false },
    reevaluate = { "again ${it.name}" },
    park = { "park" },
    publish = { group -> "publish ${group.size}" },
)
check(next == "again b")
```
