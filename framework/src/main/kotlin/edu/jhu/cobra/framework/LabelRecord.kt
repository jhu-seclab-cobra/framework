package edu.jhu.cobra.framework

import edu.jhu.cobra.commons.graph.poset.Label

// Design: docs/design-label-record.md#labelrecordv--any-d--any

/**
 * Records a value once per label, with a check for repeated declarations among the values it records.
 * A [fork] reads this record and keeps every later record to itself, so a caller can drop what it recorded
 * by dropping the fork. A caller serializes access to each instance.
 *
 * @param V The type of the value a label records.
 * @param D The type of a declaration that a recorded value can repeat.
 */
public class LabelRecord<V : Any, D : Any> private constructor(
    private val parent: LabelRecord<V, D>?,
) {
    /** Creates an empty record with no parent. */
    public constructor() : this(null)

    private val recorded = HashMap<Label, V>()
    private val repeated = HashSet<D>()

    /** The number of labels recorded by this record, those of its parents excluded. */
    public val size: Int get() = recorded.size

    /** True when this record or one of its parents holds a repeated declaration. */
    public val hasRepeated: Boolean
        get() = repeated.isNotEmpty() || parent?.hasRepeated == true

    /** A record that reads this one and keeps its own records apart. */
    public fun fork(): LabelRecord<V, D> = LabelRecord(this)

    /** The value recorded for [label] here or in a parent; null for a label never recorded. */
    public operator fun get(label: Label): V? = recorded[label] ?: parent?.get(label)

    /** True when a value recorded here or in a parent repeated [declaration]. */
    public fun isRepeated(declaration: D): Boolean = declaration in repeated || parent?.isRepeated(declaration) == true

    /**
     * Records [value] for [label] unless this record or a parent already holds it. When [value] is new,
     * [repeatedIn] names the declaration it repeats, if any, and the record keeps that declaration.
     *
     * @param repeatedIn The declaration [value] repeats among the values it follows, or null.
     * @return [label].
     * @throws IllegalStateException if [label] is already recorded with another value.
     */
    public fun record(
        label: Label,
        value: V,
        repeatedIn: (V) -> D?,
    ): Label {
        val previous = parent?.get(label) ?: recorded.putIfAbsent(label, value)
        check(previous == null || previous == value) {
            "Label ${label.core} is recorded with $previous, not with $value"
        }
        if (previous == null) repeatedIn(value)?.let(repeated::add)
        return label
    }
}

/**
 * The declaration a [subject] repeats among the earlier [edges] that lead to it: the declaration of [subject]
 * when it equals the declaration of the target of an edge before the last one, null otherwise. A history of
 * fewer than two edges repeats nothing. At most one [declarationOf] call per edge runs.
 *
 * @param subject The element the last edge leads to.
 * @param edges The edges that lead to [subject], in entry order.
 * @param targetOf The element an edge leads to.
 * @param declarationOf The declaration of an element.
 */
public fun <K, E, D : Any> repeatedDeclaration(
    subject: K,
    edges: List<E>,
    targetOf: (E) -> K,
    declarationOf: (K) -> D,
): D? {
    if (edges.size < 2) return null
    val declaration = declarationOf(subject)
    return declaration.takeIf { (0 until edges.lastIndex).any { declarationOf(targetOf(edges[it])) == declaration } }
}
