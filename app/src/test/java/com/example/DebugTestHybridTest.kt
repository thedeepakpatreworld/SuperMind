package com.example

import com.example.data.local.ProjectFileEntity
import com.example.data.remote.PcAgentGatewayClient
import com.example.domain.debug.AutonomousDebugEngine
import com.example.domain.debug.DebugEngineGateway
import com.example.domain.model.DebugFixStatus
import com.example.domain.model.DebugIssue
import com.example.domain.model.ErrorLogParser
import com.example.domain.model.HybridConnectionState
import com.example.domain.model.HybridSyncTask
import com.example.domain.model.HybridTaskSyncState
import com.example.domain.model.IssueSeverity
import com.example.domain.model.PcAgentCapabilities
import com.example.domain.model.TestRunStatus
import com.example.domain.model.TestSuiteKind
import com.example.domain.model.TestSuiteResult
import com.example.domain.testing.TestingSuiteEngine
import com.example.domain.testing.TestingSuiteGateway
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DebugTestHybridTest {

    // --- PART A: ErrorLogParser & AutonomousDebugEngine ---

    @Test
    fun errorLogParser_parsesKotlinTypeScriptPythonAndRuntimeAndRedactsSecrets() {
        val log = """
            e: file:///workspace/app/src/main/java/ui/Main.kt:12:5 Unresolved reference: foo
            src/app.ts(14,7): error TS2304: Cannot find name 'bar'
            File "src/app.py", line 42, in run
                at com.demo.Runner.run(Main.kt:88)
            API_KEY=sk-1234567890abcdefghij123456 e: src/Secret.kt:4:1 leaked
        """.trimIndent()

        val parsed = ErrorLogParser.parse(log, projectFiles = setOf("ui/Main.kt", "src/app.ts", "src/app.py"))
        assertTrue(parsed.any { it.compiler == "Kotlin/Java" && it.filePath == "ui/Main.kt" && it.lineNumber == 12 && it.column == 5 })
        assertTrue(parsed.any { it.compiler == "TypeScript/C#" && it.filePath == "src/app.ts" && it.lineNumber == 14 && it.column == 7 })
        assertTrue(parsed.any { it.compiler == "Python" && it.filePath == "src/app.py" && it.lineNumber == 42 })
        assertTrue(parsed.any { it.compiler == "Runtime" && it.filePath == "ui/Main.kt" && it.lineNumber == 88 })
        assertTrue(parsed.none { it.message.contains("sk-1234567890abcdefghij123456") })
    }

    @Test
    fun autonomousDebugEngine_proposesPendingApprovalFixWithoutAutoWriting_thenVerifiesApprovedFix() = runTest {
        val broken = "fun greet(): String = \"hi"
        val fixed = "fun greet(): String = \"hi\""
        val files = mutableMapOf(
            "src/Greet.kt" to ProjectFileEntity(
                id = "f1",
                projectId = "p1",
                path = "src/Greet.kt",
                language = "kotlin",
                content = broken,
                updatedAt = 0L
            )
        )
        var applyCalls = 0
        val engine = AutonomousDebugEngine(object : DebugEngineGateway {
            override suspend fun getProjectFiles(projectId: String): List<ProjectFileEntity> = files.values.toList()
            override suspend fun analyzeWithAi(projectId: String, prompt: String): Pair<String, String> =
                """
                    ROOT_CAUSE: Missing closing quote on string literal.
                    SUMMARY: Close the string literal in greet().
                    ```kotlin
                    $fixed
                    ```
                """.trimIndent() to "TestAI"

            override suspend fun runStaticAnalysis(files: List<ProjectFileEntity>): List<DebugIssue> =
                files.flatMap { f ->
                    if (f.content.count { it == '"' } % 2 != 0) {
                        listOf(
                            DebugIssue(
                                id = "i1",
                                severity = IssueSeverity.ERROR,
                                filePath = f.path,
                                lineNumber = 1,
                                message = "Unclosed string literal",
                                suggestion = "Add closing quote",
                                source = "StaticAnalyzer"
                            )
                        )
                    } else emptyList()
                }

            override suspend fun applyFileFix(projectId: String, path: String, content: String, source: String): Boolean {
                applyCalls++
                val existing = files[path] ?: return false
                files[path] = existing.copy(content = content)
                return true
            }
        })

        val report = engine.analyzeAndProposeFixes("p1", "e: src/Greet.kt:1:25 Unclosed string literal")
        assertEquals(0, applyCalls)
        assertEquals(1, report.proposedFixes.size)
        val proposal = report.proposedFixes.first()
        assertEquals(DebugFixStatus.PENDING_APPROVAL, proposal.status)
        assertEquals("src/Greet.kt", proposal.filePath)
        assertTrue(proposal.diffPreview.contains("-$broken"))
        assertTrue(proposal.diffPreview.contains("+$fixed"))
        assertEquals("TestAI", report.providerUsed)

        val verified = engine.applyApprovedFixAndVerify(proposal)
        assertEquals(1, applyCalls)
        assertEquals(DebugFixStatus.APPLIED_VERIFIED, verified.status)
        assertEquals(fixed, files["src/Greet.kt"]?.content)
    }

    @Test
    fun autonomousDebugEngine_marksAppliedFixStillFailingWhenErrorPersists() = runTest {
        val file = ProjectFileEntity(
            id = "f2",
            projectId = "p1",
            path = "src/Broken.kt",
            language = "kotlin",
            content = "val x = (",
            updatedAt = 0L
        )
        val files = mutableMapOf(file.path to file)
        val engine = AutonomousDebugEngine(object : DebugEngineGateway {
            override suspend fun getProjectFiles(projectId: String) = files.values.toList()
            override suspend fun analyzeWithAi(projectId: String, prompt: String) =
                "ROOT_CAUSE: Unmatched parenthesis.\nSUMMARY: Update line.\n```kotlin\nval y = (\n```" to "TestAI"

            override suspend fun runStaticAnalysis(files: List<ProjectFileEntity>) =
                listOf(
                    DebugIssue(
                        id = "e1",
                        severity = IssueSeverity.ERROR,
                        filePath = "src/Broken.kt",
                        lineNumber = 1,
                        message = "Unmatched (",
                        suggestion = "Balance parentheses",
                        source = "StaticAnalyzer"
                    )
                )

            override suspend fun applyFileFix(projectId: String, path: String, content: String, source: String): Boolean {
                files[path] = files[path]!!.copy(content = content)
                return true
            }
        })

        val report = engine.analyzeAndProposeFixes("p1", "e: src/Broken.kt:1:9 Unmatched (")
        val result = engine.applyApprovedFixAndVerify(report.proposedFixes.first())
        assertEquals(DebugFixStatus.APPLIED_STILL_FAILING, result.status)
        assertTrue(result.verificationNote.contains("1 error(s) still detected"))
    }

    // --- PART B: TestingSuiteEngine ---

    @Test
    fun testingSuiteEngine_runsStaticAndBuildLocally_andReportsMissingRunnerHonestly() = runTest {
        val files = listOf(
            ProjectFileEntity("1", "p1", "build.gradle.kts", "kotlin", "plugins { }", 0L),
            ProjectFileEntity("2", "p1", "src/Main.kt", "kotlin", "fun main() = Unit", 0L)
        )
        var remoteCalls = 0
        val engine = TestingSuiteEngine(object : TestingSuiteGateway {
            override suspend fun getProjectFiles(projectId: String) = files
            override suspend fun runStaticAnalysis(files: List<ProjectFileEntity>) = emptyList<DebugIssue>()
            override suspend fun executeRemoteSuite(projectId: String, kind: TestSuiteKind, command: String): TestSuiteResult {
                remoteCalls++
                return TestSuiteResult(
                    kind = kind,
                    status = TestRunStatus.PASSED,
                    passedCount = 7,
                    summary = "Ran $command",
                    backendUsed = "PC Agent"
                )
            }
        })

        val staticRes = engine.runSuite(
            "p1", TestSuiteKind.STATIC_ANALYSIS,
            HybridConnectionState.DISCONNECTED, PcAgentCapabilities(), sandboxReachable = false
        )
        assertEquals(TestRunStatus.PASSED, staticRes.status)
        assertEquals(2, staticRes.passedCount)

        val buildRes = engine.runSuite(
            "p1", TestSuiteKind.BUILD_VERIFICATION,
            HybridConnectionState.DISCONNECTED, PcAgentCapabilities(), sandboxReachable = false
        )
        assertEquals(TestRunStatus.PASSED, buildRes.status)
        assertEquals(4, buildRes.passedCount)

        for (kind in listOf(TestSuiteKind.UNIT, TestSuiteKind.INTEGRATION, TestSuiteKind.API, TestSuiteKind.UI)) {
            val offline = engine.runSuite(
                "p1", kind,
                HybridConnectionState.CLOUD_FALLBACK, PcAgentCapabilities(), sandboxReachable = false
            )
            assertEquals(TestRunStatus.INFRASTRUCTURE_MISSING, offline.status)
            assertTrue(offline.summary.contains("No tests were simulated"))
        }
        assertEquals(0, remoteCalls)

        val remote = engine.runSuite(
            "p1", TestSuiteKind.UNIT,
            HybridConnectionState.CONNECTED_LOCAL_PC,
            PcAgentCapabilities(codeExecAvailable = true, buildToolsAvailable = true),
            sandboxReachable = false
        )
        assertEquals(TestRunStatus.PASSED, remote.status)
        assertEquals(1, remoteCalls)
    }

    // --- PART C: PcAgentGatewayClient ---

    @Test
    fun pcAgentGatewayClient_enforcesHttpsOrLoopbackAndValidatesPairingAndFallback() = runTest {
        val client = PcAgentGatewayClient()

        // URL policy: reject plain HTTP for remote hosts; accept HTTPS & loopback/emulator host
        assertNull(client.validateEndpoint("http://192.168.1.50:8765"))
        assertNull(client.validateEndpoint("http://my-pc.example.com:8765"))
        assertNotNull(client.validateEndpoint("https://my-pc.example.com:8765/"))
        assertNotNull(client.validateEndpoint("http://localhost:8765"))
        assertNotNull(client.validateEndpoint("http://127.0.0.1:8765"))
        assertNotNull(client.validateEndpoint("http://10.0.2.2:8765"))

        // Pairing code validation
        val badCode = client.pairDevice("http://127.0.0.1:1", "abc", "dev-1")
        assertFalse(badCode.success)
        assertTrue(badCode.message.contains("6–16"))

        // Rejects insecure remote HTTP before making network request
        val insecure = client.pairDevice("http://203.0.113.10:8765", "PAIR-1234", "dev-1")
        assertFalse(insecure.success)
        assertTrue(insecure.message.contains("HTTPS"))

        // Missing token never claims connected
        val noAuth = client.verifyConnection("https://pc.example.com", deviceToken = "", deviceId = "dev-1")
        assertEquals(HybridConnectionState.AUTH_FAILED, noAuth.connectionState)
        assertFalse(noAuth.connectionState.isPcVerified)

        // Unreachable endpoint falls back to CLOUD_FALLBACK (never CONNECTED_LOCAL_PC)
        val offline = client.verifyConnection("http://127.0.0.1:1", deviceToken = "tok-xyz", deviceId = "dev-1")
        assertEquals(HybridConnectionState.CLOUD_FALLBACK, offline.connectionState)
        assertFalse(offline.connectionState.isPcVerified)

        // Sync tasks without valid token fails honestly; unreachable valid endpoint uses Cloud Fallback
        val task = HybridSyncTask(projectId = "p1", title = "Run tests", kind = "UNIT")
        val noAuthSync = client.syncTasks("http://127.0.0.1:1", deviceToken = "", deviceId = "dev-1", tasks = listOf(task))
        assertEquals(HybridTaskSyncState.FAILED, noAuthSync.first().syncState)

        val offlineSync = client.syncTasks("http://127.0.0.1:1", deviceToken = "tok-xyz", deviceId = "dev-1", tasks = listOf(task))
        assertEquals(HybridTaskSyncState.EXECUTED_CLOUD, offlineSync.first().syncState)
    }
}
