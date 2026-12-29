package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AgentMessageEntity
import com.example.data.local.DevMindDatabase
import com.example.data.local.OrchestrationTaskEntity
import com.example.data.local.ProjectEntity
import com.example.domain.model.AgentMessage
import com.example.domain.model.AgentMessageKind
import com.example.domain.model.AgentSelectionHelper
import com.example.domain.model.OrchestrationPlanParser
import com.example.domain.model.OrchestrationTask
import com.example.domain.model.OrchestrationTaskStatus
import com.example.domain.model.PendingApprovalRequest
import com.example.domain.model.ProjectType
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.SpecialistAgentCatalog
import com.example.domain.orchestration.MissionContext
import com.example.domain.orchestration.MultiAgentOrchestrator
import com.example.domain.orchestration.OrchestratorGateway
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OrchestrationTest {

    private lateinit var context: Context
    private lateinit var db: DevMindDatabase

    private val expectedAgentNames = listOf(
        "Main Assistant Agent",
        "Project Planner Agent",
        "System Architect Agent",
        "Android Developer Agent",
        "Web Developer Agent",
        "Game Developer Agent",
        "Unity Specialist Agent",
        "Unreal Engine Specialist Agent",
        "AI Application Developer Agent",
        "AI Agent Developer Agent",
        "UI/UX Designer Agent",
        "Backend Developer Agent",
        "Database Engineer Agent",
        "Debugging Agent",
        "Testing Agent",
        "Code Reviewer Agent",
        "Security Auditor Agent"
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, DevMindDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun catalogContainsAllSeventeenDefinedAgents() {
        val agents = SpecialistAgentCatalog.all
        assertEquals(17, agents.size)
        assertEquals(expectedAgentNames.toSet(), agents.map { it.name }.toSet())
        assertEquals(17, agents.map { it.id }.toSet().size)
        agents.forEach { agent ->
            assertTrue("${agent.id} missing responsibilities", agent.responsibilities.isNotEmpty())
            assertTrue("${agent.id} missing tools", agent.tools.isNotEmpty())
            assertTrue("${agent.id} missing permissions", agent.permissions.isNotEmpty())
            assertTrue("${agent.id} missing systemDirective", agent.systemDirective.isNotBlank())
        }
    }

    @Test
    fun selectionHelperPicksDomainSpecialistsAndQualityTeam() {
        val unityTeam = AgentSelectionHelper.selectRelevantSpecialists(
            projectType = ProjectType.UNITY,
            stack = "Unity C# URP",
            prompt = "Build a 3D physics arena with database leaderboards"
        ).map { it.id }.toSet()

        assertTrue(unityTeam.contains(SpecialistAgentCatalog.SYSTEM_ARCHITECT.id))
        assertTrue(unityTeam.contains(SpecialistAgentCatalog.UNITY_SPECIALIST.id))
        assertTrue(unityTeam.contains(SpecialistAgentCatalog.DATABASE_ENGINEER.id))
        assertTrue(unityTeam.contains(SpecialistAgentCatalog.DEBUGGING_AGENT.id))
        assertTrue(unityTeam.contains(SpecialistAgentCatalog.TESTING_AGENT.id))
        assertTrue(unityTeam.contains(SpecialistAgentCatalog.CODE_REVIEWER.id))
        assertTrue(unityTeam.contains(SpecialistAgentCatalog.SECURITY_AUDITOR.id))
    }

    @Test
    fun planParserValidatesJsonRejectsCyclesAndSanitizesPaths() {
        assertEquals("", OrchestrationPlanParser.sanitizeWorkspacePath("../secret.txt"))
        assertEquals("", OrchestrationPlanParser.sanitizeWorkspacePath("C:\\Windows\\system32"))
        assertEquals("src/main/App.kt", OrchestrationPlanParser.sanitizeWorkspacePath("/src/main/App.kt"))

        val validJson = """
            ```json
            {
              "summary": "Build login flow",
              "tasks": [
                {"id": "t1", "agentId": "system_architect", "title": "Design auth", "description": "Define contracts", "dependsOn": [], "targetFilePath": "docs/auth.md", "riskLevel": "LOW", "isCodeTask": false},
                {"id": "t2", "agentId": "android_developer", "title": "Implement Login", "description": "Compose screen", "dependsOn": ["t1"], "targetFilePath": "../escape.kt", "riskLevel": "MEDIUM", "isCodeTask": true}
              ]
            }
            ```
        """.trimIndent()
        val parsed = OrchestrationPlanParser.parse(validJson).getOrThrow()
        assertEquals(2, parsed.tasks.size)
        assertEquals("", parsed.tasks[1].targetFilePath)

        val cyclicJson = """
            {
              "summary": "Cycle",
              "tasks": [
                {"id": "a", "agentId": "system_architect", "title": "A", "description": "A", "dependsOn": ["b"]},
                {"id": "b", "agentId": "code_reviewer", "title": "B", "description": "B", "dependsOn": ["a"]}
              ]
            }
        """.trimIndent()
        assertTrue(OrchestrationPlanParser.parse(cyclicJson).isFailure)
    }

    @Test
    fun orchestratorExecutesDagRetriesAndQualityGates() = runTest {
        val statusTransitions = mutableListOf<OrchestrationTaskStatus>()
        val executionOrder = mutableListOf<String>()
        val messages = mutableListOf<AgentMessage>()
        val writtenFiles = mutableMapOf<String, String>()
        var androidAttempts = 0

        val planJson = """
            {
              "summary": "Scaffold and verify Kotlin feature",
              "tasks": [
                {"id": "t1", "agentId": "system_architect", "title": "Architecture", "description": "Draft layers", "dependsOn": [], "targetFilePath": "", "riskLevel": "LOW", "isCodeTask": false},
                {"id": "t2", "agentId": "android_developer", "title": "Write Feature", "description": "Write Kotlin class", "dependsOn": ["t1"], "targetFilePath": "src/Feature.kt", "riskLevel": "LOW", "isCodeTask": true},
                {"id": "t3", "agentId": "testing_agent", "title": "Verify Feature", "description": "Check edge cases", "dependsOn": ["t2"], "targetFilePath": "", "riskLevel": "LOW", "isCodeTask": false}
              ]
            }
        """.trimIndent()

        val gateway = object : OrchestratorGateway {
            override suspend fun executeAgentLlm(
                agent: SpecialistAgent,
                projectId: String,
                userPrompt: String
            ): Pair<String, String> {
                executionOrder.add(agent.id)
                return when (agent.id) {
                    SpecialistAgentCatalog.PROJECT_PLANNER.id -> planJson to "TestLLM"
                    SpecialistAgentCatalog.ANDROID_DEVELOPER.id -> {
                        androidAttempts++
                        if (androidAttempts == 1) throw RuntimeException("Transient network error")
                        "```kotlin\nclass Feature { fun ping() = \"ok\" }\n```" to "TestLLM"
                    }
                    else -> "Completed by ${agent.name}" to "TestLLM"
                }
            }

            override suspend fun fileExists(projectId: String, path: String) = writtenFiles.containsKey(path)
            override suspend fun writeFile(projectId: String, path: String, content: String): Boolean {
                writtenFiles[path] = content
                return true
            }
            override suspend fun deleteFile(projectId: String, path: String) = writtenFiles.remove(path) != null
            override suspend fun runStaticScan(projectId: String) = 0 to "Clean scan"
            override suspend fun persistTask(task: OrchestrationTask) {
                statusTransitions.add(task.status)
            }
            override suspend fun recordMessage(message: AgentMessage) {
                messages.add(message)
            }
            override suspend fun logEvent(projectId: String, level: String, source: String, message: String) = Unit
            override suspend fun requestUserApproval(request: PendingApprovalRequest) = true
        }

        val orchestrator = MultiAgentOrchestrator(gateway = gateway, retryDelayMs = 0L)
        val result = orchestrator.runMission(
            MissionContext(
                projectId = "p1",
                projectName = "Demo",
                projectType = ProjectType.ANDROID_APP,
                stack = "Kotlin",
                existingFilePaths = emptyList(),
                userRequest = "Add Feature"
            )
        )

        assertEquals(3, result.completedCount)
        assertEquals(0, result.failedCount)
        assertEquals(2, androidAttempts) // Retried once and succeeded
        assertTrue(writtenFiles.containsKey("src/Feature.kt"))
        assertTrue(statusTransitions.contains(OrchestrationTaskStatus.PLANNING))
        assertTrue(statusTransitions.contains(OrchestrationTaskStatus.RUNNING))
        assertTrue(statusTransitions.contains(OrchestrationTaskStatus.REVIEWING))
        assertTrue(statusTransitions.contains(OrchestrationTaskStatus.TESTING))
        assertTrue(statusTransitions.contains(OrchestrationTaskStatus.COMPLETED))
        assertTrue(messages.any { it.kind == AgentMessageKind.ANALYSIS })
        assertTrue(messages.any { it.kind == AgentMessageKind.PLAN })
        assertTrue(messages.any { it.kind == AgentMessageKind.DELEGATE })
        assertTrue(messages.any { it.kind == AgentMessageKind.TEST })
        assertTrue(messages.any { it.kind == AgentMessageKind.SUMMARY })
        val archIdx = executionOrder.indexOf(SpecialistAgentCatalog.SYSTEM_ARCHITECT.id)
        val andrIdx = executionOrder.indexOf(SpecialistAgentCatalog.ANDROID_DEVELOPER.id)
        val testIdx = executionOrder.indexOf(SpecialistAgentCatalog.TESTING_AGENT.id)
        assertTrue(archIdx in 0 until andrIdx && andrIdx < testIdx)
    }

    @Test
    fun deniedApprovalBlocksRiskyWriteAndDependents() = runTest {
        var wroteSensitive = false
        val approvals = mutableListOf<PendingApprovalRequest>()
        val planJson = """
            {
              "summary": "Overwrite config",
              "tasks": [
                {"id": "t1", "agentId": "backend_developer", "title": "Overwrite Prod Config", "description": "Modify prod", "dependsOn": [], "targetFilePath": "config/prod.json", "riskLevel": "HIGH", "requiresApproval": true, "isCodeTask": true},
                {"id": "t2", "agentId": "security_auditor", "title": "Audit Config", "description": "Review prod", "dependsOn": ["t1"], "targetFilePath": "", "riskLevel": "LOW", "isCodeTask": false}
              ]
            }
        """.trimIndent()

        val gateway = object : OrchestratorGateway {
            override suspend fun executeAgentLlm(agent: SpecialistAgent, projectId: String, userPrompt: String) =
                (if (agent.id == SpecialistAgentCatalog.PROJECT_PLANNER.id) planJson else "ok") to "TestLLM"
            override suspend fun fileExists(projectId: String, path: String) = path == "config/prod.json"
            override suspend fun writeFile(projectId: String, path: String, content: String): Boolean {
                wroteSensitive = true
                return true
            }
            override suspend fun deleteFile(projectId: String, path: String) = false
            override suspend fun runStaticScan(projectId: String) = 0 to "Clean"
            override suspend fun persistTask(task: OrchestrationTask) = Unit
            override suspend fun recordMessage(message: AgentMessage) = Unit
            override suspend fun logEvent(projectId: String, level: String, source: String, message: String) = Unit
            override suspend fun requestUserApproval(request: PendingApprovalRequest): Boolean {
                approvals.add(request)
                return false
            }
        }

        val result = MultiAgentOrchestrator(gateway, retryDelayMs = 0L).runMission(
            MissionContext("r1", "p1", "API", ProjectType.BACKEND_SYSTEM, "Ktor", listOf("config/prod.json"), "Update prod")
        )
        assertEquals(1, approvals.size)
        assertFalse(wroteSensitive)
        assertEquals(0, result.completedCount)
        assertEquals(2, result.failedCount)
        assertTrue(result.tasks.first().errorMessage.contains("approval", ignoreCase = true))
        assertTrue(result.tasks.last().errorMessage.contains("Blocked", ignoreCase = true))
    }

    @Test(expected = CancellationException::class)
    fun cancellationIsPropagatedImmediately() = runTest {
        val gateway = object : OrchestratorGateway {
            override suspend fun executeAgentLlm(agent: SpecialistAgent, projectId: String, userPrompt: String): Pair<String, String> {
                throw CancellationException("User cancelled")
            }
            override suspend fun fileExists(projectId: String, path: String) = false
            override suspend fun writeFile(projectId: String, path: String, content: String) = false
            override suspend fun deleteFile(projectId: String, path: String) = false
            override suspend fun runStaticScan(projectId: String) = 0 to ""
            override suspend fun persistTask(task: OrchestrationTask) = Unit
            override suspend fun recordMessage(message: AgentMessage) = Unit
            override suspend fun logEvent(projectId: String, level: String, source: String, message: String) = Unit
            override suspend fun requestUserApproval(request: PendingApprovalRequest) = false
        }
        MultiAgentOrchestrator(gateway, retryDelayMs = 0L).runMission(
            MissionContext("rc", "p1", "App", ProjectType.ANDROID_APP, "Kotlin", emptyList(), "Cancel me")
        )
    }

    @Test
    fun roomOrchestrationTablesPersistAndCascadeOnProjectDelete() = runTest {
        val proj = ProjectEntity(id = "proj_orch", name = "Orch", description = "d", type = "ANDROID_APP", stack = "Kotlin")
        db.projectDao().upsert(proj)
        db.orchestrationDao().upsertTask(
            OrchestrationTaskEntity(
                id = "t1",
                projectId = proj.id,
                runId = "run_1",
                agentId = "system_architect",
                title = "Design",
                description = "Draft architecture",
                status = OrchestrationTaskStatus.COMPLETED.name
            )
        )
        db.orchestrationDao().insertMessage(
            AgentMessageEntity(
                projectId = proj.id,
                runId = "run_1",
                fromAgentId = "main_assistant",
                toAgentId = "system_architect",
                kind = AgentMessageKind.DELEGATE.name,
                content = "Please design"
            )
        )

        assertEquals(1, db.orchestrationDao().getTasksByRun("run_1").size)
        assertEquals(1, db.orchestrationDao().getMessagesByRun("run_1").size)

        db.projectDao().deleteById(proj.id)
        assertEquals(0, db.orchestrationDao().getTasksByRun("run_1").size)
        assertEquals(0, db.orchestrationDao().getMessagesByRun("run_1").size)
    }
}
