# Bounded history entry

## Problem

A [bounded history](design-history.md) holds the edges an element was entered through. Entering one more edge must keep at most `depth` edges, and a history that dropped an edge must never claim to hold the whole path again.

## Steps

Let `entered` be the history's edges followed by the new edge.

1. Reject a `depth` below 1.
2. If the history is truncated or `entered` holds more than `depth` edges, return `truncated` of the last `depth` edges of `entered`.
3. Otherwise return `whole(entered)`.

## Invariants

- A history built by `enter` holds at most `depth` edges.
- Entering through a truncated history gives a truncated history at every depth.
- The edges of the result are the last edges of the entered path, in entry order.

## Termination

`enter` copies at most `depth + 1` edges and calls one function once.

## Complexity

Time and space are O(depth) per entry. A chain of n entries costs O(n * depth) in total and keeps O(depth) edges per history.

## Edge Cases

- Depth 1: the first entry gives a whole history of one edge; every later entry gives a truncated history of the new edge alone.
- A truncated history entered at a larger depth than it was built with stays truncated and holds its edges plus the new one, up to the new depth; a caller keeps one depth per chain.
