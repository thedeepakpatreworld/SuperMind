package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class BuilderStage(val order: Int, val label: String) {
    UNDERSTAND_REQUIREMENTS(1, "Understand requirements"),
    IDENTIFY_CATEGORY(2, "Identify project category"),
    SELECT_TECHNOLOGY(3, "Select technology"),
    SELECT_SKILLS(4, "Select development skills"),
    DESIGN_ARCHITECTURE(5, "Design architecture"),
    GENERATE_ROADMAP(6, "Generate roadmap"),
    CREATE_STRUCTURE(7, "Create project structure"),
    ASSIGN_AGENTS(8, "Assign specialist agents"),
    GENERATE_CODE(9, "Generate code"),
    INTEGRATE_DEPENDENCIES(10, "Integrate dependencies"),
    RUN_TESTS(11, "Run available tests"),
    FIX_ERRORS(12, "Fix errors"),
    GENERATE_DOCS(13, "Generate documentation"),
    PREPARE_EXPORT(14, "Prepare project export")
}

enum class UniversalBuildStatus(val label: String) {
    IDLE("Idle"),
    RUNNING("Building"),
    PAUSED("Paused"),
    AWAITING_CONFIRMATION("Confirm Required"),
    VERIFYING("Verifying"),
    COMPLETED_VERIFIED("Verified"),
    COMPLETED_WITH_ISSUES("Completed w/ Issues"),
    CANCELLED("Cancelled"),
    FAILED("Failed");

    fun isActive(): Boolean = this == RUNNING || this == PAUSED || this == AWAITING_CONFIRMATION || this == VERIFYING
}

enum class BuilderTaskStatus(val label: String) {
    PENDING("Pending"),
    RUNNING("Running"),
    COMPLETED("Completed"),
    FAILED("Failed")
}

data class BuilderTaskItem(
    val id: String = UUID.randomUUID().toString(),
    val stage: BuilderStage,
    val title: String,
    val agentId: String,
    val status: BuilderTaskStatus = BuilderTaskStatus.PENDING,
    val targetPath: String = "",
    val detail: String = "",
    val errorMessage: String = ""
)

data class BuilderPlannedFile(
    val path: String,
    val purpose: String,
    val agentId: String
)

data class UniversalProjectBlueprint(
    val projectName: String,
    val category: ProjectType,
    val technologyStack: String,
    val summary: String,
    val architectureSummary: String,
    val roadmap: List<String>,
    val folders: List<String>,
    val files: List<BuilderPlannedFile>,
    val dependencyFilePath: String,
    val dependencies: List<String>,
    val assignedAgentIds: List<String>
)

data class BuilderConfirmationRequest(
    val title: String,
    val detail: String,
    val affectedPaths: List<String>
)

data class UniversalBuilderState(
    val projectId: String? = null,
    val projectName: String = "",
    val projectCategory: ProjectType? = null,
    val technologyStack: String = "",
    val currentStage: BuilderStage? = null,
    val activeAgentId: String = "",
    val buildStatus: UniversalBuildStatus = UniversalBuildStatus.IDLE,
    val stageStates: Map<BuilderStage, StepExecutionState> = emptyMap(),
    val tasks: List<BuilderTaskItem> = emptyList(),
    val roadmap: List<String> = emptyList(),
    val selectedSkills: List<String> = emptyList(),
    val verifiedFileCount: Int = 0,
    val staticErrorCount: Int = 0,
    val fixedErrorCount: Int = 0,
    val exportManifestReady: Boolean = false,
    val confirmationRequest: BuilderConfirmationRequest? = null,
    val statusMessage: String = "",
    val errorMessage: String? = null
) {
    val completedTasks: Int get() = tasks.count { it.status == BuilderTaskStatus.COMPLETED }
    val pendingTasks: Int get() = tasks.count { it.status == BuilderTaskStatus.PENDING || it.status == BuilderTaskStatus.RUNNING }
    val failedTasks: Int get() = tasks.count { it.status == BuilderTaskStatus.FAILED }
    val stageFraction: Float
        get() {
            val done = stageStates.values.count { it == StepExecutionState.DONE || it == StepExecutionState.FAILED }
            return (done.toFloat() / BuilderStage.entries.size.toFloat()).coerceIn(0f, 1f)
        }
}

