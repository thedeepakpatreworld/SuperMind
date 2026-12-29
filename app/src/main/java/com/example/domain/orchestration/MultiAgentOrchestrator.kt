package com.example.domain.orchestration

import com.example.domain.model.AgentMessage
import com.example.domain.model.AgentMessageKind
import com.example.domain.model.AgentPermission
import com.example.domain.model.AgentSelectionHelper
import com.example.domain.model.OrchestrationPlan
import com.example.domain.model.OrchestrationPlanParser
import com.example.domain.model.OrchestrationProgress
import com.example.domain.model.OrchestrationTask
import com.example.domain.model.OrchestrationTaskStatus
import com.example.domain.model.PendingApprovalRequest
import com.example.domain.model.ProjectType
import com.example.domain.model.RiskLevel
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.SpecialistAgentCatalog
import com.example.domain.model.extractCodeBlocks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * Abstraction bridging the stateful orchestration graph to real AI providers,
 * project filesystem storage, static analyzers, and the UI approval gate.
 */
interface OrchestratorGateway {
    suspend fun executeAgentLlm(
        agent: SpecialistAgent,
        projectId: String,
        userPrompt: String
    ): Pair<String, String>

    suspend fun fileExists(projectId: String, path: String): Boolean
    suspend fun writeFile(projectId: String, path: String, content: String): Boolean
    suspend fun deleteFile(projectId: String, path: String): Boolean
    suspend fun runStaticScan(projectId: String): Pair<Int, String>
    suspend fun persistTask(task: OrchestrationTask)
    suspend fun recordMessage(message: AgentMessage)
    suspend fun logEvent(projectId: String, level: String, source: String, message: String)
    suspend fun requestUserApproval(request: PendingApprovalRequest): Boolean
}

data class MissionContext(
    val runId: String = UUID.randomUUID().toString(),
    val projectId: String,
    val projectName: String,
    val projectType: ProjectType,
    val stack: String,
    val existingFilePaths: List<String>,
    val userRequest: String
)

data class MissionResult(
    val runId: String,
    val summary: String,
    val tasks: List<OrchestrationTask>,
    val filesWritten: List<String>,
    val completedCount: Int,
    val failedCount: Int
)

/**
 * Modular LangGraph-inspired state-graph orchestrator.
 * Graph nodes: AnalyzeRequest -> PlanTaskDAG -> ExecuteDependencies -> VerifyOutputs -> Synthesize.
 * Never fabricates predefined responses; every planning, execution, review, and test node calls
 * real configured AI providers through [OrchestratorGateway].
 */
