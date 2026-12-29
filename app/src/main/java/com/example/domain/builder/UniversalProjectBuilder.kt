package com.example.domain.builder

import com.example.domain.model.AgentSelectionHelper
import com.example.domain.model.BuilderConfirmationRequest
import com.example.domain.model.BuilderStage
import com.example.domain.model.BuilderTaskItem
import com.example.domain.model.BuilderTaskStatus
import com.example.domain.model.ProjectCategoryClassifier
import com.example.domain.model.ProjectType
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.SpecialistAgentCatalog
import com.example.domain.model.StepExecutionState
import com.example.domain.model.UniversalBlueprintParser
import com.example.domain.model.UniversalBuildStatus
import com.example.domain.model.UniversalBuilderState
import com.example.domain.model.UniversalProjectBlueprint
import com.example.domain.model.extractCodeBlocks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/**
 * Cooperative pause controller allowing users to pause, resume, or cancel
 * the 14-step Universal Project Builder between any two operations.
 */
class BuilderPauseController {
    private val paused = MutableStateFlow(false)

    val isPaused: Boolean get() = paused.value

    fun pause() {
        paused.value = true
    }

    fun resume() {
        paused.value = false
    }

    fun reset() {
        paused.value = false
    }

    suspend fun awaitIfPaused() {
        if (paused.value) {
            paused.first { !it }
        }
    }
}

interface UniversalBuilderGateway {
    suspend fun ensureProject(
        existingProjectId: String?,
        name: String,
        description: String,
        category: ProjectType,
        stack: String
    ): String

    suspend fun updateProjectArchitecture(projectId: String, summary: String)
    suspend fun resolveSkills(projectId: String, category: ProjectType, stack: String, prompt: String): List<String>
    suspend fun executeAgentLlm(agent: SpecialistAgent, projectId: String, prompt: String): Pair<String, String>
    suspend fun createFolder(projectId: String, path: String): Boolean
    suspend fun fileExists(projectId: String, path: String): Boolean
    suspend fun readFile(projectId: String, path: String): String?
    suspend fun writeFile(projectId: String, path: String, content: String, source: String): Boolean
    suspend fun runStaticScan(projectId: String): Pair<Int, List<Pair<String, String>>> // (errorCount, [(path, message)])
    suspend fun generateTestFiles(projectId: String): List<String>
    suspend fun createVersionSnapshot(projectId: String, summary: String, source: String)
    suspend fun recordAgentTask(projectId: String, agent: SpecialistAgent, title: String, status: String, detail: String)
    suspend fun logEvent(projectId: String, level: String, source: String, message: String)
    suspend fun requestConfirmation(request: BuilderConfirmationRequest): Boolean
}

/**
 * Executes all 14 stages of the Universal Autonomous Project Builder:
 * Understand -> Category -> Tech -> Skills -> Architecture -> Roadmap -> Structure ->
 * Assign Agents -> Generate Code -> Integrate Dependencies -> Run Tests -> Fix Errors ->
 * Generate Docs -> Prepare Export & Verify real disk existence.
 */
