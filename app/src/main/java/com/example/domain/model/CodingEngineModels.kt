package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ChangeOperation(val label: String) {
    CREATE_FILE("CREATE"),
    EDIT_FILE("EDIT"),
    CREATE_FOLDER("FOLDER"),
    RENAME_FILE("RENAME"),
    DELETE_FILE("DELETE"),
    UPDATE_DEPENDENCIES("DEPS");

    fun isRisky(): Boolean = this == DELETE_FILE || this == EDIT_FILE || this == RENAME_FILE || this == UPDATE_DEPENDENCIES

    companion object {
        fun fromName(raw: String): ChangeOperation =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EDIT_FILE
    }
}

enum class ChangeStatus(val label: String) {
    PENDING_REVIEW("Pending Review"),
    APPLIED("Applied"),
    REJECTED("Rejected"),
    FAILED("Failed");

    companion object {
        fun fromName(raw: String): ChangeStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_REVIEW
    }
}

enum class CodingWorkflowStage(val order: Int, val label: String) {
    RECEIVE_TASK(1, "Receive task"),
    ANALYZE_CONTEXT(2, "Analyze project context"),
    LOAD_SKILLS(3, "Load relevant skills"),
    GENERATE_PLAN(4, "Generate implementation plan"),
    SELECT_AGENT(5, "Select specialist agent"),
    GENERATE_CODE(6, "Generate code & edits"),
    APPLY_CHANGES(7, "Stage changes for review"),
    REVIEW_FILES(8, "Review modified files"),
    RUN_CHECKS(9, "Run static checks"),
    REPORT_RESULTS(10, "Verify & report results")
}

data class CodingStepProgress(
    val stage: CodingWorkflowStage,
    val state: StepExecutionState = StepExecutionState.PENDING,
    val detail: String = ""
)

