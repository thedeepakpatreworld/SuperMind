package com.example.domain.testing

import com.example.data.local.ProjectFileEntity
import com.example.domain.model.DebugIssue
import com.example.domain.model.HybridConnectionState
import com.example.domain.model.IssueSeverity
import com.example.domain.model.PcAgentCapabilities
import com.example.domain.model.TestRunStatus
import com.example.domain.model.TestSuiteKind
import com.example.domain.model.TestSuiteResult

interface TestingSuiteGateway {
    suspend fun getProjectFiles(projectId: String): List<ProjectFileEntity>
    suspend fun runStaticAnalysis(files: List<ProjectFileEntity>): List<DebugIssue>
    suspend fun executeRemoteSuite(
        projectId: String,
        kind: TestSuiteKind,
        command: String
    ): TestSuiteResult?
}

/**
 * Part B: Testing Suite Engine supporting Unit, Integration, API, UI,
 * Build Verification, and Static Code Analysis.
 *
 * Runs local deterministic checks immediately offline; delegates runtime test suites
 * strictly to a verified PC Agent Gateway or Sandbox Runner and reports missing
 * infrastructure honestly when unavailable.
 */
class TestingSuiteEngine(private val gateway: TestingSuiteGateway) {

    suspend fun runSuite(
        projectId: String,
        kind: TestSuiteKind,
        pcConnectionState: HybridConnectionState,
        pcCapabilities: PcAgentCapabilities,
        sandboxReachable: Boolean
    ): TestSuiteResult {
        val files = gateway.getProjectFiles(projectId)
        return when (kind) {
            TestSuiteKind.STATIC_ANALYSIS -> runStaticSuite(files)
            TestSuiteKind.BUILD_VERIFICATION -> runBuildVerification(files)
            TestSuiteKind.UNIT,
            TestSuiteKind.INTEGRATION,
            TestSuiteKind.API,
            TestSuiteKind.UI -> runRemoteOrReportMissing(
                projectId = projectId,
                kind = kind,
                files = files,
                pcConnected = pcConnectionState.isPcVerified && (pcCapabilities.codeExecAvailable || pcCapabilities.buildToolsAvailable),
                sandboxReachable = sandboxReachable
            )
        }
    }

    private suspend fun runStaticSuite(files: List<ProjectFileEntity>): TestSuiteResult {
        if (files.isEmpty()) {
            return TestSuiteResult(
                kind = TestSuiteKind.STATIC_ANALYSIS,
                status = TestRunStatus.FAILED,
                passedCount = 0,
                failedCount = 1,
                summary = "Workspace has no source files to analyze.",
                backendUsed = "Local StaticAnalyzer"
            )
        }
        val issues = gateway.runStaticAnalysis(files)
        val errors = issues.count { it.severity == IssueSeverity.ERROR }
        val warnings = issues.count { it.severity == IssueSeverity.WARNING }
        val passedFiles = (files.size - issues.filter { it.severity == IssueSeverity.ERROR }.map { it.filePath }.distinct().size).coerceAtLeast(0)
        return TestSuiteResult(
            kind = TestSuiteKind.STATIC_ANALYSIS,
            status = if (errors == 0) TestRunStatus.PASSED else TestRunStatus.FAILED,
            passedCount = passedFiles,
            failedCount = errors,
            summary = "Scanned ${files.size} file(s): $errors error(s), $warnings warning(s).",
            outputLog = issues.take(15).joinToString("\n") { "[${it.severity.label}] ${it.filePath}:${it.lineNumber} ${it.message}" },
            backendUsed = "Local StaticAnalyzer"
        )
    }

    private suspend fun runBuildVerification(files: List<ProjectFileEntity>): TestSuiteResult {
        val checks = mutableListOf<Pair<String, Boolean>>()
        checks += "Workspace contains source files" to files.isNotEmpty()
        val hasManifest = files.any {
            val name = it.path.substringAfterLast('/')
            name in setOf("build.gradle.kts", "build.gradle", "package.json", "requirements.txt", "pyproject.toml", "Cargo.toml", "Project.uproject", "manifest.json")
        }
        checks += "Project manifest / build file present" to hasManifest
        val staticIssues = gateway.runStaticAnalysis(files)
        val syntaxErrors = staticIssues.count { it.severity == IssueSeverity.ERROR }
        checks += "Zero syntax/secret errors in static scan" to (syntaxErrors == 0)
        val nonEmpty = files.isNotEmpty() && files.none { it.content.isBlank() }
        checks += "No empty placeholder files" to nonEmpty

        val passed = checks.count { it.second }
        val failed = checks.count { !it.second }
        return TestSuiteResult(
            kind = TestSuiteKind.BUILD_VERIFICATION,
            status = if (failed == 0) TestRunStatus.PASSED else TestRunStatus.FAILED,
            passedCount = passed,
            failedCount = failed,
            summary = "Local build verification: $passed/${checks.size} check(s) passed.",
            outputLog = checks.joinToString("\n") { (label, ok) -> "${if (ok) "PASS" else "FAIL"}  $label" },
            backendUsed = "Local Build Verifier"
        )
    }

    private suspend fun runRemoteOrReportMissing(
        projectId: String,
        kind: TestSuiteKind,
        files: List<ProjectFileEntity>,
        pcConnected: Boolean,
        sandboxReachable: Boolean
    ): TestSuiteResult {
        if (!pcConnected && !sandboxReachable) {
            val missing = "${kind.label} requires a verified Local PC Agent (build tools/execution enabled) or a configured remote sandbox runner. No tests were simulated."
            return TestSuiteResult(
                kind = kind,
                status = TestRunStatus.INFRASTRUCTURE_MISSING,
                summary = missing,
                outputLog = "Tip: Pair your PC in Local PC Connection or configure a Sandbox Runner in Terminal → Sandbox.",
                backendUsed = "Unavailable"
            )
        }

        val command = inferCommand(kind, files)
        val remoteResult = gateway.executeRemoteSuite(projectId, kind, command)
        return remoteResult ?: TestSuiteResult(
            kind = kind,
            status = TestRunStatus.INFRASTRUCTURE_MISSING,
            summary = "Connected runner does not advertise execution support for ${kind.label}.",
            backendUsed = "Unavailable"
        )
    }

    private fun inferCommand(kind: TestSuiteKind, files: List<ProjectFileEntity>): String {
        val paths = files.map { it.path }
        return when {
            paths.any { it.endsWith("build.gradle.kts") || it.endsWith("build.gradle") } -> when (kind) {
                TestSuiteKind.UNIT -> "./gradlew testDebugUnitTest"
                TestSuiteKind.INTEGRATION -> "./gradlew testDebugUnitTest --tests '*Integration*'"
                TestSuiteKind.API -> "./gradlew testDebugUnitTest --tests '*Api*'"
                TestSuiteKind.UI -> "./gradlew testDebugUnitTest --tests '*Ui*'"
                else -> "./gradlew check"
            }
            paths.any { it.endsWith("package.json") } -> when (kind) {
                TestSuiteKind.UNIT -> "npm test -- --run"
                TestSuiteKind.INTEGRATION -> "npm run test:integration"
                TestSuiteKind.API -> "npm run test:api"
                TestSuiteKind.UI -> "npm run test:ui"
                else -> "npm run build"
            }
            else -> when (kind) {
                TestSuiteKind.UNIT -> "pytest tests/unit"
                TestSuiteKind.INTEGRATION -> "pytest tests/integration"
                TestSuiteKind.API -> "pytest tests/api"
                TestSuiteKind.UI -> "pytest tests/ui"
                else -> "pytest"
            }
        }
    }
}
