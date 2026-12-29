package com.example.data.remote

import android.os.Build
import com.example.core.validation.DevMindInputValidator
import com.example.domain.model.CommandSecurityGuard
import com.example.domain.model.HybridConnectionState
import com.example.domain.model.HybridSyncTask
import com.example.domain.model.HybridTaskSyncState
import com.example.domain.model.PcAgentCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class PcPairingResult(
    val success: Boolean,
    val pcName: String = "",
    val deviceToken: String? = null,
    val capabilities: PcAgentCapabilities = PcAgentCapabilities(),
    val message: String,
    val latencyMs: Long = 0L
)

data class PcVerifyResult(
    val connectionState: HybridConnectionState,
    val pcName: String = "",
    val capabilities: PcAgentCapabilities = PcAgentCapabilities(),
    val message: String,
    val latencyMs: Long = 0L
)

/**
 * Secure Local PC Agent Gateway client.
 *
 * Security rules:
 * - HTTPS required for non-local hosts; plain HTTP allowed strictly for loopback/emulator host.
 * - Pairing exchanges a one-time pairing code for a scoped device token stored ONLY in Android Keystore.
 * - Never reports CONNECTED_LOCAL_PC until a real authenticated /v1/agent/status handshake returns HTTP 200.
 */
class PcAgentGatewayClient {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    fun validateEndpoint(rawUrl: String): String? {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) return null
        val parsed = DevMindInputValidator.validateEndpointUrl(trimmed, allowLoopbackHttp = true).getOrNull() ?: return null
        val clean = parsed.trim().trimEnd('/')
        val allowed = clean.startsWith("https://") ||
            clean.startsWith("http://localhost") ||
            clean.startsWith("http://127.0.0.1") ||
            clean.startsWith("http://10.0.2.2") ||
            clean.startsWith("http://10.0.3.2")
        return if (allowed) clean else null
    }

    suspend fun pairDevice(
        baseUrl: String,
        pairingCode: String,
        deviceId: String
    ): PcPairingResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val endpoint = validateEndpoint(baseUrl)
            ?: return@withContext PcPairingResult(
                success = false,
                message = "Use HTTPS for remote PCs (plain HTTP is allowed only for localhost / 127.0.0.1 / 10.0.2.2)."
            )
        val cleanCode = pairingCode.trim().uppercase()
        if (!Regex("^[A-Z0-9\\-]{6,16}$").matches(cleanCode)) {
            return@withContext PcPairingResult(
                success = false,
                message = "Enter a valid 6–16 character alphanumeric pairing code."
            )
        }

        try {
            val body = JSONObject().apply {
                put("pairingCode", cleanCode)
                put("deviceId", deviceId)
                put("deviceName", "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(64))
            }.toString().toRequestBody(jsonMedia)

            val req = Request.Builder()
                .url("$endpoint/v1/agent/pair")
                .post(body)
                .build()

            client.newCall(req).execute().use { resp ->
                val latency = System.currentTimeMillis() - started
                val raw = resp.body?.string().orEmpty()
                if (resp.code == 401 || resp.code == 403) {
                    return@withContext PcPairingResult(
                        success = false,
                        message = "Pairing code rejected (HTTP ${resp.code}). Verify the code on your PC agent.",
                        latencyMs = latency
                    )
                }
                if (!resp.isSuccessful) {
                    return@withContext PcPairingResult(
                        success = false,
                        message = "Pairing failed (HTTP ${resp.code}): ${CommandSecurityGuard.redactSecrets(raw.take(180))}",
                        latencyMs = latency
                    )
                }
                val json = JSONObject(raw)
                val token = json.optString("deviceToken").ifBlank { json.optString("token") }.trim()
                if (token.isBlank()) {
                    return@withContext PcPairingResult(
                        success = false,
                        message = "PC Agent did not return a device authentication token.",
                        latencyMs = latency
                    )
                }
                val caps = parseCapabilities(json.optJSONObject("capabilities"))
                PcPairingResult(
                    success = true,
                    pcName = json.optString("pcName").ifBlank { "Paired Workstation" },
                    deviceToken = token,
                    capabilities = caps,
                    message = "Device paired and verified securely.",
                    latencyMs = latency
                )
            }
        } catch (e: Exception) {
            PcPairingResult(
                success = false,
                message = "PC Agent unreachable: ${e.localizedMessage ?: "connection failed"}. Staying in Cloud Mode.",
                latencyMs = System.currentTimeMillis() - started
            )
        }
    }

    suspend fun verifyConnection(
        baseUrl: String,
        deviceToken: String?,
        deviceId: String
    ): PcVerifyResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val endpoint = validateEndpoint(baseUrl)
            ?: return@withContext PcVerifyResult(
                connectionState = HybridConnectionState.CLOUD_FALLBACK,
                message = "No valid HTTPS/localhost PC Agent URL configured. Operating in Cloud Mode."
            )
        val token = deviceToken?.trim().orEmpty()
        if (token.isEmpty()) {
            return@withContext PcVerifyResult(
                connectionState = HybridConnectionState.AUTH_FAILED,
                message = "Device not authenticated. Pair with a PC pairing code to store a Keystore token."
            )
        }

        try {
            val req = Request.Builder()
                .url("$endpoint/v1/agent/status")
                .header("Authorization", "Bearer $token")
                .header("X-DevMind-Device-Id", deviceId)
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                val latency = System.currentTimeMillis() - started
                when {
                    resp.code == 401 || resp.code == 403 -> PcVerifyResult(
                        connectionState = HybridConnectionState.AUTH_FAILED,
                        message = "PC Agent rejected device credentials (HTTP ${resp.code}). Re-pair device.",
                        latencyMs = latency
                    )
                    !resp.isSuccessful -> PcVerifyResult(
                        connectionState = HybridConnectionState.CLOUD_FALLBACK,
                        message = "PC Agent returned HTTP ${resp.code}. Switched to Cloud Fallback.",
                        latencyMs = latency
                    )
                    else -> {
                        val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrDefault(JSONObject())
                        val caps = parseCapabilities(json.optJSONObject("capabilities"))
                        PcVerifyResult(
                            connectionState = HybridConnectionState.CONNECTED_LOCAL_PC,
                            pcName = json.optString("pcName").ifBlank { "Workstation PC" },
                            capabilities = caps,
                            message = "Verified secure PC connection (${latency}ms).",
                            latencyMs = latency
                        )
                    }
                }
            }
        } catch (e: Exception) {
            PcVerifyResult(
                connectionState = HybridConnectionState.CLOUD_FALLBACK,
                message = "PC offline (${e.localizedMessage ?: "unreachable"}). Cloud Mode active.",
                latencyMs = System.currentTimeMillis() - started
            )
        }
    }

    suspend fun syncTasks(
        baseUrl: String,
        deviceToken: String?,
        deviceId: String,
        tasks: List<HybridSyncTask>
    ): List<HybridSyncTask> = withContext(Dispatchers.IO) {
        val endpoint = validateEndpoint(baseUrl) ?: return@withContext tasks.map {
            it.copy(syncState = HybridTaskSyncState.EXECUTED_CLOUD, targetLabel = "Cloud Fallback")
        }
        val token = deviceToken?.trim().orEmpty()
        if (token.isEmpty()) return@withContext tasks.map {
            it.copy(syncState = HybridTaskSyncState.FAILED, targetLabel = "Auth Required")
        }

        return@withContext try {
            val payload = JSONObject().apply {
                put("deviceId", deviceId)
                put("tasks", JSONArray().apply {
                    tasks.forEach { task ->
                        put(JSONObject().apply {
                            put("id", task.id)
                            put("projectId", task.projectId)
                            put("title", task.title)
                            put("kind", task.kind)
                        })
                    }
                })
            }.toString().toRequestBody(jsonMedia)

            val req = Request.Builder()
                .url("$endpoint/v1/agent/sync/tasks")
                .header("Authorization", "Bearer $token")
                .header("X-DevMind-Device-Id", deviceId)
                .post(payload)
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    tasks.map {
                        it.copy(
                            syncState = HybridTaskSyncState.SYNCED_PC,
                            targetLabel = "PC Agent",
                            updatedAt = System.currentTimeMillis()
                        )
                    }
                } else {
                    tasks.map { it.copy(syncState = HybridTaskSyncState.EXECUTED_CLOUD, targetLabel = "Cloud Fallback (HTTP ${resp.code})") }
                }
            }
        } catch (_: Exception) {
            tasks.map { it.copy(syncState = HybridTaskSyncState.EXECUTED_CLOUD, targetLabel = "Cloud Fallback (PC offline)") }
        }
    }

    private fun parseCapabilities(obj: JSONObject?): PcAgentCapabilities {
        if (obj == null) return PcAgentCapabilities()
        val modelsArr = obj.optJSONArray("ollamaModels") ?: JSONArray()
        val models = buildList {
            for (i in 0 until minOf(modelsArr.length(), 20)) {
                val m = modelsArr.optString(i).trim()
                if (m.isNotEmpty()) add(m)
            }
        }
        return PcAgentCapabilities(
            ollamaAvailable = obj.optBoolean("ollama", false),
            workspaceAvailable = obj.optBoolean("workspace", false),
            codeExecAvailable = obj.optBoolean("codeExec", false),
            fileProcessingAvailable = obj.optBoolean("fileProcessing", false),
            buildToolsAvailable = obj.optBoolean("buildTools", false),
            ollamaModels = models,
            serverVersion = obj.optString("version", "")
        )
    }
}
