package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DevMindDatabase
import com.example.data.local.ExecutionRecordEntity
import com.example.data.local.ProjectEntity
import com.example.data.workspace.WorkspaceFilesystem
import com.example.domain.execution.ExecutionProvider
import com.example.domain.execution.ExecutionStreamEvent
import com.example.domain.execution.LocalWorkspaceCommandProvider
import com.example.domain.execution.SecureExecutionEngine
import com.example.domain.model.CommandRiskLevel
import com.example.domain.model.CommandSecurityGuard
import com.example.domain.model.ExecutionEnvironment
import com.example.domain.model.ExecutionOutputLine
import com.example.domain.model.ExecutionRequest
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.ExecutionStreamType
import com.example.domain.model.ProviderCapabilityReport
import com.example.domain.model.SandboxLimits
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SecureExecutionEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var db: DevMindDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, DevMindDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun allNineExecutionEnvironments_areDefined() {
        val expected = setOf(
            ExecutionEnvironment.PYTHON,
            ExecutionEnvironment.JAVASCRIPT,
            ExecutionEnvironment.TYPESCRIPT,
            ExecutionEnvironment.NODE_JS,
            ExecutionEnvironment.JAVA,
            ExecutionEnvironment.KOTLIN,
            ExecutionEnvironment.GRADLE_ANDROID,
            ExecutionEnvironment.UNITY,
            ExecutionEnvironment.UNREAL
        )
        assertEquals(9, ExecutionEnvironment.entries.size)
        assertEquals(expected, ExecutionEnvironment.entries.toSet())
    }

    @Test
    fun securityGuard_blocksForbiddenAndRequiresApprovalForDangerous() {
        val restricted = SandboxLimits(allowNetwork = false, confinedWorkspaceOnly = true)

        assertEquals(CommandRiskLevel.FORBIDDEN, CommandSecurityGuard.assess("rm -rf /", restricted).riskLevel)
        assertEquals(CommandRiskLevel.FORBIDDEN, CommandSecurityGuard.assess("mkfs.ext4 /dev/sda", restricted).riskLevel)
        assertEquals(CommandRiskLevel.FORBIDDEN, CommandSecurityGuard.assess("cat ../secret.txt", restricted).riskLevel)
        assertEquals(CommandRiskLevel.FORBIDDEN, CommandSecurityGuard.assess("cat /etc/passwd", restricted).riskLevel)
        assertEquals(CommandRiskLevel.FORBIDDEN, CommandSecurityGuard.assess("cat debug.keystore", restricted).riskLevel)
        assertEquals(CommandRiskLevel.FORBIDDEN, CommandSecurityGuard.assess("echo hi\nrm -rf /", restricted).riskLevel)

        assertTrue(CommandSecurityGuard.assess("rm -rf build", restricted).requiresApproval)
        assertTrue(CommandSecurityGuard.assess("pip install requests", restricted).requiresApproval)
        assertTrue(CommandSecurityGuard.assess("curl https://example.com", restricted).requiresApproval)
        assertEquals(CommandRiskLevel.SAFE, CommandSecurityGuard.assess("python3 main.py", restricted).riskLevel)
    }

    @Test
    fun securityGuard_redactsSecretsFromOutput() {
        val fakeKey = "AIza" + "1234567890abcdefghijklmno"
        val raw = "Token=Bearer abc.def.ghi key=$fakeKey"
        val redacted = CommandSecurityGuard.redactSecrets(raw)
        assertFalse(redacted.contains("abc.def.ghi"))
        assertFalse(redacted.contains(fakeKey))
        assertTrue(redacted.contains("[REDACTED]"))
        assertTrue(redacted.contains("[REDACTED_API_KEY]"))
    }

    @Test
    fun engine_reportsMissingInfrastructureHonestlyWhenNoRemoteRunnerConfigured() = runBlocking {
        val fs = WorkspaceFilesystem(tempFolder.newFolder("ws_missing"))
        val local = LocalWorkspaceCommandProvider(fs) { _, _ -> null }
        val engine = SecureExecutionEngine(localInspector = local, remoteProviders = emptyList())

        val pyRes = engine.execute(
            ExecutionRequest(projectId = "p1", environment = ExecutionEnvironment.PYTHON, command = "python3 main.py")
        )
        assertEquals(ExecutionStatus.INFRASTRUCTURE_MISSING, pyRes.process.status)
        assertTrue(pyRes.process.statusNote.contains("Python"))

        val unityRes = engine.execute(
            ExecutionRequest(projectId = "p1", environment = ExecutionEnvironment.UNITY, command = "unity-editor -batchmode")
        )
        assertEquals(ExecutionStatus.INFRASTRUCTURE_MISSING, unityRes.process.status)

        val unrealRes = engine.execute(
            ExecutionRequest(projectId = "p1", environment = ExecutionEnvironment.UNREAL, command = "RunUAT.sh BuildCookRun")
        )
        assertEquals(ExecutionStatus.INFRASTRUCTURE_MISSING, unrealRes.process.status)
    }

    @Test
    fun engine_requiresApprovalForDangerousCommandAndStreamsWhenApproved() = runBlocking {
        val fs = WorkspaceFilesystem(tempFolder.newFolder("ws_stream"))
        val local = LocalWorkspaceCommandProvider(fs) { _, _ -> null }
        val remote = FakeRemoteProvider(supported = setOf(ExecutionEnvironment.PYTHON))
        val cap = remote.probeCapabilities()
        val engine = SecureExecutionEngine(localInspector = local, remoteProviders = listOf(remote))

        val blocked = engine.execute(
            ExecutionRequest(
                projectId = "p1",
                environment = ExecutionEnvironment.PYTHON,
                command = "pip install numpy",
                approvedByUser = false
            ),
            cachedCapabilities = mapOf(remote.id to cap)
        )
        assertEquals(ExecutionStatus.AWAITING_APPROVAL, blocked.process.status)

        val approved = engine.execute(
            ExecutionRequest(
                projectId = "p1",
                environment = ExecutionEnvironment.PYTHON,
                command = "pip install numpy",
                approvedByUser = true
            ),
            cachedCapabilities = mapOf(remote.id to cap)
        )
        assertEquals(ExecutionStatus.SUCCEEDED, approved.process.status)
        assertEquals(0, approved.process.exitCode)
        assertTrue(approved.outputLines.any { it.text.contains("installed ok") })
    }

    @Test
    fun engine_enforcesTimeoutAndStopsRemoteProcess() = runBlocking {
        val fs = WorkspaceFilesystem(tempFolder.newFolder("ws_timeout"))
        val local = LocalWorkspaceCommandProvider(fs) { _, _ -> null }
        val remote = FakeRemoteProvider(supported = setOf(ExecutionEnvironment.NODE_JS), hangMs = 15_000L)
        val cap = remote.probeCapabilities()
        val engine = SecureExecutionEngine(localInspector = local, remoteProviders = listOf(remote))

        val result = engine.execute(
            ExecutionRequest(
                projectId = "p1",
                environment = ExecutionEnvironment.NODE_JS,
                command = "node forever.js",
                limits = SandboxLimits(timeoutSeconds = 5).copy(timeoutSeconds = 1) // test clamps min 5s? wait check clamped()
            ),
            cachedCapabilities = mapOf(remote.id to cap)
        )
        // SandboxLimits.clamped() enforces min 5s timeout, so hangMs=15s triggers TIMED_OUT!
        assertEquals(ExecutionStatus.TIMED_OUT, result.process.status)
        assertTrue(remote.stopCalled)
    }

    @Test
    fun roomDao_persistsAndClearsExecutionHistory() = runBlocking {
        db.projectDao().upsert(
            ProjectEntity(
                id = "proj-exec",
                name = "Exec Demo",
                description = "Test",
                type = "BACKEND_SYSTEM",
                stack = "Python"
            )
        )
        db.executionRecordDao().upsert(
            ExecutionRecordEntity(
                id = "exec-1",
                projectId = "proj-exec",
                environment = ExecutionEnvironment.PYTHON.name,
                command = "python3 main.py",
                providerId = "remote_sandbox_runner",
                providerName = "Remote Sandbox Runner",
                status = ExecutionStatus.SUCCEEDED.name,
                exitCode = 0,
                stdoutSnippet = "hello",
                cpuCores = 1,
                memoryMb = 256,
                timeoutSeconds = 30,
                durationMs = 120L
            )
        )

        val rows = db.executionRecordDao().getByProject("proj-exec")
        assertEquals(1, rows.size)
        assertEquals("python3 main.py", rows[0].command)

        db.executionRecordDao().clearProject("proj-exec")
        assertTrue(db.executionRecordDao().getByProject("proj-exec").isEmpty())
    }

    private class FakeRemoteProvider(
        private val supported: Set<ExecutionEnvironment>,
        private val hangMs: Long = 0L
    ) : ExecutionProvider {
        override val id = "fake_remote_sandbox"
        override val displayName = "Fake Sandbox Runner"
        override val isRemoteSandboxed = true
        var stopCalled = false

        override suspend fun probeCapabilities(): ProviderCapabilityReport = ProviderCapabilityReport(
            providerId = id,
            providerName = displayName,
            isReachable = true,
            isolationMode = "gVisor",
            supportedEnvironments = supported,
            message = "Ready"
        )

        override fun supports(environment: ExecutionEnvironment, report: ProviderCapabilityReport?): Boolean =
            report != null && report.isReachable && environment in supported

        override fun execute(request: ExecutionRequest): Flow<ExecutionStreamEvent> = flow {
            emit(ExecutionStreamEvent.Started(request.executionId, id, displayName, "isolated"))
            if (hangMs > 0) {
                delay(hangMs)
            }
            emit(
                ExecutionStreamEvent.Output(
                    ExecutionOutputLine(
                        executionId = request.executionId,
                        stream = ExecutionStreamType.STDOUT,
                        text = "installed ok"
                    )
                )
            )
            emit(ExecutionStreamEvent.Completed(request.executionId, ExecutionStatus.SUCCEEDED, 0, 50L))
        }

        override suspend fun stopExecution(executionId: String): Boolean {
            stopCalled = true
            return true
        }
    }
}
