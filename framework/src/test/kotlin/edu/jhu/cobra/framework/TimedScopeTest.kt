/*
 * timedScope start, body and completion.
 * - `return value passes through after start and completion run in order` checks the step order and a null exception.
 * - `completion receives the thrown exception and the exception continues unchanged` checks the throw exit.
 * - `completion runs for an Error` checks that the exit is not limited to exceptions.
 * - `failing start skips the body and the completion` checks that a start failure opens no scope.
 * - `elapsed time covers the body` checks that the completion step sees the time the body took.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal class TimedScopeTest {
    @Test
    fun `return value passes through after start and completion run in order`() {
        val steps = mutableListOf<String>()
        var thrown: Throwable? = IllegalStateException("unset")
        val result =
            timedScope(
                start = { steps += "start" },
                complete = { error, _ ->
                    steps += "complete"
                    thrown = error
                },
            ) {
                steps += "body"
                42
            }
        assertEquals(42, result)
        assertEquals(listOf("start", "body", "complete"), steps)
        assertNull(thrown)
    }

    @Test
    fun `completion receives the thrown exception and the exception continues unchanged`() {
        val error = IllegalStateException("body")
        var seen: Throwable? = null
        val thrown =
            assertFailsWith<IllegalStateException> {
                timedScope(start = {}, complete = { thrown, _ -> seen = thrown }) { throw error }
            }
        assertSame(error, thrown)
        assertSame(error, seen)
    }

    @Test
    fun `completion runs for an Error`() {
        val error = StackOverflowError("body")
        var seen: Throwable? = null
        val thrown =
            assertFailsWith<StackOverflowError> {
                timedScope(start = {}, complete = { thrown, _ -> seen = thrown }) { throw error }
            }
        assertSame(error, thrown)
        assertSame(error, seen)
    }

    @Test
    fun `failing start skips the body and the completion`() {
        var ran = false
        val error = IllegalStateException("start")
        val thrown =
            assertFailsWith<IllegalStateException> {
                timedScope(start = { throw error }, complete = { _, _ -> ran = true }) { ran = true }
            }
        assertSame(error, thrown)
        assertFalse(ran)
    }

    @Test
    fun `elapsed time covers the body`() {
        var elapsed = Duration.ZERO
        timedScope(start = {}, complete = { _, time -> elapsed = time }) { Thread.sleep(20) }
        assertTrue(elapsed >= 10.milliseconds, "elapsed $elapsed")
    }
}