class UniversalProjectBuilder(
    private val gateway: UniversalBuilderGateway,
    private val pauseController: BuilderPauseController = BuilderPauseController()
) {
    suspend fun build(
        userPrompt: String,
        existingProjectId: String? = null,
        hintType: ProjectType? = null,
        onStateChanged: (UniversalBuilderState) -> Unit
    ): UniversalBuilderState {
        val cleanPrompt = userPrompt.trim()
        if (cleanPrompt.isBlank()) {
            throw IllegalArgumentException("Describe the project you want DevMind AI to build.")
        }

        val stageStates = BuilderStage.entries.associateWith { StepExecutionState.PENDING }.toMutableMap()
        val tasks = mutableListOf<BuilderTaskItem>()
        var state = UniversalBuilderState(
            projectId = existingProjectId,
            buildStatus = UniversalBuildStatus.RUNNING,
            stageStates = stageStates.toMap(),
            statusMessage = "Analyzing project request..."
        )

        fun publish(
            stage: BuilderStage? = state.currentStage,
            agentId: String = state.activeAgentId,
            buildStatus: UniversalBuildStatus = state.buildStatus,
            message: String = state.statusMessage,
            update: UniversalBuilderState.() -> UniversalBuilderState = { this }
        ) {
            state = state.copy(
                currentStage = stage,
                activeAgentId = agentId,
                buildStatus = buildStatus,
                stageStates = stageStates.toMap(),
                tasks = tasks.toList(),
                statusMessage = message
            ).update()
            onStateChanged(state)
        }

        suspend fun checkpoint(stage: BuilderStage, message: String) {
            if (pauseController.isPaused) {
                publish(stage = stage, buildStatus = UniversalBuildStatus.PAUSED, message = "Paused at ${stage.label}")
                pauseController.awaitIfPaused()
                publish(stage = stage, buildStatus = UniversalBuildStatus.RUNNING, message = message)
            }
        }

        fun markStage(stage: BuilderStage, stepState: StepExecutionState) {
            stageStates[stage] = stepState
        }

        fun upsertTask(item: BuilderTaskItem) {
            val idx = tasks.indexOfFirst { it.id == item.id }
            if (idx >= 0) tasks[idx] = item else tasks.add(item)
        }

        try {
            // --- Stage 1: Understand requirements ---
            checkpoint(BuilderStage.UNDERSTAND_REQUIREMENTS, "Understanding requirements...")
            markStage(BuilderStage.UNDERSTAND_REQUIREMENTS, StepExecutionState.RUNNING)
            val inferredCategory = ProjectCategoryClassifier.infer(cleanPrompt, hintType)
            val bootstrapProjectId = gateway.ensureProject(
                existingProjectId = existingProjectId,
                name = cleanPrompt.split(Regex("\\s+")).take(4).joinToString(" ").ifBlank { inferredCategory.displayName }.take(44),
                description = cleanPrompt,
                category = inferredCategory,
                stack = inferredCategory.defaultStack
            )
            publish(
                stage = BuilderStage.UNDERSTAND_REQUIREMENTS,
                agentId = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                message = "Main Assistant analyzing requirements..."
            ) { copy(projectId = bootstrapProjectId, projectCategory = inferredCategory) }

            val reqPrompt = """
                Analyze this software project request and extract concrete functional requirements, core gameplay/user loop, key modules, and risk points.
                Project Idea: $cleanPrompt
                Keep it crisp and engineering-focused (6-10 lines).
            """.trimIndent()
            val (requirementsText, _) = gateway.executeAgentLlm(
                SpecialistAgentCatalog.MAIN_ASSISTANT,
                bootstrapProjectId,
                reqPrompt
            )
            markStage(BuilderStage.UNDERSTAND_REQUIREMENTS, StepExecutionState.DONE)
            upsertTask(BuilderTaskItem("req", BuilderStage.UNDERSTAND_REQUIREMENTS, "Requirements Analysis", SpecialistAgentCatalog.MAIN_ASSISTANT.id, BuilderTaskStatus.COMPLETED, detail = "Analyzed"))

            // --- Stage 2 & 3: Identify category, select technology, architecture & roadmap ---
            checkpoint(BuilderStage.IDENTIFY_CATEGORY, "Identifying project category & stack...")
            markStage(BuilderStage.IDENTIFY_CATEGORY, StepExecutionState.RUNNING)
            markStage(BuilderStage.SELECT_TECHNOLOGY, StepExecutionState.RUNNING)
            publish(stage = BuilderStage.IDENTIFY_CATEGORY, agentId = SpecialistAgentCatalog.PROJECT_PLANNER.id, message = "Selecting category & technology stack...")

            val candidates = AgentSelectionHelper.selectRelevantSpecialists(inferredCategory, inferredCategory.defaultStack, cleanPrompt)
            val blueprintPrompt = buildBlueprintPrompt(cleanPrompt, inferredCategory, requirementsText, candidates)
            val (rawBlueprint, _) = gateway.executeAgentLlm(
                SpecialistAgentCatalog.PROJECT_PLANNER,
                bootstrapProjectId,
                blueprintPrompt
            )
            val blueprint = UniversalBlueprintParser.parse(rawBlueprint, cleanPrompt, inferredCategory).getOrElse { firstErr ->
                val repairPrompt = """
                    Previous blueprint JSON was invalid: ${firstErr.message}
                    Return ONLY a valid JSON object with projectName, category, technologyStack, summary, architectureSummary, roadmap, folders, files, dependencyFilePath, dependencies, assignedAgentIds.
                    Previous output:
                    ${rawBlueprint.take(1200)}
                """.trimIndent()
                val (repaired, _) = gateway.executeAgentLlm(SpecialistAgentCatalog.PROJECT_PLANNER, bootstrapProjectId, repairPrompt)
                UniversalBlueprintParser.parse(repaired, cleanPrompt, inferredCategory).getOrThrow()
            }

            markStage(BuilderStage.IDENTIFY_CATEGORY, StepExecutionState.DONE)
            markStage(BuilderStage.SELECT_TECHNOLOGY, StepExecutionState.DONE)
            publish(
                stage = BuilderStage.SELECT_TECHNOLOGY,
                message = "${blueprint.category.displayName} · ${blueprint.technologyStack}"
            ) {
                copy(
                    projectName = blueprint.projectName,
                    projectCategory = blueprint.category,
                    technologyStack = blueprint.technologyStack,
                    roadmap = blueprint.roadmap
                )
            }
            upsertTask(BuilderTaskItem("cat", BuilderStage.IDENTIFY_CATEGORY, "Category: ${blueprint.category.displayName}", SpecialistAgentCatalog.PROJECT_PLANNER.id, BuilderTaskStatus.COMPLETED))
            upsertTask(BuilderTaskItem("tech", BuilderStage.SELECT_TECHNOLOGY, "Stack: ${blueprint.technologyStack}", SpecialistAgentCatalog.SYSTEM_ARCHITECT.id, BuilderTaskStatus.COMPLETED))

            // --- Stage 4: Select appropriate development skills ---
            checkpoint(BuilderStage.SELECT_SKILLS, "Loading domain skills...")
            markStage(BuilderStage.SELECT_SKILLS, StepExecutionState.RUNNING)
            val selectedSkills = gateway.resolveSkills(bootstrapProjectId, blueprint.category, blueprint.technologyStack, cleanPrompt)
            markStage(BuilderStage.SELECT_SKILLS, StepExecutionState.DONE)
            upsertTask(BuilderTaskItem("skills", BuilderStage.SELECT_SKILLS, "Loaded ${selectedSkills.size} skill(s)", SpecialistAgentCatalog.MAIN_ASSISTANT.id, BuilderTaskStatus.COMPLETED, detail = selectedSkills.take(3).joinToString(", ")))
            publish(stage = BuilderStage.SELECT_SKILLS, message = "Skills ready: ${selectedSkills.take(3).joinToString(", ").ifBlank { "default" }}") {
                copy(selectedSkills = selectedSkills)
            }

            // --- Stage 5: Design project architecture ---
            checkpoint(BuilderStage.DESIGN_ARCHITECTURE, "Designing architecture...")
            markStage(BuilderStage.DESIGN_ARCHITECTURE, StepExecutionState.RUNNING)
            gateway.updateProjectArchitecture(bootstrapProjectId, blueprint.architectureSummary)
            markStage(BuilderStage.DESIGN_ARCHITECTURE, StepExecutionState.DONE)
            upsertTask(BuilderTaskItem("arch", BuilderStage.DESIGN_ARCHITECTURE, "System Architecture Blueprint", SpecialistAgentCatalog.SYSTEM_ARCHITECT.id, BuilderTaskStatus.COMPLETED))

            // --- Stage 6: Generate development roadmap ---
            checkpoint(BuilderStage.GENERATE_ROADMAP, "Finalizing roadmap...")
            markStage(BuilderStage.GENERATE_ROADMAP, StepExecutionState.DONE)
            upsertTask(BuilderTaskItem("road", BuilderStage.GENERATE_ROADMAP, "Roadmap (${blueprint.roadmap.size} milestones)", SpecialistAgentCatalog.PROJECT_PLANNER.id, BuilderTaskStatus.COMPLETED))

            // --- Stage 7: Create project structure ---
            checkpoint(BuilderStage.CREATE_STRUCTURE, "Creating folders on workspace disk...")
            markStage(BuilderStage.CREATE_STRUCTURE, StepExecutionState.RUNNING)
            var foldersCreated = 0
            for (folder in blueprint.folders) {
                checkpoint(BuilderStage.CREATE_STRUCTURE, "Creating $folder/...")
                if (gateway.createFolder(bootstrapProjectId, folder)) foldersCreated++
            }
            markStage(BuilderStage.CREATE_STRUCTURE, StepExecutionState.DONE)
            upsertTask(BuilderTaskItem("struct", BuilderStage.CREATE_STRUCTURE, "Created $foldersCreated folder(s)", SpecialistAgentCatalog.SYSTEM_ARCHITECT.id, BuilderTaskStatus.COMPLETED))

            // --- Stage 8: Assign specialist agents ---
            checkpoint(BuilderStage.ASSIGN_AGENTS, "Assigning specialist agents...")
            markStage(BuilderStage.ASSIGN_AGENTS, StepExecutionState.DONE)
            upsertTask(
                BuilderTaskItem(
                    "assign",
                    BuilderStage.ASSIGN_AGENTS,
                    "Assigned ${blueprint.assignedAgentIds.size} specialist agent(s)",
                    SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                    BuilderTaskStatus.COMPLETED,
                    detail = blueprint.assignedAgentIds.joinToString(", ") { SpecialistAgentCatalog.findById(it).shortBadge }
                )
            )

            // Queue pending file tasks so Dashboard counters show exact real progress
            blueprint.files.forEachIndexed { idx, file ->
                upsertTask(
                    BuilderTaskItem(
                        id = "file_$idx",
                        stage = BuilderStage.GENERATE_CODE,
                        title = "Generate ${file.path.substringAfterLast('/')}",
                        agentId = file.agentId,
                        status = BuilderTaskStatus.PENDING,
                        targetPath = file.path,
                        detail = file.purpose
                    )
                )
            }
            publish(stage = BuilderStage.GENERATE_CODE, message = "Preparing ${blueprint.files.size} source file(s)...")

            // Check if any planned target overwrites an existing file -> require explicit confirmation!
            val existingTargets = blueprint.files.map { it.path }.filter { gateway.fileExists(bootstrapProjectId, it) }
            val allowOverwrite = if (existingTargets.isNotEmpty()) {
                publish(
                    stage = BuilderStage.GENERATE_CODE,
                    buildStatus = UniversalBuildStatus.AWAITING_CONFIRMATION,
                    message = "Confirm overwriting ${existingTargets.size} existing file(s)..."
                ) {
                    copy(
                        confirmationRequest = BuilderConfirmationRequest(
                            title = "Confirm Overwriting Existing Files",
                            detail = "These files already exist in the workspace. Approve to update them or Skip to preserve your existing files untouched.",
                            affectedPaths = existingTargets
                        )
                    )
                }
                val approved = gateway.requestConfirmation(state.confirmationRequest!!)
                publish(
                    stage = BuilderStage.GENERATE_CODE,
                    buildStatus = UniversalBuildStatus.RUNNING,
                    message = if (approved) "Overwrite approved" else "Preserving existing files"
                ) { copy(confirmationRequest = null) }
                approved
            } else true

            // --- Stage 9: Generate real source code & verify each file on disk ---
            markStage(BuilderStage.GENERATE_CODE, StepExecutionState.RUNNING)
            val verifiedFiles = mutableListOf<String>()
            var codeFailures = 0

            blueprint.files.forEachIndexed { idx, spec ->
                checkpoint(BuilderStage.GENERATE_CODE, "Generating ${spec.path} (${idx + 1}/${blueprint.files.size})...")
                val taskId = "file_$idx"
                if (!allowOverwrite && spec.path in existingTargets) {
                    upsertTask(
                        BuilderTaskItem(taskId, BuilderStage.GENERATE_CODE, "Preserved ${spec.path}", spec.agentId, BuilderTaskStatus.COMPLETED, spec.path, "Skipped overwrite per user choice")
                    )
                    return@forEachIndexed
                }

                val specialist = SpecialistAgentCatalog.findById(spec.agentId)
                upsertTask(BuilderTaskItem(taskId, BuilderStage.GENERATE_CODE, "Writing ${spec.path}", specialist.id, BuilderTaskStatus.RUNNING, spec.path))
                publish(stage = BuilderStage.GENERATE_CODE, agentId = specialist.id, message = "${specialist.shortBadge} writing ${spec.path}...")

                try {
                    val filePrompt = """
                        Generate complete, production-ready source code for `${spec.path}` in project '${blueprint.projectName}'.
                        Category: ${blueprint.category.displayName} | Stack: ${blueprint.technologyStack}
                        Architecture: ${blueprint.architectureSummary}
                        Purpose: ${spec.purpose}
                        User Goal: $cleanPrompt

                        Return ONLY the complete file code inside a single fenced code block. Zero TODO stubs or hardcoded secrets.
                    """.trimIndent()
                    val (rawCode, providerLabel) = gateway.executeAgentLlm(specialist, bootstrapProjectId, filePrompt)
                    val code = extractCodeBlocks(rawCode).firstOrNull()?.code?.takeIf { it.isNotBlank() } ?: rawCode.trim()
                    if (code.isBlank()) throw IllegalStateException("Agent returned empty code for ${spec.path}")
                    val wrote = gateway.writeFile(bootstrapProjectId, spec.path, code, "UniversalBuilder (${specialist.shortBadge})")
                    val exists = wrote && gateway.fileExists(bootstrapProjectId, spec.path)
                    if (!exists) throw IllegalStateException("Post-write check failed for ${spec.path}")
                    verifiedFiles.add(spec.path)
                    upsertTask(BuilderTaskItem(taskId, BuilderStage.GENERATE_CODE, "Created ${spec.path}", specialist.id, BuilderTaskStatus.COMPLETED, spec.path, "Verified via $providerLabel"))
                    gateway.logEvent(bootstrapProjectId, "SUCCESS", specialist.shortBadge, "Verified ${spec.path} on disk.")
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    codeFailures++
                    upsertTask(BuilderTaskItem(taskId, BuilderStage.GENERATE_CODE, "Failed ${spec.path}", specialist.id, BuilderTaskStatus.FAILED, spec.path, errorMessage = e.message ?: "Write error"))
                    gateway.logEvent(bootstrapProjectId, "ERROR", specialist.shortBadge, "${spec.path}: ${e.message}")
                }
                publish(stage = BuilderStage.GENERATE_CODE) { copy(verifiedFileCount = verifiedFiles.size) }
            }
            markStage(BuilderStage.GENERATE_CODE, if (codeFailures == 0) StepExecutionState.DONE else StepExecutionState.FAILED)

            // --- Stage 10: Integrate dependencies ---
            checkpoint(BuilderStage.INTEGRATE_DEPENDENCIES, "Integrating dependencies...")
            markStage(BuilderStage.INTEGRATE_DEPENDENCIES, StepExecutionState.RUNNING)
            val depPath = blueprint.dependencyFilePath
            if (blueprint.dependencies.isNotEmpty() && !gateway.fileExists(bootstrapProjectId, depPath)) {
                val depContent = buildDependencyManifest(blueprint)
                if (gateway.writeFile(bootstrapProjectId, depPath, depContent, "UniversalBuilder (Deps)") && gateway.fileExists(bootstrapProjectId, depPath)) {
                    verifiedFiles.add(depPath)
                }
            }
            markStage(BuilderStage.INTEGRATE_DEPENDENCIES, StepExecutionState.DONE)
            upsertTask(BuilderTaskItem("deps", BuilderStage.INTEGRATE_DEPENDENCIES, "Dependencies (${blueprint.dependencies.size})", SpecialistAgentCatalog.SYSTEM_ARCHITECT.id, BuilderTaskStatus.COMPLETED, depPath))

            // --- Stage 11: Run available tests & static checks ---
            checkpoint(BuilderStage.RUN_TESTS, "Running tests & static analysis...")
            markStage(BuilderStage.RUN_TESTS, StepExecutionState.RUNNING)
            publish(stage = BuilderStage.RUN_TESTS, agentId = SpecialistAgentCatalog.TESTING_AGENT.id, message = "Testing Agent generating tests & scanning code...")
            val testFiles = runCatching { gateway.generateTestFiles(bootstrapProjectId) }.getOrDefault(emptyList())
            testFiles.forEach { if (gateway.fileExists(bootstrapProjectId, it)) verifiedFiles.add(it) }
            var (errorCount, errors) = gateway.runStaticScan(bootstrapProjectId)
            markStage(BuilderStage.RUN_TESTS, StepExecutionState.DONE)
            upsertTask(BuilderTaskItem("test", BuilderStage.RUN_TESTS, "Tests & Static Scan", SpecialistAgentCatalog.TESTING_AGENT.id, BuilderTaskStatus.COMPLETED, detail = "${testFiles.size} test file(s), $errorCount error(s)"))

            // --- Stage 12: Fix detected errors (bounded real AI repair loop) ---
            checkpoint(BuilderStage.FIX_ERRORS, "Fixing any detected errors...")
            markStage(BuilderStage.FIX_ERRORS, StepExecutionState.RUNNING)
            var fixedCount = 0
            if (errorCount > 0 && errors.isNotEmpty()) {
                val uniqueErrorFiles = errors.map { it.first }.distinct().take(3)
                for (errPath in uniqueErrorFiles) {
                    checkpoint(BuilderStage.FIX_ERRORS, "Repairing $errPath...")
                    val currentCode = gateway.readFile(bootstrapProjectId, errPath) ?: continue
                    val issuesForFile = errors.filter { it.first == errPath }.joinToString("\n") { "- ${it.second}" }
                    val fixPrompt = """
                        Fix the static/syntax/security errors in `$errPath`. Return ONLY the complete fixed code inside a fenced code block.
                        Errors:
                        $issuesForFile
                        Current code:
                        ```
                        ${currentCode.take(5000)}
                        ```
                    """.trimIndent()
                    runCatching {
                        val (fixedRaw, _) = gateway.executeAgentLlm(SpecialistAgentCatalog.DEBUGGING_AGENT, bootstrapProjectId, fixPrompt)
                        val fixedCode = extractCodeBlocks(fixedRaw).firstOrNull()?.code?.takeIf { it.isNotBlank() } ?: fixedRaw.trim()
                        if (fixedCode.isNotBlank() && gateway.writeFile(bootstrapProjectId, errPath, fixedCode, "UniversalBuilder (AutoFix)")) {
                            fixedCount++
                        }
                    }.onFailure { if (it is CancellationException) throw it }
                }
                val recheck = gateway.runStaticScan(bootstrapProjectId)
                errorCount = recheck.first
            }
            markStage(BuilderStage.FIX_ERRORS, if (errorCount == 0) StepExecutionState.DONE else StepExecutionState.FAILED)
            upsertTask(
                BuilderTaskItem(
                    "fix",
                    BuilderStage.FIX_ERRORS,
                    "Auto-Fix Diagnostics",
                    SpecialistAgentCatalog.DEBUGGING_AGENT.id,
                    if (errorCount == 0) BuilderTaskStatus.COMPLETED else BuilderTaskStatus.FAILED,
                    detail = if (fixedCount > 0) "Fixed $fixedCount file(s), $errorCount err left" else "$errorCount err remaining"
                )
            )

            // --- Stage 13: Generate documentation ---
            checkpoint(BuilderStage.GENERATE_DOCS, "Generating documentation...")
            markStage(BuilderStage.GENERATE_DOCS, StepExecutionState.RUNNING)
            val readmeContent = buildReadme(blueprint, verifiedFiles.distinct(), selectedSkills)
            if (gateway.writeFile(bootstrapProjectId, "README.md", readmeContent, "UniversalBuilder (Docs)") && gateway.fileExists(bootstrapProjectId, "README.md")) {
                verifiedFiles.add("README.md")
            }
            markStage(BuilderStage.GENERATE_DOCS, StepExecutionState.DONE)
            upsertTask(BuilderTaskItem("docs", BuilderStage.GENERATE_DOCS, "Generated README.md", SpecialistAgentCatalog.MAIN_ASSISTANT.id, BuilderTaskStatus.COMPLETED, "README.md"))

            // --- Stage 14: Prepare project export & verify disk existence ---
            checkpoint(BuilderStage.PREPARE_EXPORT, "Verifying & preparing export...")
            markStage(BuilderStage.PREPARE_EXPORT, StepExecutionState.RUNNING)
            val finalVerified = verifiedFiles.distinct().filter { gateway.fileExists(bootstrapProjectId, it) }
            val manifestJson = JSONObject().apply {
                put("projectName", blueprint.projectName)
                put("category", blueprint.category.name)
                put("technologyStack", blueprint.technologyStack)
                put("verifiedFilesCount", finalVerified.size)
                put("remainingErrors", errorCount)
                put("verifiedFiles", JSONArray(finalVerified))
                put("roadmap", JSONArray(blueprint.roadmap))
                put("assignedAgents", JSONArray(blueprint.assignedAgentIds))
            }.toString(2)
            val exportReady = gateway.writeFile(bootstrapProjectId, "DEVMIND_PROJECT.json", manifestJson, "UniversalBuilder (Export)") &&
                gateway.fileExists(bootstrapProjectId, "DEVMIND_PROJECT.json")

            gateway.createVersionSnapshot(
                bootstrapProjectId,
                "Universal build: ${finalVerified.size} verified file(s), $errorCount error(s)",
                "Universal Project Builder"
            )

            val fullyVerified = codeFailures == 0 && errorCount == 0 && finalVerified.isNotEmpty() && exportReady
            val finalStatus = if (fullyVerified) UniversalBuildStatus.COMPLETED_VERIFIED else UniversalBuildStatus.COMPLETED_WITH_ISSUES
            markStage(BuilderStage.PREPARE_EXPORT, if (exportReady) StepExecutionState.DONE else StepExecutionState.FAILED)
            upsertTask(
                BuilderTaskItem(
                    "export",
                    BuilderStage.PREPARE_EXPORT,
                    "Export Ready (${finalVerified.size} verified)",
                    SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                    if (exportReady) BuilderTaskStatus.COMPLETED else BuilderTaskStatus.FAILED,
                    "DEVMIND_PROJECT.json"
                )
            )
            gateway.recordAgentTask(
                bootstrapProjectId,
                SpecialistAgentCatalog.MAIN_ASSISTANT,
                "Universal Build: ${blueprint.projectName}",
                if (fullyVerified) "DONE" else "FAILED",
                "${finalVerified.size} verified files, $errorCount err(s)"
            )
            publish(
                stage = BuilderStage.PREPARE_EXPORT,
                agentId = SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                buildStatus = finalStatus,
                message = if (fullyVerified) {
                    "Verified complete: ${finalVerified.size} real files ready to export."
                } else {
                    "Completed with checks needed: ${finalVerified.size} files, $errorCount error(s), $codeFailures write failure(s)."
                }
            ) {
                copy(
                    verifiedFileCount = finalVerified.size,
                    staticErrorCount = errorCount,
                    fixedErrorCount = fixedCount,
                    exportManifestReady = exportReady
                )
            }
            return state
        } catch (ce: CancellationException) {
            publish(buildStatus = UniversalBuildStatus.CANCELLED, message = "Build cancelled by user.")
            throw ce
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Universal project build failed."
            publish(buildStatus = UniversalBuildStatus.FAILED, message = msg) {
                copy(errorMessage = msg)
            }
            throw e
        }
    }

    private fun buildBlueprintPrompt(
        prompt: String,
        inferred: ProjectType,
        requirements: String,
        candidates: List<SpecialistAgent>
    ): String = """
        Create a complete Universal Project Blueprint JSON for DevMind AI.
        USER IDEA: $prompt
        INITIAL CATEGORY HINT: ${inferred.name} (${inferred.displayName})
        REQUIREMENTS ANALYSIS:
        ${requirements.take(1200)}
        AVAILABLE AGENT IDS: ${candidates.joinToString(", ") { it.id }}

        Return ONLY a single valid JSON object:
        {
          "projectName": "Concise Project Name",
          "category": "ANDROID_APP|WEBSITE|WEB_APP|GAME_2D|GAME_3D|UNITY|UNREAL|AI_APP|AI_AGENT|DESKTOP_APP|VR_AR|BACKEND_SYSTEM|API_SERVICE|AUTOMATION_TOOL",
          "technologyStack": "Recommended modern stack",
          "summary": "1-2 sentence summary",
          "architectureSummary": "Modular layer design and data flow",
          "roadmap": ["Milestone 1", "Milestone 2", "Milestone 3", "Milestone 4"],
          "folders": ["src", "src/core", "docs"],
          "files": [
            {"path": "src/main.ext", "purpose": "Entry point", "agentId": "game_developer"}
          ],
          "dependencyFilePath": "${ProjectCategoryClassifier.defaultManifestPath(inferred)}",
          "dependencies": ["dep1", "dep2"],
          "assignedAgentIds": ["main_assistant", "system_architect", "game_developer", "testing_agent"]
        }
        Rules:
        - Include 4 to 6 realistic, essential source files matching the chosen category & stack.
        - Use ONLY safe relative paths (no "../" or leading "/").
    """.trimIndent()

    private fun buildDependencyManifest(bp: UniversalProjectBlueprint): String = when {
        bp.dependencyFilePath.endsWith("package.json") -> JSONObject().apply {
            put("name", bp.projectName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "devmind-project" })
            put("version", "0.1.0")
            put("private", true)
            put("dependencies", JSONObject().apply {
                bp.dependencies.forEach { dep ->
                    val name = dep.substringBefore('@').substringBefore(':').trim()
                    if (name.isNotBlank()) put(name, "latest")
                }
            })
        }.toString(2)
        bp.dependencyFilePath.endsWith("requirements.txt") -> bp.dependencies.joinToString("\n")
        bp.dependencyFilePath.endsWith("build.gradle.kts") -> buildString {
            appendLine("// Generated dependency manifest for ${bp.projectName}")
            appendLine("dependencies {")
            bp.dependencies.forEach { dep -> appendLine("    implementation(\"$dep\")") }
            appendLine("}")
        }
        else -> bp.dependencies.joinToString("\n")
    }

    private fun buildReadme(
        bp: UniversalProjectBlueprint,
        verifiedFiles: List<String>,
        skills: List<String>
    ): String = buildString {
        appendLine("# ${bp.projectName}")
        appendLine()
        appendLine("**Category:** ${bp.category.displayName}  ")
        appendLine("**Technology Stack:** ${bp.technologyStack}  ")
        if (skills.isNotEmpty()) appendLine("**Applied Skills:** ${skills.joinToString(", ")}  ")
        appendLine()
        appendLine("## Overview")
        appendLine(bp.summary)
        appendLine()
        appendLine("## Architecture")
        appendLine(bp.architectureSummary)
        appendLine()
        appendLine("## Development Roadmap")
        bp.roadmap.forEachIndexed { idx, step -> appendLine("${idx + 1}. $step") }
        appendLine()
        appendLine("## Verified Workspace Files (${verifiedFiles.size})")
        verifiedFiles.forEach { appendLine("- `$it`") }
    }
}
