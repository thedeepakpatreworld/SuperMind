package com.example.domain.execution

import com.example.data.workspace.WorkspaceFilesystem
import com.example.domain.model.ExecutionEnvironment
import com.example.domain.model.ExecutionOutputLine
import com.example.domain.model.ExecutionRequest
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.ExecutionStreamType
import com.example.domain.model.ProviderCapabilityReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Safe in-app provider strictly limited to READ-ONLY workspace inspection commands.
 * NEVER spawns OS shells, Runtime.exec, or ProcessBuilder inside the Android process.
 * For any runtime execution (Python, JS, TS, Node, Java, Kotlin, Gradle, Unity, Unreal),
 * it explicitly reports missing sandbox infrastructure rather than simulating execution.
 */
class LocalWorkspaceCommandProvider(
    private val workspaceFs: WorkspaceFilesystem?,
    private val workspaceInspector: suspend (projectId: String, command: String) -> Pair<Boolean, String>?
) : ExecutionProvider {

    override val id: String = "local_readonly_inspector"
    override val displayName: String = "Workspace Inspector (Read-Only)"
    override val isRemoteSandboxed: Boolean = false

    private val builtInCommands = setOf("help", "ls", "cat", "tree", "check", "stats", "status", "clear", "env-check")

    override fun canHandleBuiltInCommand(command: String): Boolean {
        val verb = command.trim().split(Regex("\\s+"), limit = 2).firstOrNull()?.lowercase().orEmpty()
        return verb in builtInCommands
    }

    override suspend fun probeCapabilities(): ProviderCapabilityReport = ProviderCapabilityReport(
        providerId = id,
        providerName = displayName,
        isReachable = true,
        isolationMode = "In-app jailed read-only filesystem inspector (no shell/code exec)",
        supportedEnvironments = emptySet(),
        missingInfrastructureByEnv = ExecutionEnvironment.entries.associateWith { env ->
            "Cannot execute ${env.label} directly inside Android app. Configure an isolated remote sandbox runner. Required: ${env.infrastructureHint}"
        },
        message = "Read-only inspection ready. Configure an HTTPS/localhost sandbox runner to execute code."
    )

    override fun supports(environment: ExecutionEnvironment, report: ProviderCapabilityReport?): Boolean = false

    override fun execute(request: ExecutionRequest): Flow<ExecutionStreamEvent> = flow {
        val startedAt = System.currentTimeMillis()
        emit(
            ExecutionStreamEvent.Started(
                executionId = request.executionId,
                providerId = id,
                providerName = displayName,
                note = "Sandboxed read-only inspection"
            )
        )

        if (!canHandleBuiltInCommand(request.command)) {
            val env = request.environment
            val msg = "Execution backend missing for ${env.label}. Untrusted code is never executed inside the Android app. Required infrastructure: ${env.infrastructureHint}"
            emit(
                ExecutionStreamEvent.Output(
                    ExecutionOutputLine(
                        executionId = request.executionId,
                        stream = ExecutionStreamType.STDERR,
                        text = msg
                    )
                )
            )
            emit(
                ExecutionStreamEvent.Failed(
                    executionId = request.executionId,
                    status = ExecutionStatus.INFRASTRUCTURE_MISSING,
                    message = msg,
                    durationMs = System.currentTimeMillis() - startedAt
                )
            )
            return@flow
        }

        val custom = workspaceInspector(request.projectId, request.command)
        if (custom != null) {
            val (ok, output) = custom
            output.lines().forEach { line ->
                emit(
                    ExecutionStreamEvent.Output(
                        ExecutionOutputLine(
                            executionId = request.executionId,
                            stream = if (ok) ExecutionStreamType.STDOUT else ExecutionStreamType.STDERR,
                            text = line
                        )
                    )
                )
            }
            emit(
                ExecutionStreamEvent.Completed(
                    executionId = request.executionId,
                    status = if (ok) ExecutionStatus.SUCCEEDED else ExecutionStatus.FAILED,
                    exitCode = if (ok) 0 else 1,
                    durationMs = System.currentTimeMillis() - startedAt
                )
            )
            return@flow
        }

        val verb = request.command.trim().split(Regex("\\s+"), limit = 2).first().lowercase()
        val output = when (verb) {
            "tree" -> workspaceFs?.buildProjectTreeSummary(request.projectId) ?: "(workspace filesystem unavailable)"
            "env-check" -> buildString {
                appendLine("Configured Sandbox Execution Environments:")
                ExecutionEnvironment.entries.forEach { env ->
                    appendLine("• ${env.label}: remote runner required (${env.recommendedCpuCores} vCPU / ${env.recommendedMemoryMb} MB RAM)")
                }
            }
            else -> "Command '$verb' handled by inspector."
        }
        output.trimEnd().lines().forEach { line ->
            emit(
                ExecutionStreamEvent.Output(
                    ExecutionOutputLine(
                        executionId = request.executionId,
                        stream = ExecutionStreamType.STDOUT,
                        text = line
                    )
                )
            )
        }
        emit(
            ExecutionStreamEvent.Completed(
                executionId = request.executionId,
                status = ExecutionStatus.SUCCEEDED,
                exitCode = 0,
                durationMs = System.currentTimeMillis() - startedAt
            )
        )
    }

    override suspend fun stopExecution(executionId: String): Boolean = true
}
