package com.example.domain.model

import java.util.UUID

enum class ExecutionEnvironment(
    val label: String,
    val shortLabel: String,
    val defaultCommand: String,
    val recommendedCpuCores: Int,
    val recommendedMemoryMb: Int,
    val recommendedTimeoutSec: Int,
    val infrastructureHint: String
) {
    PYTHON(
        label = "Python 3",
        shortLabel = "Python",
        defaultCommand = "python3 main.py",
        recommendedCpuCores = 1,
        recommendedMemoryMb = 256,
        recommendedTimeoutSec = 30,
        infrastructureHint = "Isolated container runner with Python 3.11+ (gVisor/Firecracker recommended)."
    ),
    JAVASCRIPT(
        label = "JavaScript",
        shortLabel = "JS",
        defaultCommand = "node index.js",
        recommendedCpuCores = 1,
        recommendedMemoryMb = 256,
        recommendedTimeoutSec = 30,
        infrastructureHint = "Isolated container runner with Node.js LTS runtime."
    ),
    TYPESCRIPT(
        label = "TypeScript",
        shortLabel = "TS",
        defaultCommand = "npx tsx src/index.ts",
        recommendedCpuCores = 1,
        recommendedMemoryMb = 512,
        recommendedTimeoutSec = 45,
        infrastructureHint = "Isolated container runner with Node.js LTS + TypeScript/tsx toolchain."
    ),
    NODE_JS(
        label = "Node.js",
        shortLabel = "Node",
        defaultCommand = "node server.js",
        recommendedCpuCores = 1,
        recommendedMemoryMb = 512,
        recommendedTimeoutSec = 60,
        infrastructureHint = "Isolated container runner with Node.js LTS + scoped npm cache."
    ),
    JAVA(
        label = "Java (JDK)",
        shortLabel = "Java",
        defaultCommand = "java Main.java",
        recommendedCpuCores = 1,
        recommendedMemoryMb = 512,
        recommendedTimeoutSec = 45,
        infrastructureHint = "Isolated container runner with OpenJDK 17+."
    ),
    KOTLIN(
        label = "Kotlin (JVM)",
        shortLabel = "Kotlin",
        defaultCommand = "kotlinc main.kt -include-runtime -d out.jar && java -jar out.jar",
        recommendedCpuCores = 2,
        recommendedMemoryMb = 768,
        recommendedTimeoutSec = 60,
        infrastructureHint = "Isolated container runner with OpenJDK 17+ and Kotlin compiler (kotlinc)."
    ),
    GRADLE_ANDROID(
        label = "Gradle Android Build",
        shortLabel = "Gradle",
        defaultCommand = "./gradlew assembleDebug",
        recommendedCpuCores = 2,
        recommendedMemoryMb = 2048,
        recommendedTimeoutSec = 300,
        infrastructureHint = "Remote Linux build worker with JDK 17, Android SDK, Build-Tools & cached Gradle wrapper."
    ),
    UNITY(
        label = "Unity Build Workflow",
        shortLabel = "Unity",
        defaultCommand = "unity-editor -batchmode -quit -nographics -projectPath .",
        recommendedCpuCores = 4,
        recommendedMemoryMb = 4096,
        recommendedTimeoutSec = 600,
        infrastructureHint = "Dedicated Unity CI runner with licensed Unity Editor CLI and target build modules."
    ),
    UNREAL(
        label = "Unreal Engine Build",
        shortLabel = "Unreal",
        defaultCommand = "RunUAT.sh BuildCookRun -project=Project.uproject -build -cook",
        recommendedCpuCores = 4,
        recommendedMemoryMb = 8192,
        recommendedTimeoutSec = 900,
        infrastructureHint = "Dedicated Unreal Engine 5 Linux/Windows worker with UBT, UAT, and Clang toolchain."
    )
}

enum class ExecutionStatus(val label: String) {
    QUEUED("Queued"),
    AWAITING_APPROVAL("Approval Needed"),
    RUNNING("Running"),
    SUCCEEDED("Succeeded"),
    FAILED("Failed"),
    TIMED_OUT("Timed Out"),
    CANCELLED("Stopped"),
    INFRASTRUCTURE_MISSING("Runner Missing"),
    BLOCKED("Blocked");

    fun isTerminal(): Boolean = this != QUEUED && this != AWAITING_APPROVAL && this != RUNNING
}

enum class ExecutionStreamType(val prefix: String) {
    STDOUT("OUT"),
    STDERR("ERR"),
    SYSTEM("SYS")
}

enum class CommandRiskLevel(val label: String) {
    SAFE("Safe"),
    ELEVATED("Elevated"),
    DANGEROUS("Approval Required"),
    FORBIDDEN("Blocked")
}