class MultiAgentOrchestrator(
    private val gateway: OrchestratorGateway,
    private val retryDelayMs: Long = 600L
) {
    suspend fun runMission(
        context: MissionContext,
        onStageChanged: (String) -> Unit = {},
        onTaskUpdated: (OrchestrationTask) -> Unit = {},
        onProgress: (OrchestrationProgress) -> Unit = {}
    ): MissionResult {
        val runId = context.runId
        val projectId = context.projectId
        val filesWritten = mutableListOf<String>()

        // --- Node 1: Main Assistant analyzes request & selects specialist candidates ---
        onStageChanged("Main Assistant analyzing requirements...")
        gateway.logEvent(projectId, "AGENT", "MainAssistant", "Analyzing mission request...")
        val candidates = AgentSelectionHelper.selectRelevantSpecialists(
            projectType = context.projectType,
            stack = context.stack,
            prompt = context.userRequest
        )
        val analysisPrompt = buildAnalysisPrompt(context, candidates)
        val (analysisText, analysisProvider) = executeWithRetry(
            agent = SpecialistAgentCatalog.MAIN_ASSISTANT,
            projectId = projectId,
            prompt = analysisPrompt,
            maxRetries = 1
        )
        emitMessage(
            runId = runId,
            projectId = projectId,
            from = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
            to = SpecialistAgentCatalog.PROJECT_PLANNER.id,
            kind = AgentMessageKind.ANALYSIS,
            content = "[via $analysisProvider]\n${analysisText.take(2400)}"
        )

        // --- Node 2: Project Planner emits structured acyclic task DAG ---
        onStageChanged("Project Planner building task dependency graph...")
        val planningTaskId = "${runId}_plan"
        val planNodeTask = OrchestrationTask(
            id = planningTaskId,
            runId = runId,
            agentId = SpecialistAgentCatalog.PROJECT_PLANNER.id,
            title = "Create Multi-Agent Execution DAG",
            description = "Decompose user request into specialist tasks with dependencies and risk levels.",
            status = OrchestrationTaskStatus.PLANNING
        )
        updateTask(planNodeTask, onTaskUpdated)

        val plan = try {
            requestStructuredPlan(context, analysisText, candidates, projectId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            updateTask(
                planNodeTask.copy(
                    status = OrchestrationTaskStatus.FAILED,
                    errorMessage = e.message ?: "Failed to produce a valid task graph."
                ),
                onTaskUpdated
            )
            emitMessage(
                runId = runId,
                projectId = projectId,
                from = SpecialistAgentCatalog.PROJECT_PLANNER.id,
                to = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                taskId = planningTaskId,
                kind = AgentMessageKind.ERROR,
                content = "Planning failed: ${e.message}"
            )
            throw e
        }

        updateTask(
            planNodeTask.copy(
                status = OrchestrationTaskStatus.COMPLETED,
                outputSummary = "${plan.tasks.size} tasks planned across ${plan.selectedAgentIds.size} specialist(s): ${plan.summary}"
            ),
            onTaskUpdated
        )
        emitMessage(
            runId = runId,
            projectId = projectId,
            from = SpecialistAgentCatalog.PROJECT_PLANNER.id,
            to = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
            taskId = planningTaskId,
            kind = AgentMessageKind.PLAN,
            content = "Planned ${plan.tasks.size} tasks (${plan.selectedAgentIds.joinToString(", ")}): ${plan.summary}"
        )

        // Materialize persisted tasks mapped with run-scoped unique IDs
        val idMap = plan.tasks.associate { it.id to "${runId}_${it.id}" }
        val taskMap = linkedMapOf<String, OrchestrationTask>()
        for (spec in plan.tasks) {
            val taskId = idMap.getValue(spec.id)
            val task = OrchestrationTask(
                id = taskId,
                runId = runId,
                agentId = spec.agentId,
                title = spec.title,
                description = spec.description,
                status = OrchestrationTaskStatus.PENDING,
                dependsOnTaskIds = spec.dependsOn.mapNotNull { idMap[it] },
                targetFilePath = spec.targetFilePath,
                riskLevel = spec.riskLevel,
                requiresApproval = spec.requiresApproval,
                isCodeTask = spec.isCodeTask
            )
            taskMap[taskId] = task
            updateTask(task, onTaskUpdated)
        }

        // --- Node 3: Dependency-ordered execution scheduler ---
        val outputByTaskId = mutableMapOf<String, String>()
        while (taskMap.values.any { !it.status.isTerminal() }) {
            // Propagate upstream failures so dependents never deadlock
            var failedAnyBlocked = false
            for (task in taskMap.values.filter { it.status == OrchestrationTaskStatus.PENDING }) {
                val failedDep = task.dependsOnTaskIds.firstOrNull { depId ->
                    taskMap[depId]?.status == OrchestrationTaskStatus.FAILED
                }
                if (failedDep != null) {
                    val depTitle = taskMap[failedDep]?.title ?: failedDep
                    val blocked = task.copy(
                        status = OrchestrationTaskStatus.FAILED,
                        errorMessage = "Blocked: dependency '$depTitle' did not complete."
                    )
                    taskMap[task.id] = blocked
                    updateTask(blocked, onTaskUpdated)
                    emitMessage(
                        runId = runId,
                        projectId = projectId,
                        from = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                        to = task.agentId,
                        taskId = task.id,
                        kind = AgentMessageKind.ERROR,
                        content = "Skipped '${task.title}' because prerequisite '$depTitle' failed."
                    )
                    failedAnyBlocked = true
                }
            }
            if (failedAnyBlocked) {
                emitProgress(taskMap, "Resolving blocked dependencies...", onProgress)
                continue
            }

            val nextReady = taskMap.values.firstOrNull { task ->
                task.status == OrchestrationTaskStatus.PENDING &&
                    task.dependsOnTaskIds.all { depId ->
                        taskMap[depId]?.status == OrchestrationTaskStatus.COMPLETED
                    }
            } ?: break

            val updated = executeSingleTask(
                context = context,
                initialTask = nextReady,
                upstreamOutputs = outputByTaskId,
                onStageChanged = onStageChanged,
                onTaskUpdated = onTaskUpdated
            )
            taskMap[updated.id] = updated
            if (updated.status == OrchestrationTaskStatus.COMPLETED) {
                outputByTaskId[updated.id] = updated.outputSummary
                if (updated.targetFilePath.isNotBlank() && updated.isCodeTask) {
                    filesWritten.add(updated.targetFilePath)
                }
            }
            emitProgress(taskMap, "${SpecialistAgentCatalog.findById(updated.agentId).name}: ${updated.title}", onProgress)
        }

        // --- Node 4: Main Assistant final synthesis ---
        onStageChanged("Main Assistant synthesizing final results...")
        val allTasks = taskMap.values.toList()
        val completed = allTasks.count { it.status == OrchestrationTaskStatus.COMPLETED }
        val failed = allTasks.count { it.status == OrchestrationTaskStatus.FAILED }

        val synthesisPrompt = buildSynthesisPrompt(context, allTasks, filesWritten)
        val (finalSummary, synthProvider) = try {
            executeWithRetry(
                agent = SpecialistAgentCatalog.MAIN_ASSISTANT,
                projectId = projectId,
                prompt = synthesisPrompt,
                maxRetries = 1
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            "Mission completed $completed/${allTasks.size} tasks ($failed failed). Synthesis unavailable: ${e.message}" to "Orchestrator"
        }

        emitMessage(
            runId = runId,
            projectId = projectId,
            from = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
            to = "user",
            kind = AgentMessageKind.SUMMARY,
            content = "[via $synthProvider]\n$finalSummary"
        )
        emitProgress(taskMap, "Finished: $completed completed, $failed failed", onProgress)

        return MissionResult(
            runId = runId,
            summary = finalSummary,
            tasks = allTasks,
            filesWritten = filesWritten.distinct(),
            completedCount = completed,
            failedCount = failed
        )
    }

    /**
     * Retries a single failed task (and lets the caller re-evaluate downstream state).
     */
    suspend fun retryTask(
        context: MissionContext,
        task: OrchestrationTask,
        completedOutputs: Map<String, String>,
        onStageChanged: (String) -> Unit = {},
        onTaskUpdated: (OrchestrationTask) -> Unit = {}
    ): OrchestrationTask {
        val reset = task.copy(
            status = OrchestrationTaskStatus.PENDING,
            errorMessage = "",
            retryCount = task.retryCount + 1
        )
        return executeSingleTask(context, reset, completedOutputs, onStageChanged, onTaskUpdated)
    }

    private suspend fun executeSingleTask(
        context: MissionContext,
        initialTask: OrchestrationTask,
        upstreamOutputs: Map<String, String>,
        onStageChanged: (String) -> Unit,
        onTaskUpdated: (OrchestrationTask) -> Unit
    ): OrchestrationTask {
        val agent = SpecialistAgentCatalog.findById(initialTask.agentId)
        val runId = initialTask.runId
        val projectId = context.projectId

        // Delegate message from Main Assistant -> Specialist
        emitMessage(
            runId = runId,
            projectId = projectId,
            from = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
            to = agent.id,
            taskId = initialTask.id,
            kind = AgentMessageKind.DELEGATE,
            content = "Delegating '${initialTask.title}' (Risk: ${initialTask.riskLevel.label}${if (initialTask.targetFilePath.isNotBlank()) ", target: ${initialTask.targetFilePath}" else ""})."
        )

        val safePath = OrchestrationPlanParser.sanitizeWorkspacePath(initialTask.targetFilePath)
        if (initialTask.targetFilePath.isNotBlank() && safePath.isBlank()) {
            val blocked = initialTask.copy(
                status = OrchestrationTaskStatus.FAILED,
                errorMessage = "Blocked unsafe target path: '${initialTask.targetFilePath}'."
            )
            updateTask(blocked, onTaskUpdated)
            emitMessage(
                runId = runId,
                projectId = projectId,
                from = SpecialistAgentCatalog.SECURITY_AUDITOR.id,
                to = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                taskId = initialTask.id,
                kind = AgentMessageKind.ERROR,
                content = blocked.errorMessage
            )
            return blocked
        }

        // Permission check & Human-in-the-loop approval gate for risky operations
        val targetExists = safePath.isNotBlank() && gateway.fileExists(projectId, safePath)
        val isOverwrite = targetExists && initialTask.isCodeTask
        val needsApproval = initialTask.requiresApproval ||
            initialTask.riskLevel.requiresGate() ||
            isOverwrite ||
            agent.permissions.contains(AgentPermission.DELETE_FILE)

        if (needsApproval) {
            val reason = when {
                isOverwrite -> "Overwriting existing file '$safePath' requires your approval."
                initialTask.riskLevel.requiresGate() -> "${initialTask.riskLevel.label}-risk task flagged for explicit approval."
                else -> "Agent '${agent.name}' requested permission to perform '${initialTask.title}'."
            }
            val pendingTask = initialTask.copy(status = OrchestrationTaskStatus.PLANNING)
            updateTask(pendingTask, onTaskUpdated)
            onStageChanged("Awaiting approval: ${initialTask.title}")
            emitMessage(
                runId = runId,
                projectId = projectId,
                from = agent.id,
                to = "user",
                taskId = initialTask.id,
                kind = AgentMessageKind.APPROVAL,
                content = "Approval required: $reason"
            )
            val approved = gateway.requestUserApproval(
                PendingApprovalRequest(
                    taskId = initialTask.id,
                    agentId = agent.id,
                    agentName = agent.name,
                    actionTitle = initialTask.title,
                    riskLevel = if (isOverwrite && initialTask.riskLevel == RiskLevel.LOW) RiskLevel.MEDIUM else initialTask.riskLevel,
                    detail = reason,
                    targetPath = safePath,
                    previewSnippet = initialTask.description.take(280)
                )
            )
            if (!approved) {
                val denied = initialTask.copy(
                    status = OrchestrationTaskStatus.FAILED,
                    errorMessage = "Rejected by user approval gate."
                )
                updateTask(denied, onTaskUpdated)
                emitMessage(
                    runId = runId,
                    projectId = projectId,
                    from = "user",
                    to = agent.id,
                    taskId = initialTask.id,
                    kind = AgentMessageKind.APPROVAL,
                    content = "User DENIED '${initialTask.title}'. Operation aborted safely."
                )
                return denied
            }
            emitMessage(
                runId = runId,
                projectId = projectId,
                from = "user",
                to = agent.id,
                taskId = initialTask.id,
                kind = AgentMessageKind.APPROVAL,
                content = "User APPROVED '${initialTask.title}'."
            )
        }

        // Execute specialist task with automatic retry on transient failure
        var current = initialTask.copy(status = OrchestrationTaskStatus.RUNNING)
        updateTask(current, onTaskUpdated)
        onStageChanged("${agent.name}: ${initialTask.title}")
        gateway.logEvent(projectId, "AGENT", agent.shortBadge, "Running: ${initialTask.title}")

        val taskPrompt = buildSpecialistPrompt(context, current, safePath, upstreamOutputs)
        var lastError: Exception? = null
        var outputText = ""
        var providerUsed = ""
        var attempt = current.retryCount

        while (attempt <= current.maxRetries) {
            try {
                val result = gateway.executeAgentLlm(agent, projectId, taskPrompt)
                outputText = result.first
                providerUsed = result.second
                lastError = null
                break
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
                attempt++
                if (attempt <= current.maxRetries) {
                    current = current.copy(
                        retryCount = attempt,
                        errorMessage = "Retrying ($attempt/${current.maxRetries}): ${e.message?.take(120)}"
                    )
                    updateTask(current, onTaskUpdated)
                    emitMessage(
                        runId = runId,
                        projectId = projectId,
                        from = agent.id,
                        to = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                        taskId = current.id,
                        kind = AgentMessageKind.ERROR,
                        content = "Attempt failed (${e.message}). Retrying ($attempt/${current.maxRetries})..."
                    )
                    if (retryDelayMs > 0) delay(retryDelayMs)
                }
            }
        }

        if (lastError != null) {
            val failed = current.copy(
                status = OrchestrationTaskStatus.FAILED,
                errorMessage = lastError.message ?: "Execution failed after retries.",
                retryCount = attempt.coerceAtMost(current.maxRetries)
            )
            updateTask(failed, onTaskUpdated)
            gateway.logEvent(projectId, "ERROR", agent.shortBadge, "${current.title} failed: ${failed.errorMessage}")
            emitMessage(
                runId = runId,
                projectId = projectId,
                from = agent.id,
                to = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                taskId = current.id,
                kind = AgentMessageKind.ERROR,
                content = "Failed: ${failed.errorMessage}"
            )
            return failed
        }

        // Write generated file if specialist has WRITE_FILE permission and task targets a file
        if (safePath.isNotBlank() && agent.permissions.contains(AgentPermission.WRITE_FILE) && current.isCodeTask) {
            val extracted = extractCodeBlocks(outputText).firstOrNull()?.code?.takeIf { it.isNotBlank() }
                ?: outputText.trim()
            if (extracted.isNotBlank()) {
                gateway.writeFile(projectId, safePath, extracted)
                gateway.logEvent(projectId, "SUCCESS", agent.shortBadge, "Wrote $safePath")
            }
        }

        // Quality gates: Reviewing / Testing transitions
        var summary = outputText.trim().take(2400)
        if (agent.id == SpecialistAgentCatalog.TESTING_AGENT.id || agent.permissions.contains(AgentPermission.RUN_TESTS)) {
            current = current.copy(status = OrchestrationTaskStatus.TESTING, providerUsed = providerUsed)
            updateTask(current, onTaskUpdated)
            val (errCount, scanReport) = gateway.runStaticScan(projectId)
            summary = "$summary\n\n[Static Verification] $errCount error(s). $scanReport".take(2800)
            emitMessage(
                runId = runId,
                projectId = projectId,
                from = agent.id,
                to = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                taskId = current.id,
                kind = AgentMessageKind.TEST,
                content = "Verification scan complete: $errCount error(s).\n${outputText.take(1200)}"
            )
        } else if (agent.id == SpecialistAgentCatalog.CODE_REVIEWER.id ||
            agent.id == SpecialistAgentCatalog.SECURITY_AUDITOR.id ||
            current.isCodeTask
        ) {
            current = current.copy(status = OrchestrationTaskStatus.REVIEWING, providerUsed = providerUsed)
            updateTask(current, onTaskUpdated)
            val kind = if (agent.id == SpecialistAgentCatalog.CODE_REVIEWER.id || agent.id == SpecialistAgentCatalog.SECURITY_AUDITOR.id) {
                AgentMessageKind.REVIEW
            } else {
                AgentMessageKind.RESULT
            }
            emitMessage(
                runId = runId,
                projectId = projectId,
                from = agent.id,
                to = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                taskId = current.id,
                kind = kind,
                content = "[via $providerUsed]\n${outputText.take(1500)}"
            )
        } else {
            emitMessage(
                runId = runId,
                projectId = projectId,
                from = agent.id,
                to = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                taskId = current.id,
                kind = AgentMessageKind.RESULT,
                content = "[via $providerUsed]\n${outputText.take(1500)}"
            )
        }

        val completed = current.copy(
            status = OrchestrationTaskStatus.COMPLETED,
            outputSummary = summary,
            errorMessage = "",
            providerUsed = providerUsed
        )
        updateTask(completed, onTaskUpdated)
        return completed
    }

    private suspend fun requestStructuredPlan(
        context: MissionContext,
        analysisText: String,
        candidates: List<SpecialistAgent>,
        projectId: String
    ): OrchestrationPlan {
        val rosterText = candidates.joinToString("\n") {
            "- ${it.id} (${it.name}): ${it.description}"
        }
        val prompt = """
            You are creating an execution DAG for DevMind AI.
            PROJECT: ${context.projectName} (${context.projectType.displayName})
            STACK: ${context.stack}
            EXISTING FILES (${context.existingFilePaths.size}): ${context.existingFilePaths.take(20).joinToString(", ").ifBlank { "none" }}
            USER REQUEST: ${context.userRequest}
            MAIN AGENT ANALYSIS:
            ${analysisText.take(1500)}

            AVAILABLE SPECIALIST AGENT IDS:
            $rosterText

            Return ONLY a single valid JSON object (no commentary before or after):
            {
              "summary": "1-2 sentence mission summary",
              "tasks": [
                {
                  "id": "t1",
                  "agentId": "system_architect",
                  "title": "Short task title",
                  "description": "Concrete actionable instruction",
                  "dependsOn": [],
                  "targetFilePath": "relative/path.ext or empty string",
                  "riskLevel": "LOW|MEDIUM|HIGH|CRITICAL",
                  "requiresApproval": false,
                  "isCodeTask": false
                }
              ]
            }
            Rules:
            - Produce 3 to 7 ordered tasks.
            - Use ONLY valid agentId values from the list above.
            - Never include cyclic dependencies or "../" in paths.
            - Mark file overwrites, destructive changes, or sensitive security changes as HIGH risk and requiresApproval=true.
            - Include a code_reviewer, testing_agent, or security_auditor task at the end depending on the request.
        """.trimIndent()

        val (firstRaw, _) = gateway.executeAgentLlm(
            SpecialistAgentCatalog.PROJECT_PLANNER,
            projectId,
            prompt
        )
        val firstParse = OrchestrationPlanParser.parse(firstRaw)
        if (firstParse.isSuccess) return firstParse.getOrThrow()

        // Single JSON repair retry (still real AI call — never fabricated plan!)
        val repairPrompt = """
            Your previous plan failed validation: ${firstParse.exceptionOrNull()?.message}
            Fix it and return ONLY the valid JSON object matching the exact schema with 3 to 6 acyclic tasks.
            Previous output:
            ${firstRaw.take(1500)}
        """.trimIndent()
        val (repairedRaw, _) = gateway.executeAgentLlm(
            SpecialistAgentCatalog.PROJECT_PLANNER,
            projectId,
            repairPrompt
        )
        return OrchestrationPlanParser.parse(repairedRaw).getOrThrow()
    }

    private suspend fun executeWithRetry(
        agent: SpecialistAgent,
        projectId: String,
        prompt: String,
        maxRetries: Int
    ): Pair<String, String> {
        var attempt = 0
        var lastError: Exception? = null
        while (attempt <= maxRetries) {
            try {
                return gateway.executeAgentLlm(agent, projectId, prompt)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
                attempt++
                if (attempt <= maxRetries && retryDelayMs > 0) delay(retryDelayMs)
            }
        }
        throw lastError ?: IllegalStateException("${agent.name} failed.")
    }

    private fun buildAnalysisPrompt(context: MissionContext, candidates: List<SpecialistAgent>): String = """
        Analyze this engineering request for project '${context.projectName}' (${context.projectType.displayName}, stack: ${context.stack}).
        Existing files: ${context.existingFilePaths.take(20).joinToString(", ").ifBlank { "none" }}
        User Request: ${context.userRequest}

        Candidate specialist agents: ${candidates.joinToString(", ") { "${it.id} (${it.name})" }}

        Briefly outline:
        1. Core goal & technical requirements
        2. Which specialist agents should collaborate and why
        3. Any risky operations that need explicit user approval
    """.trimIndent()

    private fun buildSpecialistPrompt(
        context: MissionContext,
        task: OrchestrationTask,
        safePath: String,
        upstreamOutputs: Map<String, String>
    ): String {
        val depsContext = task.dependsOnTaskIds.mapNotNull { depId ->
            upstreamOutputs[depId]?.let { "Upstream result ($depId):\n${it.take(900)}" }
        }.joinToString("\n\n")

        return buildString {
            appendLine("MISSION: ${context.userRequest}")
            appendLine("PROJECT: ${context.projectName} (${context.projectType.displayName}, ${context.stack})")
            appendLine("YOUR TASK: ${task.title}")
            appendLine("INSTRUCTIONS: ${task.description}")
            if (safePath.isNotBlank() && task.isCodeTask) {
                appendLine("TARGET FILE: $safePath")
                appendLine("Return the complete, production-ready code for `$safePath` inside a single fenced code block. Do not include TODO stubs or placeholder secrets.")
            }
            if (depsContext.isNotBlank()) {
                appendLine()
                appendLine("DEPENDENCY CONTEXT:")
                appendLine(depsContext)
            }
        }
    }

    private fun buildSynthesisPrompt(
        context: MissionContext,
        tasks: List<OrchestrationTask>,
        filesWritten: List<String>
    ): String = buildString {
        appendLine("Provide a concise executive handoff summary for this completed multi-agent run.")
        appendLine("Project: ${context.projectName} | Request: ${context.userRequest}")
        if (filesWritten.isNotEmpty()) {
            appendLine("Files written/updated: ${filesWritten.joinToString(", ")}")
        }
        appendLine("Task outcomes:")
        tasks.forEach { t ->
            val agent = SpecialistAgentCatalog.findById(t.agentId).name
            appendLine("- [${t.status.label}] $agent: ${t.title} ${if (t.errorMessage.isNotBlank()) "(${t.errorMessage})" else ""}")
        }
        appendLine("Summarize what succeeded, what failed or was denied, and recommended next steps in 4-6 bullet lines.")
    }

    private suspend fun updateTask(task: OrchestrationTask, onTaskUpdated: (OrchestrationTask) -> Unit) {
        val stamped = task.copy(updatedAt = System.currentTimeMillis())
        gateway.persistTask(stamped)
        onTaskUpdated(stamped)
    }

    private suspend fun emitMessage(
        runId: String,
        projectId: String,
        from: String,
        to: String,
        taskId: String = "",
        kind: AgentMessageKind,
        content: String
    ) {
        gateway.recordMessage(
            AgentMessage(
                runId = runId,
                projectId = projectId,
                fromAgentId = from,
                toAgentId = to,
                taskId = taskId,
                kind = kind,
                content = content.take(3200)
            )
        )
    }

    private fun emitProgress(
        taskMap: Map<String, OrchestrationTask>,
        stage: String,
        onProgress: (OrchestrationProgress) -> Unit
    ) {
        val total = taskMap.size
        val completed = taskMap.values.count { it.status == OrchestrationTaskStatus.COMPLETED }
        val failed = taskMap.values.count { it.status == OrchestrationTaskStatus.FAILED }
        val doneOrFailed = completed + failed
        val fraction = if (total > 0) doneOrFailed.toFloat() / total.toFloat() else 0f
        onProgress(
            OrchestrationProgress(
                completed = completed,
                failed = failed,
                total = total,
                fraction = fraction.coerceIn(0f, 1f),
                currentStage = stage
            )
        )
    }
}
