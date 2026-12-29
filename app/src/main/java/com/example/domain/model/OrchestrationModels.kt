package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class AgentPermission(val label: String) {
    READ_PROJECT("Read Project"),
    SEARCH_SKILLS("Load Skills"),
    PLAN_TASKS("Plan Tasks"),
    DELEGATE_AGENTS("Delegate Agents"),
    WRITE_FILE("Write File"),
    OVERWRITE_FILE("Overwrite File"),
    DELETE_FILE("Delete File"),
    RUN_STATIC_SCAN("Static Scan"),
    RUN_TESTS("Run Tests"),
    SECURITY_AUDIT("Security Audit"),
    REQUEST_APPROVAL("Approval Gate")
}

enum class AgentTool(val label: String) {
    PROJECT_CONTEXT("Project Context"),
    FILE_READER("File Reader"),
    FILE_WRITER("File Writer"),
    FILE_DELETER("File Deleter"),
    SKILL_ROUTER("Skill Auto-Router"),
    MODEL_ROUTER("Smart Model Router"),
    STATIC_ANALYZER("Static Analyzer"),
    TEST_GENERATOR("Test Suite Builder"),
    DEBUG_AUDITOR("Deep Debug Auditor"),
    SECURITY_SCANNER("Security Scanner"),
    TASK_BOARD("Task DAG Board"),
    VERSION_SNAPSHOT("Version Snapshot")
}

enum class OrchestrationTaskStatus(val label: String) {
    PENDING("Pending"),
    PLANNING("Planning"),
    RUNNING("Running"),
    REVIEWING("Reviewing"),
    TESTING("Testing"),
    COMPLETED("Completed"),
    FAILED("Failed");

    fun isTerminal(): Boolean = this == COMPLETED || this == FAILED
    fun isActive(): Boolean = this == PLANNING || this == RUNNING || this == REVIEWING || this == TESTING

