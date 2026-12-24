# Bounded history

## Design Overview

The public interface `edu.jhu.cobra.framework.BoundedHistory<E>` and the extension function `enter` in module `framework` keep the edges an element was entered through, up to a depth the caller fixes. The caller supplies the edge type, the depth and the types that hold a history. [Bounded history entry](spec-history.md) defines the entry rule.

## Class / Type Specifications

### `BoundedHistory<E>`

Code: `BoundedHistory.kt`

| Member | Meaning |
|---|---|
| `edges: List<E>` | The edges in the order they were entered. A history built by `enter` holds at most `depth` edges. |
| `isTruncated: Boolean` | True once older edges were dropped. The default is false; a type for a truncated history overrides it. |

A caller implements the interface with one type for each kind of history it needs: a history with no edge, a history whose edges all fit the depth and a history that dropped older edges. The interface fixes no constructor; `enter` builds the result through the two functions its caller passes.

## Function Specifications

### `H.enter(edge: E, depth: Int, whole: (List<E>) -> H, truncated: (List<E>) -> H): H`

For `H : BoundedHistory<E>`. Returns `whole(entered)` while every entered edge fits `depth`, otherwise `truncated` of the last `depth` entered edges, where `entered` is `edges` followed by `edge`.

| Input | Constraint |
|---|---|
| `edge` | Any value of `E`. |
| `depth` | At least 1. |
| `whole`, `truncated` | Pure functions of the list they receive; `enter` calls exactly one of them. |

For m input edges the first copy holds m + 1 edges. Truncation copies at most `depth` edges.

## Exception / Error Types

`enter` throws `IllegalArgumentException` when `depth` is below 1.

## Caller Examples

```kotlin
import edu.jhu.cobra.framework.BoundedHistory
import edu.jhu.cobra.framework.enter

sealed interface Trail : BoundedHistory<String> {
    data object Empty : Trail {
        override val edges: List<String> = emptyList()
    }

    data class Whole(override val edges: List<String>) : Trail

    data class Cut(override val edges: List<String>) : Trail {
        override val isTruncated: Boolean get() = true
    }
}

val trail = Trail.Empty.enter("a", 2, Trail::Whole, Trail::Cut)
    .enter("b", 2, Trail::Whole, Trail::Cut)
    .enter("c", 2, Trail::Whole, Trail::Cut)
check(trail == Trail.Cut(listOf("b", "c")))
```
