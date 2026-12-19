/*
 * Unit tests for [IDispatcher.dispatch] with a fallback task identifier.
 *
 * - `dispatch with fallback returns primary worker when registered`: primary wins over fallback
 * - `dispatch with fallback returns fallback worker when primary is absent`: miss falls back
 * - `dispatch with fallback returns null when neither is registered`: both absent returns null
 * - `dispatch with fallback delegates each lookup to dispatch`: override sees one or two lookups
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class IDispatcherFallbackTest {
    private val primaryId = ITask.ID("Primary", emptySet())
    private val fallbackId = ITask.ID("Fallback", emptySet())

    @Test
    fun `dispatch with fallback returns primary worker when registered`() {
        val dispatcher = AbcDispatcher<TestTask, TestResult>()
        val primary = TestWorker()
        val fallback = TestWorker()
        dispatcher.register(primaryId, primary)
        dispatcher.register(fallbackId, fallback)
        assertSame(primary, dispatcher.dispatch(primaryId, fallbackId))
    }

    @Test
    fun `dispatch with fallback returns fallback worker when primary is absent`() {
        val dispatcher = AbcDispatcher<TestTask, TestResult>()
        val fallback = TestWorker()
        dispatcher.register(fallbackId, fallback)
        assertSame(fallback, dispatcher.dispatch(primaryId, fallbackId))
    }

    @Test
    fun `dispatch with fallback returns null when neither is registered`() {
        val dispatcher = AbcDispatcher<TestTask, TestResult>()
        assertNull(dispatcher.dispatch(primaryId, fallbackId))
    }

    @Test
    fun `dispatch with fallback delegates each lookup to dispatch`() {
        val lookups = mutableListOf<ITask.ID>()
        val fallback = TestWorker()
        val dispatcher =
            object : IDispatcher<TestWorker> {
                private val workers = mutableMapOf(fallbackId to fallback)

                override fun dispatch(forTask: ITask.ID): TestWorker? {
                    lookups.add(forTask)
                    return workers[forTask]
                }

                override fun register(
                    forTask: ITask.ID,
                    toWorker: TestWorker,
                    mode: RegisterMode,
                ) {
                    workers[forTask] = toWorker
                }
            }

        assertSame(fallback, dispatcher.dispatch(primaryId, fallbackId))
        assertEquals(listOf(primaryId, fallbackId), lookups)

        lookups.clear()
        val primary = TestWorker()
        dispatcher.register(primaryId, primary)
        assertSame(primary, dispatcher.dispatch(primaryId, fallbackId))
        assertEquals(listOf(primaryId), lookups)
    }
}
