# Occurrence selection

## Problem

An [occurrence memo](design-occurrence-memo.md) receives records of results and marks of revisits for occurrences, each a site with a label. For one occurrence it answers with the first result recorded, provided that every later record equals it and no revisit was marked; otherwise it answers with no result. The answer for an occurrence does not depend on other occurrences.

## Steps

State: a map from an occurrence to a result or to the invalid marker; an occurrence absent from the map has no entry.

1. `record(occurrence, result)`: if the map has no entry for the occurrence, store the result. Otherwise, if the stored value differs from the result, including the invalid marker, store the invalid marker.
2. `revisit(occurrence)`: store the invalid marker.
3. `get(occurrence)`: return the stored result, or no result for the invalid marker and for no entry.
4. `clear()`: empty the map.

## Invariants

- An entry is a result or the invalid marker, and only `clear` removes an entry.
- An entry that holds the invalid marker holds it until `clear`.
- An entry that holds a result holds the first result recorded and no revisit was marked since.

## Termination

Recording performs a bounded number of map operations. Clearing traverses finite storage.

## Complexity

Each operation is O(1) expected in the hash of the occurrence; `clear` is O(m) for m entries. Storage is O(m).
