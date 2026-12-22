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
- Stabilization refreshes only stale entries. Explicit refresh and the initial evaluation of a solve can also evaluate an unchanged entry.
- The first read of each entry in an evaluation fixes its clock value, so a growth between two reads of one evaluation leaves that evaluation stale.
- The call stack of one evaluation never holds more evaluations than the nesting limit; the evaluations nest in the order of the reads that start them, so the results equal those of a stack with no limit.

## Termination

A solve terminates if there are finitely many entries, each grows finitely often, each update terminates and a refresh clears staleness in the absence of further growth. After the last growth, each refresh of a stale entry clears its staleness and none becomes stale again.

## Complexity

Each read reports to the observer if present, checks the evaluation count and refreshes an unevaluated entry. With a running reader, it advances the clock and records the first read time for that dependence. Each round of step 5 calls `tarjanScc` once and repeatedly checks each component for stale entries. A round can refresh the same entry more than once. A hand-off to a new thread costs one thread start and join, and the stack depth is at most the nesting limit per thread.