data class FileChangeProposal(
    val id: String = UUID.randomUUID().toString(),
    val runId: String,
    val projectId: String,
    val operation: ChangeOperation,
    val path: String,
    val targetPath: String = "", // Used for RENAME_FILE
    val proposedContent: String = "",
    val previousContent: String = "",
    val diffText: String = "",
    val rationale: String = "",
    val agentId: String = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
    val status: ChangeStatus = ChangeStatus.PENDING_REVIEW,
    val verifiedOnDisk: Boolean = false,
    val errorMessage: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class FileVersionSnapshot(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val path: String,
    val versionNumber: Int,
    val content: String,
    val changeSource: String,
    val summary: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class WorkspaceFileStat(
    val path: String,
    val sizeBytes: Long,
    val modifiedAt: Long
)

data class CodeSearchHit(
    val path: String,
    val lineNumber: Int,
    val lineSnippet: String
)

data class DependencyItem(
    val name: String,
    val version: String,
    val ecosystem: String,
    val sourceFile: String
)

data class PlannedFileAction(
    val operation: ChangeOperation,
    val path: String,
    val targetPath: String = "",
    val rationale: String = "",
    val instructions: String = ""
)

data class CodingPlan(
    val summary: String,
    val selectedAgentId: String,
    val actions: List<PlannedFileAction>
)

/**
 * Deterministic line-level diff generator producing readable unified diffs
 * for pre-apply human code review.
 */
object UnifiedDiffGenerator {
    fun compute(
        path: String,
        oldContent: String,
        newContent: String,
        operation: ChangeOperation = ChangeOperation.EDIT_FILE
    ): String {
        if (operation == ChangeOperation.CREATE_FOLDER) {
            return "@@ mkdir $path @@"
        }
        if (operation == ChangeOperation.RENAME_FILE) {
            return "@@ rename $path @@"
        }
        val oldLines = if (oldContent.isEmpty()) emptyList() else oldContent.lines()
        val newLines = if (newContent.isEmpty()) emptyList() else newContent.lines()

        if (operation == ChangeOperation.DELETE_FILE) {
            return buildString {
                appendLine("--- a/$path")
                appendLine("+++ /dev/null")
                appendLine("@@ -1,${oldLines.size} +0,0 @@")
                oldLines.take(80).forEach { appendLine("-$it") }
                if (oldLines.size > 80) appendLine("... (${oldLines.size - 80} more lines removed)")
            }.trimEnd()
        }

        if (oldLines.isEmpty() && newLines.isNotEmpty()) {
            return buildString {
                appendLine("--- /dev/null")
                appendLine("+++ b/$path")
                appendLine("@@ -0,0 +1,${newLines.size} @@")
                newLines.take(100).forEach { appendLine("+$it") }
                if (newLines.size > 100) appendLine("... (${newLines.size - 100} more lines added)")
            }.trimEnd()
        }

        // Fast prefix/suffix + LCS hunk builder for realistic diffs
        var prefix = 0
        while (prefix < oldLines.size && prefix < newLines.size && oldLines[prefix] == newLines[prefix]) {
            prefix++
        }
        var oldEnd = oldLines.size
        var newEnd = newLines.size
        while (oldEnd > prefix && newEnd > prefix && oldLines[oldEnd - 1] == newLines[newEnd - 1]) {
            oldEnd--
            newEnd--
        }

        if (prefix == oldLines.size && prefix == newLines.size) {
            return "@@ no changes @@"
        }

        val ctxStart = (prefix - 2).coerceAtLeast(0)
        val oldCtxEnd = (oldEnd + 2).coerceAtMost(oldLines.size)
        val newCtxEnd = (newEnd + 2).coerceAtMost(newLines.size)

        return buildString {
            appendLine("--- a/$path")
            appendLine("+++ b/$path")
            appendLine("@@ -${ctxStart + 1},${oldCtxEnd - ctxStart} +${ctxStart + 1},${newCtxEnd - ctxStart} @@")
            for (i in ctxStart until prefix) {
                appendLine(" ${oldLines[i]}")
            }
            val removed = oldLines.subList(prefix, oldEnd)
            val added = newLines.subList(prefix, newEnd)
            removed.take(60).forEach { appendLine("-$it") }
            if (removed.size > 60) appendLine("... (${removed.size - 60} more lines removed)")
            added.take(60).forEach { appendLine("+$it") }
            if (added.size > 60) appendLine("... (${added.size - 60} more lines added)")
            for (i in oldEnd until oldCtxEnd) {
                appendLine(" ${oldLines[i]}")
            }
        }.trimEnd()
    }

    fun countStats(diffText: String): Pair<Int, Int> {
        var added = 0
        var removed = 0
        for (line in diffText.lineSequence()) {
            if (line.startsWith("+") && !line.startsWith("+++")) added++
            else if (line.startsWith("-") && !line.startsWith("---")) removed++
        }
        return added to removed
    }
}

/**
 * Inspects real manifest files inside a project workspace to inventory declared dependencies.
 */
object DependencyInspector {
    fun detect(files: List<Pair<String, String>>): List<DependencyItem> {
        val results = mutableListOf<DependencyItem>()
        for ((path, content) in files) {
            val fileName = path.substringAfterLast('/').lowercase()
            when {
                fileName == "package.json" -> parsePackageJson(path, content, results)
                fileName == "requirements.txt" -> parseRequirementsTxt(path, content, results)
                fileName.endsWith("build.gradle.kts") || fileName.endsWith("build.gradle") ->
                    parseGradle(path, content, results)
                fileName == "libs.versions.toml" -> parseVersionCatalog(path, content, results)
                fileName == "cargo.toml" -> parseCargoToml(path, content, results)
            }
        }
        return results.distinctBy { "${it.ecosystem}:${it.name}:${it.sourceFile}" }
    }

    private fun parsePackageJson(path: String, content: String, out: MutableList<DependencyItem>) {
        runCatching {
            val obj = JSONObject(content)
            listOf("dependencies" to "npm", "devDependencies" to "npm-dev").forEach { (key, eco) ->
                val block = obj.optJSONObject(key) ?: return@forEach
                val keys = block.keys()
                while (keys.hasNext()) {
                    val name = keys.next()
                    out.add(DependencyItem(name, block.optString(name, "*"), eco, path))
                }
            }
        }
    }

    private fun parseRequirementsTxt(path: String, content: String, out: MutableList<DependencyItem>) {
        val regex = Regex("""^([a-zA-Z0-9_.\-]+)\s*([=><!~]+.*)?$""")
        content.lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotBlank() && !it.startsWith("-") }
            .forEach { line ->
                regex.find(line)?.let { m ->
                    out.add(
                        DependencyItem(
                            name = m.groupValues[1],
                            version = m.groupValues[2].ifBlank { "latest" },
                            ecosystem = "pip",
                            sourceFile = path
                        )
                    )
                }
            }
    }

    private fun parseGradle(path: String, content: String, out: MutableList<DependencyItem>) {
        val coordRegex = Regex("""(?:implementation|api|testImplementation|ksp|kapt|compileOnly)\s*\(?\s*["']([^"':]+:[^"':]+)(?::([^"']+))?["']""")
        coordRegex.findAll(content).forEach { m ->
            out.add(
                DependencyItem(
                    name = m.groupValues[1],
                    version = m.groupValues[2].ifBlank { "catalog" },
                    ecosystem = "gradle",
                    sourceFile = path
                )
            )
        }
        val aliasRegex = Regex("""(?:implementation|api|testImplementation|ksp)\s*\(\s*(libs\.[a-zA-Z0-9_.]+)\s*\)""")
        aliasRegex.findAll(content).forEach { m ->
            out.add(DependencyItem(m.groupValues[1], "catalog", "gradle", path))
        }
    }

    private fun parseVersionCatalog(path: String, content: String, out: MutableList<DependencyItem>) {
        var inVersions = false
        content.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("[")) {
                inVersions = line.equals("[versions]", ignoreCase = true)
                return@forEach
            }
            if (inVersions && line.contains("=") && !line.startsWith("#")) {
                val key = line.substringBefore("=").trim()
                val value = line.substringAfter("=").trim().trim('"')
                if (key.isNotBlank() && value.isNotBlank()) {
                    out.add(DependencyItem(key, value, "gradle-catalog", path))
                }
            }
        }
    }

    private fun parseCargoToml(path: String, content: String, out: MutableList<DependencyItem>) {
        var inDeps = false
        content.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("[")) {
                inDeps = line.contains("dependencies", ignoreCase = true)
                return@forEach
            }
            if (inDeps && line.contains("=") && !line.startsWith("#")) {
                val key = line.substringBefore("=").trim()
                val value = line.substringAfter("=").trim().trim('"')
                out.add(DependencyItem(key, value.take(24), "cargo", path))
            }
        }
    }
}

