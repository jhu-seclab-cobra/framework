# Table evaluation

## Problem

Entries of [dependency tables](design-tables.md) grow from the entries they read, and those entries may read the first entry again. Evaluate each entry when it is first read, then evaluate again only the entries whose input grew, until no entry is out of date, with the evaluations and the answers of a call stack with no limit.

## Steps

1. A clock starts at 0 and advances at each recorded read and each stamped growth, so a growth after a read has the later value.
2. `read(entry)` evaluates `entry` by step 4 when it never was. The running entry, when there is one, then records `entry` with the clock value of the read; a later read of the same entry in the same evaluation keeps the first value.
3. An entry is stale when an entry it read grew after the value recorded for that read.
4. To evaluate an entry: when the running evaluations of the current call stack, those of every table on it, number at least the nesting limit, run this step on a new daemon thread and wait for it; otherwise report the refresh, clear what the entry read, run `update` with the entry as the running entry, and, when it returned true, count a growth, stamp the entry with the clock value and call `passOn`.
5. `solveRoot(root)` reports the solve, evaluates `root`, and lists the registered entries in table order, then `root`. While an entry in the list is stale: group the entries into strongly connected components of their dependences with `tarjanScc`, in the order that gives the components an entry reads before the entry; for each component, evaluate its stale entries and repeat until none is stale; list the entries again. Then report the end of the solve.

## Invariants

- An entry is evaluated at its first read and afterwards only while stale or through `refresh`.
- An entry that read no grown entry is not evaluated again.
- The first read of each entry in an evaluation fixes its clock value, so a growth between two reads of one evaluation leaves that evaluation stale.
- The call stack of one evaluation never holds more evaluations than the nesting limit; the evaluations nest in the order of the reads that start them, so the results equal those of a stack with no limit.

## Termination

Each entry's value only grows, so a solve ends when the values are finite and each `update` returns false for an unchanged input. Each round of step 5 evaluates only stale entries, and an entry is stale only after a growth, so the rounds are bounded by the number of growths.

## Complexity

A first read costs one evaluation and one map insert by the caller. Each round of step 5 costs one `tarjanScc` over the registered entries and their dependences, and one evaluation per stale entry. The library adds no work per read beyond the observer call. A hand-off to a new thread costs one thread start and join, and the stack depth is at most the nesting limit per thread.
