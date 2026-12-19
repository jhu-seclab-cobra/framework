# Reuse correspondence

## Problem

Input: stored inputs `S` and given inputs `G`, each a map from index to input. Output: the destination map `D` from each stored input to the given input at the same index, or none. Correctness: `D` exists exactly when `S` and `G` have the same indices, equal stored inputs meet equal given inputs, and different stored inputs meet different given inputs. Then `D` is a bijection between the distinct stored inputs and the distinct given inputs.

## Steps

1. Let `D` be an empty map.
2. For each index `i` and stored input `s` in `S`:
   1. If `G` has no input at `i`, return none.
   2. Let `g` be `G[i]`. If `D` already maps `s` to a value other than `g`, return none; otherwise set `D[s] = g`.
3. If `S` and `G` differ in size, return none.
4. If two stored inputs map to the same given input in `D`, return none.
5. Return `D`.

## Invariants

- Before each iteration of step 2, `D` maps each stored input seen so far to the given input of every index where it occurred.
- Step 3 with step 2.1 gives equal index sets: each index of `S` is in `G` and no more.

## Termination

Step 2 visits each entry of `S` once.

## Complexity

With n entries in `S`, the steps take O(n) expected time with hashed inputs and O(n) space for `D`.

## Reuse by key

`record` keeps the first entry of a key, so the result `find` reuses is the earliest recorded one. A round of the [nested rollback](spec-rollback.md) that closes without keeping removes the entries first recorded in it, and leaves the entries recorded before it opened.
