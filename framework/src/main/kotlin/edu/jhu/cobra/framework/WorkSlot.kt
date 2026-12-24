package edu.jhu.cobra.framework

// Design: docs/design-keyed-worklist.md#workslotw--anywork-w

/**
 * One place of a unit of work in a FIFO queue of a [KeyedWorklist]. Setting [work] to null retires the slot: taking
 * skips it once and drops it. A caller extends the class to name its slot type and keep its own fields; its members
 * are final.
 *
 * @param W The type of the unit of work.
 * @param work The unit the slot holds, or null once the slot is retired.
 */
public open class WorkSlot<W : Any>(
    public var work: W?,
)
