package com.example.data.remote

import com.example.core.validation.DevMindInputValidator
import com.example.domain.model.ConnectionHealth
import com.example.domain.model.OllamaModelInfo
import com.example.domain.model.isPublicUnencryptedHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Configurable OpenAI-compatible REST adapter supporting:
 * - OpenRouter (free open-weight coding models)
 * - Groq free tier
 * - Together / Fireworks / HuggingFace routers
 * - Local LM Studio / vLLM / llama.cpp servers
 * - Future custom OpenAI-compatible inference APIs
 *
 * Optional Bearer tokens are injected exclusively from the device's Android Keystore vault
 * and never embedded in URLs, Room, Firestore, or logs.
 */
class OpenAiCompatibleApiService {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun validateAndNormalize(rawUrl: String): String {
        val validated = DevMindInputValidator.validateEndpointUrl(rawUrl, allowLoopbackHttp = true).getOrThrow()
        val trimmed = validated.trim().trimEnd('/')
        require(trimmed.isNotBlank()) { "Endpoint URL is required for OpenAI-compatible providers." }
        require(!isPublicUnencryptedHttp(trimmed)) {
            "Refusing unencrypted HTTP to a non-local host. Use HTTPS (HTTP allowed only for localhost/127.0.0.1/10.0.2.2)."
        }
        return trimmed
    }

    private fun Request.Builder.withOptionalAuth(bearerToken: String?): Request.Builder {
        val token = bearerToken?.trim().orEmpty()
        if (token.isNotEmpty()) {
            header("Authorization", "Bearer $token")
        }
        return this
    }

