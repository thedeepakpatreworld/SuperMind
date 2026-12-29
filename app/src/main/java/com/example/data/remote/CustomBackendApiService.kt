package com.example.data.remote

import com.example.core.validation.DevMindInputValidator
import com.example.domain.model.ConnectionHealth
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
 * Client for connecting DevMind AI to a separately deployable backend server.
 * Optional bearer tokens are retrieved exclusively from the on-device Keystore vault.
 */
class CustomBackendApiService {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun normalizeBaseUrl(rawUrl: String): String {
        val validated = DevMindInputValidator.validateEndpointUrl(rawUrl, allowLoopbackHttp = true).getOrThrow()
        val trimmed = validated.trim().trimEnd('/')
        require(
            trimmed.startsWith("https://") ||
                trimmed.startsWith("http://localhost") ||
                trimmed.startsWith("http://10.0.2.2") ||
                trimmed.startsWith("http://10.0.3.2") ||
                trimmed.startsWith("http://127.0.0.1")
        ) {
            "Remote backend URL must use HTTPS (HTTP allowed only for localhost/10.0.2.2/10.0.3.2)."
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

    suspend fun checkHealth(baseUrl: String, bearerToken: String? = null): ConnectionHealth = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        try {
            val cleanUrl = normalizeBaseUrl(baseUrl)
            val request = Request.Builder()
                .url("$cleanUrl/health")
                .withOptionalAuth(bearerToken)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startedAt
                when {
                    response.code == 401 || response.code == 403 -> ConnectionHealth(
                        isReachable = false,
                        message = "Authentication required (HTTP ${response.code}). Save your bearer token in Keystore.",
                        latencyMs = latency
                    )
                    !response.isSuccessful -> ConnectionHealth(
                        isReachable = false,
                        message = "Backend responded HTTP ${response.code}: ${response.message}",
                        latencyMs = latency
                    )
                    else -> ConnectionHealth(
                        isReachable = true,
                        message = "Backend online (HTTP ${response.code})",
                        latencyMs = latency
                    )
                }
            }
        } catch (e: Exception) {
            ConnectionHealth(
                isReachable = false,
                message = e.localizedMessage ?: "Unable to connect to custom backend.",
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
            put("model", modelName)
            put("system", systemInstruction)
            put("messages", JSONArray().apply {
                messages.forEach { (role, content) ->
                    put(JSONObject().apply {
                        put("role", role)
                        put("content", content)
                    })
                }
            })
        }

        val request = Request.Builder()
            .url("$cleanUrl/v1/chat")
            .withOptionalAuth(bearerToken)
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (response.code == 401 || response.code == 403) {
                throw IllegalStateException("Backend rejected credentials (HTTP ${response.code}). Update your Keystore token.")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Backend HTTP ${response.code}: ${rawBody.take(240)}")
            }
            val json = JSONObject(rawBody)
            val text = json.optString("reply")
                .ifBlank { json.optString("content") }
                .ifBlank { json.optJSONObject("message")?.optString("content").orEmpty() }
            if (text.isBlank()) {
                throw IllegalStateException("Backend returned an empty response payload.")
            }
            text
        }
    }
}
