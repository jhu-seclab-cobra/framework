package edu.jhu.cobra.framework

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.nio.file.Path

// Design: docs/design-sarif.md#sariflogtoolname-string-results-listsarifresult-mapstring-any

private const val SARIF_VERSION: String = "2.1.0"

/**
 * A position in a file.
 *
 * @property file The file path. An empty path has an empty URI.
 * @property line The first line, or null when unavailable. A line of 0 or below is written as unavailable.
 */
public data class SarifLocation(
    public val file: Path,
    public val line: Int?,
)

/**
 * One step of a [SarifResult.steps] code flow.
 *
 * @property location Where the step happens.
 * @property message The text shown with the step.
 */
public data class SarifStep(
    public val location: SarifLocation,
    public val message: String,
)

/**
 * One result of a SARIF log, in the form [sarifLog] writes.
 *
 * @property ruleId The ID of the rule the result reports.
 * @property message The text of the result.
 * @property kind The SARIF kind of the result, or null to leave it out.
 * @property location Where the result is, or null for no location. A location with an empty file path counts as none.
 * @property steps The code flow of the result in order. An empty list writes no code flow.
 */
public data class SarifResult(
    public val ruleId: String,
    public val message: String,
    public val kind: String? = null,
    public val location: SarifLocation? = null,
    public val steps: List<SarifStep> = emptyList(),
)

/**
 * Builds a SARIF 2.1.0 log with one run of one tool.
 *
 * The log is an ordered tree of maps from string to value, lists, strings and integers, so the caller writes it with
 * the JSON library it already uses. The tree is a new structure that the caller owns. Calls may run concurrently
 * on stable results.
 *
 * @param toolName The name of the tool driver.
 * @param results The results of the run, written in list order.
 * @return The SARIF log tree.
 */
public fun sarifLog(
    toolName: String,
    results: List<SarifResult>,
): Map<String, Any> =
    linkedMapOf(
        "version" to SARIF_VERSION,
        "runs" to
            listOf(
                linkedMapOf(
                    "tool" to mapOf("driver" to mapOf("name" to toolName)),
                    "results" to results.map(::resultNode),
                ),
            ),
    )

private fun resultNode(result: SarifResult): Map<String, Any> {
    val node = linkedMapOf<String, Any>("ruleId" to result.ruleId)
    result.kind?.let { node["kind"] = it }
    if (result.steps.isNotEmpty()) {
        node["codeFlows"] = listOf(mapOf("threadFlows" to listOf(threadFlowNode(result.steps))))
    }
    node["message"] = mapOf("text" to result.message)
    val location = result.location
    if (location != null && location.file.toString().isNotEmpty()) node["locations"] = listOf(locationNode(location))
    return node
}

private fun threadFlowNode(steps: List<SarifStep>): Map<String, Any> =
    mapOf(
        "locations" to
            steps.map { step ->
                mapOf("location" to (locationNode(step.location) + ("message" to mapOf("text" to step.message))))
            },
    )

private fun locationNode(location: SarifLocation): Map<String, Any> {
    val physical = linkedMapOf<String, Any>("artifactLocation" to mapOf("uri" to location.file.toUriText()))
    val line = location.line
    if (line != null && line > 0) physical["region"] = mapOf("startLine" to line)
    return mapOf("physicalLocation" to physical)
}

private fun Path.toUriText(): String =
    toString().split(fileSystem.separator).joinToString("/") { segment ->
        URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20")
    }
