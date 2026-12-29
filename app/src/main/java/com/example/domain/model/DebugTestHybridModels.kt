package com.example.domain.model

import java.util.UUID

// --- PART A: Autonomous Debugging Models ---

data class ParsedErrorLocation(
    val filePath: String,
    val lineNumber: Int,
    val column: Int? = null,
    val message: String,
    val compiler: String
)

enum class DebugFixStatus(val label: String) {
    PENDING_APPROVAL("Pending Approval"),
    APPLIED_VERIFIED("Verified Fixed"),
    APPLIED_STILL_FAILING("Needs Review"),
    REJECTED("Rejected")
}

data class ProposedDebugFix(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val filePath: String,
    val rootCause: String,
    val summary: String,
    val previousContent: String,
    val proposedContent: String,
    val diffPreview: String,
    val status: DebugFixStatus = DebugFixStatus.PENDING_APPROVAL,
    val verificationNote: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class DebugSessionReport(
    val parsedErrors: List<ParsedErrorLocation> = emptyList(),
    val rootCauseSummary: String = "",
    val proposedFixes: List<ProposedDebugFix> = emptyList(),
    val remainingErrorCount: Int = 0,
    val verifiedClean: Boolean = false,
    val providerUsed: String = ""
)

object ErrorLogParser {
    private val patterns = listOf(
        // Runtime stack trace frame: at com.demo.Runner.run(Foo.kt:42)
        "Runtime" to Regex("""\bat\s+\S+\(([A-Za-z0-9_.\-/]+\.[A-Za-z0-9]+):(\d+)\)"""),
        // Kotlin / Java compiler: e: file:///.../src/Main.kt:12:5 Unresolved reference
        "Kotlin/Java" to Regex("""(?:file://)?/?([A-Za-z0-9_.\-/]+\.(?:kt|java|kts)):(\d+)(?::(\d+))?\s*[:\-]?\s*(.+)"""),
        // TypeScript: src/app.ts(14,7): error TS2304: Cannot find name
        "TypeScript/C#" to Regex("""([A-Za-z0-9_.\-/]+\.(?:ts|tsx|js|jsx|cs))\((\d+),(\d+)\):\s*(?:error|warning)\s*(.+)""", RegexOption.IGNORE_CASE),
        // Python traceback: File "src/app.py", line 42
        "Python" to Regex("""File\s+"([^"]+\.py)",\s*line\s+(\d+)(?:,\s*(.+))?"""),
        // Generic parenthesized stack frame: (Foo.kt:42)
        "Runtime" to Regex("""\(([A-Za-z0-9_.\-/]+\.[A-Za-z0-9]+):(\d+)\)""")
    )

    fun parse(rawLog: String, projectFiles: Set<String> = emptySet()): List<ParsedErrorLocation> {
        if (rawLog.isBlank()) return emptyList()
        val results = mutableListOf<ParsedErrorLocation>()
        rawLog.lines().forEach { rawLine ->
            val line = CommandSecurityGuard.redactSecrets(rawLine.trim())
            if (line.isEmpty()) return@forEach
            for ((compiler, regex) in patterns) {
                val match = regex.find(line) ?: continue
                val rawPath = match.groupValues[1].replace('\\', '/')
                val lineNum = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 1
                val colNum = if (compiler != "Python" && compiler != "Runtime") {
                    match.groupValues.getOrNull(3)?.toIntOrNull()
                } else null
                val msg = when (compiler) {
                    "Python" -> match.groupValues.getOrNull(3)?.ifBlank { line } ?: line
                    "Runtime" -> line
                    else -> match.groupValues.getOrNull(4)?.ifBlank { line } ?: line
                }.trim().take(280)

                val matchedPath = resolveWorkspacePath(rawPath, projectFiles)
                if (results.none { it.filePath == matchedPath && it.lineNumber == lineNum && it.message == msg }) {
                    results.add(
                        ParsedErrorLocation(
                            filePath = matchedPath,
                            lineNumber = lineNum,
                            column = colNum,
                            message = msg,
                            compiler = compiler
                        )
                    )
                }
                break
            }
        }
        return results.take(30)
    }

    private fun resolveWorkspacePath(rawPath: String, projectFiles: Set<String>): String {
        val clean = rawPath.substringAfter("app/src/main/java/", rawPath)
            .substringAfter("/workspace/", rawPath)
            .trimStart('/')
        if (clean in projectFiles) return clean
        val fileName = clean.substringAfterLast('/')
        return projectFiles.firstOrNull { it.endsWith(clean) || it.substringAfterLast('/') == fileName }
            ?: OrchestrationPlanParser.sanitizeWorkspacePath(clean).ifBlank { clean }
    }
}

// --- PART B: Testing Suite Models ---

enum class TestSuiteKind(
    val label: String,
    val shortLabel: String,
    val requiresRemoteRunner: Boolean,
    val description: String
) {
    STATIC_ANALYSIS(
        label = "Static Code Analysis",
        shortLabel = "Static",
        requiresRemoteRunner = false,
        description = "Local syntax, delimiter, empty-file & secret leak checks."
    ),
    BUILD_VERIFICATION(
        label = "Build Verification",
        shortLabel = "Build",
        requiresRemoteRunner = false,
        description = "Checks manifests, entrypoints, brackets & dependency hygiene."
    ),
    UNIT(
        label = "Unit Testing",
        shortLabel = "Unit",
        requiresRemoteRunner = true,
        description = "Runs isolated unit tests via PC Agent or Sandbox Runner."
    ),
    INTEGRATION(
        label = "Integration Testing",
        shortLabel = "Integration",
        requiresRemoteRunner = true,
        description = "Verifies database, service & module integration tests."
    ),
    API(
        label = "API Testing",
        shortLabel = "API",
        requiresRemoteRunner = true,
        description = "Executes endpoint contract & status verification tests."
    ),
    UI(
        label = "UI Testing",
        shortLabel = "UI",
        requiresRemoteRunner = true,
        description = "Executes headless/emulator UI assertions on connected worker."
    )
}

enum class TestRunStatus(val label: String) {
    IDLE("Idle"),
    RUNNING("Running"),
    PASSED("Passed"),
    FAILED("Failed"),
    INFRASTRUCTURE_MISSING("Runner Needed")
}

data class TestSuiteResult(
    val id: String = UUID.randomUUID().toString(),
    val kind: TestSuiteKind,
    val status: TestRunStatus,
    val passedCount: Int = 0,
    val failedCount: Int = 0,
    val summary: String,
    val outputLog: String = "",
    val backendUsed: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

// --- PART C: Hybrid Local PC Agent Gateway Models ---

enum class HybridConnectionState(val label: String) {
    DISCONNECTED("Disconnected"),
    PAIRING("Pairing"),
    VERIFYING("Verifying"),
    CONNECTED_LOCAL_PC("PC Verified"),
    CLOUD_FALLBACK("Cloud Fallback"),
    AUTH_FAILED("Auth Failed"),
    UNREACHABLE("PC Unreachable");

    val isPcVerified: Boolean get() = this == CONNECTED_LOCAL_PC
}

data class PcAgentCapabilities(
    val ollamaAvailable: Boolean = false,
    val workspaceAvailable: Boolean = false,
    val codeExecAvailable: Boolean = false,
    val fileProcessingAvailable: Boolean = false,
    val buildToolsAvailable: Boolean = false,
    val ollamaModels: List<String> = emptyList(),
    val serverVersion: String = ""
)

enum class HybridTaskSyncState(val label: String) {
    QUEUED_OFFLINE("Queued"),
    SYNCED_PC("Synced to PC"),
    EXECUTED_CLOUD("Cloud Mode"),
    FAILED("Sync Failed")
}

data class HybridSyncTask(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val title: String,
    val kind: String,
    val syncState: HybridTaskSyncState = HybridTaskSyncState.QUEUED_OFFLINE,
    val targetLabel: String = "Pending",
    val updatedAt: Long = System.currentTimeMillis()
)

data class HybridGatewayState(
    val endpointUrl: String = "",
    val deviceId: String = "",
    val pcName: String = "",
    val isPaired: Boolean = false,
    val connectionState: HybridConnectionState = HybridConnectionState.DISCONNECTED,
    val capabilities: PcAgentCapabilities = PcAgentCapabilities(),
    val lastVerifiedAt: Long? = null,
    val lastLatencyMs: Long = 0L,
    val statusMessage: String = "Not paired. Cloud Mode remains active when PC is offline.",
    val isBusy: Boolean = false,
    val syncedTasks: List<HybridSyncTask> = emptyList()
)
