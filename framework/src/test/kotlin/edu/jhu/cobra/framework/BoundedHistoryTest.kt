/*
 * BoundedHistory entry at a depth.
 * - `entry below the depth keeps every edge` checks that edges that fit the depth build the whole history.
 * - `entry at the depth keeps every edge` checks that the depth itself still fits.
 * - `entry past the depth keeps the last edges` checks truncation to the last depth edges.
 * - `entry into a truncated history stays truncated` checks that a short truncated history never turns whole again.
 * - `a depth below 1 is rejected` checks the depth precondition.
 */
package edu.jhu.cobra.framework

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class BoundedHistoryTest {
    private sealed interface Trail : BoundedHistory<String> {
        data object Empty : Trail {
            override val edges: List<String> = emptyList()
        }

        data class Whole(
            override val edges: List<String>,
        ) : Trail

        data class Cut(
            override val edges: List<String>,
        ) : Trail {
            override val isTruncated: Boolean get() = true
        }
    }

    private fun Trail.enterAt(
        edge: String,
        depth: Int,
    ): Trail = enter(edge, depth, Trail::Whole, Trail::Cut)

    private fun enterAll(
        depth: Int,
        vararg edges: String,
    ): Trail = edges.fold(Trail.Empty as Trail) { trail, edge -> trail.enterAt(edge, depth) }

    @Test
    fun `entry below the depth keeps every edge`() {
        assertEquals(Trail.Whole(listOf("a")), Trail.Empty.enterAt("a", 2))
    }

    @Test
    fun `entry at the depth keeps every edge`() {
        assertEquals(Trail.Whole(listOf("a", "b")), enterAll(2, "a", "b"))
    }

    @Test
    fun `entry past the depth keeps the last edges`() {
        assertEquals(Trail.Cut(listOf("b", "c")), enterAll(2, "a", "b", "c"))
    }

    @Test
    fun `entry into a truncated history stays truncated`() {
        assertEquals(Trail.Cut(listOf("a", "b")), Trail.Cut(listOf("a")).enterAt("b", 2))
    }

    @Test
    fun `a depth below 1 is rejected`() {
        assertFailsWith<IllegalArgumentException> { Trail.Empty.enterAt("a", 0) }
    }
}
