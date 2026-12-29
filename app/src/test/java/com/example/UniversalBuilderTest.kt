package com.example

import com.example.data.workspace.WorkspaceFilesystem
import com.example.domain.builder.BuilderPauseController
import com.example.domain.builder.UniversalBuilderGateway
import com.example.domain.builder.UniversalProjectBuilder
import com.example.domain.model.BuilderConfirmationRequest
import com.example.domain.model.BuilderStage
import com.example.domain.model.ProjectCategoryClassifier
import com.example.domain.model.ProjectType
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.StepExecutionState
import com.example.domain.model.UniversalBlueprintParser
import com.example.domain.model.UniversalBuildStatus
import com.example.domain.model.UniversalBuilderState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UniversalBuilderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun categoryClassifier_mapsAllCoreProjectTypesAccurately() {
        assertEquals(
            ProjectType.GAME_3D,
            ProjectCategoryClassifier.infer("Create a realistic 3D horse racing game with a human jockey riding the horse.")
        )
        assertEquals(ProjectType.UNITY, ProjectCategoryClassifier.infer("Build a Unity URP game with MonoBehaviour scripts"))
        assertEquals(ProjectType.UNREAL, ProjectCategoryClassifier.infer("Unreal Engine 5 blueprint arena combat"))
        assertEquals(ProjectType.VR_AR, ProjectCategoryClassifier.infer("OpenXR VR spatial simulator"))
        assertEquals(ProjectType.GAME_2D, ProjectCategoryClassifier.infer("2D pixel platformer with sprite sheets"))
        assertEquals(ProjectType.ANDROID_APP, ProjectCategoryClassifier.infer("Android Kotlin Jetpack Compose tracker"))
        assertEquals(ProjectType.WEB_APP, ProjectCategoryClassifier.infer("React SaaS analytics web app dashboard"))
        assertEquals(ProjectType.DESKTOP_APP, ProjectCategoryClassifier.infer("Tauri desktop app for notes"))
        assertEquals(ProjectType.AI_AGENT, ProjectCategoryClassifier.infer("Multi-agent autonomous AI agent workflow"))
        assertEquals(ProjectType.AI_APP, ProjectCategoryClassifier.infer("RAG LLM chatbot assistant app"))
        assertEquals(ProjectType.BACKEND_SYSTEM, ProjectCategoryClassifier.infer("Distributed backend microservice with Postgres"))
        assertEquals(ProjectType.API_SERVICE, ProjectCategoryClassifier.infer("FastAPI REST endpoint with OpenAPI schema"))
    }

    @Test
    fun blueprintParser_sanitizesTraversalPathsAndCapsFiles() {
        val raw = """
            ```json
            {
              "projectName": "Derby 3D",
              "category": "GAME_3D",
              "technologyStack": "Three.js + TypeScript + Cannon-es",
              "summary": "Realistic 3D horse racing simulation with jockey IK.",
              "architectureSummary": "Scene -> Physics -> JockeyRig -> TrackRenderer",
              "roadmap": ["Set up track scene", "Implement horse gait & jockey rig", "Add race loop"],
              "folders": ["src", "../outside", "src/entities"],
              "files": [
                {"path": "../evil.js", "purpose": "Should be stripped", "agentId": "game_developer"},
                {"path": "src/main.ts", "purpose": "Game loop entry point", "agentId": "game_developer"},
                {"path": "src/jockey.ts", "purpose": "Human jockey IK controller", "agentId": "game_developer"}
              ],
              "dependencyFilePath": "package.json",
              "dependencies": ["three", "cannon-es"],
              "assignedAgentIds": ["main_assistant", "game_developer", "testing_agent"]
            }
            ```
        """.trimIndent()

        val bp = UniversalBlueprintParser.parse(raw, "3D horse racing game", ProjectType.GAME_3D).getOrThrow()
        assertEquals(ProjectType.GAME_3D, bp.category)
        assertEquals(listOf("src", "src/entities"), bp.folders)
        assertEquals(listOf("src/main.ts", "src/jockey.ts"), bp.files.map { it.path })
        assertTrue(bp.files.none { it.path.contains("..") })
    }

    @Test
    fun fullBuild_verifiesAll14StagesAndWritesRealFilesAndManifest() = runBlocking {
        val fs = WorkspaceFilesystem(tempFolder.newFolder("ws_full"))
        val gateway = FakeBuilderGateway(fs)
        val builder = UniversalProjectBuilder(gateway)
        val snapshots = mutableListOf<UniversalBuilderState>()

        val result = builder.build(
            userPrompt = "Create a realistic 3D horse racing game with a human jockey riding the horse.",
            onStateChanged = { snapshots.add(it) }
        )

        assertEquals(UniversalBuildStatus.COMPLETED_VERIFIED, result.buildStatus)
        assertEquals(ProjectType.GAME_3D, result.projectCategory)
        assertEquals(14, BuilderStage.entries.size)
        assertTrue(result.exportManifestReady)
        assertEquals(0, result.staticErrorCount)
        assertTrue(result.verifiedFileCount >= 4)
        assertTrue(fs.fileExists("proj-1", "src/main.ts"))
        assertTrue(fs.fileExists("proj-1", "src/jockey.ts"))
        assertTrue(fs.fileExists("proj-1", "package.json"))
        assertTrue(fs.fileExists("proj-1", "README.md"))
        assertTrue(fs.fileExists("proj-1", "DEVMIND_PROJECT.json"))
        BuilderStage.entries.forEach { stage ->
            assertEquals("Stage ${stage.name} should be DONE", StepExecutionState.DONE, result.stageStates[stage])
        }
        assertTrue(snapshots.any { it.currentStage == BuilderStage.PREPARE_EXPORT })
    }

    @Test
    fun buildWithRemainingErrors_neverClaimsCompletedVerified() = runBlocking {
        val fs = WorkspaceFilesystem(tempFolder.newFolder("ws_issues"))
        val gateway = FakeBuilderGateway(fs, persistentErrorPaths = listOf("src/main.ts"))
        val builder = UniversalProjectBuilder(gateway)

        val result = builder.build("Build a 3D horse racing game", onStateChanged = {})

        assertEquals(UniversalBuildStatus.COMPLETED_WITH_ISSUES, result.buildStatus)
        assertEquals(1, result.staticErrorCount)
        assertEquals(1, result.fixedErrorCount)
    }

    @Test
    fun buildWithExistingFiles_waitsForConfirmationAndPreservesFileWhenDenied() = runBlocking {
        val fs = WorkspaceFilesystem(tempFolder.newFolder("ws_confirm"))
        val original = "// USER AUTHORED ORIGINAL\nexport const keep = true;"
        fs.writeFile("proj-1", "src/main.ts", original)

        val gateway = FakeBuilderGateway(fs, confirmAnswer = false)
        val builder = UniversalProjectBuilder(gateway)

        val result = builder.build("Build a 3D horse racing game", existingProjectId = "proj-1", onStateChanged = {})

        assertTrue(gateway.confirmationRequested)
        assertEquals(original, fs.readFile("proj-1", "src/main.ts"))
        assertEquals(UniversalBuildStatus.COMPLETED_VERIFIED, result.buildStatus)
    }

    @Test
    fun pauseController_pausesMidBuildAndResumesCleanly() = runBlocking {
        val fs = WorkspaceFilesystem(tempFolder.newFolder("ws_pause"))
        val pauseController = BuilderPauseController()
        pauseController.pause()

        val gateway = FakeBuilderGateway(fs)
        val builder = UniversalProjectBuilder(gateway, pauseController)
        var sawPaused = false

        val job = async {
            builder.build("Build a 3D horse racing game") { st ->
                if (st.buildStatus == UniversalBuildStatus.PAUSED) sawPaused = true
            }
        }

        withTimeout(2_000) {
            while (!sawPaused) delay(15)
        }
        assertFalse(job.isCompleted)

        pauseController.resume()
        val finalState = job.await()
        assertEquals(UniversalBuildStatus.COMPLETED_VERIFIED, finalState.buildStatus)
    }

    @Test(expected = CancellationException::class)
    fun cancellation_propagatesAndMarksCancelledState(): Unit = runBlocking {
        val fs = WorkspaceFilesystem(tempFolder.newFolder("ws_cancel"))
        val pauseController = BuilderPauseController()
        pauseController.pause()

        val gateway = FakeBuilderGateway(fs)
        val builder = UniversalProjectBuilder(gateway, pauseController)
        var lastStatus = UniversalBuildStatus.IDLE

        val job = async {
            builder.build("Build a 3D horse racing game") { st ->
                lastStatus = st.buildStatus
            }
        }
        withTimeout(2_000) {
            while (lastStatus != UniversalBuildStatus.PAUSED) delay(15)
        }
        job.cancel()
        try {
            job.await()
        } finally {
            assertEquals(UniversalBuildStatus.CANCELLED, lastStatus)
        }
    }

    private class FakeBuilderGateway(
        private val fs: WorkspaceFilesystem,
        private val confirmAnswer: Boolean = true,
        private val persistentErrorPaths: List<String> = emptyList()
    ) : UniversalBuilderGateway {
        var confirmationRequested = false
        private var llmCount = 0

        override suspend fun ensureProject(
            existingProjectId: String?,
            name: String,
            description: String,
            category: ProjectType,
            stack: String
        ): String = existingProjectId ?: "proj-1"

        override suspend fun updateProjectArchitecture(projectId: String, summary: String) = Unit

        override suspend fun resolveSkills(projectId: String, category: ProjectType, stack: String, prompt: String): List<String> =
            listOf("3D Game Development", "UI/UX Design", "Security Auditing")

        override suspend fun executeAgentLlm(
            agent: SpecialistAgent,
            projectId: String,
            prompt: String
        ): Pair<String, String> {
            llmCount++
            return when {
                llmCount == 1 -> "Core loop: horse physics, jockey IK animation, stadium lighting." to "FakeGemini"
                prompt.contains("Universal Project Blueprint JSON") -> """
                    {
                      "projectName": "Derby 3D",
                      "category": "GAME_3D",
                      "technologyStack": "Three.js + TypeScript",
                      "summary": "Realistic 3D horse racing game with human jockey.",
                      "architectureSummary": "Scene, physics, jockey rig, and race loop.",
                      "roadmap": ["Track setup", "Horse & jockey rig", "Race HUD"],
                      "folders": ["src", "docs"],
                      "files": [
                        {"path": "src/main.ts", "purpose": "Main game loop", "agentId": "game_developer"},
                        {"path": "src/jockey.ts", "purpose": "Jockey rig", "agentId": "game_developer"}
                      ],
                      "dependencyFilePath": "package.json",
                      "dependencies": ["three"],
                      "assignedAgentIds": ["main_assistant", "game_developer", "testing_agent"]
                    }
                """.trimIndent() to "FakeGemini"
                else -> "```ts\nexport const ok = true;\n```" to "FakeGemini"
            }
        }

        override suspend fun createFolder(projectId: String, path: String): Boolean =
            runCatching { fs.createFolder(projectId, path) }.getOrDefault(false)

        override suspend fun fileExists(projectId: String, path: String): Boolean =
            fs.fileExists(projectId, path)

        override suspend fun readFile(projectId: String, path: String): String? =
            fs.readFile(projectId, path)

        override suspend fun writeFile(projectId: String, path: String, content: String, source: String): Boolean =
            runCatching { fs.writeFile(projectId, path, content); true }.getOrDefault(false)

        override suspend fun runStaticScan(projectId: String): Pair<Int, List<Pair<String, String>>> =
            if (persistentErrorPaths.isEmpty()) 0 to emptyList()
            else persistentErrorPaths.size to persistentErrorPaths.map { it to "Synthetic syntax error" }

        override suspend fun generateTestFiles(projectId: String): List<String> = emptyList()

        override suspend fun createVersionSnapshot(projectId: String, summary: String, source: String) = Unit

        override suspend fun recordAgentTask(projectId: String, agent: SpecialistAgent, title: String, status: String, detail: String) = Unit

        override suspend fun logEvent(projectId: String, level: String, source: String, message: String) = Unit

        override suspend fun requestConfirmation(request: BuilderConfirmationRequest): Boolean {
            confirmationRequested = true
            return confirmAnswer
        }
    }
}
