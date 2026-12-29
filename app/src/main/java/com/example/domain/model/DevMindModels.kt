package com.example.domain.model

enum class ProjectType(
    val displayName: String,
    val shortLabel: String,
    val category: String,
    val defaultStack: String,
    val primaryExtension: String
) {
    ANDROID_APP(
        displayName = "Android Application",
        shortLabel = "Android",
        category = "Mobile",
        defaultStack = "Kotlin + Jetpack Compose + Material 3",
        primaryExtension = "kt"
    ),
    WEBSITE(
        displayName = "Website",
        shortLabel = "Website",
        category = "Web",
        defaultStack = "HTML5 + Modern CSS + TypeScript",
        primaryExtension = "html"
    ),
    WEB_APP(
        displayName = "Web Application",
        shortLabel = "Web App",
        category = "Web",
        defaultStack = "React + TypeScript + Vite + Tailwind",
        primaryExtension = "tsx"
    ),
    GAME_2D(
        displayName = "2D Game",
        shortLabel = "2D Game",
        category = "Games",
        defaultStack = "TypeScript + Canvas 2D Engine / Godot",
        primaryExtension = "ts"
    ),
    GAME_3D(
        displayName = "3D Game",
        shortLabel = "3D Game",
        category = "Games",
        defaultStack = "Three.js / WebGL / GLSL Shaders",
        primaryExtension = "ts"
    ),
    UNITY(
        displayName = "Unity Project",
        shortLabel = "Unity",
        category = "Games",
        defaultStack = "Unity C# + MonoBehaviour + URP",
        primaryExtension = "cs"
    ),
    UNREAL(
        displayName = "Unreal Engine Project",
        shortLabel = "Unreal",
        category = "Games",
        defaultStack = "Unreal C++ + Enhanced Input + UMG",
        primaryExtension = "cpp"
    ),
    AI_APP(
        displayName = "AI Application",
        shortLabel = "AI App",
        category = "AI",
        defaultStack = "Python + FastAPI + RAG Pipeline",
        primaryExtension = "py"
    ),
    AI_AGENT(
        displayName = "AI Agent",
        shortLabel = "AI Agent",
        category = "AI",
        defaultStack = "Python + Tool Calling + State Graph",
        primaryExtension = "py"
    ),
    DESKTOP_APP(
        displayName = "Desktop Application",
        shortLabel = "Desktop",
        category = "Native",
        defaultStack = "Compose Multiplatform / Rust + Tauri",
        primaryExtension = "kt"
    ),
    VR_AR(
        displayName = "VR & AR Application",
        shortLabel = "VR / AR",
        category = "Spatial",
        defaultStack = "OpenXR / ARCore / Spatial Anchors",
        primaryExtension = "cs"
    ),
    BACKEND_SYSTEM(
        displayName = "Backend System",
        shortLabel = "Backend",
        category = "Cloud",
        defaultStack = "Kotlin Ktor / Node.js + PostgreSQL",
        primaryExtension = "kt"
    ),
    API_SERVICE(
        displayName = "API Service",
        shortLabel = "API",
        category = "Cloud",
        defaultStack = "FastAPI / OpenAPI 3.1 + REST",
        primaryExtension = "py"
    ),
    AUTOMATION_TOOL(
        displayName = "Automation Tool",
        shortLabel = "Automation",
        category = "Tools",
        defaultStack = "Python CLI / Async Task Runner",
        primaryExtension = "py"
    );

    companion object {
        fun fromName(raw: String): ProjectType =
            entries.firstOrNull { it.name == raw } ?: ANDROID_APP
    }
}

enum class AgentRole(
    val displayName: String,
    val badge: String,
    val description: String,
    val systemDirective: String
) {
    ARCHITECT(
        displayName = "Architect",
        badge = "ARCH",
        description = "System design, modularity, folder structure, and tech decisions.",
        systemDirective = "You are the Principal Software Architect agent in DevMind AI. Produce clean, modular, scalable architectures, clear folder layouts, data flow diagrams in text, and explicit interface contracts. Be crisp and engineering-focused."
    ),
    CODER(
        displayName = "Coder",
        badge = "CODE",
        description = "Writes clean, idiomatic, production-ready source code.",
        systemDirective = "You are the Senior Autonomous Software Engineer agent in DevMind AI. Output complete, clean, idiomatic, compile-ready code with zero placeholder TODO stubs. Use fenced code blocks with file path headers when providing code."
    ),
    DEBUGGER(
        displayName = "Debugger",
        badge = "DBG",
        description = "Traces root causes, syntax flaws, race conditions, and security issues.",
        systemDirective = "You are the Staff Debugging & Security Engineer agent in DevMind AI. Diagnose root causes systematically, inspect edge cases, concurrency bugs, null-safety issues, and security vulnerabilities, and provide minimal exact fixes."
    ),
    TESTER(
        displayName = "Tester",
        badge = "TEST",
        description = "Designs unit tests, edge-case matrices, and verification plans.",
        systemDirective = "You are the QA & Test Automation Engineer agent in DevMind AI. Produce comprehensive unit tests, boundary condition checks, mocking boundaries, and deterministic verification steps."
    ),
    REVIEWER(
        displayName = "Reviewer",
        badge = "REV",
        description = "Audits maintainability, performance, accessibility, and best practices.",
        systemDirective = "You are the Principal Code Reviewer agent in DevMind AI. Provide concise, actionable engineering feedback covering correctness, performance, security, and maintainability, ranked by severity."
    );

    companion object {
        fun fromName(raw: String): AgentRole =
            entries.firstOrNull { it.name == raw } ?: CODER
    }
}

