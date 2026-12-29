package com.example.domain.execution

import com.example.domain.model.CommandSecurityGuard
import com.example.domain.model.ExecutionHistoryRecord
import com.example.domain.model.ExecutionOutputLine
import com.example.domain.model.ExecutionProcessInfo
import com.example.domain.model.ExecutionRequest
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.ExecutionStreamType
import com.example.domain.model.ProviderCapabilityReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

data class ExecutionResult(
    val process: ExecutionProcessInfo,
    val outputLines: List<ExecutionOutputLine>,
    val historyRecord: ExecutionHistoryRecord
)

/**
 * Coordinates modular execution providers, enforces security checks & approval gates,
 * tracks live processes, enforces execution timeouts, and captures redacted history.
 */
class SecureExecutionEngine(
    private val localInspector: ExecutionProvider,
    private val remoteProviders: List<ExecutionProvider> = emptyList()
) {
    private val _activeProcesses = MutableStateFlow<List<ExecutionProcessInfo>>(emptyList())
    val activeProcesses: StateFlow<List<ExecutionProcessInfo>> = _activeProcesses.asStateFlow()

    private val processProviderMap = mutableMapOf<String, ExecutionProvider>()

    suspend fun probeAllCapabilities(): List<ProviderCapabilityReport> =
        buildList {
            remoteProviders.forEach { add(it.probeCapabilities()) }
            add(localInspector.probeCapabilities())
        }

    suspend fun execute(
        request: ExecutionRequest,
        cachedCapabilities: Map<String, ProviderCapabilityReport> = emptyMap(),
        onOutputLine: (ExecutionOutputLine) -> Unit = {},
        onProcessChanged: (ExecutionProcessInfo) -> Unit = {}
    ): ExecutionResult {
        val startedAt = System.currentTimeMillis()
        val clampedLimits = request.limits.clamped()
        val normalizedRequest = request.copy(limits = clampedLimits)
        val lines = mutableListOf<ExecutionOutputLine>()

        fun emitLine(stream: ExecutionStreamType, text: String) {
            val safe = ExecutionOutputLine(
                executionId = normalizedRequest.executionId,
                stream = stream,
                text = CommandSecurityGuard.redactSecrets(text)
            )
            lines.add(safe)
            onOutputLine(safe)
        }

        // 1. Security assessment before touching ANY provider
        val safety = CommandSecurityGuard.assess(normalizedRequest.command, clampedLimits)
        if (safety.isForbidden) {
            val reason = safety.reasons.joinToString(" ")
            emitLine(ExecutionStreamType.STDERR, "BLOCKED: $reason")
            val proc = ExecutionProcessInfo(
                executionId = normalizedRequest.executionId,
                projectId = normalizedRequest.projectId,
                command = normalizedRequest.command,
                environment = normalizedRequest.environment,
                providerId = "security_guard",
                providerName = "Command Security Guard",
                status = ExecutionStatus.BLOCKED,
                limits = clampedLimits,
                startedAt = startedAt,
                finishedAt = System.currentTimeMillis(),
                durationMs = System.currentTimeMillis() - startedAt,
                statusNote = reason
            )
            onProcessChanged(proc)
            return ExecutionResult(proc, lines, proc.toHistory(lines, reason))
        }

        if (safety.requiresApproval && !normalizedRequest.approvedByUser) {
            val reason = safety.reasons.joinToString(" ")
            val proc = ExecutionProcessInfo(
                executionId = normalizedRequest.executionId,
                projectId = normalizedRequest.projectId,
                command = normalizedRequest.command,
                environment = normalizedRequest.environment,
                providerId = "security_guard",
                providerName = "Command Security Guard",
                status = ExecutionStatus.AWAITING_APPROVAL,
                limits = clampedLimits,
                startedAt = startedAt,
                statusNote = reason
            )
            onProcessChanged(proc)
            return ExecutionResult(proc, lines, proc.toHistory(lines, reason))
        }

        // 2. Select modular provider (built-in read-only inspector OR capable remote sandbox)
        val selectedProvider = if (localInspector.canHandleBuiltInCommand(safety.normalizedCommand)) {
            localInspector
        } else {
            remoteProviders.firstOrNull { provider ->
                val cap = cachedCapabilities[provider.id]
                provider.supports(normalizedRequest.environment, cap)
            }
        }

        // 3. Honest missing-infrastructure report (NEVER pretend code ran!)
        if (selectedProvider == null) {
            val env = normalizedRequest.environment
            val remoteMsg = cachedCapabilities.values
                .firstOrNull { it.providerId != localInspector.id }
                ?.missingInfrastructureByEnv?.get(env)
            val missingReason = remoteMsg
                ?: "Missing isolated execution backend for ${env.label}. DevMind AI does not run untrusted code inside the Android app. Required: ${env.infrastructureHint}"
            emitLine(ExecutionStreamType.STDERR, missingReason)
            val proc = ExecutionProcessInfo(
                executionId = normalizedRequest.executionId,
                projectId = normalizedRequest.projectId,
                command = safety.normalizedCommand,
                environment = env,
                providerId = "none",
                providerName = "Unavailable",
                status = ExecutionStatus.INFRASTRUCTURE_MISSING,
                limits = clampedLimits,
                startedAt = startedAt,
                finishedAt = System.currentTimeMillis(),
                durationMs = System.currentTimeMillis() - startedAt,
                statusNote = missingReason
            )
            onProcessChanged(proc)
            return ExecutionResult(proc, lines, proc.toHistory(lines, missingReason))
        }

        // 4. Track active process & stream with strict execution timeout watchdog
        var currentProc = ExecutionProcessInfo(
            executionId = normalizedRequest.executionId,
            projectId = normalizedRequest.projectId,
            command = safety.normalizedCommand,
            environment = normalizedRequest.environment,
            providerId = selectedProvider.id,
            providerName = selectedProvider.displayName,
            status = ExecutionStatus.RUNNING,
            limits = clampedLimits,
            startedAt = startedAt
        )
        processProviderMap[normalizedRequest.executionId] = selectedProvider
        registerActive(currentProc)
        onProcessChanged(currentProc)

        var errorMsg = ""
        try {
            val timeoutMs = clampedLimits.timeoutSeconds * 1000L
            val completedInTime = withTimeoutOrNull(timeoutMs) {
                selectedProvider.execute(normalizedRequest.copy(command = safety.normalizedCommand)).collect { event ->
                    when (event) {
                        is ExecutionStreamEvent.Started -> {
                            currentProc = currentProc.copy(
                                providerId = event.providerId,
                                providerName = event.providerName,
                                statusNote = event.note
                            )
                            updateActive(currentProc)
                            onProcessChanged(currentProc)
                        }
                        is ExecutionStreamEvent.Output -> emitLine(event.line.stream, event.line.text)
                        is ExecutionStreamEvent.Completed -> {
                            currentProc = currentProc.copy(
                                status = event.status,
                                exitCode = event.exitCode,
                                durationMs = event.durationMs,
                                finishedAt = System.currentTimeMillis(),
                                statusNote = event.summary
                            )
                        }
                        is ExecutionStreamEvent.Failed -> {
                            errorMsg = event.message
                            currentProc = currentProc.copy(
                                status = event.status,
                                durationMs = event.durationMs,
                                finishedAt = System.currentTimeMillis(),
                                statusNote = event.message
                            )
                        }
                    }
                }
                true
            }

            if (completedInTime == null) {
                selectedProvider.stopExecution(normalizedRequest.executionId)
                errorMsg = "Execution stopped after reaching the ${clampedLimits.timeoutSeconds}s sandbox timeout."
                emitLine(ExecutionStreamType.STDERR, errorMsg)
                currentProc = currentProc.copy(
                    status = ExecutionStatus.TIMED_OUT,
                    finishedAt = System.currentTimeMillis(),
                    durationMs = System.currentTimeMillis() - startedAt,
                    statusNote = errorMsg
                )
            } else if (!currentProc.status.isTerminal()) {
                currentProc = currentProc.copy(
                    status = ExecutionStatus.SUCCEEDED,
                    exitCode = 0,
                    finishedAt = System.currentTimeMillis(),
                    durationMs = System.currentTimeMillis() - startedAt
                )
            }
        } catch (ce: CancellationException) {
            runCatching { selectedProvider.stopExecution(normalizedRequest.executionId) }
            errorMsg = "Stopped by user."
            emitLine(ExecutionStreamType.SYSTEM, errorMsg)
            currentProc = currentProc.copy(
                status = ExecutionStatus.CANCELLED,
                finishedAt = System.currentTimeMillis(),
                durationMs = System.currentTimeMillis() - startedAt,
                statusNote = errorMsg
            )
            onProcessChanged(currentProc)
            unregisterActive(normalizedRequest.executionId)
            processProviderMap.remove(normalizedRequest.executionId)
            throw ce
        } catch (e: Exception) {
            errorMsg = CommandSecurityGuard.redactSecrets(e.localizedMessage ?: "Execution engine error.")
            emitLine(ExecutionStreamType.STDERR, errorMsg)
            currentProc = currentProc.copy(
                status = ExecutionStatus.FAILED,
                finishedAt = System.currentTimeMillis(),
                durationMs = System.currentTimeMillis() - startedAt,
                statusNote = errorMsg
            )
        } finally {
            unregisterActive(normalizedRequest.executionId)
            processProviderMap.remove(normalizedRequest.executionId)
        }

        onProcessChanged(currentProc)
        return ExecutionResult(currentProc, lines, currentProc.toHistory(lines, errorMsg))
    }

    suspend fun stopTask(executionId: String): Boolean {
        val provider = processProviderMap[executionId]
        val stopped = provider?.stopExecution(executionId) ?: true
        unregisterActive(executionId)
        return stopped
    }

    private fun registerActive(info: ExecutionProcessInfo) {
        _activeProcesses.update { list -> list.filterNot { it.executionId == info.executionId } + info }
    }

    private fun updateActive(info: ExecutionProcessInfo) {
        _activeProcesses.update { list -> list.map { if (it.executionId == info.executionId) info else it } }
    }

    private fun unregisterActive(executionId: String) {
        _activeProcesses.update { list -> list.filterNot { it.executionId == executionId } }
    }

    private fun ExecutionProcessInfo.toHistory(
        lines: List<ExecutionOutputLine>,
        errorMessage: String
    ): ExecutionHistoryRecord {
        val stdout = lines.filter { it.stream == ExecutionStreamType.STDOUT }.joinToString("\n") { it.text }.take(1500)
        val stderr = lines.filter { it.stream == ExecutionStreamType.STDERR }.joinToString("\n") { it.text }.take(1500)
        return ExecutionHistoryRecord(
            id = executionId,
            projectId = projectId,
            environment = environment,
            command = command,
            providerId = providerId,
            providerName = providerName,
            status = status,
            exitCode = exitCode,
            stdoutSnippet = stdout,
            stderrSnippet = stderr,
            errorMessage = errorMessage.take(500),
            cpuCores = limits.cpuCores,
            memoryMb = limits.memoryMb,
            timeoutSeconds = limits.timeoutSeconds,
            networkAllowed = limits.allowNetwork,
            durationMs = durationMs,
            startedAt = startedAt,
            finishedAt = finishedAt
        )
    }
}
