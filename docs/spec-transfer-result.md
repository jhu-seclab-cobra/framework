# Transfer completion

## Problem

Given a normal kind, an exceptional kind and the ways a transfer can finish, construct its [result](design-transfer-result.md#class--type-specifications). A caller must distinguish infeasible input from completed work even when neither has a successor.

## Steps

1. Choose distinct normal and exceptional kinds for the family of results.
2. For infeasible input, return the empty set with the completion flag clear.
3. For completed work without a successor, return the empty set with the flag set.
4. For normal completion, return the normal kind alone or with the exceptional kind when both are possible. Clear the flag.
5. For completion with successors but no normal continuation, call `noNormal`. It rejects an empty set or a set containing the normal kind. Otherwise retain a snapshot of the supplied kinds in iteration order and clear the flag.

## Invariants

- Only completed work without a successor sets the flag.
- The set and the flag determine equality. Iteration order affects the printed order only.
- Changes to the supplied set after construction leave the result unchanged.

## Termination

The fixed results require no loop. Construction from a finite set ends after checking membership and copying its elements once.

## Complexity

The four fixed results take O(1) time and space to construct. For n supplied kinds with constant-time hashing and equality, a snapshot takes O(n) expected time and O(n) space, plus one membership test on the input set. Equality and hashing take O(n) expected time and O(1) extra space. Rendering takes time and space proportional to the text produced, excluding the cost of rendering each kind.
