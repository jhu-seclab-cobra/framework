package edu.jhu.cobra.framework

// Design: docs/design-transfer-result.md#transferresultk--any

/**
 * The continuation kinds of a transfer and whether it completed without a successor.
 * Equality and hashing use [continuations] and [completesWithoutSuccessor].
 *
 * @param K A kind with stable equality and hash code.
 */
public class TransferResult<K : Any> private constructor(
    /** The kinds by which the transfer continues, in the order supplied by the caller. */
    public val continuations: Set<K>,
    /** True only for completed work with no successor. */
    public val completesWithoutSuccessor: Boolean = false,
    private val isApplied: Boolean = false,
) {
    public override fun equals(other: Any?): Boolean =
        other is TransferResult<*> && other.continuations == continuations &&
            other.completesWithoutSuccessor == completesWithoutSuccessor

    public override fun hashCode(): Int = 31 * continuations.hashCode() + completesWithoutSuccessor.hashCode()

    /** Names the normal and empty results and lists the kinds of every other completed transfer. */
    public override fun toString(): String = when {
        isApplied -> "APPLIED"
        completesWithoutSuccessor -> "NO_CONTINUATION"
        continuations.isEmpty() -> "BOTTOM"
        else -> "completed$continuations"
    }

    /**
     * Supplies results for one [normal] kind and one [exceptional] kind.
     *
     * @throws IllegalArgumentException if the two kinds are equal.
     */
    public class Factory<K : Any>(private val normal: K, exceptional: K) {
        init {
            require(normal != exceptional) { "Normal and exceptional continuations must differ" }
        }

        /** Only the normal continuation is possible. */
        public val applied: TransferResult<K> = TransferResult(setOf(normal), isApplied = true)

        /** Infeasible input has no successor and completes no work. */
        public val bottom: TransferResult<K> = TransferResult(emptySet())

        /** The work completed without reaching a successor. */
        public val noContinuation: TransferResult<K> = TransferResult(emptySet(), completesWithoutSuccessor = true)

        /** Both normal and exceptional continuations are possible. */
        public val mayRaise: TransferResult<K> = TransferResult(setOf(normal, exceptional))

        /**
         * Returns a completed transfer with a snapshot of the supplied [continuations].
         *
         * @throws IllegalArgumentException if [continuations] is empty or includes the normal kind.
         */
        public fun noNormal(continuations: Set<K>): TransferResult<K> {
            require(continuations.isNotEmpty() && normal !in continuations) {
                "Expected nonempty continuations without $normal, got $continuations"
            }
            return TransferResult(continuations.toSet())
        }
    }
}
