package com.example.domain.coding

import com.example.domain.model.AgentSelectionHelper
import com.example.domain.model.ChangeOperation
import com.example.domain.model.ChangeStatus
import com.example.domain.model.CodeSearchHit
import com.example.domain.model.CodingPlanParser
import com.example.domain.model.CodingStepProgress
import com.example.domain.model.CodingWorkflowStage
import com.example.domain.model.DependencyItem
import com.example.domain.model.FileChangeProposal
import com.example.domain.model.ProjectType
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.SpecialistAgentCatalog
import com.example.domain.model.StepExecutionState
import com.example.domain.model.UnifiedDiffGenerator
import com.example.domain.model.extractCodeBlocks
import kotlinx.coroutines.CancellationException
import java.util.UUID

/**
 * Controlled backend gateway decoupling the 10-step Autonomous AI Coding Engine
 * from concrete Android filesystem, Room, StaticAnalyzer, and LLM implementations.
 */
interface CodingEngineGateway {
    suspend fun readProjectTree(projectId: String): String
    suspend fun listProjectFiles(projectId: String): List<String>
    suspend fun readFile(projectId: String, path: String): String?
    suspend fun fileExists(projectId: String, path: String): Boolean
    suspend fun searchCode(projectId: String, query: String): List<CodeSearchHit>
    suspend fun detectDependencies(projectId: String): List<DependencyItem>
    suspend fun resolveSkillsSummary(projectId: String, prompt: String): List<String>
    suspend fun executeAgentLlm(
        agent: SpecialistAgent,
        projectId: String,
        prompt: String
    ): Pair<String, String>
    suspend fun stageChangeProposal(proposal: FileChangeProposal)
    suspend fun applyChangeProposal(proposal: FileChangeProposal): FileChangeProposal
    suspend fun runStaticChecks(projectId: String): Pair<Int, String>
    suspend fun logEvent(projectId: String, level: String, source: String, message: String)
}

data class CodingTaskContext(
    val runId: String = UUID.randomUUID().toString(),
    val projectId: String,
    val projectName: String,
    val projectType: ProjectType,
    val stack: String,
    val userTask: String,
    val requireReviewBeforeApply: Boolean = true
)

data class CodingEngineReport(
    val runId: String,
    val summary: String,
    val selectedAgentName: String,
    val loadedSkills: List<String>,
    val stagedChanges: List<FileChangeProposal>,
    val appliedVerifiedPaths: List<String>,
    val pendingReviewCount: Int,
    val failedCount: Int,
    val reviewNotes: String,
    val staticCheckSummary: String
)

/**
 * Executes the full 10-step Autonomous AI Coding Workflow:
 * 1. Receive task
 * 2. Analyze project context (real tree, files, deps, code search)
 * 3. Load relevant skills
 * 4. Generate implementation plan
 * 5. Select specialist agent
 * 6. Generate real source code / edits
 * 7. Stage changes as diffs (and apply only when review gate allows; never silently delete/overwrite unrelated files)
 * 8. Review modified files with Code Reviewer / Security Auditor
 * 9. Run static syntax & security checks
 * 10. Verify real disk state and report honest results
 */
