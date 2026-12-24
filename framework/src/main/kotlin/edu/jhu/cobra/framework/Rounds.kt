package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.storage.InterpretationStorage
import edu.jhu.cobra.commons.graph.storage.ReferenceEnumeration
import edu.jhu.cobra.commons.graph.storage.WriteBuffer

// Design: docs/design-rounds.md#interpretationstoragerunroundsreferences-records-beforeround-traverse-grow-retire-t

/**
 * Runs [traverse] in rounds on this storage until a round leaves [grow] false, and returns the result of that
 * last round. All rounds write into one outer buffer, which commits after the last round and is discarded when an
 * exception ends the run earlier. Per round, in order:
 * 1. [beforeRound] runs; an exception ends the run.
 * 2. A round buffer opens, and each of [records] opens a round.
 * 3. [traverse] runs and the round buffer commits.
 * 4. [grow] runs on the result. False means the result is stable and ends the run; true starts the next round.
 * 5. Each of [records] closes its round, keeping its actions when the result is stable and running them
 *    otherwise, and also when [traverse] or [grow] threw. A round buffer still open is discarded.
 * 6. After a round that is not stable, [retire] receives the committed round buffer.
 *
 * A stable round commits before [grow] runs, so [grow] sees the writes of its own round.
 *
 * @param T The result of one traversal.
 * @param references Names what the buffers' records refer to; null opens plain buffers.
 * @param records The nested rollbacks that open and close with each round.
 * @param beforeRound Runs at the start of each round, to check cancellation and reset the per-round inputs.
 * @param traverse One traversal of the round.
 * @param grow True when the result of a round differs from what the next round must take as input.
 * @param retire Receives the committed buffer of a round that is not stable, before the next round.
 */
public fun <T> InterpretationStorage.runRounds(
    references: ReferenceEnumeration?,
    records: List<NestedRollback>,
    beforeRound: () -> Unit,
    traverse: () -> T,
    grow: (T) -> Boolean,
    retire: (WriteBuffer) -> Unit,
): T {
    val outer = references?.let { openBuffer(it) } ?: openBuffer()
    try {
        val result = roundsUntilStable(records, beforeRound, traverse, grow, retire)
        outer.commit()
        return result
    } finally {
        if (outer.state == WriteBuffer.State.OPEN) outer.discard()
    }
}

private fun <T> InterpretationStorage.roundsUntilStable(
    records: List<NestedRollback>,
    beforeRound: () -> Unit,
    traverse: () -> T,
    grow: (T) -> Boolean,
    retire: (WriteBuffer) -> Unit,
): T {
    while (true) {
        beforeRound()
        val round = openBuffer()
        records.forEach(NestedRollback::open)
        var stable = false
        try {
            val result = traverse()
            round.commit()
            stable = !grow(result)
            if (stable) return result
        } finally {
            records.forEach { it.close(keep = stable) }
            if (round.state == WriteBuffer.State.OPEN) round.discard()
        }
        retire(round)
    }
}