/**
 * Safely parses structured JSON coding plans produced by the AI planner.
 * Strictly sanitizes paths and rejects path traversal or malformed operations.
 */
object CodingPlanParser {
    private const val MAX_ACTIONS = 12

    fun parse(raw: String): Result<CodingPlan> {
        val fenced = Regex("```(?:json)?\\s*(\\{[\\s\\S]*?})\\s*```", RegexOption.IGNORE_CASE)
            .find(raw)?.groupValues?.get(1)
        val jsonText = fenced?.trim() ?: run {
            val s = raw.indexOf('{')
            val e = raw.lastIndexOf('}')
            if (s >= 0 && e > s) raw.substring(s, e + 1).trim() else null
        } ?: return Result.failure(IllegalArgumentException("Planner did not return a JSON implementation plan."))

        return runCatching {
            val root = JSONObject(jsonText)
            val summary = root.optString("summary", "Autonomous code implementation plan").trim().take(400)
            val rawAgent = root.optString("selectedAgentId", "android_developer").trim().lowercase()
            val selectedAgentId = if (SpecialistAgentCatalog.exists(rawAgent)) rawAgent else "system_architect"
            val actionsArr = root.optJSONArray("actions") ?: JSONArray()
            if (actionsArr.length() == 0) {
                throw IllegalArgumentException("Implementation plan contained zero file actions.")
            }

            val parsed = mutableListOf<PlannedFileAction>()
            for (i in 0 until minOf(actionsArr.length(), MAX_ACTIONS)) {
                val obj = actionsArr.optJSONObject(i) ?: continue
                val op = ChangeOperation.fromName(obj.optString("operation", "CREATE_FILE"))
                val safePath = OrchestrationPlanParser.sanitizeWorkspacePath(obj.optString("path", ""))
                if (safePath.isBlank()) continue
                val safeTarget = if (op == ChangeOperation.RENAME_FILE) {
                    OrchestrationPlanParser.sanitizeWorkspacePath(obj.optString("targetPath", ""))
                } else ""
                if (op == ChangeOperation.RENAME_FILE && safeTarget.isBlank()) continue

                parsed.add(
                    PlannedFileAction(
                        operation = op,
                        path = safePath,
                        targetPath = safeTarget,
                        rationale = obj.optString("rationale", "").trim().take(300),
                        instructions = obj.optString("instructions", "").trim().take(1200)
                    )
                )
            }
            if (parsed.isEmpty()) {
                throw IllegalArgumentException("No safe workspace actions remained after path validation.")
            }
            CodingPlan(summary = summary, selectedAgentId = selectedAgentId, actions = parsed)
        }
    }
}
