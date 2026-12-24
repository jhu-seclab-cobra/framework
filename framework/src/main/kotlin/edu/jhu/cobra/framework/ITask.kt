package edu.jhu.cobra.framework

// Design: docs/design.md#itask

/**
 * A unit of work that a worker performs.
 *
 * The dispatch key [uid] selects the registered worker; tasks can share one key.
 */
public interface ITask {
    /**
     * Dispatch key: a license name and a set of properties.
     *
     * @property license The license name; [WorkLicense.getTaskID] takes it from the license class's `Class.name`.
     * @property props The set of properties describing the task.
     */
    public data class ID(
        val license: String,
        val props: Set<String>,
    )

    /** The dispatch key of the task; several tasks can share it. */
    public val uid: ID
}
