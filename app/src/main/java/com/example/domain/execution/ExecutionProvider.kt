package com.example.domain.execution

import com.example.domain.model.ExecutionEnvironment
import com.example.domain.model.ExecutionOutputLine
import com.example.domain.model.ExecutionRequest
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.ProviderCapabilityReport
import kotlinx.coroutines.flow.Flow

sealed interface ExecutionStreamEvent {
    data class Started(
        val executionId: String,
        val providerId: String,
        val providerName: String,
        val note: String = ""
    ) : ExecutionStreamEvent

    data class Output(val line: ExecutionOutputLine) : ExecutionStreamEvent

    data class Completed(
        val executionId: String,
        val status: ExecutionStatus,
        val exitCode: Int?,
        val durationMs: Long,
        val summary: String = ""
    ) : ExecutionStreamEvent

    data class Failed(
        val executionId: String,
        val status: ExecutionStatus,
        val message: String,
        val durationMs: Long = 0L
    ) : ExecutionStreamEvent
}

/**
 * Modular execution backend contract.
 * Implementations MUST isolate untrusted code inside a remote container/sandbox worker
 * or restrict local handling strictly to read-only workspace inspection commands.
 */
interface ExecutionProvider {
    val id: String
    val displayName: String
    val isRemoteSandboxed: Boolean

    fun canHandleBuiltInCommand(command: String): Boolean = false
    suspend fun probeCapabilities(): ProviderCapabilityReport
    fun supports(environment: ExecutionEnvironment, report: ProviderCapabilityReport?): Boolean
    fun execute(request: ExecutionRequest): Flow<ExecutionStreamEvent>
    suspend fun stopExecution(executionId: String): Boolean
}
