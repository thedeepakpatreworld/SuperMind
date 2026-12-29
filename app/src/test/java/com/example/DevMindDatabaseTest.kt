package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.validation.DevMindInputValidator
import com.example.data.cloud.SyncEntityType
import com.example.data.local.AgentTaskEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DevMindDatabase
import com.example.data.local.ModelConfigEntity
import com.example.data.local.PendingSyncEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.SkillEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevMindDatabaseTest {

    private lateinit var context: Context
    private lateinit var db: DevMindDatabase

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
    fun `firebase config resources define named database and oauth client`() {
        val dbId = context.getString(R.string.firestore_database_id)
        val clientId = context.getString(R.string.default_web_client_id)
        assertTrue("Expected named firestore_database_id", dbId.isNotBlank() && dbId != "(default)")
        assertTrue("Expected default_web_client_id", clientId.isNotBlank())
    }

    @Test
    fun `projects files messages agent_tasks and project_versions persist offline and cascade delete`() = runTest {
        val project = ProjectEntity(
            id = "proj_offline_1",
            name = "Offline Studio",
            description = "Cached workspace",
            type = "ANDROID_APP",
            stack = "Kotlin + Compose"
        )
        db.projectDao().upsert(project)
        db.fileDao().upsert(
            ProjectFileEntity(
                projectId = project.id,
                path = "src/Main.kt",
                language = "kotlin",
                content = "fun main() = println(\"offline\")"
            )
        )
        db.chatDao().insert(
            ChatMessageEntity(
                id = "msg_1",
                projectId = project.id,
                role = "user",
                agentRole = "ARCHITECT",
                providerUsed = "User",
                content = "Outline the offline cache."
            )
        )
        db.agentTaskDao().upsert(
            AgentTaskEntity(
                id = "task_1",
                projectId = project.id,
                agentRole = "CODER",
                title = "Scaffold Room schema",
                status = "DONE",
                detail = "10 tables created"
            )
        )
        db.projectVersionDao().insert(
            ProjectVersionEntity(
                id = "ver_1",
                projectId = project.id,
                versionNumber = 1,
                summary = "Initial commit",
                fileCount = 1,
                changeSource = "User"
            )
        )

        assertNotNull(db.projectDao().getById(project.id))
        assertEquals(1, db.fileDao().getFileCount(project.id))
        assertEquals(1, db.chatDao().getByProject(project.id).size)
        assertEquals(1, db.agentTaskDao().getAll().size)
        assertEquals(1, db.projectVersionDao().getMaxVersionNumber(project.id))

        // Deleting parent project cascades cleanly to child offline caches
        db.projectDao().deleteById(project.id)
        assertNull(db.projectDao().getById(project.id))
        assertEquals(0, db.fileDao().getFileCount(project.id))
        assertEquals(0, db.chatDao().getByProject(project.id).size)
        assertEquals(0, db.agentTaskDao().getAll().size)
        assertEquals(0, db.projectVersionDao().getAll().size)
    }

    @Test
    fun `skills and model_configs support local updates and active switching`() = runTest {
        db.skillDao().upsert(
            SkillEntity(
                id = "skill_1",
                name = "Security Audit",
                category = "Security",
                description = "Check secret hygiene",
                instructions = "Never hardcode API keys.",
                isEnabled = false,
                isBuiltIn = false
            )
        )
        db.skillDao().setEnabled("skill_1", true)
        assertEquals(1, db.skillDao().getEnabled().size)

        db.modelConfigDao().insertAll(
            listOf(
                ModelConfigEntity("m1", "FIREBASE_GEMINI", "Gemini", "", "gemini-4-hydrogen", isActive = true),
                ModelConfigEntity("m2", "OLLAMA_LOCAL", "Ollama", "http://10.0.2.2:11434", "qwen2.5-coder:7b", isActive = false)
            )
        )
        db.modelConfigDao().setActive("m2")
        assertEquals("m2", db.modelConfigDao().getActive()?.id)
    }

    @Test
    fun `pending_sync_ops deduplicates by entity and tracks retry failures`() = runTest {
        db.pendingSyncDao().enqueue(PendingSyncEntity(id = "op1", entityType = SyncEntityType.PROJECT, entityId = "p1", operation = "UPSERT"))
        db.pendingSyncDao().enqueue(PendingSyncEntity(id = "op2", entityType = SyncEntityType.PROJECT, entityId = "p1", operation = "UPDATE"))
        val pending = db.pendingSyncDao().getAllPending()
        assertEquals(1, pending.size)
        assertEquals("UPDATE", pending.first().operation)

        db.pendingSyncDao().recordFailure(pending.first().id, "Offline timeout")
        assertEquals(1, db.pendingSyncDao().getAllPending().first().attempts)
        assertEquals("Offline timeout", db.pendingSyncDao().getAllPending().first().lastError)

        db.pendingSyncDao().deleteById(pending.first().id)
        assertTrue(db.pendingSyncDao().getAllPending().isEmpty())
    }

    @Test
    fun `input validator enforces firestore rules bounds and blocks leaked secrets`() {
        assertTrue(DevMindInputValidator.validateDisplayName("  ").isFailure)
        assertTrue(DevMindInputValidator.validateDisplayName("A".repeat(81)).isFailure)
        assertTrue(DevMindInputValidator.validateDisplayName("Alice Dev").isSuccess)

        assertTrue(DevMindInputValidator.validateEndpointUrl("https://api.example.com/v1", allowLoopbackHttp = false).isSuccess)
        assertTrue(DevMindInputValidator.validateEndpointUrl("http://api.example.com/v1", allowLoopbackHttp = false).isFailure)
        assertTrue(DevMindInputValidator.validateEndpointUrl("http://10.0.2.2:11434", allowLoopbackHttp = true).isSuccess)
        assertTrue(DevMindInputValidator.validateEndpointUrl("https://api.example.com?api_key=LEAK", allowLoopbackHttp = false).isFailure)
        assertTrue(DevMindInputValidator.validateEndpointUrl("https://api.example.com?token=SECRET", allowLoopbackHttp = true).isFailure)

        assertEquals(10, DevMindInputValidator.validateFontSize(4))
        assertEquals(20, DevMindInputValidator.validateFontSize(32))
        assertEquals("PENDING", DevMindInputValidator.validateTaskStatus("INVALID"))
        assertEquals("DONE", DevMindInputValidator.validateTaskStatus("DONE"))
    }
}