object ProjectCategoryClassifier {
    fun infer(description: String, hint: ProjectType? = null): ProjectType {
        val text = description.lowercase()
        return when {
            Regex("""\bunreal\b|blueprint|uproperty|ue5""").containsMatchIn(text) -> ProjectType.UNREAL
            Regex("""\bunity\b|monobehaviour|scriptableobject|urp""").containsMatchIn(text) -> ProjectType.UNITY
            Regex("""\bvr\b|\bar\b|\bxr\b|openxr|arcore|headset|spatial""").containsMatchIn(text) -> ProjectType.VR_AR
            Regex("""\b3d\b|three\.?js|webgl|shader|horse racing|jockey|racing game|rpg 3d|fps game""").containsMatchIn(text) -> ProjectType.GAME_3D
            Regex("""\b2d\b|platformer|arcade|sprite|tilemap|pixel game|side scroller""").containsMatchIn(text) -> ProjectType.GAME_2D
            Regex("""ai agent|multi-agent|langgraph|autonomous agent|tool calling""").containsMatchIn(text) -> ProjectType.AI_AGENT
            Regex("""\brag\b|\bllm\b|chatbot|ai app|machine learning|embedding|classifier""").containsMatchIn(text) -> ProjectType.AI_APP
            Regex("""\bandroid\b|kotlin|jetpack compose|\bapk\b|play store""").containsMatchIn(text) -> ProjectType.ANDROID_APP
            Regex("""\bdesktop\b|tauri|electron|windows app|macos app|compose multiplatform""").containsMatchIn(text) -> ProjectType.DESKTOP_APP
            Regex("""\bapi\b|rest endpoint|graphql|openapi|fastapi|webhook""").containsMatchIn(text) -> ProjectType.API_SERVICE
            Regex("""\bbackend\b|microservice|postgres|server|distributed|auth service""").containsMatchIn(text) -> ProjectType.BACKEND_SYSTEM
            Regex("""\bautomation\b|scraper|\bcli\b|cron|pipeline script""").containsMatchIn(text) -> ProjectType.AUTOMATION_TOOL
            Regex("""landing page|portfolio|marketing site|\bwebsite\b|blog site""").containsMatchIn(text) -> ProjectType.WEBSITE
            Regex("""web app|dashboard|saas|react|next\.js|vue|svelte""").containsMatchIn(text) -> ProjectType.WEB_APP
            hint != null -> hint
            else -> ProjectType.WEB_APP
        }
    }

    fun defaultManifestPath(type: ProjectType): String = when (type) {
        ProjectType.ANDROID_APP, ProjectType.DESKTOP_APP, ProjectType.BACKEND_SYSTEM -> "build.gradle.kts"
        ProjectType.WEBSITE, ProjectType.WEB_APP, ProjectType.GAME_2D, ProjectType.GAME_3D -> "package.json"
        ProjectType.AI_APP, ProjectType.AI_AGENT, ProjectType.API_SERVICE, ProjectType.AUTOMATION_TOOL -> "requirements.txt"
        ProjectType.UNITY, ProjectType.VR_AR -> "Packages/manifest.json"
        ProjectType.UNREAL -> "Project.uproject"
    }
}

object UniversalBlueprintParser {
    private const val MAX_FILES = 8
    private const val MAX_FOLDERS = 10

