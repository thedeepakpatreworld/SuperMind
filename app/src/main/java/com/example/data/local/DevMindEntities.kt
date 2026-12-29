package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String,
    val type: String, // ProjectType.name
    val stack: String,
    val architectureSummary: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "project_files",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["projectId", "path"], unique = true)
    ]
)
data class ProjectFileEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val path: String, // e.g., "src/main/App.kt"
    val language: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_sessions",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ChatSessionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val title: String = "New Chat",
    val chatMode: String = "CODING_ASSISTANT", // ChatMode.name
    val defaultAgentRole: String = "ARCHITECT", // AgentRole.name
    val messageCount: Int = 0,
    val lastMessagePreview: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["sessionId"])
    ]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val sessionId: String = "",
    val role: String, // "user", "model", "system"
    val agentRole: String, // AgentRole.name
    val providerUsed: String, // e.g. "Firebase Gemini (gemini-4-hydrogen)"
    val content: String,
    val attachmentSummary: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "terminal_logs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class TerminalLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val level: String, // LogLevel.name
    val source: String, // e.g., "Architect", "StaticAnalyzer", "Ollama", "Export"
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "project_memories",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class MemoryItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val category: String, // "Architecture", "Constraint", "API", "Convention", "Decision"
    val content: String,
    val isPinned: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String, // e.g., "Mobile", "Web", "Backend", "Games", "AI", "Spatial", "Design", "Data", "Quality", "Security", "Performance", "Custom"
    val description: String,
    val instructions: String, // Compact summary / legacy prompt body (synced to Firestore <= 2000 chars)
    val isEnabled: Boolean = false,
    val isBuiltIn: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val roleAndExpertise: String = "",
    val technologyKnowledge: String = "",
    val architectureGuidelines: String = "",
    val developmentWorkflow: String = "",
    val codingStandards: String = "",
    val bestPractices: String = "",
    val testingProcedures: String = "",
    val debuggingProcedures: String = "",
    val commonMistakes: String = "",
    val qualityChecklist: String = "",
    val matchedProjectTypes: String = "", // Comma-separated ProjectType.name values for auto-loading
    val keywords: String = "", // Comma-separated trigger keywords for search & auto-routing
    val version: String = "1.0.0"
)

@Entity(tableName = "model_configs")
data class ModelConfigEntity(
    @PrimaryKey val id: String,
    val providerType: String, // Wire type: FIREBASE_GEMINI | OLLAMA_LOCAL | CUSTOM_BACKEND (firestore.rules compatible)
    val displayName: String,
    val endpointUrl: String, // empty for Firebase AI Logic
    val modelName: String,
    val isActive: Boolean = false,
    val lastStatus: String = "Not tested",
    val lastCheckedAt: Long = 0L,
    val category: String = "CLOUD_AI", // ModelCategory.name
    val adapter: String = "FIREBASE_GEMINI", // ProviderAdapter.name
    val contextWindowTokens: Int = 32_768,
    val supportsVision: Boolean = false,
    val supportsCoding: Boolean = true,
    val supportsStreaming: Boolean = true,
    val isFreeTier: Boolean = true,
    val isOpenWeight: Boolean = false,
    val isBuiltIn: Boolean = false,
    val requiresAuth: Boolean = false,
    val lastLatencyMs: Long = 0L,
    val availabilityState: String = "NOT_TESTED" // ModelAvailabilityState.name
)

@Entity(
    tableName = "agent_tasks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class AgentTaskEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val agentRole: String,
    val title: String,
    val status: String, // PENDING, RUNNING, DONE, FAILED
    val detail: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "project_versions",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ProjectVersionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val versionNumber: Int,
    val summary: String,
    val fileCount: Int,
    val changeSource: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Persistent offline-first sync queue storing pending mutations
 * to flush into Cloud Firestore whenever connectivity is restored.
 */
@Entity(
    tableName = "pending_sync_ops",
    indices = [Index(value = ["entityType", "entityId"], unique = true)]
)
data class PendingSyncEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val entityType: String, // PROJECT, CONVERSATION, MESSAGE, AGENT_TASK, SKILL, MODEL_SETTING, PROJECT_VERSION, USER_PREFS
    val entityId: String,
    val operation: String, // UPSERT, DELETE
    val createdAt: Long = System.currentTimeMillis(),
    val attempts: Int = 0,
    val lastError: String = ""
)

@Entity(
    tableName = "orchestration_tasks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["runId"])
    ]
)
data class OrchestrationTaskEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val runId: String,
    val agentId: String,
    val title: String,
    val description: String,
    val status: String, // OrchestrationTaskStatus.name
    val dependsOnCsv: String = "",
    val targetFilePath: String = "",
    val riskLevel: String = "LOW",
    val requiresApproval: Boolean = false,
    val isCodeTask: Boolean = false,
    val outputSummary: String = "",
    val errorMessage: String = "",
    val retryCount: Int = 0,
    val maxRetries: Int = 2,
    val providerUsed: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "agent_messages",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["runId"])
    ]
)
data class AgentMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val runId: String,
    val fromAgentId: String,
    val toAgentId: String,
    val taskId: String = "",
    val kind: String, // AgentMessageKind.name
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "file_versions",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["projectId", "path"])
    ]
)
data class FileVersionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val path: String,
    val versionNumber: Int,
    val content: String,
    val changeSource: String,
    val summary: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pending_code_changes",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["runId"])
    ]
)
data class PendingCodeChangeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val runId: String,
    val projectId: String,
    val operation: String, // ChangeOperation.name
    val path: String,
    val targetPath: String = "",
    val proposedContent: String = "",
    val previousContent: String = "",
    val diffText: String = "",
    val rationale: String = "",
    val agentId: String = "main_assistant",
    val status: String = "PENDING_REVIEW", // ChangeStatus.name
    val verifiedOnDisk: Boolean = false,
    val errorMessage: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "workspace_folders",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["projectId", "path"], unique = true)
    ]
)
data class WorkspaceFolderEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val path: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "execution_records",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["startedAt"])
    ]
)
data class ExecutionRecordEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val environment: String,
    val command: String,
    val providerId: String,
    val providerName: String,
    val status: String,
    val exitCode: Int? = null,
    val stdoutSnippet: String = "",
    val stderrSnippet: String = "",
    val errorMessage: String = "",
    val cpuCores: Int = 1,
    val memoryMb: Int = 512,
    val timeoutSeconds: Int = 30,
    val networkAllowed: Boolean = false,
    val durationMs: Long = 0L,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null
)