    /**
     * Checks live reachability, authentication, and whether [expectedModel] is listed on /models.
     */
    suspend fun checkHealthAndAvailability(
        baseUrl: String,
        expectedModel: String,
        bearerToken: String?
    ): ConnectionHealth = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        try {
            val cleanUrl = validateAndNormalize(baseUrl)
            val request = Request.Builder()
                .url("$cleanUrl/models")
                .withOptionalAuth(bearerToken)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startedAt
                if (response.code == 401 || response.code == 403) {
                    return@withContext ConnectionHealth(
                        isReachable = false,
                        message = "Authentication required (HTTP ${response.code}). Save a valid API key in the Keystore vault.",
                        latencyMs = latency
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext ConnectionHealth(
                        isReachable = false,
                        message = "Provider responded HTTP ${response.code}: ${response.message}",
                        latencyMs = latency
                    )
                }
                val raw = response.body?.string().orEmpty()
                val arr = JSONObject(raw).optJSONArray("data") ?: JSONArray()
                val models = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val id = obj.optString("id").trim()
                        if (id.isNotBlank()) {
                            add(
                                OllamaModelInfo(
                                    name = id,
                                    sizeBytes = 0L,
                                    modifiedAt = obj.optString("owned_by", "")
                                )
                            )
                        }
                    }
                }
                val foundTarget = expectedModel.isBlank() || models.any {
                    it.name.equals(expectedModel, ignoreCase = true) ||
                        it.name.contains(expectedModel, ignoreCase = true)
                }
                val statusMsg = when {
                    models.isEmpty() -> "Connected (server online; model list empty)"
                    foundTarget -> "Connected — '$expectedModel' available (${models.size} models)"
                    else -> "Connected — warning: '$expectedModel' not listed among ${models.size} models"
                }
                ConnectionHealth(
                    isReachable = true,
                    message = statusMsg,
                    latencyMs = latency,
                    models = models.take(80)
                )
            }
        } catch (e: Exception) {
            ConnectionHealth(
                isReachable = false,
                message = e.localizedMessage ?: "Unable to reach OpenAI-compatible provider.",
                latencyMs = System.currentTimeMillis() - startedAt
            )
        }
    }

    suspend fun chat(
        baseUrl: String,
        modelName: String,
        systemInstruction: String,
        messages: List<Pair<String, String>>,
        bearerToken: String?
    ): String = withContext(Dispatchers.IO) {
        val cleanUrl = validateAndNormalize(baseUrl)
        val payload = JSONObject().apply {
            put("model", modelName.trim())
            put("stream", false)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemInstruction)
                })
                messages.forEach { (role, content) ->
                    put(JSONObject().apply {
                        put("role", if (role == "model") "assistant" else role)
                        put("content", content)
                    })
                }
            })
        }

        val request = Request.Builder()
            .url("$cleanUrl/chat/completions")
            .withOptionalAuth(bearerToken)
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (response.code == 401 || response.code == 403) {
                throw IllegalStateException("Provider rejected credentials (HTTP ${response.code}). Update your Keystore API key.")
            }
            if (response.code == 429) {
                throw IllegalStateException("Provider rate limit reached (HTTP 429). Try another free model or wait a moment.")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Provider HTTP ${response.code}: ${rawBody.take(240)}")
            }
            val json = JSONObject(rawBody)
            val content = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
            if (content.isBlank()) {
                throw IllegalStateException("Provider returned an empty response for '$modelName'.")
            }
            content
        }
    }

    /**
     * Streams tokens from OpenAI-compatible /chat/completions via SSE (`data: {...}`).
     * Supports immediate cancellation and gracefully parses non-streamed JSON replies.
     */
    suspend fun chatStream(
        baseUrl: String,
        modelName: String,
        systemInstruction: String,
        messages: List<Pair<String, String>>,
        bearerToken: String?,
        onToken: (accumulatedText: String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val cleanUrl = validateAndNormalize(baseUrl)
        val payload = JSONObject().apply {
            put("model", modelName.trim())
            put("stream", true)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemInstruction)
                })
                messages.forEach { (role, content) ->
                    put(JSONObject().apply {
                        put("role", if (role == "model") "assistant" else role)
                        put("content", content)
                    })
                }
            })
        }

        val request = Request.Builder()
            .url("$cleanUrl/chat/completions")
            .header("Accept", "text/event-stream, application/json")
            .withOptionalAuth(bearerToken)
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        val call = client.newCall(request)
        try {
            call.execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    throw IllegalStateException("Provider rejected credentials (HTTP ${response.code}). Update your Keystore API key.")
                }
                if (response.code == 429) {
                    throw IllegalStateException("Provider rate limit reached (HTTP 429). Try another free model or wait a moment.")
                }
                if (!response.isSuccessful) {
                    val rawErr = response.body?.string().orEmpty()
                    throw IllegalStateException("Provider HTTP ${response.code}: ${rawErr.take(240)}")
                }
                val body = response.body ?: throw IllegalStateException("Provider returned an empty response body.")
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                if (!contentType.contains("event-stream") && contentType.contains("json")) {
                    val raw = body.string()
                    val json = JSONObject(raw)
                    val fullText = json.optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content")
                        .orEmpty()
                    if (fullText.isBlank()) {
                        throw IllegalStateException("Provider returned an empty response for '$modelName'.")
                    }
                    onToken(fullText)
                    return@withContext fullText
                }

                val accumulated = StringBuilder()
                java.io.BufferedReader(java.io.InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                    var line: String? = reader.readLine()
                    while (line != null) {
                        val ctx = kotlinx.coroutines.currentCoroutineContext()
                        if (ctx[kotlinx.coroutines.Job]?.isActive == false) {
                            call.cancel()
                            throw kotlinx.coroutines.CancellationException("SSE stream cancelled")
                        }
                        val trimmed = line.trim()
                        if (trimmed.startsWith("data:")) {
                            val data = trimmed.removePrefix("data:").trim()
                            if (data == "[DONE]") break
                            val json = runCatching { JSONObject(data) }.getOrNull()
                            val delta = json?.optJSONArray("choices")
                                ?.optJSONObject(0)
                                ?.optJSONObject("delta")
                                ?.optString("content")
                                .orEmpty()
                            if (delta.isNotEmpty()) {
                                accumulated.append(delta)
                                onToken(accumulated.toString())
                            }
                        } else if (trimmed.startsWith("{") && accumulated.isEmpty()) {
                            // Fallback if a proxy ignored Accept: text/event-stream
                            val json = runCatching { JSONObject(trimmed) }.getOrNull()
                            val fallback = json?.optJSONArray("choices")
                                ?.optJSONObject(0)
                                ?.optJSONObject("message")
                                ?.optString("content")
                                .orEmpty()
                            if (fallback.isNotEmpty()) {
                                accumulated.append(fallback)
                                onToken(accumulated.toString())
                            }
                        }
                        line = reader.readLine()
                    }
                }
                val result = accumulated.toString()
                if (result.isBlank()) {
                    throw IllegalStateException("Provider returned an empty response for '$modelName'.")
                }
                result
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            call.cancel()
            throw ce
        }
    }
}
