# Combining operand reads

## Problem

Given a finite sequence of independent [read results](design-operand-read.md#class--type-specifications), produce one result that keeps the order of the inputs. Unless iteration throws, consume every query even after a result rules out a list. A later incomplete query can still change the result.

## Steps

1. Start with a delivered empty list.
2. For each query in order, obtain its result once.
3. If either the accumulated result or the new result is `Pending`, keep `Pending` and continue.
4. Otherwise, if either is `Absent` or `Bottom`, keep `Bottom` and continue.
5. Otherwise append the delivered payload, or null for `Missing`, to the list.
6. Return the accumulated result after the last query.

For two independent inputs, apply the same precedence to the pair and pass the two payloads to the caller in order instead of building a list. Either input can supply null for `Missing`. A dependent query runs only when its input supplies a payload or is `Missing`.

## Invariants

- After each prefix, the result is `Pending` exactly when at least one query in that prefix is incomplete.
- With no incomplete query, a single `Absent` or `Bottom` suffices for `Bottom`.
- A delivered list has one position per consumed query, including each missing input.

## Termination

Each iteration consumes one of the remaining queries. An empty sequence returns the initial result. A thrown exception ends evaluation immediately.

## Complexity

For n queries, collection takes O(n) time and O(n) space for one list. Each append takes amortized O(1) time. Combining two reads, mapping one payload or selecting a dependent query takes O(1) time and space. These bounds exclude the work supplied by the caller.
