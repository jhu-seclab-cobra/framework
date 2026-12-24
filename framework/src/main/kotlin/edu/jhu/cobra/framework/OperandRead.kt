package edu.jhu.cobra.framework

// Design: docs/design-operand-read.md#class--type-specifications

/** The result of one operand query with payload type [T]. */
public sealed interface OperandRead<out T> {
    /** A delivered [value], which may be null when [T] permits it. */
    public data class Value<T>(public val value: T) : OperandRead<T>

    /** The optional input was omitted. */
    public data object Missing : OperandRead<Nothing>

    /** The requested binding is absent. */
    public data object Absent : OperandRead<Nothing>

    /** The completed query has no result. */
    public data object Bottom : OperandRead<Nothing>

    /** The query has yet to complete. */
    public data object Pending : OperandRead<Nothing>
}

/** Returns the delivered payload mapped by [transform], or the original case without calling [transform]. */
public inline fun <T, R> OperandRead<T>.mapRead(transform: (T) -> R): OperandRead<R> = when (this) {
    is OperandRead.Value -> OperandRead.Value(transform(value))
    OperandRead.Missing -> OperandRead.Missing
    OperandRead.Absent -> OperandRead.Absent
    OperandRead.Bottom -> OperandRead.Bottom
    OperandRead.Pending -> OperandRead.Pending
}

/**
 * Returns [next] of the delivered payload or of null for [OperandRead.Missing].
 * Pending input stays pending. Absent and bottom inputs give [OperandRead.Bottom] without calling [next].
 */
public inline fun <T, R> OperandRead<T>.thenRead(next: (T?) -> OperandRead<R>): OperandRead<R> = when (this) {
    OperandRead.Pending -> OperandRead.Pending
    OperandRead.Absent, OperandRead.Bottom -> OperandRead.Bottom
    OperandRead.Missing, is OperandRead.Value -> next((this as? OperandRead.Value)?.value)
}

/**
 * Combines the evaluated [left] and [right] reads. Pending takes precedence over absent and bottom inputs.
 * Absent or bottom input gives [OperandRead.Bottom] when neither input is pending.
 * Only a pair of values or missing inputs reaches [finish], with null for each missing input.
 * The result of [finish] is wrapped in [OperandRead.Value].
 */
public inline fun <A, B, R> combineReads(
    left: OperandRead<A>,
    right: OperandRead<B>,
    finish: (A?, B?) -> R,
): OperandRead<R> {
    if (right === OperandRead.Pending) return OperandRead.Pending
    return left.thenRead { first -> right.thenRead { second -> OperandRead.Value(finish(first, second)) } }
}

/**
 * Consumes every query in this finite sequence once, including those after an incomplete query.
 * Any pending query gives [OperandRead.Pending]. Otherwise an absent or bottom input gives [OperandRead.Bottom].
 * On success the list contains the ordered payloads with null for each missing input.
 */
public fun <T> Sequence<OperandRead<T>>.collectReads(): OperandRead<List<T?>> =
    fold<OperandRead<T>, OperandRead<MutableList<T?>>>(OperandRead.Value(ArrayList())) { previous, next ->
        combineReads(previous, next) { values, value -> checkNotNull(values).apply { add(value) } }
    }
