package com.example.data.remote

import com.example.core.validation.DevMindInputValidator
import com.example.domain.execution.ExecutionProvider
import com.example.domain.execution.ExecutionStreamEvent
import com.example.domain.model.CommandSecurityGuard
import com.example.domain.model.ExecutionEnvironment
import com.example.domain.model.ExecutionOutputLine
import com.example.domain.model.ExecutionRequest
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.ExecutionStreamType
import com.example.domain.model.ProviderCapabilityReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Connects DevMind AI to a separately deployable isolated container/sandbox runner service.
 *
 * Expected runner endpoints:
 * - GET  /v1/sandbox/capabilities -> { isolationMode, supportedEnvironments[], missing{} }
 * - POST /v1/sandbox/execute      -> streams NDJSON lines { stream, text } and terminal { event:"exit", exitCode }
 * - POST /v1/sandbox/stop/{id}    -> terminates running container process
 *
 * Security:
 * - HTTPS required for remote hosts; HTTP allowed only for localhost / 127.0.0.1 / 10.0.2.2.
 * - Optional Bearer token retrieved exclusively from Android Keystore vault.
 * - Never executes untrusted code locally on the Android device.
 */
class RemoteSandboxExecutionProvider(
    private val baseUrlProvider: () -> String,
    private val bearerTokenProvider: () -> String?,
    private val workspaceFilesProvider: suspend (projectId: String) -> Map<String, String> = { emptyMap() }
) : ExecutionProvider {

    override val id: String = "remote_sandbox_runner"
    override val displayName: String = "Remote Sandbox Runner"
    override val isRemoteSandboxed: Boolean = true

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val activeCalls = ConcurrentHashMap<String, Call>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS) // streaming execution; bounded by SecureExecutionEngine timeout
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private fun normalizedEndpointOrNull(): String? {
        val raw = baseUrlProvider().trim()
        if (raw.isBlank()) return null
        val validated = DevMindInputValidator.validateEndpointUrl(raw, allowLoopbackHttp = true).getOrNull() ?: return null
        val clean = validated.trim().trimEnd('/')
        val allowed = clean.startsWith("https://") ||
            clean.startsWith("http://localhost") ||
            clean.startsWith("http://127.0.0.1") ||
            clean.startsWith("http://10.0.2.2")
        return if (allowed) clean else null
    }

    private fun Request.Builder.withAuth(): Request.Builder {
        val token = bearerTokenProvider()?.trim().orEmpty()
        if (token.isNotEmpty()) header("Authorization", "Bearer $token")
        return this
    }

    override suspend fun probeCapabilities(): ProviderCapabilityReport = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val endpoint = normalizedEndpointOrNull()
            ?: return@withContext ProviderCapabilityReport(
                providerId = id,
                providerName = displayName,
                isReachable = false,
                isolationMode = "Not configured",
                supportedEnvironments = emptySet(),
                missingInfrastructureByEnv = ExecutionEnvironment.entries.associateWith { env ->
                    "No sandbox runner configured. Required: ${env.infrastructureHint}"
                },
                message = "Configure an HTTPS (or localhost) sandbox runner URL in Terminal → Sandbox."
            )

        try {
            val req = Request.Builder()
                .url("$endpoint/v1/sandbox/capabilities")
                .withAuth()
                .get()
                .build()

            probeClient.newCall(req).execute().use { resp ->
                val latency = System.currentTimeMillis() - startedAt
                if (resp.code == 401 || resp.code == 403) {
                    return@withContext ProviderCapabilityReport(
                        providerId = id,
                        providerName = displayName,
                        isReachable = false,
                        isolationMode = "Auth rejected",
                        supportedEnvironments = emptySet(),
                        message = "Runner rejected authentication (HTTP ${resp.code}). Update your Keystore bearer token.",
                        latencyMs = latency
                    )
                }
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ProviderCapabilityReport(
                        providerId = id,
                        providerName = displayName,
                        isReachable = false,
                        isolationMode = "HTTP ${resp.code}",
                        supportedEnvironments = emptySet(),
                        message = "Runner returned HTTP ${resp.code}: ${CommandSecurityGuard.redactSecrets(raw.take(180))}",
                        latencyMs = latency
                    )
                }
                val json = JSONObject(raw)
                val supportedSet = mutableSetOf<ExecutionEnvironment>()
                val supportedArr = json.optJSONArray("supportedEnvironments") ?: JSONArray()
                for (i in 0 until supportedArr.length()) {
                    val key = supportedArr.optString(i).trim().uppercase()
                    ExecutionEnvironment.entries.firstOrNull { it.name == key }?.let { supportedSet.add(it) }
                }
                val missingObj = json.optJSONObject("missing")
                val missingMap = ExecutionEnvironment.entries
                    .filter { it !in supportedSet }
                    .associateWith { env ->
                        missingObj?.optString(env.name)?.takeIf { it.isNotBlank() } ?: env.infrastructureHint
                    }
                ProviderCapabilityReport(
                    providerId = id,
                    providerName = json.optString("runnerName").ifBlank { displayName },
                    isReachable = true,
                    isolationMode = json.optString("isolationMode").ifBlank { "Container sandbox" },
                    supportedEnvironments = supportedSet,
                    missingInfrastructureByEnv = missingMap,
                    message = "Connected (${supportedSet.size}/${ExecutionEnvironment.entries.size} environments available).",
                    latencyMs = latency
                )
            }
        } catch (e: Exception) {
            ProviderCapabilityReport(
                providerId = id,
                providerName = displayName,
                isReachable = false,
                isolationMode = "Unreachable",
                supportedEnvironments = emptySet(),
                missingInfrastructureByEnv = ExecutionEnvironment.entries.associateWith { it.infrastructureHint },
                message = "Runner unreachable: ${e.localizedMessage ?: "connection error"}",
                latencyMs = System.currentTimeMillis() - startedAt
            )
        }
    }

    override fun supports(environment: ExecutionEnvironment, report: ProviderCapabilityReport?): Boolean {
        if (normalizedEndpointOrNull() == null) return false
        return report != null && report.isReachable && environment in report.supportedEnvironments
    }

    override fun execute(request: ExecutionRequest): Flow<ExecutionStreamEvent> = flow {
        val startedAt = System.currentTimeMillis()
        val endpoint = normalizedEndpointOrNull()
        if (endpoint == null) {
            emit(
                ExecutionStreamEvent.Failed(
                    executionId = request.executionId,
                    status = ExecutionStatus.INFRASTRUCTURE_MISSING,
                    message = "No valid HTTPS/localhost sandbox runner URL configured for ${request.environment.label}."
                )
            )
            return@flow
        }

        val clamped = request.limits.clamped()
        val files = workspaceFilesProvider(request.projectId)
        val payload = JSONObject().apply {
            put("executionId", request.executionId)
            put("projectId", request.projectId)
            put("environment", request.environment.name)
            put("command", request.command)
            put("approvedByUser", request.approvedByUser)
            put("limits", JSONObject().apply {
                put("cpuCores", clamped.cpuCores)
                put("memoryMb", clamped.memoryMb)
                put("timeoutSeconds", clamped.timeoutSeconds)
                put("allowNetwork", clamped.allowNetwork)
                put("readOnlyRoot", clamped.readOnlyRoot)
                put("confinedWorkspaceOnly", clamped.confinedWorkspaceOnly)
            })
            put("workspaceFiles", JSONObject().apply {
                files.entries.take(64).forEach { (path, content) ->
                    put(path, content.take(65_536))
                }
            })
        }

        val httpReq = Request.Builder()
            .url("$endpoint/v1/sandbox/execute")
            .withAuth()
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        val call = client.newCall(httpReq)
        activeCalls[request.executionId] = call
        emit(
            ExecutionStreamEvent.Started(
                executionId = request.executionId,
                providerId = id,
                providerName = displayName,
                note = "Isolated runner · ${clamped.cpuCores}vCPU · ${clamped.memoryMb}MB · ${clamped.timeoutSeconds}s"
            )
        )

        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errText = CommandSecurityGuard.redactSecrets(resp.body?.string().orEmpty().take(320))
                    val status = when (resp.code) {
                        501, 404 -> ExecutionStatus.INFRASTRUCTURE_MISSING
                        else -> ExecutionStatus.FAILED
                    }
                    emit(
                        ExecutionStreamEvent.Failed(
                            executionId = request.executionId,
                            status = status,
                            message = "Runner HTTP ${resp.code}: $errText",
                            durationMs = System.currentTimeMillis() - startedAt
                        )
                    )
                    return@flow
                }

                val bodyStream = resp.body?.byteStream()
                if (bodyStream == null) {
                    emit(
                        ExecutionStreamEvent.Failed(
                            executionId = request.executionId,
                            status = ExecutionStatus.FAILED,
                            message = "Runner returned an empty response stream.",
                            durationMs = System.currentTimeMillis() - startedAt
                        )
                    )
                    return@flow
                }

                var exitCode: Int? = null
                var explicitStatus: ExecutionStatus? = null
                BufferedReader(InputStreamReader(bodyStream, Charsets.UTF_8)).use { reader ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val rawLine = reader.readLine() ?: break
                        val line = rawLine.trim()
                        if (line.isEmpty()) continue
                        val jsonLine = runCatching {
                            JSONObject(if (line.startsWith("data:")) line.removePrefix("data:").trim() else line)
                        }.getOrNull()

                        if (jsonLine != null) {
                            when (jsonLine.optString("event")) {
                                "exit" -> {
                                    if (jsonLine.has("exitCode")) exitCode = jsonLine.optInt("exitCode")
                                    val statusStr = jsonLine.optString("status").uppercase()
                                    explicitStatus = ExecutionStatus.entries.firstOrNull { it.name == statusStr }
                                }
                                else -> {
                                    val streamType = when (jsonLine.optString("stream").lowercase()) {
                                        "stderr", "err" -> ExecutionStreamType.STDERR
                                        "system", "sys" -> ExecutionStreamType.SYSTEM
                                        else -> ExecutionStreamType.STDOUT
                                    }
                                    val text = CommandSecurityGuard.redactSecrets(
                                        jsonLine.optString("text").ifBlank { jsonLine.optString("output") }
                                    )
                                    if (text.isNotEmpty()) {
                                        emit(
                                            ExecutionStreamEvent.Output(
                                                ExecutionOutputLine(
                                                    executionId = request.executionId,
                                                    stream = streamType,
                                                    text = text
                                                )
                                            )
                                        )
                                    }
                                }
                            }
                        } else {
                            emit(
                                ExecutionStreamEvent.Output(
                                    ExecutionOutputLine(
                                        executionId = request.executionId,
                                        stream = ExecutionStreamType.STDOUT,
                                        text = CommandSecurityGuard.redactSecrets(line)
                                    )
                                )
                            )
                        }
                    }
                }

                val finalCode = exitCode ?: 0
                val finalStatus = explicitStatus ?: if (finalCode == 0) ExecutionStatus.SUCCEEDED else ExecutionStatus.FAILED
                emit(
                    ExecutionStreamEvent.Completed(
                        executionId = request.executionId,
                        status = finalStatus,
                        exitCode = finalCode,
                        durationMs = System.currentTimeMillis() - startedAt
                    )
                )
            }
        } catch (e: Exception) {
            emit(
                ExecutionStreamEvent.Failed(
                    executionId = request.executionId,
                    status = ExecutionStatus.FAILED,
                    message = CommandSecurityGuard.redactSecrets(e.localizedMessage ?: "Sandbox execution error."),
                    durationMs = System.currentTimeMillis() - startedAt
                )
            )
        } finally {
            activeCalls.remove(request.executionId)
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun stopExecution(executionId: String): Boolean = withContext(Dispatchers.IO) {
        activeCalls.remove(executionId)?.cancel()
        val endpoint = normalizedEndpointOrNull() ?: return@withContext true
        runCatching {
            val req = Request.Builder()
                .url("$endpoint/v1/sandbox/stop/$executionId")
                .withAuth()
                .post("{}".toRequestBody(jsonMedia))
                .build()
            probeClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }
}
