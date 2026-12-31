package edu.jhu.cobra.framework

import java.util.TreeMap

// Design: docs/design-active-frames.md#activeframesf-k

/**
 * The stack of open evaluations of a depth-first search, registered under their indices. A frame read by another
 * frame lowers the reader's lowlink and records the reader; the frames at or above the index of a root form its
 * group, which [closeGroup] closes by re-evaluating a frame, parking the group or publishing it. The caller numbers
 * the frames with [nextIndex], calls [complete] when an evaluation ends and serializes access.
 *
 * @param F The caller's frame type.
 * @param K The type of an output key of a frame.
 */
public open class ActiveFrames<F : ActiveFrame<F, K>, K : Any> {
    private val indices = TreeMap<Int, F>()
    private var completed = 0

    /** The index of the next frame the caller opens; the stack never changes it. */
    public var nextIndex: Int = 0

    /** Registers [frame] under its index, replacing the frame registered under that index. */
    public open fun add(frame: F) {
        indices[frame.index] = frame
    }

    /** Removes the frame registered under the index of [frame], whichever instance it is; does nothing when none is. */
    public open fun remove(frame: F) {
        indices.remove(frame.index)
    }

    /** True when [frame] itself is the frame registered under its index. */
    public fun isRegistered(frame: F): Boolean = indices[frame.index] === frame

    /** The registered frames in increasing index order, as a view that follows the stack. */
    public fun values(): Collection<F> = indices.values

    /**
     * A new list of the registered frames whose index is at least the index of [root], in increasing index order.
     * [root] need not be registered. Later changes of the stack leave the list unchanged.
     */
    public fun group(root: F): List<F> = indices.tailMap(root.index, true).values.toList()

    /**
     * The frame at which a chain of lowlinks from [frame] ends: [frame] when its lowlink is its index, otherwise the
     * root of the registered frame under its lowlink.
     *
     * @throws NoSuchElementException if no frame is registered under a lowlink the chain reaches.
     */
    public fun root(frame: F): F {
        var root = frame
        while (root.lowlink != root.index) root = indices.getValue(root.lowlink)
        return root
    }

    /**
     * Records that [reader] read [supplier]: lowers the lowlink of [reader] to that of [supplier] when it is smaller
     * and adds [reader] to the readers of [supplier], or to those of its [output] key when [output] is not null.
     * Neither frame needs to be registered.
     */
    public fun read(
        supplier: F,
        reader: F,
        output: K? = null,
    ) {
        reader.lowlink = minOf(reader.lowlink, supplier.lowlink)
        if (output == null) {
            supplier.readers += reader
        } else {
            supplier.outputReaders.getOrPut(output) { LinkedHashSet() }.add(reader)
        }
    }

    /**
     * Gives [frame] the next [ActiveFrame.completion] position when it has none; a later call leaves the position. The
     * caller calls it when an evaluation of the frame ends, so that a frame comes after the frames it read.
     */
    public fun complete(frame: F) {
        if (frame.completion == Int.MAX_VALUE) frame.completion = completed++
    }

    /**
     * True when a reader of [frame], whole or of one output, has an index below [index] and is registered. A reader
     * that left the stack, or whose index now holds another frame, does not count.
     */
    public fun hasLiveReaderBefore(
        frame: F,
        index: Int,
    ): Boolean =
        frame.readers.any { it.index < index && isRegistered(it) } ||
            frame.outputReaders.values.any { readers -> readers.any { it.index < index && isRegistered(it) } }

    /**
     * Removes, from each registered frame in increasing index order, every reader whose index is at least [index],
     * registered or not, and removes each output entry that the removal leaves without readers.
     */
    public fun dropReadersFrom(index: Int) {
        indices.values.forEach { frame ->
            frame.readers.removeAll { it.index >= index }
            frame.outputReaders.values.removeAll { readers ->
                readers.removeAll { it.index >= index }
                readers.isEmpty()
            }
        }
    }

    /**
     * Closes the group of [root] on one read of it, and returns the result of the one callback it chooses. When some
     * member satisfies [hasChange] it returns `reevaluate` of one such member; otherwise, when some member satisfies
     * [isWaiting], `park` of the group; otherwise `publish` of the group. The group is in increasing index order.
     *
     * The closes of [root] re-evaluate the changed members in passes in increasing [ActiveFrame.completion] order: the
     * chosen member has the smallest position after that of the member the last close of [root] chose, or the smallest
     * position of all when none comes after it. A close that finds no change ends the pass.
     */
    public inline fun <R> closeGroup(
        root: F,
        hasChange: (F) -> Boolean,
        isWaiting: (F) -> Boolean,
        reevaluate: (F) -> R,
        park: (List<F>) -> R,
        publish: (List<F>) -> R,
    ): R {
        val group = group(root)
        val next = nextInPass(root, group.filter(hasChange))
        return when {
            next != null -> reevaluate(next)
            group.any(isWaiting) -> park(group)
            else -> publish(group)
        }
    }

    /** The member of [changed] the pass of [root] takes next, recorded as its last choice; null when it is empty. */
    @PublishedApi
    internal fun nextInPass(
        root: F,
        changed: List<F>,
    ): F? {
        val next =
            changed.filter { it.completion > root.chosen }.minByOrNull { it.completion }
                ?: changed.minByOrNull { it.completion }
        root.chosen = next?.completion ?: -1
        return next
    }
}
