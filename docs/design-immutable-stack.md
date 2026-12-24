# Immutable stack

## Design Overview

The public value class `edu.jhu.cobra.framework.ImmutableStack<E>` in module `framework` is a stack whose operations return a new stack and leave the receiver unchanged. A caller that carries a stack along a path, and shares the stack of a prefix between paths, uses it in place of a mutable stack that each path would copy. Each `push` and `pop` copies the elements, so they cost time proportional to the size of the stack; sharing and comparison need no defensive copy.

The class holds no domain type: the element type is a parameter. Two stacks are equal when they hold equal elements in the same order, and their hash codes agree.

## Class / Type Specifications

### `ImmutableStack<E>`

Code: `ImmutableStack.kt`

The class has no public constructor; `ImmutableStack.empty<E>()` gives the stack with no element.

| Member | Input and behavior | Output |
|---|---|---|
| `push(element: E)` | Returns a stack with `element` on top of the receiver. | `ImmutableStack<E>` |
| `pop()` | Returns the receiver without its top element. | `ImmutableStack<E>` |
| `top` | The top element. | `E?`, null on the empty stack |
| `size` | The number of elements. | `Int` |
| `isEmpty` | Whether the stack holds no element. | `Boolean` |

`top` cannot tell a null element from the empty stack, so a caller with nullable elements reads `isEmpty` first.

## Exception / Error Types

`pop()` on the empty stack throws `IllegalStateException`; a caller checks `isEmpty` first when the empty case is possible.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.ImmutableStack

val base = ImmutableStack.empty<String>().push("outer")
val inner = base.push("inner")
check(inner.top == "inner" && base.top == "outer")
check(inner.pop() == base)
```
