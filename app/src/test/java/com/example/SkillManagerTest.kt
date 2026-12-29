package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DevMindDatabase
import com.example.data.local.ProjectEntity
import com.example.data.local.WorkspaceDefaults
import com.example.domain.model.AgentRole
import com.example.domain.model.ProjectType
import com.example.domain.model.SkillAutoRouter
import com.example.domain.model.SkillCodec
import com.example.domain.model.filledSectionCount
import com.example.domain.model.matchesSearchQuery
import com.example.domain.model.structuredSections
import com.example.domain.model.toCloudCompactInstructions
import com.example.domain.model.toExportMarkdown
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class SkillManagerTest {

    private lateinit var context: Context
    private lateinit var db: DevMindDatabase

    private val expectedSkillNames = listOf(
        "Android Development",
        "Web Development",
        "Backend Development",
        "Python Development",
        "Unity Game Development",
        "Unreal Engine Development",
        "2D Game Development",
        "3D Game Development",
        "AI Application Development",
        "AI Agent Development",
        "VR/AR Development",
        "UI/UX Design",
        "Database Engineering",
        "API Development",
        "Debugging",
        "Software Testing",
        "Security Auditing",
        "Performance Optimization"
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
    fun `all 18 required built-in skills exist with deep non-superficial 10 sections`() {
        val skills = WorkspaceDefaults.builtInSkills
        assertEquals(18, skills.size)
        val actualNames = skills.map { it.name }.toSet()
        expectedSkillNames.forEach { name ->
            assertTrue("Missing required skill: $name", name in actualNames)
        }
        skills.forEach { skill ->
            assertEquals("Skill ${skill.name} must have all 10 sections filled", 10, skill.filledSectionCount())
            skill.structuredSections().forEach { (sectionTitle, body) ->
                assertTrue(
                    "Skill '${skill.name}' section '$sectionTitle' is too short (${body.length} chars)",
                    body.trim().length >= 80
                )
            }
            assertTrue(
                "Cloud compact instructions for '${skill.name}' must fit Firestore 2000-char limit",
                skill.toCloudCompactInstructions().length in 1..2000
            )
        }
    }

    @Test
    fun `auto router matches domain skills for every project type`() {
        val skills = WorkspaceDefaults.builtInSkills

        val androidRes = SkillAutoRouter.resolve(skills, ProjectType.ANDROID_APP, "Kotlin Jetpack Compose", listOf("MainActivity.kt"))
        assertTrue("skill_android_dev" in androidRes.autoLoadedIds)
        assertTrue("skill_ui_ux_design" in androidRes.autoLoadedIds)

        val webRes = SkillAutoRouter.resolve(skills, ProjectType.WEB_APP, "React TypeScript Tailwind", listOf("src/App.tsx"))
        assertTrue("skill_web_dev" in webRes.autoLoadedIds)
        assertTrue("skill_api_dev" in webRes.autoLoadedIds)

        val unityRes = SkillAutoRouter.resolve(skills, ProjectType.UNITY, "Unity C# URP", listOf("Assets/Player.cs"))
        assertTrue("skill_unity_dev" in unityRes.autoLoadedIds)
        assertTrue("skill_3d_game_dev" in unityRes.autoLoadedIds)

        val unrealRes = SkillAutoRouter.resolve(skills, ProjectType.UNREAL, "UE5 C++", listOf("Source/Hero.cpp"))
        assertTrue("skill_unreal_dev" in unrealRes.autoLoadedIds)

        val game2dRes = SkillAutoRouter.resolve(skills, ProjectType.GAME_2D, "Canvas 2D", listOf("game.ts"))
        assertTrue("skill_2d_game_dev" in game2dRes.autoLoadedIds)

        val agentRes = SkillAutoRouter.resolve(skills, ProjectType.AI_AGENT, "Python tool calling", listOf("agent.py"))
        assertTrue("skill_ai_agent_dev" in agentRes.autoLoadedIds)
        assertTrue("skill_ai_app_dev" in agentRes.autoLoadedIds)
        assertTrue("skill_python_dev" in agentRes.autoLoadedIds)

        val xrRes = SkillAutoRouter.resolve(skills, ProjectType.VR_AR, "OpenXR", listOf("Rig.cs"))
        assertTrue("skill_vr_ar_dev" in xrRes.autoLoadedIds)

        val backendRes = SkillAutoRouter.resolve(skills, ProjectType.BACKEND_SYSTEM, "Ktor PostgreSQL", listOf("Server.kt"))
        assertTrue("skill_backend_dev" in backendRes.autoLoadedIds)
        assertTrue("skill_database_eng" in backendRes.autoLoadedIds)
        assertTrue("skill_api_dev" in backendRes.autoLoadedIds)
    }

    @Test
    fun `auto router loads cross-cutting skills from prompt intent and agent role`() {
        val skills = WorkspaceDefaults.builtInSkills
        val res = SkillAutoRouter.resolve(
            allSkills = skills,
            projectType = ProjectType.WEB_APP,
            agentRole = AgentRole.DEBUGGER,
            promptText = "Fix this slow memory leak crash and audit XSS security with unit tests"
        )
        assertTrue("skill_debugging" in res.autoLoadedIds)
        assertTrue("skill_software_testing" in res.autoLoadedIds)
        assertTrue("skill_security_auditing" in res.autoLoadedIds)
        assertTrue("skill_perf_optimization" in res.autoLoadedIds)
    }

    @Test
    fun `json and markdown export-import round trips preserve structured sections`() {
        val original = WorkspaceDefaults.builtInSkills.take(2)
        val jsonPayload = SkillCodec.exportToJson(original)
        val importedJson = SkillCodec.importFromText(jsonPayload)
        assertTrue(importedJson.isSuccess)
        val list = importedJson.getOrThrow()
        assertEquals(2, list.size)
        assertEquals(original[0].name, list[0].name)
        assertEquals(original[0].roleAndExpertise, list[0].roleAndExpertise)
        assertEquals(original[0].qualityChecklist, list[0].qualityChecklist)
        assertFalse(list[0].isBuiltIn)

        val mdPayload = original[0].toExportMarkdown()
        val importedMd = SkillCodec.importFromText(mdPayload)
        assertTrue(importedMd.isSuccess)
        val mdSkill = importedMd.getOrThrow().single()
        assertEquals(original[0].name, mdSkill.name)
        assertEquals(10, mdSkill.filledSectionCount())
        assertEquals(original[0].category, mdSkill.category)
    }

    @Test
    fun `import rejects oversized or malformed skill files safely`() {
        val oversized = "A".repeat(SkillCodec.MAX_IMPORT_BYTES + 100)
        assertTrue(SkillCodec.importFromText(oversized).isFailure)
        assertTrue(SkillCodec.importFromText("").isFailure)
        assertTrue(SkillCodec.importFromText("{\"skills\":[]}").isFailure)
        assertTrue(SkillCodec.importFromText("{\"name\":\"\"}").isFailure)
    }

    @Test
    fun `search query matches name, category, keywords, and section bodies`() {
        val unitySkill = WorkspaceDefaults.builtInSkills.first { it.id == "skill_unity_dev" }
        assertTrue(unitySkill.matchesSearchQuery("scriptableobject"))
        assertTrue(unitySkill.matchesSearchQuery("fixedupdate"))
        assertTrue(unitySkill.matchesSearchQuery("games"))
        assertFalse(unitySkill.matchesSearchQuery("kubernetes_nonexistent"))
    }

    @Test
    fun `room v5 skill dao persists structured columns, edits, toggles, and deletes custom only`() = runTest {
        val dao = db.skillDao()
        dao.insertAll(WorkspaceDefaults.builtInSkills)
        assertEquals(18, dao.count())

        val android = dao.getById("skill_android_dev")
        assertNotNull(android)
        assertEquals(10, android!!.filledSectionCount())

        dao.setEnabled(android.id, false)
        assertFalse(dao.getById(android.id)!!.isEnabled)

        // Built-in skill cannot be deleted via deleteCustomById
        dao.deleteCustomById(android.id)
        assertNotNull(dao.getById(android.id))

        // Custom skill can be inserted, edited, and deleted
        val custom = android.copy(
            id = "custom_rust",
            name = "Rust Systems",
            isBuiltIn = false,
            roleAndExpertise = "Principal Rust Engineer focused on ownership, lifetimes, and async Tokio."
        )
        dao.upsert(custom)
        assertEquals("Rust Systems", dao.getById("custom_rust")?.name)

        dao.deleteCustomById("custom_rust")
        assertNull(dao.getById("custom_rust"))
    }
}
