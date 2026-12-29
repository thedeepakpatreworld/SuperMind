package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.data.analysis.StaticCodeAnalyzer
import com.example.data.cloud.SyncEntityType
import com.example.data.export.ProjectExporter
import com.example.data.local.AgentTaskEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.DevMindDatabase
import com.example.data.local.MemoryItemEntity
import com.example.data.local.ModelConfigEntity
import com.example.data.local.PendingSyncEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.SkillEntity
import com.example.data.local.TerminalLogEntity
import com.example.data.local.WorkspaceDefaults
import com.example.data.remote.HybridAiRouter
import com.example.data.local.AgentMessageEntity
import com.example.data.local.OrchestrationTaskEntity
import com.example.domain.model.AgentMessage
import com.example.domain.model.AgentMessageKind
import com.example.domain.model.AgentRole
import com.example.domain.model.AutonomousBuildPlan
import com.example.domain.model.ChatMode
import com.example.domain.model.ConnectionHealth
import com.example.domain.model.DebugIssue
import com.example.domain.model.GeneratedFileSpec
import com.example.domain.model.LogLevel
import com.example.domain.model.ModelAvailabilityState
import com.example.domain.model.OrchestrationPlanParser
import com.example.domain.model.OrchestrationTask
import com.example.domain.model.OrchestrationTaskStatus
import com.example.domain.model.ProjectType
import com.example.domain.model.RiskLevel
import com.example.domain.model.SkillAutoRouter
import com.example.domain.model.SkillResolutionResult
import com.example.domain.model.SmartContextBuilder
import com.example.domain.model.SpecialistAgent
import com.example.data.local.FileVersionEntity
import com.example.data.local.PendingCodeChangeEntity
import com.example.data.local.WorkspaceFolderEntity
import com.example.data.workspace.WorkspaceFilesystem
import com.example.domain.model.ChangeOperation
import com.example.domain.model.ChangeStatus
import com.example.domain.model.CodeSearchHit
import com.example.domain.model.DependencyInspector
import com.example.domain.model.DependencyItem
import com.example.domain.model.FileChangeProposal
import com.example.domain.model.FileVersionSnapshot
import com.example.domain.model.detectLanguageFromPath
import com.example.data.local.ExecutionRecordEntity
import com.example.domain.model.ExecutionEnvironment
import com.example.domain.model.ExecutionHistoryRecord
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.toAgentPromptBlock
import com.example.domain.model.toCloudCompactInstructions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class DevMindRepository(
    private val database: DevMindDatabase,
    private val aiRouter: HybridAiRouter,
    private val workspaceFs: WorkspaceFilesystem? = null
) {
    val projects: Flow<List<ProjectEntity>> = database.projectDao().observeAll()
    val allFiles: Flow<List<ProjectFileEntity>> = database.fileDao().observeAllFiles()
    val recentLogs: Flow<List<TerminalLogEntity>> = database.terminalDao().observeRecentAll()
    val totalMessageCount: Flow<Int> = database.chatDao().observeTotalCount()
    val skills: Flow<List<SkillEntity>> = database.skillDao().observeAll()
    val modelConfigs: Flow<List<ModelConfigEntity>> = database.modelConfigDao().observeAll()
    val activeModelConfig: Flow<ModelConfigEntity?> = database.modelConfigDao().observeActive()
    val agentTasks: Flow<List<AgentTaskEntity>> = database.agentTaskDao().observeAllRecent()
    val projectVersions: Flow<List<ProjectVersionEntity>> = database.projectVersionDao().observeAllRecent()
    val pendingSyncCount: Flow<Int> = database.pendingSyncDao().observePendingCount()

    private suspend fun queueSync(entityType: String, entityId: String, operation: String = "UPSERT") {
        database.pendingSyncDao().enqueue(
            PendingSyncEntity(entityType = entityType, entityId = entityId, operation = operation)
        )
    }

    suspend fun ensureDefaultsInitialized() {
        // Insert all missing built-in skills cleanly without overwriting user-enabled toggles
        database.skillDao().insertAll(WorkspaceDefaults.builtInSkills)
        // Upgrade any legacy built-in skill rows whose structured sections are still empty
        for (template in WorkspaceDefaults.builtInSkills) {
            val existing = database.skillDao().getById(template.id)
            if (existing != null && existing.isBuiltIn && existing.roleAndExpertise.isBlank()) {
                database.skillDao().upsert(template.copy(isEnabled = existing.isEnabled))
            }
        }
        if (database.modelConfigDao().count() == 0) {
            database.modelConfigDao().insertAll(WorkspaceDefaults.defaultModelConfigs)
        }
    }

    fun observeProject(projectId: String): Flow<ProjectEntity?> = database.projectDao().observeById(projectId)
    fun observeFiles(projectId: String): Flow<List<ProjectFileEntity>> = database.fileDao().observeByProject(projectId)
    fun observeSessions(projectId: String): Flow<List<ChatSessionEntity>> = database.chatSessionDao().observeByProject(projectId)
    fun observeMessages(projectId: String): Flow<List<ChatMessageEntity>> = database.chatDao().observeByProject(projectId)
    fun observeSessionMessages(sessionId: String): Flow<List<ChatMessageEntity>> = database.chatDao().observeBySession(sessionId)
    fun observeTerminalLogs(projectId: String): Flow<List<TerminalLogEntity>> = database.terminalDao().observeByProject(projectId)
    fun observeMemories(projectId: String): Flow<List<MemoryItemEntity>> = database.memoryDao().observeByProject(projectId)
    fun observeVersionsForProject(projectId: String): Flow<List<ProjectVersionEntity>> =
        database.projectVersionDao().observeByProject(projectId)

    fun observeOrchestrationTasks(projectId: String): Flow<List<OrchestrationTask>> =
        database.orchestrationDao().observeTasksByProject(projectId).map { list ->
            list.map { it.toDomain() }
        }

    fun observeAgentMessages(projectId: String): Flow<List<AgentMessage>> =
        database.orchestrationDao().observeMessagesByProject(projectId).map { list ->
            list.map { it.toDomain() }
        }

    fun observeFileVersions(projectId: String): Flow<List<FileVersionSnapshot>> =
        database.codingEngineDao().observeVersionsForProject(projectId).map { list ->
            list.map { it.toDomain() }
        }

    fun observePendingCodeChanges(projectId: String): Flow<List<FileChangeProposal>> =
        database.codingEngineDao().observeChangesForProject(projectId).map { list ->
            list.map { it.toDomain() }
        }

    fun observeWorkspaceFolders(projectId: String): Flow<List<String>> =
        database.codingEngineDao().observeFolders(projectId).map { list ->
            list.map { it.path }
        }

    suspend fun getProject(projectId: String): ProjectEntity? = database.projectDao().getById(projectId)
    suspend fun getFiles(projectId: String): List<ProjectFileEntity> = database.fileDao().getByProject(projectId)
    suspend fun getMessages(projectId: String): List<ChatMessageEntity> = database.chatDao().getByProject(projectId)
    suspend fun getSessionMessages(sessionId: String): List<ChatMessageEntity> = database.chatDao().getBySession(sessionId)
    suspend fun getSessions(projectId: String): List<ChatSessionEntity> = database.chatSessionDao().getByProject(projectId)
    suspend fun getActiveModel(): ModelConfigEntity {
        ensureDefaultsInitialized()
        return database.modelConfigDao().getActive() ?: WorkspaceDefaults.defaultModelConfigs.first()
    }

    suspend fun createProject(
        name: String,
        description: String,
        type: ProjectType,
        stackOverride: String? = null
    ): ProjectEntity {
        val project = ProjectEntity(
            name = name.trim(),
            description = description.trim(),
            type = type.name,
            stack = stackOverride?.trim().takeUnless { it.isNullOrBlank() } ?: type.defaultStack
        )
        database.projectDao().upsert(project)
        queueSync(SyncEntityType.PROJECT, project.id)
        createProjectVersion(project.id, "Initial ${type.displayName} workspace created", "User")
        logTerminal(
            project.id,
            LogLevel.INFO,
            "Workspace",
            "Created ${type.displayName} project '${project.name}' (${project.stack})."
        )
        return project
    }

    suspend fun updateProjectArchitecture(projectId: String, summary: String) {
        database.projectDao().updateArchitecture(projectId, summary.take(1500))
        queueSync(SyncEntityType.PROJECT, projectId)
    }

    suspend fun deleteProject(projectId: String) {
        withContext(Dispatchers.IO) {
            runCatching { workspaceFs?.deleteProjectWorkspace(projectId) }
        }
        database.projectDao().deleteById(projectId)
        queueSync(SyncEntityType.PROJECT, projectId, "DELETE")
    }

    suspend fun saveFile(
        projectId: String,
        path: String,
        content: String,
        language: String? = null,
        changeSource: String = "Editor",
        versionSummary: String = ""
    ): ProjectFileEntity {
        val normalizedPath = OrchestrationPlanParser.sanitizeWorkspacePath(path)
        if (normalizedPath.isBlank()) {
            throw SecurityException("Unsafe workspace path rejected: '$path'")
        }
        // Write to sandboxed real filesystem first & verify existence before recording metadata
        if (workspaceFs != null) {
            withContext(Dispatchers.IO) {
                workspaceFs.writeFile(projectId, normalizedPath, content)
            }
        }
        val existing = database.fileDao().getByPath(projectId, normalizedPath)
        val file = ProjectFileEntity(
            id = existing?.id ?: java.util.UUID.randomUUID().toString(),
            projectId = projectId,
            path = normalizedPath,
            language = language ?: detectLanguageFromPath(normalizedPath),
            content = content,
            updatedAt = System.currentTimeMillis()
        )
        database.fileDao().upsert(file)
        database.projectDao().touch(projectId)

        // Track explicit parent folder & version snapshot when content changed or file is new
        val parentDir = normalizedPath.substringBeforeLast('/', "")
        if (parentDir.isNotBlank()) {
            database.codingEngineDao().insertFolder(
                WorkspaceFolderEntity(projectId = projectId, path = parentDir)
            )
        }
        if (existing == null || existing.content != content) {
            val nextVer = database.codingEngineDao().getMaxFileVersion(projectId, normalizedPath) + 1
            val summary = versionSummary.ifBlank {
                if (existing == null) "Created file (${content.lines().size} lines)" else "Updated file (${content.lines().size} lines)"
            }
            database.codingEngineDao().insertFileVersion(
                FileVersionEntity(
                    projectId = projectId,
                    path = normalizedPath,
                    versionNumber = nextVer,
                    content = content,
                    changeSource = changeSource,
                    summary = summary
                )
            )
        }
        queueSync(SyncEntityType.PROJECT, projectId)
        return file
    }

    suspend fun deleteFile(projectId: String, file: ProjectFileEntity) {
        if (workspaceFs != null) {
            withContext(Dispatchers.IO) {
                workspaceFs.deleteFile(projectId, file.path)
            }
        }
        database.fileDao().deleteById(file.id)
        queueSync(SyncEntityType.PROJECT, projectId)
        logTerminal(projectId, LogLevel.WARN, "FileSystem", "Deleted ${file.path}")
    }

    suspend fun ensureDefaultSession(
        projectId: String,
        chatMode: ChatMode = ChatMode.CODING_ASSISTANT,
        agentRole: AgentRole = AgentRole.ARCHITECT
    ): ChatSessionEntity {
        val existing = database.chatSessionDao().getByProject(projectId)
        if (existing.isNotEmpty()) return existing.first()
        val defaultSession = ChatSessionEntity(
            id = "session_$projectId",
            projectId = projectId,
            title = "Main Session",
            chatMode = chatMode.name,
            defaultAgentRole = agentRole.name
        )
        database.chatSessionDao().upsert(defaultSession)
        queueSync(SyncEntityType.CONVERSATION, defaultSession.id)
        return defaultSession
    }

    suspend fun createChatSession(
        projectId: String,
        title: String = "New Chat",
        chatMode: ChatMode = ChatMode.CODING_ASSISTANT,
        agentRole: AgentRole = AgentRole.ARCHITECT
    ): ChatSessionEntity {
        val session = ChatSessionEntity(
            projectId = projectId,
            title = title.trim().ifBlank { "New Chat" }.take(80),
            chatMode = chatMode.name,
            defaultAgentRole = agentRole.name
        )
        database.chatSessionDao().upsert(session)
        queueSync(SyncEntityType.CONVERSATION, session.id)
        return session
    }

    suspend fun renameChatSession(sessionId: String, newTitle: String) {
        val clean = newTitle.trim().ifBlank { "Untitled Chat" }.take(80)
        database.chatSessionDao().rename(sessionId, clean)
        queueSync(SyncEntityType.CONVERSATION, sessionId)
    }

    suspend fun updateSessionChatMode(sessionId: String, chatMode: ChatMode) {
        database.chatSessionDao().updateMode(sessionId, chatMode.name)
        queueSync(SyncEntityType.CONVERSATION, sessionId)
    }

    suspend fun updateSessionAgentRole(sessionId: String, role: AgentRole) {
        database.chatSessionDao().updateAgentRole(sessionId, role.name)
        queueSync(SyncEntityType.CONVERSATION, sessionId)
    }

    suspend fun deleteChatSession(sessionId: String) {
        database.chatDao().clearSession(sessionId)
        database.chatSessionDao().deleteById(sessionId)
    }

    suspend fun appendMessage(
        projectId: String,
        role: String,
        agentRole: AgentRole,
        providerUsed: String,
        content: String,
        sessionId: String = "",
        attachmentSummary: String = ""
    ): ChatMessageEntity {
        val resolvedSessionId = sessionId.ifBlank { ensureDefaultSession(projectId, agentRole = agentRole).id }
        val msg = ChatMessageEntity(
            projectId = projectId,
            sessionId = resolvedSessionId,
            role = role,
            agentRole = agentRole.name,
            providerUsed = providerUsed,
            content = content,
            attachmentSummary = attachmentSummary
        )
        database.chatDao().insert(msg)
        database.projectDao().touch(projectId)

        // Refresh session metadata and auto-title on first user message
        val session = database.chatSessionDao().getById(resolvedSessionId)
        val total = database.chatDao().countBySession(resolvedSessionId)
        if (session != null && role == "user" && total == 1 && (session.title == "New Chat" || session.title == "Main Session")) {
            val autoTitle = content.lineSequence().firstOrNull().orEmpty()
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(44)
                .ifBlank { session.title }
            database.chatSessionDao().rename(resolvedSessionId, autoTitle)
        }
        database.chatSessionDao().updateSummary(
            sessionId = resolvedSessionId,
            count = total,
            preview = content.replace(Regex("\\s+"), " ").trim().take(120)
        )

        queueSync(SyncEntityType.MESSAGE, msg.id)
        queueSync(SyncEntityType.CONVERSATION, resolvedSessionId)
        return msg
    }

    suspend fun deleteMessageById(messageId: String, sessionId: String) {
        database.chatDao().deleteById(messageId)
        val remaining = database.chatDao().getBySession(sessionId)
        database.chatSessionDao().updateSummary(
            sessionId = sessionId,
            count = remaining.size,
            preview = remaining.lastOrNull()?.content?.replace(Regex("\\s+"), " ")?.trim()?.take(120).orEmpty()
        )
    }

    suspend fun clearSessionChat(sessionId: String) {
        database.chatDao().clearSession(sessionId)
        database.chatSessionDao().updateSummary(sessionId = sessionId, count = 0, preview = "")
        queueSync(SyncEntityType.CONVERSATION, sessionId)
    }

    suspend fun clearChat(projectId: String) {
        database.chatDao().clearProject(projectId)
    }

    suspend fun recordAgentTask(
        projectId: String,
        agentRole: AgentRole,
        title: String,
        status: String,
        detail: String = ""
    ): AgentTaskEntity {
        val task = AgentTaskEntity(
            projectId = projectId,
            agentRole = agentRole.name,
            title = title,
            status = status,
            detail = detail
        )
        database.agentTaskDao().upsert(task)
        queueSync(SyncEntityType.AGENT_TASK, task.id)
        return task
    }

    suspend fun createProjectVersion(
        projectId: String,
        summary: String,
        changeSource: String
    ): ProjectVersionEntity {
        val nextNum = database.projectVersionDao().getMaxVersionNumber(projectId) + 1
        val fileCount = database.fileDao().getFileCount(projectId)
        val version = ProjectVersionEntity(
            projectId = projectId,
            versionNumber = nextNum,
            summary = summary,
            fileCount = fileCount,
            changeSource = changeSource
        )
        database.projectVersionDao().insert(version)
        queueSync(SyncEntityType.PROJECT_VERSION, version.id)
        queueSync(SyncEntityType.PROJECT, projectId)
        return version
    }

    suspend fun logTerminal(projectId: String, level: LogLevel, source: String, message: String) {
        database.terminalDao().insert(
            TerminalLogEntity(
                projectId = projectId,
                level = level.name,
                source = source,
                message = message
            )
        )
    }

    suspend fun clearTerminal(projectId: String) {
        database.terminalDao().clearProject(projectId)
    }

    suspend fun addMemory(projectId: String, category: String, content: String) {
        database.memoryDao().upsert(
            MemoryItemEntity(
                projectId = projectId,
                category = category.trim().ifEmpty { "Decision" },
                content = content.trim(),
                isPinned = true
            )
        )
        logTerminal(projectId, LogLevel.INFO, "Memory", "Stored [$category] memory item.")
    }

    suspend fun toggleMemoryPin(id: String, pinned: Boolean) {
        database.memoryDao().setPinned(id, pinned)
    }

    suspend fun deleteMemory(id: String) {
        database.memoryDao().deleteById(id)
    }

    suspend fun toggleSkill(skillId: String, enabled: Boolean) {
        database.skillDao().setEnabled(skillId, enabled)
        queueSync(SyncEntityType.SKILL, skillId)
    }

    suspend fun addCustomSkill(name: String, category: String, description: String, instructions: String) {
        val cleanName = name.trim().take(100)
        val cleanInstr = instructions.trim().ifBlank { "Custom instructions for $cleanName." }.take(1950)
        val entity = SkillEntity(
            name = cleanName,
            category = category.trim().ifEmpty { "Custom" }.take(48),
            description = description.trim().take(300),
            instructions = cleanInstr,
            isEnabled = true,
            isBuiltIn = false
        )
        database.skillDao().upsert(entity)
        queueSync(SyncEntityType.SKILL, entity.id)
    }

    suspend fun upsertStructuredSkill(skill: SkillEntity) {
        val clean = skill.copy(
            name = skill.name.trim().take(100),
            category = skill.category.trim().ifEmpty { "Custom" }.take(48),
            description = skill.description.trim().take(300),
            instructions = skill.toCloudCompactInstructions(),
            updatedAt = System.currentTimeMillis()
        )
        database.skillDao().upsert(clean)
        queueSync(SyncEntityType.SKILL, clean.id)
    }

    suspend fun importSkills(skills: List<SkillEntity>): Int {
        var count = 0
        for (skill in skills) {
            val clean = skill.copy(
                isBuiltIn = false,
                instructions = skill.toCloudCompactInstructions(),
                updatedAt = System.currentTimeMillis()
            )
            database.skillDao().upsert(clean)
            queueSync(SyncEntityType.SKILL, clean.id)
            count++
        }
        return count
    }

    suspend fun deleteCustomSkill(skillId: String) {
        database.skillDao().deleteCustomById(skillId)
        queueSync(SyncEntityType.SKILL, skillId, "DELETE")
    }

    suspend fun addModelConfig(config: ModelConfigEntity) {
        database.modelConfigDao().upsert(config)
        queueSync(SyncEntityType.MODEL_SETTING, config.id)
    }

    suspend fun removeModelConfig(configId: String) {
        val target = database.modelConfigDao().getById(configId) ?: return
        database.modelConfigDao().deleteById(configId)
        if (target.isActive) {
            val fallback = database.modelConfigDao().getAll().firstOrNull {
                ModelAvailabilityState.fromName(it.availabilityState).isUsable()
            } ?: database.modelConfigDao().getAll().firstOrNull()
            if (fallback != null) {
                database.modelConfigDao().setActive(fallback.id)
            }
        }
    }

    suspend fun setActiveModel(configId: String) {
        database.modelConfigDao().setActive(configId)
        database.modelConfigDao().getAll().forEach { cfg ->
            queueSync(SyncEntityType.MODEL_SETTING, cfg.id)
        }
    }

    suspend fun updateModelConfig(config: ModelConfigEntity) {
        database.modelConfigDao().update(config)
        queueSync(SyncEntityType.MODEL_SETTING, config.id)
    }

    suspend fun testModelConnection(config: ModelConfigEntity): ConnectionHealth {
        val result = aiRouter.testConnection(config)
        val availability = when {
            result.isReachable && config.adapter == "FIREBASE_GEMINI" -> ModelAvailabilityState.READY
            result.isReachable -> ModelAvailabilityState.ONLINE
            result.message.contains("auth", ignoreCase = true) ||
                result.message.contains("401") ||
                result.message.contains("403") -> ModelAvailabilityState.NEEDS_AUTH
            else -> ModelAvailabilityState.OFFLINE
        }
        val statusText = if (result.isReachable) {
            if (result.latencyMs > 0) "${result.message} (${result.latencyMs}ms)" else result.message
        } else {
            result.message
        }
        val updated = config.copy(
            lastStatus = statusText.take(240),
            lastCheckedAt = System.currentTimeMillis(),
            lastLatencyMs = result.latencyMs,
            availabilityState = availability.name
        )
        database.modelConfigDao().update(updated)
        queueSync(SyncEntityType.MODEL_SETTING, updated.id)
        return result
    }

    suspend fun resolveSkillsForProject(
        projectId: String,
        agentRole: AgentRole? = null,
        promptText: String = "",
        autoLoadEnabled: Boolean = true
    ): SkillResolutionResult {
        val project = database.projectDao().getById(projectId)
        val files = database.fileDao().getByProject(projectId)
        val allSkills = database.skillDao().getAll()
        return SkillAutoRouter.resolve(
            allSkills = allSkills,
            projectType = project?.let { ProjectType.fromName(it.type) },
            projectStack = "${project?.stack.orEmpty()} ${project?.description.orEmpty()}",
            filePaths = files.map { it.path },
            agentRole = agentRole,
            promptText = promptText,
            autoLoadEnabled = autoLoadEnabled
        )
    }

    suspend fun buildSystemPrompt(
        projectId: String,
        agentRole: AgentRole,
        chatMode: ChatMode = ChatMode.CODING_ASSISTANT,
        omittedHistoryCount: Int = 0,
        userPromptHint: String = "",
        autoLoadSkills: Boolean = true
    ): String {
        val project = database.projectDao().getById(projectId)
        val files = database.fileDao().getByProject(projectId)
        val memories = database.memoryDao().getPinnedForProject(projectId)
        val skillResolution = SkillAutoRouter.resolve(
            allSkills = database.skillDao().getAll(),
            projectType = project?.let { ProjectType.fromName(it.type) },
            projectStack = "${project?.stack.orEmpty()} ${project?.description.orEmpty()}",
            filePaths = files.map { it.path },
            agentRole = agentRole,
            promptText = userPromptHint,
            autoLoadEnabled = autoLoadSkills
        )

        return buildString {
            appendLine(chatMode.systemDirective)
            appendLine()
            appendLine("ACTIVE AGENT SPECIALIZATION (${agentRole.displayName}):")
            appendLine(agentRole.systemDirective)
            if (omittedHistoryCount > 0) {
                appendLine()
                appendLine("CONTEXT NOTE: $omittedHistoryCount earlier message(s) in this session were trimmed automatically to stay within the active context budget. Rely on the project context, memories, and recent turns below.")
            }
            if (project != null) {
                val type = ProjectType.fromName(project.type)
                appendLine()
                appendLine("ACTIVE PROJECT CONTEXT:")
                appendLine("- Name: ${project.name}")
                appendLine("- Type: ${type.displayName}")
                appendLine("- Stack: ${project.stack}")
                appendLine("- Goal: ${project.description}")
                if (project.architectureSummary.isNotBlank()) {
                    appendLine("- Architecture: ${project.architectureSummary}")
                }
                if (files.isNotEmpty()) {
                    appendLine("- Workspace Files (${files.size}): ${files.joinToString(", ") { it.path }}")
                }
            }
            if (memories.isNotEmpty()) {
                appendLine()
                appendLine("PROJECT MEMORY (always honor these decisions):")
                memories.forEach { appendLine("- [${it.category}] ${it.content}") }
            }
            if (skillResolution.selectedSkills.isNotEmpty()) {
                val useCompact = skillResolution.selectedSkills.size >= 4
                appendLine()
                appendLine("LOADED DEVELOPER SKILLS (follow AGENTS.md & quality checklists):")
                skillResolution.selectedSkills.forEach { skill ->
                    val reason = skillResolution.matchReasons[skill.id]?.let { " [$it]" }.orEmpty()
                    appendLine()
                    appendLine("${skill.toAgentPromptBlock(compact = useCompact)}$reason")
                }
            }
        }
    }

    suspend fun streamAgentChat(
        projectId: String,
        sessionId: String,
        chatMode: ChatMode,
        agentRole: AgentRole,
        userPrompt: String,
        configOverride: ModelConfigEntity? = null,
        autoLoadSkills: Boolean = true,
        historyOverride: List<ChatMessageEntity>? = null,
        attachmentBitmaps: List<Bitmap> = emptyList(),
        attachmentTexts: List<Pair<String, String>> = emptyList(),
        inlineBlobs: List<Pair<ByteArray, String>> = emptyList(),
        onToken: (text: String, providerLabel: String) -> Unit
    ): Pair<String, String> {
        val activeConfig = configOverride ?: getActiveModel()
        val rawHistory = historyOverride ?: database.chatDao().getBySession(sessionId)
        val trimmed = SmartContextBuilder.trimHistory(rawHistory)
        val systemPrompt = buildSystemPrompt(
            projectId = projectId,
            agentRole = agentRole,
            chatMode = chatMode,
            omittedHistoryCount = trimmed.omittedCount,
            userPromptHint = userPrompt,
            autoLoadSkills = autoLoadSkills
        )
        return aiRouter.streamChat(
            config = activeConfig,
            systemInstruction = systemPrompt,
            history = rawHistory,
            prompt = userPrompt,
            attachmentBitmaps = attachmentBitmaps,
            attachmentTexts = attachmentTexts,
            inlineBlobs = inlineBlobs,
            onToken = onToken
        )
    }

    suspend fun generateProjectPlan(
        project: ProjectEntity,
        userBrief: String
    ): AutonomousBuildPlan {
        val activeConfig = getActiveModel()
        val system = buildSystemPrompt(project.id, AgentRole.ARCHITECT)
        val type = ProjectType.fromName(project.type)
        val prompt = """
            $system

            Create a clean, modular starter architecture for this ${type.displayName}.
            Project: ${project.name}
            Preferred Stack: ${project.stack}
            Brief: $userBrief

            List 4 to 6 essential, realistic source files that form a working foundation.
            Include an entry point, core logic/model file, UI/route/service file, and README.md.
        """.trimIndent()
        val plan = aiRouter.generateProjectPlan(activeConfig, prompt)
        database.projectDao().updateArchitecture(project.id, plan.architectureSummary)
        queueSync(SyncEntityType.PROJECT, project.id)
        return plan
    }

    suspend fun generateFileCode(
        projectId: String,
        fileSpec: GeneratedFileSpec,
        planSummary: String,
        brief: String,
        onToken: (String) -> Unit = {}
    ): Pair<ProjectFileEntity, String> {
        val activeConfig = getActiveModel()
        val system = buildSystemPrompt(projectId, AgentRole.CODER)
        val prompt = """
            Generate the complete, production-quality source code for the file `${fileSpec.path}`.
            Language: ${fileSpec.language}
            Purpose: ${fileSpec.purpose}
            Architecture Summary: $planSummary
            Project Brief: $brief

            Return ONLY the raw code for this file (no extra explanation outside the code). Do not leave placeholders or TODO stubs.
        """.trimIndent()
        val (code, providerUsed) = aiRouter.generateCodeForFile(activeConfig, system, prompt, onToken)
        val saved = saveFile(projectId, fileSpec.path, code, detectLanguageFromPath(fileSpec.path))
        return saved to providerUsed
    }

    fun runStaticAnalysis(files: List<ProjectFileEntity>): List<DebugIssue> =
        StaticCodeAnalyzer.analyzeFiles(files)

    suspend fun runAiDeepDebugAudit(projectId: String): Pair<String, List<DebugIssue>> {
        val activeConfig = getActiveModel()
        val files = database.fileDao().getByProject(projectId)
        val combined = files.take(6).joinToString("\n\n") { file ->
            "=== FILE: ${file.path} ===\n${file.content.take(3000)}"
        }
        val prompt = """
            Perform a thorough engineering code review, bug hunt, and security audit across these project files.
            Report concrete bugs, null-safety risks, performance flaws, or security issues with approximate line numbers and exact fix recommendations.

            $combined
        """.trimIndent()
        return aiRouter.runDeepDebugAudit(activeConfig, prompt)
    }

    suspend fun generateTestSuite(projectId: String): Pair<String, List<ProjectFileEntity>> {
        val activeConfig = getActiveModel()
        val files = database.fileDao().getByProject(projectId)
        val combined = files.take(5).joinToString("\n\n") { file ->
            "=== FILE: ${file.path} ===\n${file.content.take(2500)}"
        }
        val prompt = """
            Generate 1 to 2 clean, deterministic unit test files covering core logic, edge cases, and failure handling for these project files.
            Use standard idiomatic test frameworks matching the project language.

            $combined
        """.trimIndent()
        val (summary, generated) = aiRouter.generateTestSuite(activeConfig, prompt)
        val savedFiles = generated.map { spec ->
            saveFile(projectId, spec.path, spec.content, detectLanguageFromPath(spec.path))
        }
        return summary to savedFiles
    }

    suspend fun exportProjectZip(context: Context, uri: Uri, projectId: String): Int {
        val project = database.projectDao().getById(projectId)
            ?: throw IllegalStateException("Project not found.")
        val files = database.fileDao().getByProject(projectId)
        val count = ProjectExporter.writeProjectZip(context, uri, project, files)
        logTerminal(projectId, LogLevel.SUCCESS, "Export", "Exported $count archive entries to ZIP.")
        return count
    }

    suspend fun buildShareSummary(projectId: String): String {
        val project = database.projectDao().getById(projectId) ?: return ""
        val files = database.fileDao().getByProject(projectId)
        return ProjectExporter.buildProjectSummary(project, files)
    }

    // --- Multi-Agent Orchestration Support ---

    suspend fun fileExists(projectId: String, path: String): Boolean {
        val safe = OrchestrationPlanParser.sanitizeWorkspacePath(path)
        if (safe.isBlank()) return false
        return database.fileDao().getByPath(projectId, safe) != null
    }

    suspend fun deleteFileByPath(projectId: String, path: String): Boolean {
        val safe = OrchestrationPlanParser.sanitizeWorkspacePath(path)
        if (safe.isBlank()) return false
        val existing = database.fileDao().getByPath(projectId, safe) ?: return false
        deleteFile(projectId, existing)
        return true
    }

    suspend fun upsertOrchestrationTask(projectId: String, task: OrchestrationTask) {
        database.orchestrationDao().upsertTask(
            OrchestrationTaskEntity(
                id = task.id,
                projectId = projectId,
                runId = task.runId,
                agentId = task.agentId,
                title = task.title.take(120),
                description = task.description.take(1200),
                status = task.status.name,
                dependsOnCsv = task.dependsOnTaskIds.joinToString(","),
                targetFilePath = task.targetFilePath.take(160),
                riskLevel = task.riskLevel.name,
                requiresApproval = task.requiresApproval,
                isCodeTask = task.isCodeTask,
                outputSummary = task.outputSummary.take(2800),
                errorMessage = task.errorMessage.take(600),
                retryCount = task.retryCount,
                maxRetries = task.maxRetries,
                providerUsed = task.providerUsed.take(120),
                updatedAt = task.updatedAt
            )
        )
    }

    suspend fun insertAgentMessage(message: AgentMessage) {
        database.orchestrationDao().insertMessage(
            AgentMessageEntity(
                id = message.id,
                projectId = message.projectId,
                runId = message.runId,
                fromAgentId = message.fromAgentId,
                toAgentId = message.toAgentId,
                taskId = message.taskId,
                kind = message.kind.name,
                content = message.content.take(3200),
                timestamp = message.timestamp
            )
        )
    }

    suspend fun clearOrchestrationHistory(projectId: String) {
        database.orchestrationDao().clearTasksForProject(projectId)
        database.orchestrationDao().clearMessagesForProject(projectId)
    }

    suspend fun executeOrchestratedAgentPrompt(
        projectId: String,
        agent: SpecialistAgent,
        userPrompt: String,
        autoLoadSkills: Boolean = true
    ): Pair<String, String> {
        val activeConfig = getActiveModel()
        val baseSystem = buildSystemPrompt(
            projectId = projectId,
            agentRole = agent.linkedChatRole,
            chatMode = ChatMode.CODING_ASSISTANT,
            userPromptHint = userPrompt,
            autoLoadSkills = autoLoadSkills
        )
        val systemPrompt = buildString {
            appendLine("SPECIALIST AGENT IDENTITY: ${agent.name} (${agent.shortBadge})")
            appendLine(agent.systemDirective)
            appendLine("RESPONSIBILITIES: ${agent.responsibilities.joinToString("; ")}")
            appendLine("ALLOWED TOOLS: ${agent.tools.joinToString(", ") { it.label }}")
            appendLine()
            append(baseSystem)
        }
        return aiRouter.streamChat(
            config = activeConfig,
            systemInstruction = systemPrompt,
            history = emptyList(),
            prompt = userPrompt,
            onToken = { _, _ -> }
        )
    }

    private fun OrchestrationTaskEntity.toDomain(): OrchestrationTask = OrchestrationTask(
        id = id,
        runId = runId,
        agentId = agentId,
        title = title,
        description = description,
        status = OrchestrationTaskStatus.fromName(status),
        dependsOnTaskIds = dependsOnCsv.split(',').map { it.trim() }.filter { it.isNotBlank() },
        targetFilePath = targetFilePath,
        riskLevel = RiskLevel.fromName(riskLevel),
        requiresApproval = requiresApproval,
        isCodeTask = isCodeTask,
        outputSummary = outputSummary,
        errorMessage = errorMessage,
        retryCount = retryCount,
        maxRetries = maxRetries,
        providerUsed = providerUsed,
        updatedAt = updatedAt
    )

    private fun AgentMessageEntity.toDomain(): AgentMessage = AgentMessage(
        id = id,
        runId = runId,
        projectId = projectId,
        fromAgentId = fromAgentId,
        toAgentId = toAgentId,
        taskId = taskId,
        kind = AgentMessageKind.fromName(kind),
        content = content,
        timestamp = timestamp
    )

    // --- Autonomous AI Coding Engine Filesystem & Diff Support ---

    suspend fun syncProjectToDisk(projectId: String) {
        val fs = workspaceFs ?: return
        val files = database.fileDao().getByProject(projectId)
        withContext(Dispatchers.IO) {
            files.forEach { file ->
                if (!fs.fileExists(projectId, file.path)) {
                    runCatching { fs.writeFile(projectId, file.path, file.content) }
                }
            }
        }
    }

    suspend fun createFolder(projectId: String, folderPath: String): Boolean {
        val safe = OrchestrationPlanParser.sanitizeWorkspacePath(folderPath)
        if (safe.isBlank()) throw SecurityException("Unsafe folder path rejected: '$folderPath'")
        val ok = if (workspaceFs != null) {
            withContext(Dispatchers.IO) { workspaceFs.createFolder(projectId, safe) }
        } else true
        if (ok) {
            database.codingEngineDao().insertFolder(
                WorkspaceFolderEntity(projectId = projectId, path = safe)
            )
            logTerminal(projectId, LogLevel.SUCCESS, "FileSystem", "Created folder '$safe/'")
        }
        return ok
    }

    suspend fun renameFile(projectId: String, oldPath: String, newPath: String): ProjectFileEntity? {
        val safeOld = OrchestrationPlanParser.sanitizeWorkspacePath(oldPath)
        val safeNew = OrchestrationPlanParser.sanitizeWorkspacePath(newPath)
        if (safeOld.isBlank() || safeNew.isBlank()) {
            throw SecurityException("Unsafe rename path rejected.")
        }
        if (safeOld == safeNew) return database.fileDao().getByPath(projectId, safeOld)
        val existing = database.fileDao().getByPath(projectId, safeOld) ?: return null
        if (database.fileDao().getByPath(projectId, safeNew) != null) {
            throw IllegalStateException("A file already exists at '$safeNew'. Refusing to overwrite.")
        }
        if (workspaceFs != null) {
            withContext(Dispatchers.IO) {
                if (workspaceFs.fileExists(projectId, safeOld)) {
                    workspaceFs.renameFile(projectId, safeOld, safeNew)
                } else {
                    workspaceFs.writeFile(projectId, safeNew, existing.content)
                }
            }
        }
        val renamed = existing.copy(
            path = safeNew,
            language = detectLanguageFromPath(safeNew),
            updatedAt = System.currentTimeMillis()
        )
        database.fileDao().upsert(renamed)
        val parentDir = safeNew.substringBeforeLast('/', "")
        if (parentDir.isNotBlank()) {
            database.codingEngineDao().insertFolder(WorkspaceFolderEntity(projectId = projectId, path = parentDir))
        }
        val nextVer = database.codingEngineDao().getMaxFileVersion(projectId, safeNew) + 1
        database.codingEngineDao().insertFileVersion(
            FileVersionEntity(
                projectId = projectId,
                path = safeNew,
                versionNumber = nextVer,
                content = renamed.content,
                changeSource = "Rename",
                summary = "Renamed from $safeOld"
            )
        )
        database.projectDao().touch(projectId)
        queueSync(SyncEntityType.PROJECT, projectId)
        logTerminal(projectId, LogLevel.INFO, "FileSystem", "Renamed $safeOld -> $safeNew")
        return renamed
    }

    suspend fun readFileContent(projectId: String, path: String): String? {
        val safe = OrchestrationPlanParser.sanitizeWorkspacePath(path)
        if (safe.isBlank()) return null
        val disk = workspaceFs?.let {
            withContext(Dispatchers.IO) { it.readFile(projectId, safe) }
        }
        return disk ?: database.fileDao().getByPath(projectId, safe)?.content
    }

    suspend fun readProjectTreeSummary(projectId: String): String {
        syncProjectToDisk(projectId)
        if (workspaceFs != null) {
            return withContext(Dispatchers.IO) { workspaceFs.buildProjectTreeSummary(projectId) }
        }
        val files = database.fileDao().getByProject(projectId)
        val folders = database.codingEngineDao().getFolders(projectId).map { it.path }
        return buildString {
            if (folders.isNotEmpty()) appendLine("Folders (${folders.size}): ${folders.joinToString(", ")}")
            appendLine("Files (${files.size}):")
            files.forEach { appendLine("- ${it.path} (${it.content.length} B)") }
        }.trimEnd()
    }

    suspend fun searchProjectCode(projectId: String, query: String): List<CodeSearchHit> {
        val clean = query.trim()
        if (clean.isBlank()) return emptyList()
        syncProjectToDisk(projectId)
        if (workspaceFs != null) {
            return withContext(Dispatchers.IO) { workspaceFs.searchCode(projectId, clean) }
        }
        val q = clean.lowercase()
        val hits = mutableListOf<CodeSearchHit>()
        for (file in database.fileDao().getByProject(projectId)) {
            file.content.lines().forEachIndexed { idx, line ->
                if (line.lowercase().contains(q)) {
                    hits.add(CodeSearchHit(file.path, idx + 1, line.trim().take(180)))
                    if (hits.size >= 100) return hits
                }
            }
        }
        return hits
    }

    suspend fun detectProjectDependencies(projectId: String): List<DependencyItem> {
        val files = database.fileDao().getByProject(projectId).map { it.path to it.content }
        return DependencyInspector.detect(files)
    }

    suspend fun getFileVersions(projectId: String, path: String): List<FileVersionSnapshot> =
        database.codingEngineDao().getVersionsForFile(projectId, path).map { it.toDomain() }

    suspend fun restoreFileVersion(projectId: String, snapshot: FileVersionSnapshot): ProjectFileEntity {
        val restored = saveFile(
            projectId = projectId,
            path = snapshot.path,
            content = snapshot.content,
            changeSource = "Restore v${snapshot.versionNumber}",
            versionSummary = "Restored from v${snapshot.versionNumber}"
        )
        logTerminal(projectId, LogLevel.INFO, "History", "Restored ${snapshot.path} to v${snapshot.versionNumber}")
        return restored
    }

    suspend fun upsertPendingCodeChange(proposal: FileChangeProposal) {
        database.codingEngineDao().upsertChange(
            PendingCodeChangeEntity(
                id = proposal.id,
                runId = proposal.runId,
                projectId = proposal.projectId,
                operation = proposal.operation.name,
                path = proposal.path,
                targetPath = proposal.targetPath,
                proposedContent = proposal.proposedContent,
                previousContent = proposal.previousContent,
                diffText = proposal.diffText,
                rationale = proposal.rationale,
                agentId = proposal.agentId,
                status = proposal.status.name,
                verifiedOnDisk = proposal.verifiedOnDisk,
                errorMessage = proposal.errorMessage,
                createdAt = proposal.createdAt
            )
        )
    }

    suspend fun applyPendingCodeChange(proposal: FileChangeProposal): FileChangeProposal {
        return try {
            val verified: Boolean = when (proposal.operation) {
                ChangeOperation.CREATE_FOLDER -> {
                    createFolder(proposal.projectId, proposal.path)
                }
                ChangeOperation.CREATE_FILE,
                ChangeOperation.EDIT_FILE,
                ChangeOperation.UPDATE_DEPENDENCIES -> {
                    saveFile(
                        projectId = proposal.projectId,
                        path = proposal.path,
                        content = proposal.proposedContent,
                        changeSource = "AI Engine (${proposal.agentId})",
                        versionSummary = proposal.rationale.ifBlank { "${proposal.operation.label} by AI Coding Engine" }
                    )
                    if (workspaceFs != null) {
                        withContext(Dispatchers.IO) { workspaceFs.fileExists(proposal.projectId, proposal.path) }
                    } else {
                        database.fileDao().getByPath(proposal.projectId, proposal.path) != null
                    }
                }
                ChangeOperation.RENAME_FILE -> {
                    val renamed = renameFile(proposal.projectId, proposal.path, proposal.targetPath)
                    renamed != null && (workspaceFs == null || withContext(Dispatchers.IO) {
                        workspaceFs.fileExists(proposal.projectId, proposal.targetPath)
                    })
                }
                ChangeOperation.DELETE_FILE -> {
                    val ok = deleteFileByPath(proposal.projectId, proposal.path)
                    ok && (workspaceFs == null || withContext(Dispatchers.IO) {
                        !workspaceFs.fileExists(proposal.projectId, proposal.path)
                    })
                }
            }
            val updated = proposal.copy(
                status = if (verified) ChangeStatus.APPLIED else ChangeStatus.FAILED,
                verifiedOnDisk = verified,
                errorMessage = if (verified) "" else "Post-operation verification failed for '${proposal.path}'."
            )
            upsertPendingCodeChange(updated)
            updated
        } catch (e: Exception) {
            val failed = proposal.copy(
                status = ChangeStatus.FAILED,
                verifiedOnDisk = false,
                errorMessage = e.message ?: "Failed to apply change."
            )
            upsertPendingCodeChange(failed)
            failed
        }
    }

    suspend fun rejectPendingCodeChange(proposal: FileChangeProposal) {
        upsertPendingCodeChange(proposal.copy(status = ChangeStatus.REJECTED, verifiedOnDisk = false))
    }

    suspend fun clearResolvedCodeChanges(projectId: String) {
        database.codingEngineDao().clearResolvedChanges(projectId)
    }

    private fun FileVersionEntity.toDomain(): FileVersionSnapshot = FileVersionSnapshot(
        id = id,
        projectId = projectId,
        path = path,
        versionNumber = versionNumber,
        content = content,
        changeSource = changeSource,
        summary = summary,
        createdAt = createdAt
    )

    private fun PendingCodeChangeEntity.toDomain(): FileChangeProposal = FileChangeProposal(
        id = id,
        runId = runId,
        projectId = projectId,
        operation = ChangeOperation.fromName(operation),
        path = path,
        targetPath = targetPath,
        proposedContent = proposedContent,
        previousContent = previousContent,
        diffText = diffText,
        rationale = rationale,
        agentId = agentId,
        status = ChangeStatus.fromName(status),
        verifiedOnDisk = verifiedOnDisk,
        errorMessage = errorMessage,
        createdAt = createdAt
    )

    // --- Secure Code Execution History ---

    fun getWorkspaceFilesystemOrNull(): WorkspaceFilesystem? = workspaceFs

    fun observeExecutionHistory(projectId: String): Flow<List<ExecutionHistoryRecord>> =
        database.executionRecordDao().observeByProject(projectId).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun recordExecution(record: ExecutionHistoryRecord) {
        database.executionRecordDao().upsert(
            ExecutionRecordEntity(
                id = record.id,
                projectId = record.projectId,
                environment = record.environment.name,
                command = record.command.take(1024),
                providerId = record.providerId,
                providerName = record.providerName,
                status = record.status.name,
                exitCode = record.exitCode,
                stdoutSnippet = record.stdoutSnippet.take(1500),
                stderrSnippet = record.stderrSnippet.take(1500),
                errorMessage = record.errorMessage.take(500),
                cpuCores = record.cpuCores,
                memoryMb = record.memoryMb,
                timeoutSeconds = record.timeoutSeconds,
                networkAllowed = record.networkAllowed,
                durationMs = record.durationMs,
                startedAt = record.startedAt,
                finishedAt = record.finishedAt
            )
        )
    }

    suspend fun clearExecutionHistory(projectId: String) {
        database.executionRecordDao().clearProject(projectId)
    }

    suspend fun readWorkspaceFilesSnapshot(projectId: String): Map<String, String> = withContext(Dispatchers.IO) {
        val dbFiles = database.fileDao().getByProject(projectId)
        dbFiles.take(64).associate { it.path to it.content.take(65_536) }
    }

    private fun ExecutionRecordEntity.toDomain(): ExecutionHistoryRecord = ExecutionHistoryRecord(
        id = id,
        projectId = projectId,
        environment = ExecutionEnvironment.entries.firstOrNull { it.name == environment } ?: ExecutionEnvironment.PYTHON,
        command = command,
        providerId = providerId,
        providerName = providerName,
        status = ExecutionStatus.entries.firstOrNull { it.name == status } ?: ExecutionStatus.FAILED,
        exitCode = exitCode,
        stdoutSnippet = stdoutSnippet,
        stderrSnippet = stderrSnippet,
        errorMessage = errorMessage,
        cpuCores = cpuCores,
        memoryMb = memoryMb,
        timeoutSeconds = timeoutSeconds,
        networkAllowed = networkAllowed,
        durationMs = durationMs,
        startedAt = startedAt,
        finishedAt = finishedAt
    )
}