    fun parse(raw: String, fallbackDescription: String, fallbackType: ProjectType): Result<UniversalProjectBlueprint> {
        val jsonText = extractJson(raw)
            ?: return Result.failure(IllegalArgumentException("Blueprint response did not contain valid JSON."))

        return runCatching {
            val root = JSONObject(jsonText)
            val inferred = ProjectCategoryClassifier.infer(fallbackDescription, fallbackType)
            val rawCat = root.optString("category", inferred.name).trim().uppercase()
            val category = ProjectType.entries.firstOrNull { it.name == rawCat } ?: inferred

            val name = root.optString("projectName", "")
                .trim()
                .ifBlank { fallbackDescription.split(Regex("\\s+")).take(4).joinToString(" ").ifBlank { category.displayName } }
                .take(48)
            val stack = root.optString("technologyStack", category.defaultStack).trim().ifBlank { category.defaultStack }.take(120)
            val summary = root.optString("summary", fallbackDescription.take(200)).trim().take(360)
            val arch = root.optString("architectureSummary", "Modular ${category.displayName} architecture using $stack.").trim().take(1200)

            val roadmap = root.optJSONArray("roadmap").toStringList(max = 8)
                .ifEmpty { listOf("Scaffold core structure", "Implement core features", "Integrate dependencies", "Run verification & tests", "Generate docs & export") }

            val folders = root.optJSONArray("folders").toStringList(max = MAX_FOLDERS)
                .mapNotNull { OrchestrationPlanParser.sanitizeWorkspacePath(it).takeIf { p -> p.isNotBlank() } }
                .distinct()

            val filesArr = root.optJSONArray("files") ?: JSONArray()
            val files = mutableListOf<BuilderPlannedFile>()
            for (i in 0 until minOf(filesArr.length(), MAX_FILES)) {
                val obj = filesArr.optJSONObject(i) ?: continue
                val safePath = OrchestrationPlanParser.sanitizeWorkspacePath(obj.optString("path", ""))
                if (safePath.isBlank()) continue
                val purpose = obj.optString("purpose", "Core project file").trim().take(240)
                val rawAgent = obj.optString("agentId", "").trim().lowercase()
                val agentId = if (SpecialistAgentCatalog.exists(rawAgent)) rawAgent else defaultBuilderAgent(category)
                if (files.none { it.path == safePath }) {
                    files.add(BuilderPlannedFile(path = safePath, purpose = purpose, agentId = agentId))
                }
            }
            if (files.isEmpty()) {
                throw IllegalArgumentException("Blueprint contained no valid safe file targets.")
            }

            val depPathRaw = root.optString("dependencyFilePath", ProjectCategoryClassifier.defaultManifestPath(category))
            val depPath = OrchestrationPlanParser.sanitizeWorkspacePath(depPathRaw)
                .ifBlank { ProjectCategoryClassifier.defaultManifestPath(category) }
            val deps = root.optJSONArray("dependencies").toStringList(max = 16)
            val assigned = root.optJSONArray("assignedAgentIds").toStringList(max = 10)
                .filter { SpecialistAgentCatalog.exists(it) }
                .ifEmpty {
                    (listOf(
                        SpecialistAgentCatalog.MAIN_ASSISTANT.id,
                        SpecialistAgentCatalog.PROJECT_PLANNER.id,
                        SpecialistAgentCatalog.SYSTEM_ARCHITECT.id,
                        defaultBuilderAgent(category),
                        SpecialistAgentCatalog.TESTING_AGENT.id,
                        SpecialistAgentCatalog.DEBUGGING_AGENT.id,
                        SpecialistAgentCatalog.SECURITY_AUDITOR.id
                    ) + files.map { it.agentId }).distinct()
                }

            UniversalProjectBlueprint(
                projectName = name,
                category = category,
                technologyStack = stack,
                summary = summary,
                architectureSummary = arch,
                roadmap = roadmap,
                folders = folders,
                files = files,
                dependencyFilePath = depPath,
                dependencies = deps,
                assignedAgentIds = assigned
            )
        }
    }

    fun defaultBuilderAgent(type: ProjectType): String = when (type) {
        ProjectType.ANDROID_APP, ProjectType.DESKTOP_APP -> SpecialistAgentCatalog.ANDROID_DEVELOPER.id
        ProjectType.WEBSITE, ProjectType.WEB_APP -> SpecialistAgentCatalog.WEB_DEVELOPER.id
        ProjectType.GAME_2D, ProjectType.GAME_3D, ProjectType.VR_AR -> SpecialistAgentCatalog.GAME_DEVELOPER.id
        ProjectType.UNITY -> SpecialistAgentCatalog.UNITY_SPECIALIST.id
        ProjectType.UNREAL -> SpecialistAgentCatalog.UNREAL_SPECIALIST.id
        ProjectType.AI_APP, ProjectType.AUTOMATION_TOOL -> SpecialistAgentCatalog.AI_APP_DEVELOPER.id
        ProjectType.AI_AGENT -> SpecialistAgentCatalog.AI_AGENT_DEVELOPER.id
        ProjectType.BACKEND_SYSTEM, ProjectType.API_SERVICE -> SpecialistAgentCatalog.BACKEND_DEVELOPER.id
    }

    private fun JSONArray?.toStringList(max: Int): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until minOf(length(), max)) {
                val item = optString(i).trim()
                if (item.isNotBlank()) add(item.take(180))
            }
        }
    }

    private fun extractJson(raw: String): String? {
        val fenced = Regex("```(?:json)?\\s*(\\{[\\s\\S]*?})\\s*```", RegexOption.IGNORE_CASE)
            .find(raw)?.groupValues?.get(1)
        if (!fenced.isNullOrBlank()) return fenced.trim()
        val s = raw.indexOf('{')
        val e = raw.lastIndexOf('}')
        return if (s >= 0 && e > s) raw.substring(s, e + 1).trim() else null
    }
}
