package edu.jhu.cobra.framework

// Design: docs/design-active-frames.md#activeframef-k

/**
 * One open evaluation of a depth-first search that numbers its evaluations in the order they open. A frame has an
 * [index] and a [lowlink], and records the frames that read it in [readers] and, per output key, in [outputReaders].
 * A caller extends this class with the data of its evaluation and keeps the frames in an [ActiveFrames]. Frames
 * compare by identity.
 *
 * @param F The caller's frame type, the class that extends this one.
 * @param K The type of an output key, compared by `equals`.
 * @param index The position of the frame in the order the evaluations opened.
 */
public open class ActiveFrame<F : ActiveFrame<F, K>, K : Any>(
    public val index: Int,
) {
    /** The smallest lowlink of this frame and of the frames it has read; it starts at [index]. */
    public var lowlink: Int = index

    /** The frames that read this frame as a whole, in the order they first read it. */
    public val readers: MutableSet<F> = LinkedHashSet()

    /** The frames that read the output under each key of this frame, in the order they first read it. */
    public val outputReaders: MutableMap<K, MutableSet<F>> = HashMap()
}
