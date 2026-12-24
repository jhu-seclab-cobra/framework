package edu.jhu.cobra.framework

// Design: docs/design-live-counts.md#livecounto--any

/**
 * The live count of one scope in [LiveCounts] and the owner that waits for it to reach zero. A caller extends the
 * class to name its count type; its members are final.
 *
 * @param O The owner type.
 */
public open class LiveCount<O : Any> {
    /** The units of work live in the scope; never negative. */
    public var count: Int = 0

    /** The owner marked as affected whenever [count] changes; null for a scope nobody waits on. */
    public var owner: O? = null
}
