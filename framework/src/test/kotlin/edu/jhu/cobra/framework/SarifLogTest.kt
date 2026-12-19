/*
 * Unit tests for [sarifLog].
 *
 * - `log of no results has the version, one run and the tool name`: document skeleton
 * - `results keep list order and key order`: order of results and of each result's fields
 * - `result without steps has no code flow`: empty step list
 * - `steps become one thread flow with their messages`: code flow shape
 * - `line of 0 or below or absent writes no region`: startLine only for a line above 0
 * - `path is written as a URI of encoded segments`: space, plus and non-ASCII character
 * - `empty file text or absent location writes no locations`: result location rules
 */
package edu.jhu.cobra.framework

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SarifLogTest {
    private fun at(
        file: String,
        line: Int? = null,
    ) = SarifLocation(Path.of(file), line)

    @Suppress("UNCHECKED_CAST")
    private fun resultsOf(log: Map<String, Any>): List<Map<String, Any>> {
        val run = (log["runs"] as List<Map<String, Any>>).single()
        return run["results"] as List<Map<String, Any>>
    }

    @Suppress("UNCHECKED_CAST")
    private fun uriOf(location: Map<String, Any>): String =
        ((location["physicalLocation"] as Map<String, Any>)["artifactLocation"] as Map<String, Any>)["uri"] as String

    @Test
    fun `log of no results has the version, one run and the tool name`() {
        val log = sarifLog("tool", emptyList())

        assertEquals(
            mapOf(
                "version" to "2.1.0",
                "runs" to
                    listOf(
                        mapOf(
                            "tool" to mapOf("driver" to mapOf("name" to "tool")),
                            "results" to emptyList<Any>(),
                        ),
                    ),
            ),
            log,
        )
        assertEquals(listOf("version", "runs"), log.keys.toList())
    }

    @Test
    fun `results keep list order and key order`() {
        val results =
            listOf(
                SarifResult("b", "second", kind = "informational", location = at("b.php", 3)),
                SarifResult("a", "first", location = at("a.php", 1), steps = listOf(SarifStep(at("a.php", 1), "step"))),
            )

        val written = resultsOf(sarifLog("tool", results))

        assertEquals(listOf("b", "a"), written.map { it["ruleId"] })
        assertEquals(listOf("ruleId", "kind", "message", "locations"), written[0].keys.toList())
        assertEquals(listOf("ruleId", "codeFlows", "message", "locations"), written[1].keys.toList())
        assertEquals("informational", written[0]["kind"])
    }

    @Test
    fun `result without steps has no code flow`() {
        val written = resultsOf(sarifLog("tool", listOf(SarifResult("r", "m"))))

        assertFalse("codeFlows" in written.single())
        assertEquals(mapOf("text" to "m"), written.single()["message"])
    }

    @Test
    fun `steps become one thread flow with their messages`() {
        val steps = listOf(SarifStep(at("a.php", 2), "x = 1"), SarifStep(at("b.php", 5), "sink(x)"))

        val written = resultsOf(sarifLog("tool", listOf(SarifResult("r", "m", steps = steps)))).single()

        val expectedLocations =
            listOf(
                mapOf(
                    "location" to
                        mapOf(
                            "physicalLocation" to
                                mapOf("artifactLocation" to mapOf("uri" to "a.php"), "region" to mapOf("startLine" to 2)),
                            "message" to mapOf("text" to "x = 1"),
                        ),
                ),
                mapOf(
                    "location" to
                        mapOf(
                            "physicalLocation" to
                                mapOf("artifactLocation" to mapOf("uri" to "b.php"), "region" to mapOf("startLine" to 5)),
                            "message" to mapOf("text" to "sink(x)"),
                        ),
                ),
            )
        assertEquals(
            listOf(mapOf("threadFlows" to listOf(mapOf("locations" to expectedLocations)))),
            written["codeFlows"],
        )
    }

    @Test
    fun `line of 0 or below or absent writes no region`() {
        val results =
            listOf(
                SarifResult("r", "m", location = at("a.php", 1)),
                SarifResult("r", "m", location = at("a.php", 0)),
                SarifResult("r", "m", location = at("a.php", -4)),
                SarifResult("r", "m", location = at("a.php", null)),
            )

        val physicals =
            resultsOf(sarifLog("tool", results)).map { result ->
                @Suppress("UNCHECKED_CAST")
                ((result["locations"] as List<Map<String, Any>>).single()["physicalLocation"] as Map<String, Any>)
            }

        assertEquals(listOf(true, false, false, false), physicals.map { "region" in it })
        assertEquals(mapOf("startLine" to 1), physicals[0]["region"])
    }

    @Test
    fun `path is written as a URI of encoded segments`() {
        val file = Path.of("src", "a b+c", "café.php")
        val results = listOf(SarifResult("r", "m", location = SarifLocation(file, 1)))

        @Suppress("UNCHECKED_CAST")
        val location = (resultsOf(sarifLog("tool", results)).single()["locations"] as List<Map<String, Any>>).single()

        assertEquals("src/a%20b%2Bc/caf%C3%A9.php", uriOf(location))
    }

    @Test
    fun `empty file text or absent location writes no locations`() {
        val results =
            listOf(
                SarifResult("r", "m", location = SarifLocation(Path.of(""), 7)),
                SarifResult("r", "m", location = null),
            )

        assertTrue(resultsOf(sarifLog("tool", results)).none { "locations" in it })
    }
}
