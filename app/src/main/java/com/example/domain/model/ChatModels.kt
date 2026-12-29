package com.example.domain.model

import com.example.data.local.ChatMessageEntity

enum class ChatMode(
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val systemDirective: String,
    val starterPrompts: List<String>
) {
    GENERAL_ASSISTANT(
        displayName = "General Assistant",
        shortLabel = "General",
        description = "Versatile technical & product guidance across any domain.",
        systemDirective = "You are DevMind AI General Assistant. Give clear, concise, accurate engineering and product answers. Use structured Markdown with headings, bullet points, and fenced code blocks when helpful.",
        starterPrompts = listOf(
            "Summarize this project and suggest next milestones",
            "Draft a clean README for my workspace"
        )
    ),
    CODING_ASSISTANT(
        displayName = "Coding Assistant",
        shortLabel = "Coding",
        description = "Production-ready implementations, refactors, and bug fixes.",
        systemDirective = "You are DevMind AI Coding Assistant. Provide complete, idiomatic, compile-ready code with zero placeholder TODO stubs. Always wrap code in fenced code blocks with language tags and optional file path comment on line 1 (e.g. // path: src/App.kt).",
        starterPrompts = listOf(
            "Write a clean repository helper with error handling",
            "Refactor the current code for clarity and null safety"
        )
    ),
    ANDROID_DEVELOPER(
        displayName = "Android Developer",
        shortLabel = "Android",
        description = "Kotlin, Jetpack Compose, Material 3, MVVM, Coroutines & Room.",
        systemDirective = "You are a Staff Android Engineer inside DevMind AI. Specialize in modern Kotlin, Jetpack Compose, Material 3, StateFlow, MVVM/Clean Architecture, Room, Navigation Compose, Coroutines, accessibility (48dp touch targets, content descriptions), and Google Play policy compliance.",
        starterPrompts = listOf(
            "Build a responsive Material 3 Compose screen with StateFlow",
            "Review my ViewModel for lifecycle and coroutine safety"
        )
    ),
    GAME_DEVELOPER(
        displayName = "Game Developer",
        shortLabel = "Games",
        description = "2D/3D engines, Unity C#, Unreal C++, shaders, physics & loops.",
        systemDirective = "You are a Principal Game Engineer inside DevMind AI. Specialize in 2D/3D game loops, fixed-timestep physics, input handling, Unity C#/URP, Unreal C++, Three.js/WebGL, Canvas 2D, and GLSL shaders. Optimize for smooth frame pacing and zero GC spikes in hot loops.",
        starterPrompts = listOf(
            "Design a fixed-timestep game loop with collision handling",
            "Write a player controller with smooth acceleration and coyote time"
        )
    ),
    AI_ENGINEER(
        displayName = "AI Engineer",
        shortLabel = "AI Eng",
        description = "LLMs, RAG pipelines, agents, evals, tool calling & prompts.",
        systemDirective = "You are a Senior AI/ML Engineer inside DevMind AI. Specialize in LLM orchestration, RAG retrieval pipelines, structured outputs, multi-agent tool calling, evaluation harnesses, latency/token budgeting, and safe prompt engineering.",
        starterPrompts = listOf(
            "Design a token-budgeted RAG context pipeline",
            "Define JSON tool schemas for an autonomous coding agent"
        )
    ),
    SOFTWARE_ARCHITECT(
        displayName = "Software Architect",
        shortLabel = "Architect",
        description = "System design, modular boundaries, API contracts & scaling.",
        systemDirective = "You are a Principal Software Architect inside DevMind AI. Produce crisp, scalable system architectures, clean module boundaries, offline-first data flows, API contracts, security threat notes, and explicit trade-off tables.",
        starterPrompts = listOf(
            "Design the clean module structure and data flow",
            "Evaluate trade-offs between local cache and cloud sync"
        )
    );

    companion object {
        fun fromName(raw: String): ChatMode =
            entries.firstOrNull { it.name == raw } ?: CODING_ASSISTANT
    }
}

data class ChatAttachment(
    val id: String,
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isImage: Boolean,
    val isPdf: Boolean = false,
    val textContent: String? = null
)

fun formatAttachmentSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${"%.0f".format(kb)} KB"
    return "${"%.1f".format(kb / 1024.0)} MB"
}

fun buildAttachmentSummary(attachments: List<ChatAttachment>): String {
    if (attachments.isEmpty()) return ""
    return attachments.joinToString(" · ") { it.displayName }
}

data class TrimmedContextWindow(
    val history: List<ChatMessageEntity>,
    val omittedCount: Int,
    val usedChars: Int
)

/**
 * Maintains smart conversation context by capping total character budget and message count
 * while guaranteeing strict alternating user/model turns starting with "user" for Gemini startChat.
 */
object SmartContextBuilder {
    const val DEFAULT_MAX_MESSAGES = 12
    const val DEFAULT_MAX_CHARS = 12_000

