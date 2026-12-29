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

class OllamaApiService {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun normalizeBaseUrl(rawUrl: String): String {
        val validated = DevMindInputValidator.validateEndpointUrl(rawUrl, allowLoopbackHttp = true).getOrThrow()
        val trimmed = validated.trim().trimEnd('/')
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            "Ollama endpoint must start with http:// (loopback) or https:// (remote)."
        }
        require(!isPublicUnencryptedHttp(trimmed)) {
            "Do not expose Ollama over plain HTTP on public/non-local networks. Use localhost/10.0.2.2 or an authenticated HTTPS reverse proxy."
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

    suspend fun checkHealthAndListModels(
        baseUrl: String,
        expectedModel: String = "",
        bearerToken: String? = null
    ): ConnectionHealth = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        try {
            val cleanUrl = normalizeBaseUrl(baseUrl)
            val request = Request.Builder()
                .url("$cleanUrl/api/tags")
                .withOptionalAuth(bearerToken)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startedAt
                if (response.code == 401 || response.code == 403) {
                    return@withContext ConnectionHealth(
                        isReachable = false,
                        message = "Ollama proxy requires authentication (HTTP ${response.code}). Save your token in Keystore.",
                        latencyMs = latency
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext ConnectionHealth(
                        isReachable = false,
                        message = "Ollama responded HTTP ${response.code}: ${response.message}",
                        latencyMs = latency
                    )
                }
                val body = response.body?.string().orEmpty()
                val root = JSONObject(body)
                val modelsArr = root.optJSONArray("models") ?: JSONArray()
                val models = buildList {
                    for (i in 0 until modelsArr.length()) {
                        val item = modelsArr.getJSONObject(i)
                        add(
                            OllamaModelInfo(
                                name = item.optString("name", "unknown"),
                                sizeBytes = item.optLong("size", 0L),
                                modifiedAt = item.optString("modified_at", "")
                            )
                        )
                    }
                }
                val modelAvailable = expectedModel.isBlank() || models.any {
                    it.name.equals(expectedModel, ignoreCase = true) ||
                        it.name.startsWith("$expectedModel:", ignoreCase = true)
                }
                val statusMessage = when {
                    models.isEmpty() -> "Connected (no models pulled yet — run 'ollama pull qwen2.5-coder:7b')"
                    modelAvailable -> "Connected — '$expectedModel' ready (${models.size} local model${if (models.size == 1) "" else "s"})"
                    else -> "Connected — '$expectedModel' missing locally (${models.size} other model(s) found)"
                }
                ConnectionHealth(
                    isReachable = true,
                    message = statusMessage,
                    latencyMs = latency,
                    models = models
                )
            }
        } catch (e: Exception) {
            ConnectionHealth(
                isReachable = false,
                message = e.localizedMessage ?: "Unable to reach Ollama server.",
                latencyMs = System.currentTimeMillis() - startedAt
            )
        }
    }

    suspend fun chat(
        baseUrl: String,
        modelName: String,
        systemInstruction: String,
        messages: List<Pair<String, String>>,
        bearerToken: String? = null
    ): String = withContext(Dispatchers.IO) {
        val cleanUrl = normalizeBaseUrl(baseUrl)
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
            .url("$cleanUrl/api/chat")
            .withOptionalAuth(bearerToken)
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (response.code == 401 || response.code == 403) {
                throw IllegalStateException("Ollama endpoint rejected authentication (HTTP ${response.code}).")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Ollama HTTP ${response.code}: ${rawBody.take(240)}")
            }
            val json = JSONObject(rawBody)
            val content = json.optJSONObject("message")?.optString("content").orEmpty()
            if (content.isBlank()) {
                throw IllegalStateException("Ollama returned an empty message for model '$modelName'.")
            }
            content
        }
    }

    /**
     * Streams tokens from Ollama /api/chat (NDJSON) with immediate cancellation support.
     * Falls back cleanly if the server returns a single non-streamed JSON object.
     */
    suspend fun chatStream(
        baseUrl: String,
        modelName: String,
        systemInstruction: String,
        messages: List<Pair<String, String>>,
        bearerToken: String? = null,
        onToken: (accumulatedText: String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val cleanUrl = normalizeBaseUrl(baseUrl)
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
            .url("$cleanUrl/api/chat")
            .withOptionalAuth(bearerToken)
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        val call = client.newCall(request)
        try {
            call.execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    throw IllegalStateException("Ollama endpoint rejected authentication (HTTP ${response.code}).")
                }
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    throw IllegalStateException("Ollama HTTP ${response.code}: ${err.take(240)}")
                }
                val body = response.body ?: throw IllegalStateException("Ollama returned an empty body.")
                val accumulated = StringBuilder()
                java.io.BufferedReader(java.io.InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                    var line: String? = reader.readLine()
                    while (line != null) {
                        val ctx = kotlinx.coroutines.currentCoroutineContext()
                        if (ctx[kotlinx.coroutines.Job]?.isActive == false) {
                            call.cancel()
                            throw kotlinx.coroutines.CancellationException("Ollama stream cancelled")
                        }
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty()) {
                            val chunk = runCatching { JSONObject(trimmed) }.getOrNull()
                            if (chunk != null) {
                                val delta = chunk.optJSONObject("message")?.optString("content").orEmpty()
                                if (delta.isNotEmpty()) {
                                    accumulated.append(delta)
                                    onToken(accumulated.toString())
                                }
                                if (chunk.optBoolean("done", false)) break
                            }
                        }
                        line = reader.readLine()
                    }
                }
                val result = accumulated.toString()
                if (result.isBlank()) {
                    throw IllegalStateException("Ollama returned an empty message for model '$modelName'.")
                }
                result
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            call.cancel()
            throw ce
        }
    }
}
