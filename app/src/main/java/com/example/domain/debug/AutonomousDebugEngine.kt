package com.example.domain.debug

import com.example.data.local.ProjectFileEntity
import com.example.domain.model.CommandSecurityGuard
import com.example.domain.model.DebugFixStatus
import com.example.domain.model.DebugIssue
import com.example.domain.model.DebugSessionReport
import com.example.domain.model.ErrorLogParser
import com.example.domain.model.IssueSeverity
import com.example.domain.model.OrchestrationPlanParser
import com.example.domain.model.ProposedDebugFix
import com.example.domain.model.UnifiedDiffGenerator
import com.example.domain.model.extractCodeBlocks
import kotlinx.coroutines.CancellationException

interface DebugEngineGateway {
    suspend fun getProjectFiles(projectId: String): List<ProjectFileEntity>
    suspend fun analyzeWithAi(projectId: String, prompt: String): Pair<String, String>
    suspend fun runStaticAnalysis(files: List<ProjectFileEntity>): List<DebugIssue>
    suspend fun applyFileFix(projectId: String, path: String, content: String, source: String): Boolean
}

/**
 * Part A: Autonomous Debugging Engine.
 * Parses error/compiler logs, locates affected files, asks the real AI Debugger agent
 * for root cause + complete fix proposals, gates writes behind user approval, and
 * re-verifies after applying approved fixes.
 */
class AutonomousDebugEngine(private val gateway: DebugEngineGateway) {

    suspend fun analyzeAndProposeFixes(
        projectId: String,
        rawErrorLog: String
    ): DebugSessionReport {
        val cleanLog = CommandSecurityGuard.redactSecrets(rawErrorLog.trim())
        val files = gateway.getProjectFiles(projectId)
        val filePaths = files.map { it.path }.toSet()
        val staticIssues = gateway.runStaticAnalysis(files)
        val parsed = ErrorLogParser.parse(cleanLog, filePaths)

        val targetFiles = buildList {
            parsed.mapNotNull { err -> files.firstOrNull { it.path == err.filePath } }.forEach { add(it) }
            staticIssues.filter { it.severity == IssueSeverity.ERROR }
                .mapNotNull { iss -> files.firstOrNull { it.path == iss.filePath } }
                .forEach { add(it) }
        }.distinctBy { it.path }.take(3)

        if (targetFiles.isEmpty()) {
            val noErrSummary = if (cleanLog.isBlank() && staticIssues.isEmpty()) {
                "No compilation errors or critical static issues detected across ${files.size} file(s)."
            } else {
                "Analyzed ${parsed.size} parsed error(s) and ${staticIssues.size} static finding(s), but no matching project file could be located automatically."
            }
            return DebugSessionReport(
                parsedErrors = parsed,
                rootCauseSummary = noErrSummary,
                proposedFixes = emptyList(),
                remainingErrorCount = parsed.size + staticIssues.count { it.severity == IssueSeverity.ERROR },
                verifiedClean = parsed.isEmpty() && staticIssues.none { it.severity == IssueSeverity.ERROR }
            )
        }

        val errorContext = buildString {
            if (cleanLog.isNotBlank()) {
                appendLine("COMPILER / RUNTIME ERROR LOG:")
                appendLine(cleanLog.take(2500))
            }
            if (staticIssues.isNotEmpty()) {
                appendLine("STATIC DIAGNOSTICS:")
                staticIssues.take(15).forEach {
                    appendLine("- [${it.severity.label}] ${it.filePath}:${it.lineNumber} ${it.message}")
                }
            }
        }

        val proposals = mutableListOf<ProposedDebugFix>()
        val rootCauses = mutableListOf<String>()
        var lastProvider = ""

        for (file in targetFiles) {
            val safePath = OrchestrationPlanParser.sanitizeWorkspacePath(file.path)
            if (safePath.isBlank()) continue
            val prompt = """
                You are the Senior Autonomous Debugging Agent for DevMind AI.
                Locate the root cause of the errors affecting `$safePath` and output:
                1) ROOT_CAUSE: <1-2 crisp sentences explaining why this failed>
                2) SUMMARY: <1 short sentence describing the fix>
                3) One fenced code block containing the COMPLETE corrected file content for `$safePath`.

                $errorContext

                CURRENT CONTENT OF `$safePath`:
                ```
                ${file.content.take(6000)}
                ```
                Rules: Fix only the real issue, preserve unrelated logic, zero TODO stubs, zero hardcoded secrets.
            """.trimIndent()

            try {
                val (rawReply, provider) = gateway.analyzeWithAi(projectId, prompt)
                lastProvider = provider
                val rootCause = Regex("""ROOT_CAUSE:\s*(.+)""", RegexOption.IGNORE_CASE)
                    .find(rawReply)?.groupValues?.get(1)?.trim()
                    ?.take(320)
                    ?: "Detected error pattern in $safePath requiring targeted repair."
                val summary = Regex("""SUMMARY:\s*(.+)""", RegexOption.IGNORE_CASE)
                    .find(rawReply)?.groupValues?.get(1)?.trim()
                    ?.take(200)
                    ?: "Applied targeted fix to $safePath"

                val fixedCode = extractCodeBlocks(rawReply).firstOrNull()?.code?.trimEnd()
                if (!fixedCode.isNullOrBlank() && fixedCode != file.content.trimEnd()) {
                    val diff = UnifiedDiffGenerator.compute(safePath, file.content, fixedCode)
                    proposals.add(
                        ProposedDebugFix(
                            projectId = projectId,
                            filePath = safePath,
                            rootCause = rootCause,
                            summary = summary,
                            previousContent = file.content,
                            proposedContent = fixedCode,
                            diffPreview = diff,
                            status = DebugFixStatus.PENDING_APPROVAL
                        )
                    )
                    rootCauses.add("$safePath: $rootCause")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                rootCauses.add("$safePath: Unable to generate AI fix right now (check active AI provider).")
            }
        }

        val errCount = staticIssues.count { it.severity == IssueSeverity.ERROR } + parsed.size
        return DebugSessionReport(
            parsedErrors = parsed,
            rootCauseSummary = rootCauses.joinToString("\n").ifBlank { "Root-cause analysis complete." },
            proposedFixes = proposals,
            remainingErrorCount = errCount,
            verifiedClean = errCount == 0 && proposals.isEmpty(),
            providerUsed = lastProvider
        )
    }

    suspend fun applyApprovedFixAndVerify(fix: ProposedDebugFix): ProposedDebugFix {
        val applied = gateway.applyFileFix(
            projectId = fix.projectId,
            path = fix.filePath,
            content = fix.proposedContent,
            source = "AutonomousDebugger (Approved)"
        )
        if (!applied) {
            return fix.copy(
                status = DebugFixStatus.APPLIED_STILL_FAILING,
                verificationNote = "Failed to persist fix to workspace disk."
            )
        }

        val updatedFiles = gateway.getProjectFiles(fix.projectId)
        val postIssues = gateway.runStaticAnalysis(updatedFiles)
            .filter { it.filePath == fix.filePath && it.severity == IssueSeverity.ERROR }
        return if (postIssues.isEmpty()) {
            fix.copy(
                status = DebugFixStatus.APPLIED_VERIFIED,
                verificationNote = "Verified: 0 static errors remain in ${fix.filePath}."
            )
        } else {
            fix.copy(
                status = DebugFixStatus.APPLIED_STILL_FAILING,
                verificationNote = "${postIssues.size} error(s) still detected in ${fix.filePath}: ${postIssues.first().message}"
            )
        }
    }
}