    fun trimHistory(
        messages: List<ChatMessageEntity>,
        maxMessages: Int = DEFAULT_MAX_MESSAGES,
        maxChars: Int = DEFAULT_MAX_CHARS
    ): TrimmedContextWindow {
        val eligible = messages.filter { (it.role == "user" || it.role == "model") && it.content.isNotBlank() }
        if (eligible.isEmpty()) {
            return TrimmedContextWindow(emptyList(), omittedCount = 0, usedChars = 0)
        }

        // Select most recent messages within both message count and char budget
        val selectedReversed = mutableListOf<ChatMessageEntity>()
        var charTotal = 0
        for (i in eligible.indices.reversed()) {
            if (selectedReversed.size >= maxMessages) break
            val msg = eligible[i]
            val msgLen = msg.content.length
            if (selectedReversed.isNotEmpty() && charTotal + msgLen > maxChars) break
            val cappedMsg = if (msgLen > maxChars) {
                msg.copy(content = msg.content.takeLast(maxChars))
            } else {
                msg
            }
            selectedReversed.add(cappedMsg)
            charTotal += cappedMsg.content.length
        }

        val chronological = selectedReversed.asReversed().toMutableList()

        // Drop leading model turns so history always starts with "user"
        while (chronological.isNotEmpty() && chronological.first().role != "user") {
            chronological.removeAt(0)
        }

        // Collapse consecutive same-role messages to guarantee strict alternation
        val alternating = mutableListOf<ChatMessageEntity>()
        for (msg in chronological) {
            val prev = alternating.lastOrNull()
            if (prev != null && prev.role == msg.role) {
                alternating[alternating.lastIndex] = prev.copy(
                    content = "${prev.content}\n\n${msg.content}"
                )
            } else {
                alternating.add(msg)
            }
        }

        // Avoid ending history with an unanswered "user" message right before a new user prompt
        if (alternating.isNotEmpty() && alternating.last().role == "user") {
            alternating.removeAt(alternating.lastIndex)
        }

        val finalChars = alternating.sumOf { it.content.length }
        val omitted = (eligible.size - alternating.size).coerceAtLeast(0)
        return TrimmedContextWindow(
            history = alternating,
            omittedCount = omitted,
            usedChars = finalChars
        )
    }
}

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class BulletItem(val text: String) : MarkdownBlock
    data class NumberedItem(val number: String, val text: String) : MarkdownBlock
    data class BlockQuote(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class CodeBlock(
        val language: String,
        val code: String,
        val suggestedPath: String,
        val isComplete: Boolean
    ) : MarkdownBlock
}

object MarkdownParser {
    private val headingRegex = Regex("^(#{1,4})\\s+(.+)$")
    private val bulletRegex = Regex("^\\s*[-*•]\\s+(.+)$")
    private val numberedRegex = Regex("^\\s*(\\d+)[.)]\\s+(.+)$")
    private val fenceOpenRegex = Regex("^\\s*```([a-zA-Z0-9_+#.-]*)\\s*$")
    private val fenceCloseRegex = Regex("^\\s*```\\s*$")
    private val dividerRegex = Regex("^\\s*(?:---|\\*\\*\\*|___)\\s*$")

    fun parse(markdown: String): List<MarkdownBlock> {
        if (markdown.isEmpty()) return emptyList()
        val lines = markdown.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraphLines = mutableListOf<String>()
        var inCode = false
        var codeLang = "txt"
        var codeLines = mutableListOf<String>()
        var codeIndex = 0

        fun flushParagraph() {
            if (paragraphLines.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(paragraphLines.joinToString("\n").trim()))
                paragraphLines.clear()
            }
        }

        fun emitCodeBlock(isComplete: Boolean) {
            val code = codeLines.joinToString("\n").trimEnd()
            val firstLine = codeLines.firstOrNull().orEmpty().trim()
            val pathHint = Regex("(?:file|path):\\s*([\\w./-]+)", RegexOption.IGNORE_CASE)
                .find(firstLine)?.groupValues?.get(1)
            val ext = languageToExtension(codeLang)
            codeIndex++
            blocks.add(
                MarkdownBlock.CodeBlock(
                    language = codeLang.ifBlank { "txt" },
                    code = code,
                    suggestedPath = pathHint ?: "generated/snippet_$codeIndex.$ext",
                    isComplete = isComplete
                )
            )
            codeLines = mutableListOf()
            codeLang = "txt"
        }

        for (line in lines) {
            if (inCode) {
                if (fenceCloseRegex.matches(line)) {
                    emitCodeBlock(isComplete = true)
                    inCode = false
                } else {
                    codeLines.add(line)
                }
                continue
            }

            val fenceMatch = fenceOpenRegex.matchEntire(line)
            if (fenceMatch != null) {
                flushParagraph()
                inCode = true
                codeLang = fenceMatch.groupValues[1].trim().ifEmpty { "txt" }
                continue
            }

            if (line.isBlank()) {
                flushParagraph()
                continue
            }

            if (dividerRegex.matches(line)) {
                flushParagraph()
                blocks.add(MarkdownBlock.Divider)
                continue
            }

            val headingMatch = headingRegex.matchEntire(line.trim())
            if (headingMatch != null) {
                flushParagraph()
                blocks.add(MarkdownBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2].trim()))
                continue
            }

            if (line.trimStart().startsWith("> ")) {
                flushParagraph()
                blocks.add(MarkdownBlock.BlockQuote(line.trimStart().removePrefix("> ").trim()))
                continue
            }

            val numberedMatch = numberedRegex.matchEntire(line)
            if (numberedMatch != null) {
                flushParagraph()
                blocks.add(MarkdownBlock.NumberedItem(numberedMatch.groupValues[1], numberedMatch.groupValues[2].trim()))
                continue
            }

            val bulletMatch = bulletRegex.matchEntire(line)
            if (bulletMatch != null) {
                flushParagraph()
                blocks.add(MarkdownBlock.BulletItem(bulletMatch.groupValues[1].trim()))
                continue
            }

            paragraphLines.add(line)
        }

        flushParagraph()
        if (inCode) {
            // Gracefully render live streaming unclosed code fences
            emitCodeBlock(isComplete = false)
        }
        return blocks
    }
}
