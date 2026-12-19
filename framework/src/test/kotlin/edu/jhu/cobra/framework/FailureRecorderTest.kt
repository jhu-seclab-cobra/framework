/*
 * FailureRecorder recording and propagation.
 * - `fail fast rethrows the same exception and calls neither step` checks the fail-fast setting.
 * - `cancellation and interruption are rethrown when failures are kept` checks both exceptions in the keeping setting.
 * - `kept failure is reported once and listed in recording order` checks the callback count and the order of `all`.
 * - `failed lookup rethrows the unit exception with the lookup suppressed` checks the suppressed exception.
 * - `a reporting exception escapes after the failure is kept` checks the order of keeping and reporting.
 * - `tracking recognizes the rethrown exception and a copy that wraps it` checks `didPropagate` with tracking on.
 * - `tracking off never recognizes an exception` checks `didPropagate` with tracking off.
 */
package edu.jhu.cobra.framework

import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class FailureRecorderTest {
    @Test
    fun `fail fast rethrows the same exception and calls neither step`() {
        var calls = 0
        val recorder = FailureRecorder<String>(shouldFailFast = true, recorded = { calls++ })
        val error = IllegalStateException("unit")
        val thrown = assertFailsWith<IllegalStateException> { recorder.record(error) { calls++.toString() } }
        assertSame(error, thrown)
        assertEquals(0, calls)
        assertTrue(recorder.all.isEmpty())
    }

    @Test
    fun `cancellation and interruption are rethrown when failures are kept`() {
        val recorder = FailureRecorder<String>(shouldFailFast = false)
        val cancelled = CancellationException("cancelled")
        val interrupted = InterruptedException("interrupted")
        assertSame(cancelled, assertFailsWith<CancellationException> { recorder.record(cancelled) { "unit" } })
        assertSame(interrupted, assertFailsWith<InterruptedException> { recorder.record(interrupted) { "unit" } })
        assertTrue(recorder.all.isEmpty())
    }

    @Test
    fun `kept failure is reported once and listed in recording order`() {
        val reported = mutableListOf<String>()
        val recorder = FailureRecorder<String>(shouldFailFast = false, recorded = { reported += it })
        recorder.record(IllegalStateException()) { "first" }
        recorder.record(IllegalArgumentException()) { "second" }
        assertEquals(listOf("first", "second"), recorder.all)
        assertEquals(listOf("first", "second"), reported)
    }

    @Test
    fun `failed lookup rethrows the unit exception with the lookup suppressed`() {
        var calls = 0
        val recorder = FailureRecorder<String>(shouldFailFast = false, recorded = { calls++ })
        val error = IllegalStateException("unit")
        val lookup = NoSuchElementException("lookup")
        val thrown = assertFailsWith<IllegalStateException> { recorder.record(error) { throw lookup } }
        assertSame(error, thrown)
        assertEquals(listOf<Throwable>(lookup), thrown.suppressed.toList())
        assertEquals(0, calls)
        assertTrue(recorder.all.isEmpty())
    }

    @Test
    fun `a reporting exception escapes after the failure is kept`() {
        val reporting = UnsupportedOperationException("report")
        val recorder = FailureRecorder<String>(shouldFailFast = false, recorded = { throw reporting })
        assertSame(reporting, assertFailsWith<UnsupportedOperationException> { recorder.record(Exception()) { "unit" } })
        assertEquals(listOf("unit"), recorder.all)
    }

    @Test
    fun `tracking recognizes the rethrown exception and a copy that wraps it`() {
        val recorder = FailureRecorder<String>(shouldFailFast = true, trackPropagation = true)
        val error = IllegalStateException("unit")
        assertFailsWith<IllegalStateException> { recorder.record(error) { "unit" } }
        assertTrue(recorder.didPropagate(error))
        assertTrue(recorder.didPropagate(IllegalStateException("copy", error)))
        assertFalse(recorder.didPropagate(IllegalArgumentException("other class", error)))
        assertFalse(recorder.didPropagate(IllegalStateException("other")))
    }

    @Test
    fun `tracking off never recognizes an exception`() {
        val recorder = FailureRecorder<String>(shouldFailFast = true)
        val error = IllegalStateException("unit")
        assertFailsWith<IllegalStateException> { recorder.record(error) { "unit" } }
        assertFalse(recorder.didPropagate(error))
    }
}
