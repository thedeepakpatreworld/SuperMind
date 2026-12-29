package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.ChatMessageEntity
import com.example.domain.model.AutonomousBuildPlan
import com.example.domain.model.DebugIssue
import com.example.domain.model.GeneratedFileSpec
import com.example.domain.model.IssueSeverity
import com.example.domain.model.SmartContextBuilder
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "FirebaseGeminiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class FirebaseGeminiService {

    private val buildPlanSchema = Schema.obj(
        properties = mapOf(
            "architectureSummary" to Schema.string(description = "Concise architecture overview"),
            "recommendedStack" to Schema.string(description = "Concrete tech stack summary"),
            "files" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "path" to Schema.string(description = "Relative file path e.g. src/main.kt"),
                        "language" to Schema.string(description = "Programming language identifier"),
                        "purpose" to Schema.string(description = "Single-sentence file responsibility")
                    )
                ),
                description = "Ordered list of 4 to 6 essential starter source files"
            ),
            "nextSteps" to Schema.array(
                items = Schema.string(),
                description = "Short engineering next steps"
            )
        )
    )

    private val debugAuditSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Brief engineering assessment"),
            "issues" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "severity" to Schema.enumeration(
                            values = listOf("ERROR", "WARNING", "INFO"),
                            description = "Severity level"
                        ),
                        "filePath" to Schema.string(description = "Target file path"),
                        "lineNumber" to Schema.integer(description = "Approximate line number (1-based)"),
                        "message" to Schema.string(description = "Concise issue description"),
                        "suggestion" to Schema.string(description = "Actionable fix recommendation")
                    )
                )
            )
        )
    )

    private val testSuiteSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Test strategy summary"),
            "testFiles" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "path" to Schema.string(description = "Test file path"),
                        "language" to Schema.string(description = "Programming language"),
                        "content" to Schema.string(description = "Complete runnable unit test source code")
                    )
                )
            )
        )
    )

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryPlanModel by lazy {
        createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, buildPlanSchema, 4096)
    }
    private val fallbackPlanModel by lazy {
        createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, buildPlanSchema, 4096)
    }

    private val primaryDebugModel by lazy {
        createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, debugAuditSchema, 4096)
    }
    private val fallbackDebugModel by lazy {
        createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, debugAuditSchema, 4096)
    }

    private val primaryTestModel by lazy {
        createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, testSuiteSchema, 8192)
    }
    private val fallbackTestModel by lazy {
        createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, testSuiteSchema, 8192)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        preferFastOnly: Boolean = false,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        if (preferFastOnly) {
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, "gemini-3.5-flash-lite") }
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, "gemini-4-hydrogen") }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, "gemini-3.5-flash-lite") }
    }

    suspend fun streamChat(
        preferredModel: String,
        systemInstruction: String,
        history: List<ChatMessageEntity>,
        prompt: String,
        attachmentBitmaps: List<Bitmap> = emptyList(),
        attachmentTexts: List<Pair<String, String>> = emptyList(),
        inlineBlobs: List<Pair<ByteArray, String>> = emptyList(),
        onToken: (accumulatedText: String, activeModelName: String) -> Unit
    ): Pair<String, String> {
        val totalInlineBytes = inlineBlobs.sumOf { it.first.size.toLong() }
        if (totalInlineBytes > 19L * 1024L * 1024L) {
            throw IllegalArgumentException("Combined inline attachments exceed the 19 MB limit.")
        }

        val preferFast = preferredModel.contains("flash-lite", ignoreCase = true)
        val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstruction)
        val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)

        val trimmed = SmartContextBuilder.trimHistory(history)
        val formattedHistory: List<Content> = trimmed.history.map { msg ->
            content(role = msg.role) { text(msg.content) }
        }

        val enrichedPrompt = buildString {
            if (attachmentTexts.isNotEmpty()) {
                appendLine("ATTACHED FILES:")
                attachmentTexts.forEach { (name, body) ->
                    appendLine("--- FILE: $name ---")
                    appendLine(body)
                    appendLine("--- END FILE ---")
                    appendLine()
                }
            }
            append(prompt)
        }

        val requestContent = content(role = "user") {
            attachmentBitmaps.forEach { bitmap ->
                image(bitmap)
            }
            inlineBlobs.forEach { (bytes, mimeType) ->
                inlineData(bytes, mimeType)
            }
            text(enrichedPrompt)
        }

        return runWithFallback(primary, fallback, preferFast) { model, usedName ->
            val chat = model.startChat(history = formattedHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onToken(buffer.toString(), usedName)
                }
            }
            val result = buffer.toString()
            if (result.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response.")
            }
            result to usedName
        }
    }

    suspend fun streamSingleGeneration(
        preferredModel: String,
        systemInstruction: String,
        prompt: String,
        onToken: (String) -> Unit = {}
    ): Pair<String, String> {
        val preferFast = preferredModel.contains("flash-lite", ignoreCase = true)
        val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstruction)
        val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)

        return runWithFallback(primary, fallback, preferFast) { model, usedName ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onToken(buffer.toString())
                }
            }
            val result = buffer.toString()
            if (result.isBlank()) {
                throw IllegalStateException("Model returned an empty output.")
            }
            result to usedName
        }
    }

    suspend fun generateProjectPlan(prompt: String, preferFast: Boolean = false): AutonomousBuildPlan {
        val jsonText = runWithFallback(primaryPlanModel, fallbackPlanModel, preferFast) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Architect agent returned empty JSON plan.")
        }
        val root = JSONObject(jsonText)
        val summary = root.optString("architectureSummary", "Modular project architecture")
        val stack = root.optString("recommendedStack", "")
        val filesJson = root.optJSONArray("files")
        val files = buildList {
            if (filesJson != null) {
                for (i in 0 until filesJson.length()) {
                    val obj = filesJson.getJSONObject(i)
                    val path = obj.optString("path").trim().trimStart('/')
                    if (path.isNotBlank()) {
                        add(
                            GeneratedFileSpec(
                                path = path,
                                language = obj.optString("language", "text"),
                                purpose = obj.optString("purpose", "Project source file")
                            )
                        )
                    }
                }
            }
        }
        val nextJson = root.optJSONArray("nextSteps")
        val nextSteps = buildList {
            if (nextJson != null) {
                for (i in 0 until nextJson.length()) {
                    add(nextJson.getString(i))
                }
            }
        }
        return AutonomousBuildPlan(
            architectureSummary = summary,
            recommendedStack = stack,
            files = files,
            nextSteps = nextSteps
        )
    }

    suspend fun runDeepDebugAudit(prompt: String, preferFast: Boolean = false): Pair<String, List<DebugIssue>> {
        val jsonText = runWithFallback(primaryDebugModel, fallbackDebugModel, preferFast) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Debugger agent returned empty audit JSON.")
        }
        val root = JSONObject(jsonText)
        val summary = root.optString("summary", "Audit completed.")
        val arr = root.optJSONArray("issues")
        val issues = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val sev = when (obj.optString("severity", "INFO").uppercase()) {
                        "ERROR" -> IssueSeverity.ERROR
                        "WARNING" -> IssueSeverity.WARNING
                        else -> IssueSeverity.INFO
                    }
                    add(
                        DebugIssue(
                            id = UUID.randomUUID().toString(),
                            severity = sev,
                            filePath = obj.optString("filePath", "project"),
                            lineNumber = obj.optInt("lineNumber", 1).coerceAtLeast(1),
                            message = obj.optString("message", "Potential issue detected"),
                            suggestion = obj.optString("suggestion", "Review implementation"),
                            source = "AI Debugger"
                        )
                    )
                }
            }
        }
        return summary to issues
    }

    suspend fun generateTestSuite(prompt: String, preferFast: Boolean = false): Pair<String, List<GeneratedFileSpec>> {
        val jsonText = runWithFallback(primaryTestModel, fallbackTestModel, preferFast) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Tester agent returned empty JSON.")
        }
        val root = JSONObject(jsonText)
        val summary = root.optString("summary", "Generated unit test suite.")
        val arr = root.optJSONArray("testFiles")
        val files = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val path = obj.optString("path").trim().trimStart('/')
                    if (path.isNotBlank()) {
                        add(
                            GeneratedFileSpec(
                                path = path,
                                language = obj.optString("language", "kotlin"),
                                purpose = "Automated test file",
                                content = obj.optString("content", "")
                            )
                        )
                    }
                }
            }
        }
        return summary to files
    }
}
