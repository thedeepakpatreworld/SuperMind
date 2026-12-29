package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DevMindDatabase
import com.example.data.local.FileVersionEntity
import com.example.data.local.PendingCodeChangeEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.WorkspaceFolderEntity
import com.example.data.workspace.WorkspaceFilesystem
import com.example.domain.coding.AutonomousCodingEngine
import com.example.domain.coding.CodingEngineGateway
import com.example.domain.coding.CodingTaskContext
import com.example.domain.model.ChangeOperation
import com.example.domain.model.ChangeStatus
import com.example.domain.model.CodingPlanParser
import com.example.domain.model.CodingWorkflowStage
import com.example.domain.model.DependencyInspector
import com.example.domain.model.FileChangeProposal
import com.example.domain.model.ProjectType
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.SpecialistAgentCatalog
import com.example.domain.model.StepExecutionState
import com.example.domain.model.UnifiedDiffGenerator
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CodingEngineTest {

    private lateinit var context: Context
    private lateinit var db: DevMindDatabase
    private lateinit var tempRoot: File
    private lateinit var fs: WorkspaceFilesystem

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, DevMindDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempRoot = Files.createTempDirectory("devmind_ws_test").toFile()
        fs = WorkspaceFilesystem(tempRoot)
    }

    @After
    fun tearDown() {
        db.close()
        tempRoot.deleteRecursively()
    }

    @Test
    fun filesystemSupportsRealCrudSearchAndBlocksTraversal() {
        val pid = "proj_real"
        assertTrue(fs.createFolder(pid, "src/auth"))
        assertTrue(fs.folderExists(pid, "src/auth"))

        val stat = fs.writeFile(pid, "src/auth/Login.kt", "class Login {\n    fun submit() = true\n}\n")
        assertTrue(stat.sizeBytes > 0)
        assertTrue(fs.fileExists(pid, "src/auth/Login.kt"))
        assertEquals("class Login {\n    fun submit() = true\n}\n", fs.readFile(pid, "src/auth/Login.kt"))

        // Code search finds exact line
        val hits = fs.searchCode(pid, "submit")
        assertEquals(1, hits.size)
        assertEquals("src/auth/Login.kt", hits.first().path)
        assertEquals(2, hits.first().lineNumber)

        // Rename works on real disk and refuses overwriting an existing file
        fs.writeFile(pid, "src/auth/Existing.kt", "class Existing")
        val overwriteFailed = runCatching { fs.renameFile(pid, "src/auth/Login.kt", "src/auth/Existing.kt") }.isFailure
        assertTrue(overwriteFailed)
        assertTrue(fs.renameFile(pid, "src/auth/Login.kt", "src/auth/AuthScreen.kt"))
        assertFalse(fs.fileExists(pid, "src/auth/Login.kt"))
        assertTrue(fs.fileExists(pid, "src/auth/AuthScreen.kt"))

        // Delete removes real file
        assertTrue(fs.deleteFile(pid, "src/auth/AuthScreen.kt"))
        assertNull(fs.readFile(pid, "src/auth/AuthScreen.kt"))

        // Traversal jail blocks escaping sandbox
        val escaped = runCatching { fs.writeFile(pid, "../../outside.txt", "nope") }.isFailure
        assertTrue(escaped)
        assertFalse(File(tempRoot.parentFile, "outside.txt").exists())
    }

    @Test
    fun diffGeneratorAndDependencyInspectorProduceAccurateResults() {
        val editDiff = UnifiedDiffGenerator.compute(
            path = "src/App.kt",
            oldContent = "line1\noldValue\nline3",
            newContent = "line1\nnewValue\nextraLine\nline3",
            operation = ChangeOperation.EDIT_FILE
        )
        val (added, removed) = UnifiedDiffGenerator.countStats(editDiff)
        assertEquals(2, added)
        assertEquals(1, removed)
        assertTrue(editDiff.contains("-oldValue"))
        assertTrue(editDiff.contains("+newValue"))

        val deleteDiff = UnifiedDiffGenerator.compute("tmp.txt", "hello\nworld", "", ChangeOperation.DELETE_FILE)
        assertTrue(deleteDiff.contains("+++ /dev/null"))
        assertEquals(0 to 2, UnifiedDiffGenerator.countStats(deleteDiff))

        val deps = DependencyInspector.detect(
            listOf(
                "package.json" to """{"dependencies":{"react":"^18.3.0"},"devDependencies":{"vitest":"^2.0.0"}}""",
                "requirements.txt" to "fastapi>=0.115.0\nuvicorn==0.30.0\n# comment",
                "app/build.gradle.kts" to """dependencies { implementation(libs.androidx.core.ktx) }""",
                "gradle/libs.versions.toml" to "[versions]\nkotlin = \"2.2.10\"\n"
            )
        )
        assertTrue(deps.any { it.name == "react" && it.ecosystem == "npm" })
        assertTrue(deps.any { it.name == "fastapi" && it.ecosystem == "pip" })
        assertTrue(deps.any { it.name == "libs.androidx.core.ktx" && it.ecosystem == "gradle" })
        assertTrue(deps.any { it.name == "kotlin" && it.version == "2.2.10" })
    }

    @Test
    fun codingPlanParserFiltersUnsafePathsAndParsesValidPlan() {
        val raw = """
            ```json
            {
              "summary": "Add validator",
              "selectedAgentId": "android_developer",
              "actions": [
                {"operation": "CREATE_FILE", "path": "src/Validator.kt", "rationale": "New helper", "instructions": "Validate email"},
                {"operation": "EDIT_FILE", "path": "../evil.kt", "rationale": "Bad path", "instructions": "Should be stripped"}
              ]
            }
            ```
        """.trimIndent()
        val plan = CodingPlanParser.parse(raw).getOrThrow()
        assertEquals(1, plan.actions.size)
        assertEquals("src/Validator.kt", plan.actions.first().path)
    }

    @Test
    fun codingEngineRunsTenStepsStagesDeletesAndVerifiesDisk() = runTest {
        val pid = "proj_engine"
        fs.writeFile(pid, "src/Old.kt", "class Old")
        fs.writeFile(pid, "src/Unrelated.kt", "class KeepMe")

        val staged = mutableListOf<FileChangeProposal>()
        var latestSteps = emptyList<com.example.domain.model.CodingStepProgress>()

        val planJson = """
            {
              "summary": "Create Validator and propose removing Old.kt",
              "selectedAgentId": "android_developer",
              "actions": [
                {"operation": "CREATE_FILE", "path": "src/Validator.kt", "rationale": "Add validator", "instructions": "Create Validator class"},
                {"operation": "DELETE_FILE", "path": "src/Old.kt", "rationale": "Obsolete", "instructions": "Remove old class"}
              ]
            }
        """.trimIndent()

        val gateway = object : CodingEngineGateway {
            override suspend fun readProjectTree(projectId: String) = fs.buildProjectTreeSummary(projectId)
            override suspend fun listProjectFiles(projectId: String) = fs.listFiles(projectId).map { it.path }
            override suspend fun readFile(projectId: String, path: String) = fs.readFile(projectId, path)
            override suspend fun fileExists(projectId: String, path: String) = fs.fileExists(projectId, path)
            override suspend fun searchCode(projectId: String, query: String) = fs.searchCode(projectId, query)
            override suspend fun detectDependencies(projectId: String) = emptyList<com.example.domain.model.DependencyItem>()
            override suspend fun resolveSkillsSummary(projectId: String, prompt: String) = listOf("Android Development")
            override suspend fun executeAgentLlm(agent: SpecialistAgent, projectId: String, prompt: String) = when (agent.id) {
                SpecialistAgentCatalog.PROJECT_PLANNER.id -> planJson to "TestLLM"
                SpecialistAgentCatalog.CODE_REVIEWER.id -> "- Looks clean, confirm deletion of Old.kt" to "TestLLM"
                else -> "```kotlin\nclass Validator { fun isValid(s: String) = s.isNotBlank() }\n```" to "TestLLM"
            }
            override suspend fun stageChangeProposal(proposal: FileChangeProposal) {
                staged.add(proposal)
            }
            override suspend fun applyChangeProposal(proposal: FileChangeProposal): FileChangeProposal {
                fs.writeFile(proposal.projectId, proposal.path, proposal.proposedContent)
                return proposal.copy(status = ChangeStatus.APPLIED, verifiedOnDisk = fs.fileExists(proposal.projectId, proposal.path))
            }
            override suspend fun runStaticChecks(projectId: String) = 0 to "Clean"
            override suspend fun logEvent(projectId: String, level: String, source: String, message: String) = Unit
        }

        val report = AutonomousCodingEngine(gateway).execute(
            context = CodingTaskContext(
                projectId = pid,
                projectName = "EngineDemo",
                projectType = ProjectType.ANDROID_APP,
                stack = "Kotlin",
                userTask = "Create Validator and remove Old.kt",
                requireReviewBeforeApply = false // Even with auto-review off, DELETE must stay PENDING_REVIEW!
            ),
            onStepsUpdated = { latestSteps = it }
        )

        assertEquals(CodingWorkflowStage.entries.size, latestSteps.size)
        assertTrue(latestSteps.all { it.state == StepExecutionState.DONE })
        assertEquals(listOf("src/Validator.kt"), report.appliedVerifiedPaths)
        assertEquals(1, report.pendingReviewCount)
        assertTrue(fs.fileExists(pid, "src/Validator.kt"))
        assertTrue(fs.fileExists(pid, "src/Old.kt")) // NOT deleted without explicit approval!
        assertTrue(fs.fileExists(pid, "src/Unrelated.kt")) // Unrelated file untouched!
    }

    @Test
    fun roomV7TablesPersistAndCascadeOnProjectDelete() = runTest {
        val proj = ProjectEntity(id = "p_v7", name = "V7", description = "d", type = "ANDROID_APP", stack = "Kotlin")
        db.projectDao().upsert(proj)
        db.codingEngineDao().insertFileVersion(
            FileVersionEntity(projectId = proj.id, path = "src/A.kt", versionNumber = 1, content = "v1", changeSource = "Editor", summary = "init")
        )
        db.codingEngineDao().upsertChange(
            PendingCodeChangeEntity(runId = "r1", projectId = proj.id, operation = "CREATE_FILE", path = "src/B.kt")
        )
        db.codingEngineDao().insertFolder(
            WorkspaceFolderEntity(projectId = proj.id, path = "src/models")
        )

        assertEquals(1, db.codingEngineDao().getVersionsForFile(proj.id, "src/A.kt").size)
        assertEquals(1, db.codingEngineDao().getFolders(proj.id).size)

        db.projectDao().deleteById(proj.id)
        assertEquals(0, db.codingEngineDao().getVersionsForFile(proj.id, "src/A.kt").size)
        assertEquals(0, db.codingEngineDao().getFolders(proj.id).size)
    }
}