class AutonomousCodingEngine(
    private val gateway: CodingEngineGateway
) {
    suspend fun execute(
        context: CodingTaskContext,
        onStepsUpdated: (List<CodingStepProgress>) -> Unit = {}
    ): CodingEngineReport {
        val steps = CodingWorkflowStage.entries.map { CodingStepProgress(it) }.toMutableList()
        fun setStep(stage: CodingWorkflowStage, state: StepExecutionState, detail: String = "") {
            val idx = steps.indexOfFirst { it.stage == stage }
            if (idx >= 0) {
                steps[idx] = steps[idx].copy(state = state, detail = detail)
                onStepsUpdated(steps.toList())
            }
        }

        val projectId = context.projectId
        val cleanTask = context.userTask.trim()
        if (cleanTask.isBlank()) {
            setStep(CodingWorkflowStage.RECEIVE_TASK, StepExecutionState.FAILED, "Empty task")
            throw IllegalArgumentException("Coding task cannot be empty.")
        }

        // 1. Receive user task
        setStep(CodingWorkflowStage.RECEIVE_TASK, StepExecutionState.DONE, cleanTask.take(60))
        gateway.logEvent(projectId, "AGENT", "CodingEngine", "Task received: ${cleanTask.take(90)}")

        // 2. Analyze project context (real tree, dependencies, relevant code search)
        setStep(CodingWorkflowStage.ANALYZE_CONTEXT, StepExecutionState.RUNNING, "Scanning workspace...")
        val treeSummary = gateway.readProjectTree(projectId)
        val existingFiles = gateway.listProjectFiles(projectId)
        val deps = gateway.detectDependencies(projectId)
        val keywords = extractSearchKeywords(cleanTask)
        val searchHits = keywords.flatMap { kw -> gateway.searchCode(projectId, kw).take(4) }
            .distinctBy { "${it.path}:${it.lineNumber}" }
            .take(12)
        setStep(
            CodingWorkflowStage.ANALYZE_CONTEXT,
            StepExecutionState.DONE,
            "${existingFiles.size} file(s), ${deps.size} dep(s), ${searchHits.size} match(es)"
        )

        // 3. Load relevant skills
        setStep(CodingWorkflowStage.LOAD_SKILLS, StepExecutionState.RUNNING, "Routing skills...")
        val loadedSkills = gateway.resolveSkillsSummary(projectId, cleanTask)
        setStep(
            CodingWorkflowStage.LOAD_SKILLS,
            StepExecutionState.DONE,
            if (loadedSkills.isEmpty()) "Base engineering standards" else loadedSkills.take(3).joinToString(", ")
        )

        // 4. Generate implementation plan
        setStep(CodingWorkflowStage.GENERATE_PLAN, StepExecutionState.RUNNING, "Planning file edits...")
        val candidates = AgentSelectionHelper.selectRelevantSpecialists(
            projectType = context.projectType,
            stack = context.stack,
            prompt = cleanTask
        )
        val planPrompt = buildPlanPrompt(context, treeSummary, deps, searchHits, loadedSkills, candidates)
        val (rawPlan, _) = try {
            gateway.executeAgentLlm(SpecialistAgentCatalog.PROJECT_PLANNER, projectId, planPrompt)
        } catch (ce: CancellationException) {
            throw ce
        }
        val plan = CodingPlanParser.parse(rawPlan).getOrElse { firstError ->
            // One real JSON repair attempt (never mock plan)
            val repairPrompt = """
                Your previous implementation plan failed validation: ${firstError.message}
                Fix it and output ONLY a valid JSON object matching the schema with safe relative paths.
                Previous response:
                ${rawPlan.take(1200)}
            """.trimIndent()
            val (repaired, _) = gateway.executeAgentLlm(SpecialistAgentCatalog.PROJECT_PLANNER, projectId, repairPrompt)
            CodingPlanParser.parse(repaired).getOrElse { err ->
                setStep(CodingWorkflowStage.GENERATE_PLAN, StepExecutionState.FAILED, err.message ?: "Invalid plan")
                throw err
            }
        }
        setStep(
            CodingWorkflowStage.GENERATE_PLAN,
            StepExecutionState.DONE,
            "${plan.actions.size} planned action(s)"
        )

        // 5. Select appropriate specialist agent
        val selectedAgent = SpecialistAgentCatalog.findById(plan.selectedAgentId)
        setStep(CodingWorkflowStage.SELECT_AGENT, StepExecutionState.DONE, "${selectedAgent.name} (${selectedAgent.shortBadge})")
        gateway.logEvent(projectId, "AGENT", selectedAgent.shortBadge, "Selected for: ${plan.summary}")

        // 6. Generate code & exact diffs for each planned action
        setStep(CodingWorkflowStage.GENERATE_CODE, StepExecutionState.RUNNING, "0/${plan.actions.size} generated")
        val proposals = mutableListOf<FileChangeProposal>()
        plan.actions.forEachIndexed { idx, action ->
            val previousContent = when (action.operation) {
                ChangeOperation.EDIT_FILE,
                ChangeOperation.DELETE_FILE,
                ChangeOperation.UPDATE_DEPENDENCIES -> gateway.readFile(projectId, action.path).orEmpty()
                else -> ""
            }
            val proposedContent = when (action.operation) {
                ChangeOperation.CREATE_FOLDER,
                ChangeOperation.RENAME_FILE,
                ChangeOperation.DELETE_FILE -> ""
                else -> {
                    val codePrompt = buildCodePrompt(context, action, previousContent, plan.summary, treeSummary)
                    val (rawCode, _) = try {
                        gateway.executeAgentLlm(selectedAgent, projectId, codePrompt)
                    } catch (ce: CancellationException) {
                        throw ce
                    }
                    extractCodeBlocks(rawCode).firstOrNull()?.code?.takeIf { it.isNotBlank() } ?: rawCode.trim()
                }
            }
            val diff = UnifiedDiffGenerator.compute(
                path = action.path,
                oldContent = previousContent,
                newContent = proposedContent,
                operation = action.operation
            )
            proposals.add(
                FileChangeProposal(
                    runId = context.runId,
                    projectId = projectId,
                    operation = action.operation,
                    path = action.path,
                    targetPath = action.targetPath,
                    proposedContent = proposedContent,
                    previousContent = previousContent,
                    diffText = diff,
                    rationale = action.rationale.ifBlank { action.instructions.take(180) },
                    agentId = selectedAgent.id,
                    status = ChangeStatus.PENDING_REVIEW,
                    verifiedOnDisk = false
                )
            )
            setStep(
                CodingWorkflowStage.GENERATE_CODE,
                StepExecutionState.RUNNING,
                "${idx + 1}/${plan.actions.size} generated"
            )
        }
        setStep(CodingWorkflowStage.GENERATE_CODE, StepExecutionState.DONE, "${proposals.size} change(s) prepared")

        // 7. Stage changes for review (and auto-apply only safe new files/folders if review gate disabled)
        setStep(CodingWorkflowStage.APPLY_CHANGES, StepExecutionState.RUNNING, "Staging diffs...")
        val processed = mutableListOf<FileChangeProposal>()
        val appliedVerifiedPaths = mutableListOf<String>()
        for (proposal in proposals) {
            gateway.stageChangeProposal(proposal)
            val canAutoApply = !context.requireReviewBeforeApply &&
                (proposal.operation == ChangeOperation.CREATE_FOLDER ||
                    (proposal.operation == ChangeOperation.CREATE_FILE && !gateway.fileExists(projectId, proposal.path)))
            if (canAutoApply) {
                val applied = gateway.applyChangeProposal(proposal)
                processed.add(applied)
                if (applied.status == ChangeStatus.APPLIED && applied.verifiedOnDisk) {
                    appliedVerifiedPaths.add(applied.path)
                }
            } else {
                processed.add(proposal)
            }
        }
        val pendingCount = processed.count { it.status == ChangeStatus.PENDING_REVIEW }
        setStep(
            CodingWorkflowStage.APPLY_CHANGES,
            StepExecutionState.DONE,
            if (pendingCount > 0) "$pendingCount awaiting your review" else "${appliedVerifiedPaths.size} applied & verified"
        )

        // 8. Review modified files with Code Reviewer agent
        setStep(CodingWorkflowStage.REVIEW_FILES, StepExecutionState.RUNNING, "Auditing diffs...")
        val diffDigest = processed.joinToString("\n\n") { p ->
            "### ${p.operation.label}: ${p.path}${if (p.targetPath.isNotBlank()) " -> ${p.targetPath}" else ""}\n${p.diffText.take(900)}"
        }
        val reviewPrompt = """
            Review these proposed/applied file changes for correctness, edge cases, accidental overwrites, and security issues.
            Keep your review concise (4-6 bullets, ordered by severity).
            $diffDigest
        """.trimIndent()
        val (reviewNotes, _) = try {
            gateway.executeAgentLlm(SpecialistAgentCatalog.CODE_REVIEWER, projectId, reviewPrompt)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            "Review skipped: ${e.message}" to "Local"
        }
        setStep(CodingWorkflowStage.REVIEW_FILES, StepExecutionState.DONE, "Review notes ready")

        // 9. Run available static checks
        setStep(CodingWorkflowStage.RUN_CHECKS, StepExecutionState.RUNNING, "Running analyzer...")
        val (errCount, checkSummary) = gateway.runStaticChecks(projectId)
        setStep(
            CodingWorkflowStage.RUN_CHECKS,
            if (errCount == 0) StepExecutionState.DONE else StepExecutionState.FAILED,
            "$errCount error(s)"
        )

        // 10. Verify & honestly report disk results (NEVER claim unverified files were created!)
        val verifiedFiles = appliedVerifiedPaths.filter { gateway.fileExists(projectId, it) }
        val failedCount = processed.count { it.status == ChangeStatus.FAILED }
        val reportSummary = buildString {
            append(plan.summary)
            append(" | Verified on disk: ${verifiedFiles.size}")
            if (pendingCount > 0) append(", awaiting review: $pendingCount")
            if (failedCount > 0) append(", failed: $failedCount")
        }
        setStep(CodingWorkflowStage.REPORT_RESULTS, StepExecutionState.DONE, reportSummary.take(80))
        gateway.logEvent(projectId, "SUCCESS", "CodingEngine", reportSummary)

        return CodingEngineReport(
            runId = context.runId,
            summary = reportSummary,
            selectedAgentName = selectedAgent.name,
            loadedSkills = loadedSkills,
            stagedChanges = processed,
            appliedVerifiedPaths = verifiedFiles,
            pendingReviewCount = pendingCount,
            failedCount = failedCount,
            reviewNotes = reviewNotes.take(2000),
            staticCheckSummary = checkSummary
        )
    }

    private fun extractSearchKeywords(task: String): List<String> {
        val stopWords = setOf(
            "the", "and", "for", "with", "this", "that", "from", "into", "your", "make", "add",
            "create", "build", "update", "edit", "file", "files", "code", "new", "app", "should"
        )
        return Regex("[a-zA-Z_][a-zA-Z0-9_]{3,}")
            .findAll(task)
            .map { it.value }
            .filter { it.lowercase() !in stopWords }
            .distinctBy { it.lowercase() }
            .take(4)
            .toList()
    }

    private fun buildPlanPrompt(
        context: CodingTaskContext,
        treeSummary: String,
        deps: List<DependencyItem>,
        searchHits: List<CodeSearchHit>,
        loadedSkills: List<String>,
        candidates: List<SpecialistAgent>
    ): String = """
        Plan exact filesystem edits for DevMind AI's Autonomous Coding Engine.
        PROJECT: ${context.projectName} (${context.projectType.displayName})
        STACK: ${context.stack}
        USER TASK: ${context.userTask}
        LOADED SKILLS: ${loadedSkills.joinToString(", ").ifBlank { "default" }}

        CURRENT WORKSPACE:
        $treeSummary

        DETECTED DEPENDENCIES (${deps.size}):
        ${deps.take(12).joinToString(", ") { "${it.name}:${it.version}" }.ifBlank { "none detected" }}

        RELEVANT CODE SEARCH MATCHES:
        ${searchHits.joinToString("\n") { "${it.path}:${it.lineNumber}: ${it.lineSnippet}" }.ifBlank { "none" }}

        AVAILABLE SPECIALIST AGENT IDS:
        ${candidates.joinToString(", ") { it.id }}

        Return ONLY a single valid JSON object:
        {
          "summary": "Brief plan summary",
          "selectedAgentId": "android_developer",
          "actions": [
            {
              "operation": "CREATE_FILE|EDIT_FILE|CREATE_FOLDER|RENAME_FILE|DELETE_FILE|UPDATE_DEPENDENCIES",
              "path": "relative/path/to/file.ext",
              "targetPath": "only needed for RENAME_FILE",
              "rationale": "Why this exact file must change",
              "instructions": "Exact implementation details"
            }
          ]
        }
        Safety rules:
        - NEVER touch unrelated existing files.
        - NEVER use "../" or absolute paths.
        - Keep actions minimal and directly tied to the task (1 to 6 actions).
    """.trimIndent()

    private fun buildCodePrompt(
        context: CodingTaskContext,
        action: com.example.domain.model.PlannedFileAction,
        previousContent: String,
        planSummary: String,
        treeSummary: String
    ): String = buildString {
        appendLine("PROJECT: ${context.projectName} (${context.projectType.displayName}, ${context.stack})")
        appendLine("PLAN: $planSummary")
        appendLine("TASK: ${context.userTask}")
        appendLine("OPERATION: ${action.operation.label} on `${action.path}`")
        appendLine("RATIONALE: ${action.rationale}")
        appendLine("INSTRUCTIONS: ${action.instructions}")
        appendLine()
        appendLine("WORKSPACE TREE:")
        appendLine(treeSummary)
        if (previousContent.isNotBlank()) {
            appendLine()
            appendLine("CURRENT CONTENT OF `${action.path}` (modify ONLY what is needed, preserve existing working code):")
            appendLine("```")
            appendLine(previousContent.take(6000))
            appendLine("```")
        }
        appendLine()
        appendLine("Return ONLY the complete final content of `${action.path}` inside a single fenced code block. Zero TODO stubs and zero hardcoded secrets.")
    }
}