enum class ProviderType(
    val displayName: String,
    val badge: String,
    val isLocal: Boolean
) {
    FIREBASE_GEMINI("Firebase Gemini Cloud", "CLOUD", false),
    OLLAMA_LOCAL("Ollama Local AI", "LOCAL", true),
    CUSTOM_BACKEND("Custom Backend Server", "REMOTE", false);

    companion object {
        fun fromName(raw: String): ProviderType =
            entries.firstOrNull { it.name == raw } ?: FIREBASE_GEMINI
    }
}

enum class LogLevel(val prefix: String) {
    INFO("INFO"),
    SUCCESS("OK"),
    WARN("WARN"),
    ERROR("ERR"),
    AGENT("AGENT"),
    CMD("CMD");

    companion object {
        fun fromName(raw: String): LogLevel =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

enum class IssueSeverity(val label: String) {
    ERROR("ERROR"),
    WARNING("WARN"),
    INFO("INFO")
}

data class DebugIssue(
    val id: String,
    val severity: IssueSeverity,
    val filePath: String,
    val lineNumber: Int,
    val message: String,
    val suggestion: String,
    val source: String
)

data class GeneratedFileSpec(
    val path: String,
    val language: String,
    val purpose: String,
    val content: String = ""
)

data class AutonomousBuildPlan(
    val architectureSummary: String,
    val recommendedStack: String,
    val files: List<GeneratedFileSpec>,
    val nextSteps: List<String>
)

data class AgentStepStatus(
    val role: AgentRole,
    val title: String,
    val state: StepExecutionState,
    val detail: String = ""
)

enum class StepExecutionState {
    PENDING,
    RUNNING,
    DONE,
    FAILED
}

data class OllamaModelInfo(
    val name: String,
    val sizeBytes: Long,
    val modifiedAt: String
)

data class ConnectionHealth(
    val isReachable: Boolean,
    val message: String,
    val latencyMs: Long = 0L,
    val models: List<OllamaModelInfo> = emptyList()
)

data class GeneratedCodeBlock(
    val language: String,
    val suggestedPath: String,
    val code: String
)

fun extractCodeBlocks(markdown: String): List<GeneratedCodeBlock> {
    val regex = Regex("```([a-zA-Z0-9_+#.-]*)\\s*\\n([\\s\\S]*?)```")
    return regex.findAll(markdown).mapIndexed { index, match ->
        val rawLang = match.groupValues[1].trim().ifEmpty { "txt" }
        val code = match.groupValues[2].trimEnd()
        val firstLine = code.lineSequence().firstOrNull().orEmpty().trim()
        val pathHint = Regex("(?:file|path):\\s*([\\w./-]+)", RegexOption.IGNORE_CASE)
            .find(firstLine)?.groupValues?.get(1)
        val ext = languageToExtension(rawLang)
        val suggested = pathHint ?: "generated/snippet_${index + 1}.$ext"
        GeneratedCodeBlock(language = rawLang, suggestedPath = suggested, code = code)
    }.toList()
}

fun languageToExtension(lang: String): String = when (lang.lowercase()) {
    "kotlin", "kt" -> "kt"
    "java" -> "java"
    "python", "py" -> "py"
    "typescript", "ts" -> "ts"
    "tsx" -> "tsx"
    "javascript", "js" -> "js"
    "jsx" -> "jsx"
    "html" -> "html"
    "css" -> "css"
    "json" -> "json"
    "xml" -> "xml"
    "yaml", "yml" -> "yml"
    "csharp", "cs", "c#" -> "cs"
    "cpp", "c++", "cc" -> "cpp"
    "c", "h" -> "h"
    "rust", "rs" -> "rs"
    "go" -> "go"
    "sql" -> "sql"
    "bash", "sh", "shell" -> "sh"
    "markdown", "md" -> "md"
    "gradle", "kts" -> "kts"
    "glsl", "hlsl" -> "glsl"
    else -> "txt"
}

fun detectLanguageFromPath(path: String): String {
    val ext = path.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "kt", "kts" -> "kotlin"
        "java" -> "java"
        "py" -> "python"
        "ts" -> "typescript"
        "tsx" -> "tsx"
        "js" -> "javascript"
        "jsx" -> "jsx"
        "html", "htm" -> "html"
        "css" -> "css"
        "json" -> "json"
        "xml" -> "xml"
        "yaml", "yml" -> "yaml"
        "cs" -> "csharp"
        "cpp", "cc", "cxx", "hpp" -> "cpp"
        "c", "h" -> "c"
        "rs" -> "rust"
        "go" -> "go"
        "sql" -> "sql"
        "sh" -> "bash"
        "md" -> "markdown"
        "toml" -> "toml"
        "glsl", "hlsl", "shader" -> "glsl"
        else -> "text"
    }
}
