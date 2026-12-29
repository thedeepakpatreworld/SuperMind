package com.example.data.remote

import android.graphics.Bitmap
import com.example.core.security.SecureCredentialVault
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ModelConfigEntity
import com.example.domain.model.AutonomousBuildPlan
import com.example.domain.model.ConnectionHealth
import com.example.domain.model.DebugIssue
import com.example.domain.model.GeneratedFileSpec
import com.example.domain.model.ProviderAdapter
import com.example.domain.model.SmartContextBuilder

class HybridAiRouter(
    val firebaseGemini: FirebaseGeminiService,
    val ollamaApi: OllamaApiService,
    val customBackendApi: CustomBackendApiService,
    val openAiCompatibleApi: OpenAiCompatibleApiService,
    val credentialVault: SecureCredentialVault
) {
    private fun resolveAdapter(config: ModelConfigEntity): ProviderAdapter {
        val explicit = ProviderAdapter.entries.firstOrNull { it.name == config.adapter }
        if (explicit != null) return explicit
        return when (config.providerType) {
            "FIREBASE_GEMINI" -> ProviderAdapter.FIREBASE_GEMINI
            "OLLAMA_LOCAL" -> ProviderAdapter.OLLAMA_LOCAL
            else -> ProviderAdapter.CUSTOM_BACKEND
        }
    }

    suspend fun streamChat(
        config: ModelConfigEntity,
        systemInstruction: String,
        history: List<ChatMessageEntity>,
        prompt: String,
        attachmentBitmaps: List<Bitmap> = emptyList(),
        attachmentTexts: List<Pair<String, String>> = emptyList(),
        inlineBlobs: List<Pair<ByteArray, String>> = emptyList(),
        onToken: (accumulatedText: String, providerLabel: String) -> Unit
    ): Pair<String, String> {
        val adapter = resolveAdapter(config)
        val trimmedHistory = SmartContextBuilder.trimHistory(history).history
        val bearerToken = credentialVault.getCredential(config.id)

        if (adapter != ProviderAdapter.FIREBASE_GEMINI && (attachmentBitmaps.isNotEmpty() || inlineBlobs.isNotEmpty())) {
            throw IllegalArgumentException(
                "Image and PDF attachments require a vision-capable Gemini Cloud model. Switch to Gemini or remove binary attachments."
            )
        }

        val textEnrichedPrompt = if (attachmentTexts.isEmpty()) {
            prompt
        } else {
            buildString {
                appendLine("ATTACHED FILES:")
                attachmentTexts.forEach { (name, body) ->
                    appendLine("--- FILE: $name ---")
                    appendLine(body)
                    appendLine("--- END FILE ---")
                    appendLine()
                }
                append(prompt)
            }
        }

        return when (adapter) {
            ProviderAdapter.FIREBASE_GEMINI -> {
                val (reply, usedModel) = firebaseGemini.streamChat(
                    preferredModel = config.modelName,
                    systemInstruction = systemInstruction,
                    history = history,
                    prompt = prompt,
                    attachmentBitmaps = attachmentBitmaps,
                    attachmentTexts = attachmentTexts,
                    inlineBlobs = inlineBlobs,
                    onToken = { text, modelUsed ->
                        onToken(text, "Gemini Cloud ($modelUsed)")
                    }
                )
                reply to "Gemini Cloud ($usedModel)"
            }
            ProviderAdapter.OLLAMA_LOCAL -> {
                val messages = trimmedHistory.map { it.role to it.content } + ("user" to textEnrichedPrompt)
                val label = "Ollama (${config.modelName})"
                val reply = ollamaApi.chatStream(
                    baseUrl = config.endpointUrl,
                    modelName = config.modelName,
                    systemInstruction = systemInstruction,
                    messages = messages,
                    bearerToken = bearerToken,
                    onToken = { acc -> onToken(acc, label) }
                )
                reply to label
            }
            ProviderAdapter.OPENAI_COMPATIBLE -> {
                val messages = trimmedHistory.map { it.role to it.content } + ("user" to textEnrichedPrompt)
                val label = "${config.displayName.take(20)} (${config.modelName.substringAfterLast('/')})"
                val reply = openAiCompatibleApi.chatStream(
                    baseUrl = config.endpointUrl,
                    modelName = config.modelName,
                    systemInstruction = systemInstruction,
                    messages = messages,
                    bearerToken = bearerToken,
                    onToken = { acc -> onToken(acc, label) }
                )
                reply to label
            }
            ProviderAdapter.CUSTOM_BACKEND -> {
                val messages = trimmedHistory.map { it.role to it.content } + ("user" to textEnrichedPrompt)
                val reply = customBackendApi.chat(
                    baseUrl = config.endpointUrl,
                    modelName = config.modelName,
                    systemInstruction = systemInstruction,
                    messages = messages,
                    bearerToken = bearerToken
                )
                val label = "Backend (${config.modelName})"
                onToken(reply, label)
                reply to label
            }
        }
    }

    suspend fun generateCodeForFile(
        config: ModelConfigEntity,
        systemInstruction: String,
        prompt: String,
        onToken: (String) -> Unit = {}
    ): Pair<String, String> {
        val adapter = resolveAdapter(config)
        val bearerToken = credentialVault.getCredential(config.id)
        return when (adapter) {
            ProviderAdapter.FIREBASE_GEMINI -> {
                val (text, model) = firebaseGemini.streamSingleGeneration(
                    preferredModel = config.modelName,
                    systemInstruction = systemInstruction,
                    prompt = prompt,
                    onToken = onToken
                )
                cleanSingleCodeBlock(text) to "Gemini Cloud ($model)"
            }
            ProviderAdapter.OLLAMA_LOCAL -> {
                val text = ollamaApi.chat(
                    baseUrl = config.endpointUrl,
                    modelName = config.modelName,
                    systemInstruction = systemInstruction,
                    messages = listOf("user" to prompt),
                    bearerToken = bearerToken
                )
                onToken(text)
                cleanSingleCodeBlock(text) to "Ollama (${config.modelName})"
            }
            ProviderAdapter.OPENAI_COMPATIBLE -> {
                val text = openAiCompatibleApi.chat(
                    baseUrl = config.endpointUrl,
                    modelName = config.modelName,
                    systemInstruction = systemInstruction,
                    messages = listOf("user" to prompt),
                    bearerToken = bearerToken
                )
                onToken(text)
                cleanSingleCodeBlock(text) to config.displayName
            }
            ProviderAdapter.CUSTOM_BACKEND -> {
                val text = customBackendApi.chat(
                    baseUrl = config.endpointUrl,
                    modelName = config.modelName,
                    systemInstruction = systemInstruction,
                    messages = listOf("user" to prompt),
                    bearerToken = bearerToken
                )
                onToken(text)
                cleanSingleCodeBlock(text) to "Backend (${config.modelName})"
            }
        }
    }

    suspend fun generateProjectPlan(
        config: ModelConfigEntity,
        prompt: String
    ): AutonomousBuildPlan {
        val preferFast = config.modelName.contains("flash-lite", ignoreCase = true)
        return firebaseGemini.generateProjectPlan(prompt, preferFast)
    }

    suspend fun runDeepDebugAudit(
        config: ModelConfigEntity,
        prompt: String
    ): Pair<String, List<DebugIssue>> {
        val preferFast = config.modelName.contains("flash-lite", ignoreCase = true)
        return firebaseGemini.runDeepDebugAudit(prompt, preferFast)
    }

    suspend fun generateTestSuite(
        config: ModelConfigEntity,
        prompt: String
    ): Pair<String, List<GeneratedFileSpec>> {
        val preferFast = config.modelName.contains("flash-lite", ignoreCase = true)
        return firebaseGemini.generateTestSuite(prompt, preferFast)
    }

    suspend fun testConnection(config: ModelConfigEntity): ConnectionHealth {
        val adapter = resolveAdapter(config)
        val bearerToken = credentialVault.getCredential(config.id)
        return when (adapter) {
            ProviderAdapter.FIREBASE_GEMINI -> ConnectionHealth(
                isReachable = true,
                message = "Ready — Firebase AI Logic (${config.modelName}, App Check secured)"
            )
            ProviderAdapter.OLLAMA_LOCAL -> ollamaApi.checkHealthAndListModels(
                baseUrl = config.endpointUrl,
                expectedModel = config.modelName,
                bearerToken = bearerToken
            )
            ProviderAdapter.OPENAI_COMPATIBLE -> openAiCompatibleApi.checkHealthAndAvailability(
                baseUrl = config.endpointUrl,
                expectedModel = config.modelName,
                bearerToken = bearerToken
            )
            ProviderAdapter.CUSTOM_BACKEND -> customBackendApi.checkHealth(
                baseUrl = config.endpointUrl,
                bearerToken = bearerToken
            )
        }
    }

    private fun cleanSingleCodeBlock(raw: String): String {
        val trimmed = raw.trim()
        val match = Regex("^```[a-zA-Z0-9_+#.-]*\\s*\\n([\\s\\S]*?)\\n```$").find(trimmed)
        return if (match != null) match.groupValues[1].trimEnd() else trimmed
    }
}