data class SandboxLimits(
    val cpuCores: Int = 1,
    val memoryMb: Int = 512,
    val timeoutSeconds: Int = 30,
    val allowNetwork: Boolean = false,
    val readOnlyRoot: Boolean = true,
    val confinedWorkspaceOnly: Boolean = true
) {
    fun clamped(): SandboxLimits = copy(
        cpuCores = cpuCores.coerceIn(1, 8),
        memoryMb = memoryMb.coerceIn(64, 16384),
        timeoutSeconds = timeoutSeconds.coerceIn(5, 1800)
    )
}

data class CommandSafetyAssessment(
    val riskLevel: CommandRiskLevel,
    val reasons: List<String> = emptyList(),
    val normalizedCommand: String = ""
) {
    val requiresApproval: Boolean get() = riskLevel == CommandRiskLevel.DANGEROUS
    val isForbidden: Boolean get() = riskLevel == CommandRiskLevel.FORBIDDEN
}

data class ExecutionRequest(
    val executionId: String = UUID.randomUUID().toString(),
    val projectId: String,
    val environment: ExecutionEnvironment,
    val command: String,
    val limits: SandboxLimits = SandboxLimits(),
    val approvedByUser: Boolean = false
)

data class ExecutionOutputLine(
    val id: String = UUID.randomUUID().toString(),
    val executionId: String,
    val stream: ExecutionStreamType,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class ExecutionProcessInfo(
    val executionId: String,
    val projectId: String,
    val command: String,
    val environment: ExecutionEnvironment,
    val providerId: String,
    val providerName: String,
    val status: ExecutionStatus,
    val limits: SandboxLimits,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null,
    val exitCode: Int? = null,
    val durationMs: Long = 0L,
    val statusNote: String = ""
)

data class PendingCommandApproval(
    val request: ExecutionRequest,
    val assessment: CommandSafetyAssessment
)

data class ProviderCapabilityReport(
    val providerId: String,
    val providerName: String,
    val isReachable: Boolean,
    val isolationMode: String,
    val supportedEnvironments: Set<ExecutionEnvironment>,
    val missingInfrastructureByEnv: Map<ExecutionEnvironment, String> = emptyMap(),
    val message: String,
    val latencyMs: Long = 0L,
    val checkedAt: Long = System.currentTimeMillis()
)

data class ExecutionHistoryRecord(
    val id: String,
    val projectId: String,
    val environment: ExecutionEnvironment,
    val command: String,
    val providerId: String,
    val providerName: String,
    val status: ExecutionStatus,
    val exitCode: Int?,
    val stdoutSnippet: String,
    val stderrSnippet: String,
    val errorMessage: String,
    val cpuCores: Int,
    val memoryMb: Int,
    val timeoutSeconds: Int,
    val networkAllowed: Boolean,
    val durationMs: Long,
    val startedAt: Long,
    val finishedAt: Long?
)

/**
 * Security validator & secret redactor for terminal commands and streamed output.
 * Prevents path traversal, unauthorized network access, forbidden destructive operations,
 * and ensures dangerous commands always pause for explicit user approval.
 */
object CommandSecurityGuard {
    private const val MAX_COMMAND_LENGTH = 1024

    private val forbiddenPatterns = listOf(
        Regex("""\brm\s+-[a-z]*r[a-z]*f?[a-z]*\s+/(\s|$|\*)""") to "Deleting system root filesystem is strictly prohibited.",
        Regex("""\bmkfs(\.[a-z0-9]+)?\b""") to "Disk formatting commands are blocked.",
        Regex("""\bdd\s+.*\bof=/dev/""") to "Raw block device writes are blocked.",
        Regex(""":\(\)\s*\{\s*:\|:&\s*\}\s*;?\s*:""") to "Fork bomb pattern detected and blocked.",
        Regex("""\bchmod\s+(-R\s+)?777\s+/(\s|$)""") to "Recursive permission wipe on root is blocked.",
        Regex("""\b(shutdown|reboot|halt|poweroff)\b""") to "Host power control commands are blocked.",
        Regex("""(/data/data/|debug\.keystore|release\.keystore|/etc/shadow)""") to "Direct access to protected system/signing paths is blocked."
    )

    private val dangerousPatterns = listOf(
        Regex("""\brm\s+(-[a-z]*r|-[a-z]*f|--recursive|--force)""") to "Recursive or forced file deletion requires confirmation.",
        Regex("""\bsudo\b|\bsu\s+""") to "Privilege escalation requires confirmation.",
        Regex("""\bgit\s+(push\s+.*--force|push\s+-f|reset\s+--hard|clean\s+-[a-z]*f)""") to "Destructive git history/worktree command requires confirmation.",
        Regex("""\b(chmod|chown)\b""") to "File permission/ownership modification requires confirmation.",
        Regex("""\b(kill\s+-9|pkill|killall)\b""") to "Force-stopping processes requires confirmation.",
        Regex("""\b(pip3?\s+install|npm\s+install|yarn\s+add|pnpm\s+add|apt(-get)?\s+install|brew\s+install)\b""") to "Package installation modifies dependencies and accesses registries.",
        Regex("""\b(docker|podman|kubectl)\b""") to "Container/orchestrator control command requires confirmation.",
        Regex("""\b(printenv|\benv\b)""") to "Environment variable dump could expose secrets.",
        Regex("""\b(eval|exec)\s+""") to "Dynamic shell evaluation requires confirmation."
    )

    private val networkPatterns = listOf(
        Regex("""\b(curl|wget|nc|netcat|ssh|scp|rsync|ftp|telnet|ping)\b""") to "Outbound network utility detected.",
        Regex("""https?://[^\s'"]+""") to "External HTTP/HTTPS URL reference detected."
    )

    private val pathEscapePatterns = listOf(
        Regex("""(^|[\s'":=])\.\./""") to "Parent directory traversal ('../') escapes workspace sandbox.",
        Regex("""(^|[\s'":=])/(etc|var|usr|root|proc|sys|dev|boot)/""") to "Absolute system path escapes workspace sandbox."
    )

    private val secretRedactionPatterns = listOf(
        Regex("""AIza[0-9A-Za-z_\-]{20,}""") to "[REDACTED_API_KEY]",
        Regex("""sk-[0-9A-Za-z_\-]{20,}""") to "[REDACTED_SECRET]",
        Regex("""ghp_[0-9A-Za-z]{20,}""") to "[REDACTED_TOKEN]",
        Regex("""(?i)Bearer\s+[A-Za-z0-9\-._~+/]+=*""") to "Bearer [REDACTED]"
    )

    fun assess(rawCommand: String, limits: SandboxLimits): CommandSafetyAssessment {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) {
            return CommandSafetyAssessment(CommandRiskLevel.FORBIDDEN, listOf("Command cannot be empty."), "")
        }
        if (trimmed.length > MAX_COMMAND_LENGTH) {
            return CommandSafetyAssessment(
                CommandRiskLevel.FORBIDDEN,
                listOf("Command exceeds maximum safe length ($MAX_COMMAND_LENGTH chars)."),
                trimmed.take(MAX_COMMAND_LENGTH)
            )
        }
        if (trimmed.any { it == '\u0000' || (it.code < 0x20 && it != '\t') }) {
            return CommandSafetyAssessment(
                CommandRiskLevel.FORBIDDEN,
                listOf("Control characters and newlines inside commands are blocked."),
                trimmed
            )
        }

        val forbiddenReasons = forbiddenPatterns.mapNotNull { (regex, msg) -> if (regex.containsMatchIn(trimmed)) msg else null }
        if (forbiddenReasons.isNotEmpty()) {
            return CommandSafetyAssessment(CommandRiskLevel.FORBIDDEN, forbiddenReasons, trimmed)
        }

        val reasons = mutableListOf<String>()
        var isDangerous = false

        if (limits.confinedWorkspaceOnly) {
            pathEscapePatterns.forEach { (regex, msg) ->
                if (regex.containsMatchIn(trimmed)) {
                    return CommandSafetyAssessment(CommandRiskLevel.FORBIDDEN, listOf(msg), trimmed)
                }
            }
        }

        dangerousPatterns.forEach { (regex, msg) ->
            if (regex.containsMatchIn(trimmed)) {
                isDangerous = true
                reasons.add(msg)
            }
        }

        val touchesNetwork = networkPatterns.any { (regex, _) -> regex.containsMatchIn(trimmed) }
        if (touchesNetwork && !limits.allowNetwork) {
            isDangerous = true
            reasons.add("Network access is disabled by sandbox policy. Enable Network or approve this command carefully.")
        }

        val hasChain = Regex("""(\|\||&&|\||;|\$\(|`)""").containsMatchIn(trimmed)
        val risk = when {
            isDangerous -> CommandRiskLevel.DANGEROUS
            hasChain -> {
                reasons.add("Chained or piped shell operators detected.")
                CommandRiskLevel.ELEVATED
            }
            else -> CommandRiskLevel.SAFE
        }

        return CommandSafetyAssessment(
            riskLevel = risk,
            reasons = reasons.distinct(),
            normalizedCommand = trimmed
        )
    }

    fun redactSecrets(output: String): String {
        var sanitized = output
        secretRedactionPatterns.forEach { (regex, replacement) ->
            sanitized = regex.replace(sanitized, replacement)
        }
        return sanitized
    }
}
