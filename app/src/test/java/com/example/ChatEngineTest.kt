package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.DevMindDatabase
import com.example.data.local.ProjectEntity
import com.example.domain.model.ChatAttachment
import com.example.domain.model.ChatMode
import com.example.domain.model.MarkdownBlock
import com.example.domain.model.MarkdownParser
import com.example.domain.model.SmartContextBuilder
import com.example.domain.model.buildAttachmentSummary
import com.example.domain.model.formatAttachmentSize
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatEngineTest {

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
    fun `smart context builder trims old turns enforces alternation and starts with user`() {
        val rawMessages = listOf(
            ChatMessageEntity(id = "m0", projectId = "p1", sessionId = "s1", role = "model", agentRole = "CODER", providerUsed = "AI", content = "Orphan leading model reply"),
            ChatMessageEntity(id = "m1", projectId = "p1", sessionId = "s1", role = "user", agentRole = "CODER", providerUsed = "User", content = "Q1 ".repeat(1500)),
            ChatMessageEntity(id = "m2", projectId = "p1", sessionId = "s1", role = "model", agentRole = "CODER", providerUsed = "AI", content = "A1 ".repeat(1500)),
            ChatMessageEntity(id = "m3", projectId = "p1", sessionId = "s1", role = "user", agentRole = "CODER", providerUsed = "User", content = "Second question"),
            ChatMessageEntity(id = "m4", projectId = "p1", sessionId = "s1", role = "user", agentRole = "CODER", providerUsed = "User", content = "Follow-up right after"),
            ChatMessageEntity(id = "m5", projectId = "p1", sessionId = "s1", role = "model", agentRole = "CODER", providerUsed = "AI", content = "Second answer"),
            ChatMessageEntity(id = "m6", projectId = "p1", sessionId = "s1", role = "user", agentRole = "CODER", providerUsed = "User", content = "Unanswered trailing user")
        )

        val trimmed = SmartContextBuilder.trimHistory(rawMessages, maxMessages = 6, maxChars = 2000)

        assertTrue("Expected non-empty trimmed history", trimmed.history.isNotEmpty())
        assertEquals("user", trimmed.history.first().role)
        assertEquals("model", trimmed.history.last().role)
        assertTrue("Expected old turns to be counted as omitted", trimmed.omittedCount > 0)
        assertTrue("Expected strict alternation", trimmed.history.zipWithNext().all { (a, b) -> a.role != b.role })
        assertTrue("Expected consecutive user messages merged", trimmed.history.first().content.contains("Follow-up right after"))
    }

    @Test
    fun `markdown parser handles headings lists quotes complete and streaming code blocks`() {
        val sample = """
            # Architecture Overview
            Here is **bold** and `inline()` text.
            - First point
            1. Step one
            > Important constraint
            ---
            ```kotlin
            // path: src/App.kt
            fun greet() = "Hello"
            ```
            ```python
            def streaming_fn():
        """.trimIndent()

        val blocks = MarkdownParser.parse(sample)
        assertTrue(blocks.any { it is MarkdownBlock.Heading && it.level == 1 && it.text == "Architecture Overview" })
        assertTrue(blocks.any { it is MarkdownBlock.Paragraph })
        assertTrue(blocks.any { it is MarkdownBlock.BulletItem && it.text == "First point" })
        assertTrue(blocks.any { it is MarkdownBlock.NumberedItem && it.number == "1" })
        assertTrue(blocks.any { it is MarkdownBlock.BlockQuote && it.text == "Important constraint" })
        assertTrue(blocks.any { it is MarkdownBlock.Divider })

        val codeBlocks = blocks.filterIsInstance<MarkdownBlock.CodeBlock>()
        assertEquals(2, codeBlocks.size)
        assertEquals("kotlin", codeBlocks[0].language)
        assertEquals("src/App.kt", codeBlocks[0].suggestedPath)
        assertTrue(codeBlocks[0].isComplete)

        assertEquals("python", codeBlocks[1].language)
        assertFalse("Unclosed fence must be marked streaming/incomplete", codeBlocks[1].isComplete)
    }

    @Test
    fun `all six chat modes provide unique names and system directives`() {
        assertEquals(6, ChatMode.entries.size)
        assertEquals(6, ChatMode.entries.map { it.displayName }.toSet().size)
        assertTrue(ChatMode.entries.all { it.systemDirective.isNotBlank() && it.starterPrompts.isNotEmpty() })
        assertEquals(ChatMode.ANDROID_DEVELOPER, ChatMode.fromName("ANDROID_DEVELOPER"))
        assertEquals(ChatMode.CODING_ASSISTANT, ChatMode.fromName("UNKNOWN_MODE"))
    }

    @Test
    fun `multi-session chat persists per session renames clears and cascades on project delete`() = runTest {
        val project = ProjectEntity(
            id = "proj_chat_1",
            name = "Chat Studio",
            description = "Multi-session test",
            type = "ANDROID_APP",
            stack = "Kotlin"
        )
        db.projectDao().upsert(project)

        val s1 = ChatSessionEntity(id = "sess_1", projectId = project.id, title = "Architecture", chatMode = ChatMode.SOFTWARE_ARCHITECT.name)
        val s2 = ChatSessionEntity(id = "sess_2", projectId = project.id, title = "Android UI", chatMode = ChatMode.ANDROID_DEVELOPER.name)
        db.chatSessionDao().upsert(s1)
        db.chatSessionDao().upsert(s2)

        db.chatDao().insert(ChatMessageEntity(id = "cm1", projectId = project.id, sessionId = s1.id, role = "user", agentRole = "ARCHITECT", providerUsed = "User", content = "Design layers"))
        db.chatDao().insert(ChatMessageEntity(id = "cm2", projectId = project.id, sessionId = s1.id, role = "model", agentRole = "ARCHITECT", providerUsed = "Gemini", content = "Use Clean Architecture"))
        db.chatDao().insert(ChatMessageEntity(id = "cm3", projectId = project.id, sessionId = s2.id, role = "user", agentRole = "CODER", providerUsed = "User", content = "Write Compose card"))

        assertEquals(2, db.chatSessionDao().getByProject(project.id).size)
        assertEquals(2, db.chatDao().getBySession(s1.id).size)
        assertEquals(1, db.chatDao().getBySession(s2.id).size)

        db.chatSessionDao().rename(s1.id, "Core Architecture")
        assertEquals("Core Architecture", db.chatSessionDao().getById(s1.id)?.title)

        // Clearing s1 leaves s2 untouched
        db.chatDao().clearSession(s1.id)
        assertEquals(0, db.chatDao().getBySession(s1.id).size)
        assertEquals(1, db.chatDao().getBySession(s2.id).size)

        // Deleting parent project cascades to sessions and messages
        db.projectDao().deleteById(project.id)
        assertNull(db.chatSessionDao().getById(s1.id))
        assertNull(db.chatSessionDao().getById(s2.id))
        assertEquals(0, db.chatDao().getByProject(project.id).size)
    }

    @Test
    fun `attachment summary and size formatting handle edge cases`() {
        val attachments = listOf(
            ChatAttachment("1", "content://1", "Main.kt", "text/plain", 1536, isImage = false, textContent = "fun main() {}"),
            ChatAttachment("2", "content://2", "wireframe.png", "image/png", 2L * 1024L * 1024L, isImage = true)
        )
        assertEquals("Main.kt · wireframe.png", buildAttachmentSummary(attachments))
        assertEquals("0 B", formatAttachmentSize(0))
        assertEquals("2 KB", formatAttachmentSize(2048))
        assertEquals("2.0 MB", formatAttachmentSize(2L * 1024L * 1024L))
    }
}
