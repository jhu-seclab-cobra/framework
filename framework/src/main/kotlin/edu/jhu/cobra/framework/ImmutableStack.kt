package edu.jhu.cobra.framework

// Design: docs/design-immutable-stack.md#immutablestacke

/**
 * A stack whose operations return a new stack and leave the receiver unchanged. Two stacks are equal when they
 * hold equal elements in the same order. Each [push] and [pop] copies the elements.
 *
 * @param E The element type.
 */
@JvmInline
public value class ImmutableStack<E> private constructor(
    private val elements: List<E>,
) {
    /** Returns a stack with [element] on top. */
    public fun push(element: E): ImmutableStack<E> = ImmutableStack(elements + element)

    /**
     * Returns the stack without its top element.
     *
     * @throws IllegalStateException if the stack is empty.
     */
    public fun pop(): ImmutableStack<E> {
        check(elements.isNotEmpty()) { "Cannot pop an empty stack" }
        return ImmutableStack(elements.dropLast(1))
    }

    /** The top element, or null on the empty stack. */
    public val top: E? get() = elements.lastOrNull()

    /** Whether the stack holds no element. */
    public val isEmpty: Boolean get() = elements.isEmpty()

    /** The number of elements. */
    public val size: Int get() = elements.size

    public companion object {
        /** Returns the stack with no element. */
        public fun <E> empty(): ImmutableStack<E> = ImmutableStack(emptyList())
    }
}