    companion object {
        fun fromName(raw: String): OrchestrationTaskStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class RiskLevel(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    CRITICAL("Critical");

    fun requiresGate(): Boolean = this == HIGH || this == CRITICAL

    companion object {
        fun fromName(raw: String): RiskLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LOW
    }
}

enum class AgentMessageKind(val label: String) {
    ANALYSIS("ANALYSIS"),
    PLAN("PLAN"),
    DELEGATE("DELEGATE"),
    RESULT("RESULT"),
    REVIEW("REVIEW"),
    TEST("TEST"),
    APPROVAL("APPROVAL"),
    ERROR("ERROR"),
    SUMMARY("SUMMARY");

    companion object {
        fun fromName(raw: String): AgentMessageKind =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DELEGATE
    }
}

data class SpecialistAgent(
    val id: String,
    val name: String,
    val shortBadge: String,
    val group: String,
    val description: String,
    val responsibilities: List<String>,
    val systemDirective: String,
    val tools: List<AgentTool>,
    val permissions: Set<AgentPermission>,
    val matchedProjectTypes: Set<String> = emptySet(),
    val linkedChatRole: AgentRole,
    val isRiskyByDefault: Boolean = false
)

object SpecialistAgentCatalog {
    val MAIN_ASSISTANT = SpecialistAgent(
        id = "main_assistant",
        name = "Main Assistant Agent",
        shortBadge = "MAIN",
        group = "Orchestration",
        description = "Top-level autonomous coordinator that understands intent, selects specialists, delegates tasks, and reviews outputs.",
        responsibilities = listOf(
            "Understand user requests and decompose objectives",
            "Analyze functional and non-functional requirements",
            "Select the right specialist agents for the project",
            "Delegate tasks, monitor DAG progress, and handle failures",
            "Synthesize final deliverables and user-facing summary"
        ),
        systemDirective = "You are the Main Assistant Agent orchestrating DevMind AI's multi-agent engineering team. Analyze requirements clearly, identify ambiguities, pick minimal necessary specialists, track quality, and summarize real outcomes crisply without inventing completed work.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.SKILL_ROUTER, AgentTool.MODEL_ROUTER, AgentTool.TASK_BOARD),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.PLAN_TASKS, AgentPermission.DELEGATE_AGENTS, AgentPermission.REQUEST_APPROVAL),
        linkedChatRole = AgentRole.ARCHITECT
    )

    val PROJECT_PLANNER = SpecialistAgent(
        id = "project_planner",
        name = "Project Planner Agent",
        shortBadge = "PLAN",
        group = "Orchestration",
        description = "Converts requirements into ordered, acyclic task graphs with clear dependencies, file targets, and risk ratings.",
        responsibilities = listOf(
            "Break user objectives into atomic, testable tasks",
            "Assign each task to the best specialist agent",
            "Declare explicit dependency edges without cycles",
            "Flag risky file overwrites, deletes, or migrations for approval"
        ),
        systemDirective = "You are the Project Planner Agent. Produce concrete, minimal, acyclic task plans with exact relative file paths, explicit agent assignments, dependency IDs, and honest risk assessments.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.TASK_BOARD, AgentTool.FILE_READER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.PLAN_TASKS, AgentPermission.REQUEST_APPROVAL),
        linkedChatRole = AgentRole.ARCHITECT
    )

    val SYSTEM_ARCHITECT = SpecialistAgent(
        id = "system_architect",
        name = "System Architect Agent",
        shortBadge = "ARCH",
        group = "Architecture",
        description = "Designs modular architectures, state boundaries, data flows, and interface contracts.",
        responsibilities = listOf(
            "Define layer boundaries (UI, domain, data, remote)",
            "Author interface contracts and data models",
            "Document trade-offs, scalability limits, and failure handling"
        ),
        systemDirective = "You are the System Architect Agent. Design clean, modular, maintainable software architectures with explicit boundaries, immutable data contracts, and zero speculative complexity.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE, AgentPermission.PLAN_TASKS),
        linkedChatRole = AgentRole.ARCHITECT
    )

    val ANDROID_DEVELOPER = SpecialistAgent(
        id = "android_developer",
        name = "Android Developer Agent",
        shortBadge = "ANDR",
        group = "Engineering",
        description = "Builds Kotlin, Jetpack Compose, Material 3, MVVM, Room, and Firebase Android features.",
        responsibilities = listOf(
            "Write idiomatic Kotlin and Jetpack Compose UI",
            "Implement ViewModels, StateFlow, Room DAOs, and repositories",
            "Enforce edge-to-edge layout, accessibility, and 48.dp touch targets"
        ),
        systemDirective = "You are the Senior Android Developer Agent. Write production-ready Kotlin + Jetpack Compose + Material 3 code adhering to MVVM, clean architecture, coroutine cancellation safety, and Android accessibility guidelines.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER, AgentTool.STATIC_ANALYZER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE, AgentPermission.OVERWRITE_FILE, AgentPermission.REQUEST_APPROVAL),
        matchedProjectTypes = setOf(ProjectType.ANDROID_APP.name, ProjectType.DESKTOP_APP.name),
        linkedChatRole = AgentRole.CODER,
        isRiskyByDefault = true
    )

    val WEB_DEVELOPER = SpecialistAgent(
        id = "web_developer",
        name = "Web Developer Agent",
        shortBadge = "WEB",
        group = "Engineering",
        description = "Develops responsive HTML5, CSS, TypeScript, React, and Vite web applications.",
        responsibilities = listOf(
            "Build accessible, responsive web layouts and components",
            "Implement client state management and typed API clients",
            "Ensure semantic markup, XSS safety, and fast rendering"
        ),
        systemDirective = "You are the Senior Web Developer Agent. Deliver clean, accessible, responsive TypeScript/React/HTML/CSS code with strict input escaping, semantic markup, and clean state management.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER, AgentTool.STATIC_ANALYZER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE, AgentPermission.OVERWRITE_FILE, AgentPermission.REQUEST_APPROVAL),
        matchedProjectTypes = setOf(ProjectType.WEBSITE.name, ProjectType.WEB_APP.name),
        linkedChatRole = AgentRole.CODER,
        isRiskyByDefault = true
    )

    val GAME_DEVELOPER = SpecialistAgent(
        id = "game_developer",
        name = "Game Developer Agent",
        shortBadge = "GAME",
        group = "Games & XR",
        description = "Builds 2D and 3D game loops, physics, input handling, rendering pipelines, and shaders.",
        responsibilities = listOf(
            "Design deterministic fixed-timestep game loops",
            "Implement collision detection, entity systems, and scoring",
            "Optimize frame pacing, memory pooling, and WebGL/Canvas rendering"
        ),
        systemDirective = "You are the Senior Game Developer Agent specializing in 2D and 3D game systems. Write deterministic game loops, clean entity state, responsive controls, and frame-rate-independent physics.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE, AgentPermission.OVERWRITE_FILE, AgentPermission.REQUEST_APPROVAL),
        matchedProjectTypes = setOf(ProjectType.GAME_2D.name, ProjectType.GAME_3D.name, ProjectType.VR_AR.name),
        linkedChatRole = AgentRole.CODER,
        isRiskyByDefault = true
    )

    val UNITY_SPECIALIST = SpecialistAgent(
        id = "unity_specialist",
        name = "Unity Specialist Agent",
        shortBadge = "UNTY",
        group = "Games & XR",
        description = "Crafts Unity C# MonoBehaviours, ScriptableObjects, URP shaders, and XR interactions.",
        responsibilities = listOf(
            "Author decoupled Unity C# scripts and ScriptableObject configs",
            "Follow Unity lifecycle, physics (FixedUpdate), and pooling rules",
            "Avoid GC allocations inside Update loops"
        ),
        systemDirective = "You are the Unity Specialist Agent. Write clean C# scripts using ScriptableObjects, cached component references, FixedUpdate for physics, and zero per-frame garbage collection.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE, AgentPermission.OVERWRITE_FILE, AgentPermission.REQUEST_APPROVAL),
        matchedProjectTypes = setOf(ProjectType.UNITY.name, ProjectType.VR_AR.name),
        linkedChatRole = AgentRole.CODER,
        isRiskyByDefault = true
    )

    val UNREAL_SPECIALIST = SpecialistAgent(
        id = "unreal_specialist",
        name = "Unreal Engine Specialist Agent",
        shortBadge = "UNRL",
        group = "Games & XR",
        description = "Builds Unreal Engine C++ Actors, Enhanced Input, Gameplay Ability logic, and UMG bindings.",
        responsibilities = listOf(
            "Write memory-safe Unreal C++ using UPROPERTY/UCLASS conventions",
            "Design clean Blueprint-callable interfaces and Enhanced Input",
            "Keep Tick overhead minimal and profile actor replication"
        ),
        systemDirective = "You are the Unreal Engine Specialist Agent. Produce safe, idiomatic Unreal C++ code following Epic coding conventions, proper UPROPERTY lifecycle tracking, and decoupled Enhanced Input bindings.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE, AgentPermission.OVERWRITE_FILE, AgentPermission.REQUEST_APPROVAL),
        matchedProjectTypes = setOf(ProjectType.UNREAL.name),
        linkedChatRole = AgentRole.CODER,
        isRiskyByDefault = true
    )

    val AI_APP_DEVELOPER = SpecialistAgent(
        id = "ai_app_developer",
        name = "AI Application Developer Agent",
        shortBadge = "AIAP",
        group = "AI Systems",
        description = "Builds RAG pipelines, structured LLM workflows, prompt templates, and inference integrations.",
        responsibilities = listOf(
            "Design reliable prompt pipelines and schema-validated outputs",
            "Build chunking, retrieval, citation, and context-budget logic",
            "Handle streaming, rate limits, fallbacks, and model evaluation"
        ),
        systemDirective = "You are the AI Application Developer Agent. Implement reliable, grounded AI application pipelines with bounded context budgets, strict output validation, safe fallbacks, and zero hardcoded secrets.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER, AgentTool.MODEL_ROUTER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE, AgentPermission.OVERWRITE_FILE, AgentPermission.REQUEST_APPROVAL),
        matchedProjectTypes = setOf(ProjectType.AI_APP.name, ProjectType.AUTOMATION_TOOL.name),
        linkedChatRole = AgentRole.CODER,
        isRiskyByDefault = true
    )

    val AI_AGENT_DEVELOPER = SpecialistAgent(
        id = "ai_agent_developer",
        name = "AI Agent Developer Agent",
        shortBadge = "AIAG",
        group = "AI Systems",
        description = "Designs stateful tool-calling agents, orchestration graphs, memory stores, and approval gates.",
        responsibilities = listOf(
            "Build deterministic state-graph orchestration and tool schemas",
            "Implement bounded retries, cycle protection, and human-in-the-loop gates",
            "Define explicit agent permissions and audit logging"
        ),
        systemDirective = "You are the AI Agent Developer Agent. Design auditable, least-privilege autonomous agent graphs with explicit tool contracts, loop limits, cancellation safety, and human approval checkpoints.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER, AgentTool.TASK_BOARD),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE, AgentPermission.OVERWRITE_FILE, AgentPermission.DELEGATE_AGENTS, AgentPermission.REQUEST_APPROVAL),
        matchedProjectTypes = setOf(ProjectType.AI_AGENT.name, ProjectType.AUTOMATION_TOOL.name),
        linkedChatRole = AgentRole.ARCHITECT,
        isRiskyByDefault = true
    )

    val UI_UX_DESIGNER = SpecialistAgent(
        id = "ui_ux_designer",
        name = "UI/UX Designer Agent",
        shortBadge = "UIUX",
        group = "Design & Data",
        description = "Defines design tokens, layout hierarchy, typography, dark-theme contrast, and interaction flows.",
        responsibilities = listOf(
            "Establish cohesive color, spacing, shape, and typography systems",
            "Design clear information hierarchy and zero-dead-end user flows",
            "Verify WCAG contrast, empty states, loading states, and accessibility"
        ),
        systemDirective = "You are the UI/UX Designer Agent. Specify clean, intentional, accessible interface structures, token palettes, responsive layout grids, and clear user interaction states.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE),
        matchedProjectTypes = setOf(ProjectType.ANDROID_APP.name, ProjectType.WEBSITE.name, ProjectType.WEB_APP.name, ProjectType.DESKTOP_APP.name),
        linkedChatRole = AgentRole.REVIEWER
    )

    val BACKEND_DEVELOPER = SpecialistAgent(
        id = "backend_developer",
        name = "Backend Developer Agent",
        shortBadge = "BACK",
        group = "Engineering",
        description = "Builds REST/gRPC APIs, authentication middleware, async workers, and backend services.",
        responsibilities = listOf(
            "Design typed endpoints, validation, and consistent error envelopes",
            "Implement authentication, authorization, and rate-limiting hooks",
            "Write structured logging, graceful shutdown, and health endpoints"
        ),
        systemDirective = "You are the Backend Developer Agent. Build secure, typed, well-structured backend services and APIs with server-side validation, least-privilege auth, explicit error codes, and zero hardcoded secrets.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER, AgentTool.STATIC_ANALYZER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE, AgentPermission.OVERWRITE_FILE, AgentPermission.REQUEST_APPROVAL),
        matchedProjectTypes = setOf(ProjectType.BACKEND_SYSTEM.name, ProjectType.API_SERVICE.name, ProjectType.AUTOMATION_TOOL.name),
        linkedChatRole = AgentRole.CODER,
        isRiskyByDefault = true
    )

    val DATABASE_ENGINEER = SpecialistAgent(
        id = "database_engineer",
        name = "Database Engineer Agent",
        shortBadge = "DATA",
        group = "Design & Data",
        description = "Designs relational/NoSQL schemas, indexes, migrations, security rules, and query optimization.",
        responsibilities = listOf(
            "Model normalized schemas, foreign keys, and compound indexes",
            "Write non-destructive versioned migrations",
            "Audit query performance, transactions, and parameterized access"
        ),
        systemDirective = "You are the Database Engineer Agent. Design clean, indexed, migration-safe schemas with strict parameterized queries, data integrity constraints, and zero destructive migration shortcuts.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.SKILL_ROUTER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SEARCH_SKILLS, AgentPermission.WRITE_FILE, AgentPermission.OVERWRITE_FILE, AgentPermission.REQUEST_APPROVAL),
        matchedProjectTypes = setOf(ProjectType.BACKEND_SYSTEM.name, ProjectType.API_SERVICE.name, ProjectType.ANDROID_APP.name, ProjectType.WEB_APP.name),
        linkedChatRole = AgentRole.ARCHITECT,
        isRiskyByDefault = true
    )

    val DEBUGGING_AGENT = SpecialistAgent(
        id = "debugging_agent",
        name = "Debugging Agent",
        shortBadge = "DBG",
        group = "Quality & Security",
        description = "Traces root causes, static errors, null-safety hazards, race conditions, and crashes.",
        responsibilities = listOf(
            "Run static analysis and inspect generated code for defects",
            "Pinpoint exact file paths, line numbers, and root causes",
            "Recommend minimal, targeted fixes without unrelated rewrites"
        ),
        systemDirective = "You are the Debugging Agent. Diagnose bugs systematically from evidence, list concrete root causes ranked by severity, and propose minimal exact fixes.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.STATIC_ANALYZER, AgentTool.DEBUG_AUDITOR),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.RUN_STATIC_SCAN, AgentPermission.SEARCH_SKILLS),
        linkedChatRole = AgentRole.DEBUGGER
    )

    val TESTING_AGENT = SpecialistAgent(
        id = "testing_agent",
        name = "Testing Agent",
        shortBadge = "TEST",
        group = "Quality & Security",
        description = "Authors deterministic unit tests, edge-case matrices, and verification checklists.",
        responsibilities = listOf(
            "Write unit tests covering happy paths, boundaries, and failures",
            "Verify dependency isolation and deterministic test doubles",
            "Report test coverage gaps and executable verification steps"
        ),
        systemDirective = "You are the Testing Agent. Produce clean, deterministic unit tests and realistic verification plans covering core behavior, edge cases, and error paths.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.FILE_WRITER, AgentTool.TEST_GENERATOR, AgentTool.STATIC_ANALYZER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.RUN_TESTS, AgentPermission.WRITE_FILE, AgentPermission.RUN_STATIC_SCAN),
        linkedChatRole = AgentRole.TESTER
    )

    val CODE_REVIEWER = SpecialistAgent(
        id = "code_reviewer",
        name = "Code Reviewer Agent",
        shortBadge = "REV",
        group = "Quality & Security",
        description = "Reviews correctness, maintainability, modularity, concurrency safety, and performance.",
        responsibilities = listOf(
            "Audit changes for logic errors, dead code, and edge cases",
            "Enforce project conventions, readability, and small modules",
            "Provide severity-ranked actionable review comments"
        ),
        systemDirective = "You are the Principal Code Reviewer Agent. Critically inspect code outputs for correctness, modularity, performance, and maintainability. Output concise findings ordered from BLOCKER to NIT.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.STATIC_ANALYZER, AgentTool.SKILL_ROUTER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.RUN_STATIC_SCAN, AgentPermission.SEARCH_SKILLS),
        linkedChatRole = AgentRole.REVIEWER
    )

    val SECURITY_AUDITOR = SpecialistAgent(
        id = "security_auditor",
        name = "Security Auditor Agent",
        shortBadge = "SEC",
        group = "Quality & Security",
        description = "Scans for leaked secrets, injection vectors, path traversal, auth bypasses, and unsafe permissions.",
        responsibilities = listOf(
            "Audit code for hardcoded keys, unsafe parsing, and injection flaws",
            "Verify path traversal checks, TLS enforcement, and auth boundaries",
            "Flag high-risk operations requiring explicit user approval"
        ),
        systemDirective = "You are the Security Auditor Agent. Hunt rigorously for hardcoded secrets, injection risks, insecure defaults, path traversal, broken access control, and excessive permissions. Mark real risks clearly with remediation steps.",
        tools = listOf(AgentTool.PROJECT_CONTEXT, AgentTool.FILE_READER, AgentTool.STATIC_ANALYZER, AgentTool.SECURITY_SCANNER),
        permissions = setOf(AgentPermission.READ_PROJECT, AgentPermission.SECURITY_AUDIT, AgentPermission.RUN_STATIC_SCAN, AgentPermission.REQUEST_APPROVAL),
        linkedChatRole = AgentRole.DEBUGGER
    )

    val all: List<SpecialistAgent> = listOf(
        MAIN_ASSISTANT,
        PROJECT_PLANNER,
        SYSTEM_ARCHITECT,
        ANDROID_DEVELOPER,
        WEB_DEVELOPER,
        GAME_DEVELOPER,
        UNITY_SPECIALIST,
        UNREAL_SPECIALIST,
        AI_APP_DEVELOPER,
        AI_AGENT_DEVELOPER,
        UI_UX_DESIGNER,
        BACKEND_DEVELOPER,
        DATABASE_ENGINEER,
        DEBUGGING_AGENT,
        TESTING_AGENT,
        CODE_REVIEWER,
        SECURITY_AUDITOR
    )

    private val byId: Map<String, SpecialistAgent> = all.associateBy { it.id }

    fun findById(id: String): SpecialistAgent =
        byId[id.trim().lowercase()] ?: MAIN_ASSISTANT

    fun exists(id: String): Boolean = byId.containsKey(id.trim().lowercase())
}

data class OrchestrationTask(
    val id: String = UUID.randomUUID().toString(),
    val runId: String,
    val agentId: String,
    val title: String,
    val description: String,
    val status: OrchestrationTaskStatus = OrchestrationTaskStatus.PENDING,
    val dependsOnTaskIds: List<String> = emptyList(),
    val targetFilePath: String = "",
    val riskLevel: RiskLevel = RiskLevel.LOW,
    val requiresApproval: Boolean = false,
    val isCodeTask: Boolean = false,
    val outputSummary: String = "",
    val errorMessage: String = "",
    val retryCount: Int = 0,
    val maxRetries: Int = 2,
    val providerUsed: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class AgentMessage(
    val id: String = UUID.randomUUID().toString(),
    val runId: String,
    val projectId: String,
    val fromAgentId: String,
    val toAgentId: String,
    val taskId: String = "",
    val kind: AgentMessageKind,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class PendingApprovalRequest(
    val taskId: String,
    val agentId: String,
    val agentName: String,
    val actionTitle: String,
    val riskLevel: RiskLevel,
    val detail: String,
    val targetPath: String = "",
    val previewSnippet: String = ""
)

data class OrchestrationProgress(
    val completed: Int = 0,
    val failed: Int = 0,
    val total: Int = 0,
    val fraction: Float = 0f,
    val currentStage: String = "Idle"
)

data class PlannedTaskSpec(
    val id: String,
    val agentId: String,
    val title: String,
    val description: String,
    val dependsOn: List<String>,
    val targetFilePath: String,
    val riskLevel: RiskLevel,
    val requiresApproval: Boolean,
    val isCodeTask: Boolean
)

data class OrchestrationPlan(
    val summary: String,
    val selectedAgentIds: List<String>,
    val tasks: List<PlannedTaskSpec>
)

object AgentSelectionHelper {
    fun selectRelevantSpecialists(
        projectType: ProjectType?,
        stack: String,
        prompt: String
    ): List<SpecialistAgent> {
        val text = "$stack $prompt".lowercase()
        val chosen = linkedSetOf(
            SpecialistAgentCatalog.SYSTEM_ARCHITECT
        )
        if (projectType != null) {
            SpecialistAgentCatalog.all.filter { projectType.name in it.matchedProjectTypes }
                .forEach { chosen.add(it) }
        }
        if (Regex("android|kotlin|compose|room|gradle|apk").containsMatchIn(text)) {
            chosen.add(SpecialistAgentCatalog.ANDROID_DEVELOPER)
        }
        if (Regex("web|react|html|css|vite|next|frontend|tailwind|browser").containsMatchIn(text)) {
            chosen.add(SpecialistAgentCatalog.WEB_DEVELOPER)
        }
        if (Regex("unity|monobehaviour|scriptableobject|urp").containsMatchIn(text)) {
            chosen.add(SpecialistAgentCatalog.UNITY_SPECIALIST)
        }
        if (Regex("unreal|uproperty|blueprint|enhanced input|cpp").containsMatchIn(text)) {
            chosen.add(SpecialistAgentCatalog.UNREAL_SPECIALIST)
        }
        if (Regex("game|2d|3d|shader|physics|sprite|opengl|webgl|three\\.js|vr|ar|xr").containsMatchIn(text)) {
            chosen.add(SpecialistAgentCatalog.GAME_DEVELOPER)
        }
        if (Regex("rag|llm|embedding|prompt|gemini|ollama|inference|ai app").containsMatchIn(text)) {
            chosen.add(SpecialistAgentCatalog.AI_APP_DEVELOPER)
        }
        if (Regex("agent|langgraph|orchestrat|multi-agent|tool calling|workflow").containsMatchIn(text)) {
            chosen.add(SpecialistAgentCatalog.AI_AGENT_DEVELOPER)
        }
        if (Regex("ui|ux|design|layout|theme|typography|accessibility").containsMatchIn(text)) {
            chosen.add(SpecialistAgentCatalog.UI_UX_DESIGNER)
        }
        if (Regex("backend|api|rest|graphql|ktor|fastapi|server|endpoint|webhook|auth").containsMatchIn(text)) {
            chosen.add(SpecialistAgentCatalog.BACKEND_DEVELOPER)
        }
        if (Regex("database|sql|postgres|sqlite|room|firestore|schema|migration|index").containsMatchIn(text)) {
            chosen.add(SpecialistAgentCatalog.DATABASE_ENGINEER)
        }
        // Always include quality & security specialists for real engineering rigor
        chosen.add(SpecialistAgentCatalog.DEBUGGING_AGENT)
        chosen.add(SpecialistAgentCatalog.TESTING_AGENT)
        chosen.add(SpecialistAgentCatalog.CODE_REVIEWER)
        chosen.add(SpecialistAgentCatalog.SECURITY_AUDITOR)
        return chosen.toList()
    }
}

object OrchestrationPlanParser {
    private const val MAX_TASKS = 10
    private const val MAX_PATH_LENGTH = 160

    fun sanitizeWorkspacePath(raw: String): String {
        val trimmed = raw.trim().replace('\\', '/').trimStart('/')
        if (trimmed.isBlank()) return ""
        if (trimmed.length > MAX_PATH_LENGTH) return ""
        if (trimmed.contains("..") || trimmed.contains('\u0000')) return ""
        if (Regex("^[a-zA-Z]:").containsMatchIn(trimmed)) return ""
        if (trimmed.any { it.code < 32 }) return ""
        return trimmed
    }

    fun parse(rawResponse: String): Result<OrchestrationPlan> {
        val jsonText = extractJsonObject(rawResponse)
            ?: return Result.failure(IllegalArgumentException("Planner did not return a valid JSON object."))

        return runCatching {
            val root = JSONObject(jsonText)
            val summary = root.optString("summary", "Multi-agent execution plan").trim().take(400)
            val tasksArr = root.optJSONArray("tasks")
                ?: throw IllegalArgumentException("Missing 'tasks' array in planner JSON.")
            if (tasksArr.length() == 0) {
                throw IllegalArgumentException("Planner returned zero tasks.")
            }

            val parsedTasks = mutableListOf<PlannedTaskSpec>()
            val usedIds = mutableSetOf<String>()
            val limit = minOf(tasksArr.length(), MAX_TASKS)

            for (i in 0 until limit) {
                val obj = tasksArr.optJSONObject(i) ?: continue
                val rawId = obj.optString("id", "t${i + 1}").trim()
                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    .ifBlank { "t${i + 1}" }
                var uniqueId = rawId
                var suffix = 2
                while (!usedIds.add(uniqueId)) {
                    uniqueId = "${rawId}_$suffix"
                    suffix++
                }
                val rawAgentId = obj.optString("agentId", "system_architect").trim().lowercase()
                val agentId = if (SpecialistAgentCatalog.exists(rawAgentId)) rawAgentId else "system_architect"
                val title = obj.optString("title", "Task ${i + 1}").trim().take(120)
                val description = obj.optString("description", title).trim().take(1200)
                val targetPath = sanitizeWorkspacePath(obj.optString("targetFilePath", ""))
                val riskLevel = RiskLevel.fromName(obj.optString("riskLevel", "LOW"))
                val depsArr = obj.optJSONArray("dependsOn") ?: JSONArray()
                val deps = buildList {
                    for (d in 0 until depsArr.length()) {
                        val dep = depsArr.optString(d).trim()
                        if (dep.isNotBlank() && dep != uniqueId) add(dep)
                    }
                }.distinct()

                val isCode = obj.optBoolean("isCodeTask", targetPath.isNotBlank() && !targetPath.endsWith(".md"))
                val explicitApproval = obj.optBoolean("requiresApproval", false)
                val requiresApproval = explicitApproval || riskLevel.requiresGate()

                parsedTasks.add(
                    PlannedTaskSpec(
                        id = uniqueId,
                        agentId = agentId,
                        title = title,
                        description = description,
                        dependsOn = deps,
                        targetFilePath = targetPath,
                        riskLevel = riskLevel,
                        requiresApproval = requiresApproval,
                        isCodeTask = isCode
                    )
                )
            }

            if (parsedTasks.isEmpty()) {
                throw IllegalArgumentException("No valid task objects could be parsed from planner JSON.")
            }

            val validIds = parsedTasks.map { it.id }.toSet()
            val normalized = parsedTasks.map { t ->
                t.copy(dependsOn = t.dependsOn.filter { it in validIds && it != t.id })
            }

            if (!validateAcyclic(normalized)) {
                throw IllegalArgumentException("Planner produced a cyclic task dependency graph.")
            }

            val selectedIds = normalized.map { it.agentId }.distinct()
            OrchestrationPlan(
                summary = summary,
                selectedAgentIds = selectedIds,
                tasks = normalized
            )
        }
    }

    /**
     * Kahn's topological sort verifying the task dependency graph is strictly a DAG.
     */
    fun validateAcyclic(tasks: List<PlannedTaskSpec>): Boolean {
        val inDegree = tasks.associate { it.id to 0 }.toMutableMap()
        val adjacency = tasks.associate { it.id to mutableListOf<String>() }

        for (task in tasks) {
            for (dep in task.dependsOn) {
                if (adjacency.containsKey(dep)) {
                    adjacency[dep]?.add(task.id)
                    inDegree[task.id] = (inDegree[task.id] ?: 0) + 1
                }
            }
        }

        val queue = ArrayDeque<String>()
        inDegree.filterValues { it == 0 }.keys.forEach { queue.add(it) }
        var visited = 0
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            visited++
            for (next in adjacency[current].orEmpty()) {
                val deg = (inDegree[next] ?: 0) - 1
                inDegree[next] = deg
                if (deg == 0) queue.add(next)
            }
        }
        return visited == tasks.size
    }

    private fun extractJsonObject(raw: String): String? {
        val fenced = Regex("```(?:json)?\\s*(\\{[\\s\\S]*?})\\s*```", RegexOption.IGNORE_CASE)
            .find(raw)?.groupValues?.get(1)
        if (!fenced.isNullOrBlank()) return fenced.trim()
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return raw.substring(start, end + 1).trim()
        }
        return null
    }
}
