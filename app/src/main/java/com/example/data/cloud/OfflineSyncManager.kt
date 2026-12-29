package com.example.data.cloud

import com.example.data.local.AgentTaskEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DevMindDatabase
import com.example.data.local.ModelConfigEntity
import com.example.data.local.PendingSyncEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.SkillEntity
import com.example.data.prefs.AppPreferencesRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean

object SyncEntityType {
    const val PROJECT = "PROJECT"
    const val CONVERSATION = "CONVERSATION"
    const val MESSAGE = "MESSAGE"
    const val AGENT_TASK = "AGENT_TASK"
    const val SKILL = "SKILL"
    const val MODEL_SETTING = "MODEL_SETTING"
    const val PROJECT_VERSION = "PROJECT_VERSION"
    const val USER_PREFS = "USER_PREFS"
}

/**
 * Coordinates offline-first Room caching with Cloud Firestore across all 8 collections.
 * Queues local edits when offline and automatically flushes + hydrates when online.
 */
class OfflineSyncManager(
    private val database: DevMindDatabase,
    private val cloudSync: CloudSyncRepository,
    private val prefsRepo: AppPreferencesRepository
) {
    private val syncInProgress = AtomicBoolean(false)

    suspend fun enqueue(entityType: String, entityId: String, operation: String = "UPSERT") {
        database.pendingSyncDao().enqueue(
            PendingSyncEntity(
                entityType = entityType,
                entityId = entityId,
                operation = operation
            )
        )
    }

    /**
     * Flushes all queued offline writes to Cloud Firestore, then pulls remote updates into Room.
     */
    suspend fun syncBidirectional(enabledAgentRoles: String = "ARCHITECT,CODER,DEBUGGER,TESTER,REVIEWER"): Result<SyncSummary> {
        if (!syncInProgress.compareAndSet(false, true)) {
            return Result.success(SyncSummary())
        }
        return try {
            var pushed = 0
            var failed = 0
            var pulled = 0

            val pending = database.pendingSyncDao().getAllPending()
            for (op in pending) {
                val res = dispatchPendingOp(op, enabledAgentRoles)
                if (res.isSuccess) {
                    database.pendingSyncDao().deleteById(op.id)
                    pushed++
                } else {
                    database.pendingSyncDao().recordFailure(
                        op.id,
                        res.exceptionOrNull()?.localizedMessage?.take(160) ?: "Sync failed"
                    )
                    failed++
                }
            }

            // Pull cloud state down into Room cache for offline access
            pulled += pullFromCloudInternal()

            Result.success(SyncSummary(pushed = pushed, pulled = pulled, failed = failed))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            syncInProgress.set(false)
        }
    }

    /**
     * Performs a full initial push of all local Room rows across all 8 collections.
     */
    suspend fun pushAllLocalState(enabledAgentRoles: String = "ARCHITECT,CODER,DEBUGGER,TESTER,REVIEWER"): Result<SyncSummary> {
        if (!syncInProgress.compareAndSet(false, true)) {
            return Result.success(SyncSummary())
        }
        return try {
            var pushed = 0
            var failed = 0

            val prefs = prefsRepo.preferences.first()
            cloudSync.syncPreferencesOnly(prefs, enabledAgentRoles).onSuccess { pushed++ }.onFailure { failed++ }

            val projects = database.projectDao().getAll()
            for (proj in projects) {
                val fileCount = database.fileDao().getFileCount(proj.id)
                val versionCount = database.projectVersionDao().getMaxVersionNumber(proj.id)
                cloudSync.upsertProject(proj, fileCount, versionCount).onSuccess { pushed++ }.onFailure { failed++ }

                val sessions = database.chatSessionDao().getByProject(proj.id)
                if (sessions.isNotEmpty()) {
                    for (session in sessions) {
                        val sMsgs = database.chatDao().getBySession(session.id)
                        if (sMsgs.isNotEmpty()) {
                            cloudSync.upsertConversation(
                                projectId = proj.id,
                                title = session.title,
                                defaultAgentRole = session.defaultAgentRole,
                                messageCount = sMsgs.size,
                                lastMessagePreview = sMsgs.last().content,
                                conversationId = session.id
                            ).onSuccess { pushed++ }.onFailure { failed++ }
                            for (m in sMsgs) {
                                cloudSync.createMessage(m).onSuccess { pushed++ }.onFailure { failed++ }
                            }
                        }
                    }
                } else {
                    val msgs = database.chatDao().getByProject(proj.id)
                    if (msgs.isNotEmpty()) {
                        cloudSync.upsertConversation(
                            projectId = proj.id,
                            title = "${proj.name} Chat",
                            defaultAgentRole = msgs.last().agentRole,
                            messageCount = msgs.size,
                            lastMessagePreview = msgs.last().content
                        ).onSuccess { pushed++ }.onFailure { failed++ }
                        for (m in msgs) {
                            cloudSync.createMessage(m).onSuccess { pushed++ }.onFailure { failed++ }
                        }
                    }
                }
            }

            for (task in database.agentTaskDao().getAll()) {
                cloudSync.upsertAgentTask(task).onSuccess { pushed++ }.onFailure { failed++ }
            }
            for (skill in database.skillDao().getAll()) {
                cloudSync.upsertSkill(skill).onSuccess { pushed++ }.onFailure { failed++ }
            }
            for (model in database.modelConfigDao().getAll()) {
                cloudSync.upsertModelSetting(model).onSuccess { pushed++ }.onFailure { failed++ }
            }
            for (version in database.projectVersionDao().getAll()) {
                cloudSync.createProjectVersion(version).onSuccess { pushed++ }.onFailure { failed++ }
            }

            // Clear queue if everything pushed cleanly
            if (failed == 0) {
                database.pendingSyncDao().clearAll()
            }

            Result.success(SyncSummary(pushed = pushed, pulled = 0, failed = failed))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            syncInProgress.set(false)
        }
    }

    private suspend fun dispatchPendingOp(op: PendingSyncEntity, enabledAgentRoles: String): Result<Unit> =
        when (op.entityType) {
            SyncEntityType.PROJECT -> {
                if (op.operation == "DELETE") cloudSync.deleteProject(op.entityId)
                else {
                    val proj = database.projectDao().getById(op.entityId) ?: return Result.success(Unit)
                    val fileCount = database.fileDao().getFileCount(proj.id)
                    val versionCount = database.projectVersionDao().getMaxVersionNumber(proj.id)
                    cloudSync.upsertProject(proj, fileCount, versionCount)
                }
            }
            SyncEntityType.CONVERSATION -> {
                val session = database.chatSessionDao().getById(op.entityId)
                if (session != null) {
                    val msgs = database.chatDao().getBySession(session.id)
                    cloudSync.upsertConversation(
                        projectId = session.projectId,
                        title = session.title,
                        defaultAgentRole = session.defaultAgentRole,
                        messageCount = msgs.size,
                        lastMessagePreview = msgs.lastOrNull()?.content.orEmpty(),
                        conversationId = session.id
                    )
                } else {
                    val proj = database.projectDao().getById(op.entityId) ?: return Result.success(Unit)
                    val msgs = database.chatDao().getByProject(proj.id)
                    cloudSync.upsertConversation(
                        projectId = proj.id,
                        title = "${proj.name} Chat",
                        defaultAgentRole = msgs.lastOrNull()?.agentRole ?: "ARCHITECT",
                        messageCount = msgs.size,
                        lastMessagePreview = msgs.lastOrNull()?.content.orEmpty()
                    )
                }
            }
            SyncEntityType.MESSAGE -> {
                val msg = database.chatDao().getById(op.entityId) ?: return Result.success(Unit)
                cloudSync.createMessage(msg)
            }
            SyncEntityType.AGENT_TASK -> {
                val task = database.agentTaskDao().getById(op.entityId) ?: return Result.success(Unit)
                cloudSync.upsertAgentTask(task)
            }
            SyncEntityType.SKILL -> {
                if (op.operation == "DELETE") cloudSync.deleteSkill(op.entityId)
                else {
                    val skill = database.skillDao().getById(op.entityId) ?: return Result.success(Unit)
                    cloudSync.upsertSkill(skill)
                }
            }
            SyncEntityType.MODEL_SETTING -> {
                val cfg = database.modelConfigDao().getById(op.entityId) ?: return Result.success(Unit)
                cloudSync.upsertModelSetting(cfg)
            }
            SyncEntityType.PROJECT_VERSION -> {
                val ver = database.projectVersionDao().getById(op.entityId) ?: return Result.success(Unit)
                cloudSync.createProjectVersion(ver)
            }
            SyncEntityType.USER_PREFS -> {
                val prefs = prefsRepo.preferences.first()
                cloudSync.syncPreferencesOnly(prefs, enabledAgentRoles)
            }
            else -> Result.success(Unit)
        }

    private suspend fun pullFromCloudInternal(): Int {
        var pulled = 0

        cloudSync.fetchProfile().getOrNull()?.let { profile ->
            prefsRepo.applyRemotePreferences(
                fontSizeSp = profile.editorFontSizeSp,
                showLineNumbers = profile.showLineNumbers,
                autoAnalyzeOnSave = profile.autoAnalyzeOnSave,
                streamResponses = profile.streamResponses,
                autoScrollTerminal = profile.autoScrollTerminal,
                cloudAutoSync = profile.cloudAutoSync,
                compactCards = profile.compactCards,
                localPcHostLabel = profile.localPcHostLabel
            )
            pulled++
        }

        val remoteProjects = cloudSync.fetchAllProjects().getOrNull().orEmpty()
        for (doc in remoteProjects) {
            val local = database.projectDao().getById(doc.projectKey)
            val remoteUpdated = doc.updatedAt?.toDate()?.time ?: 0L
            if (local == null || remoteUpdated > local.updatedAt) {
                database.projectDao().upsert(
                    ProjectEntity(
                        id = doc.projectKey,
                        name = doc.name,
                        description = doc.description,
                        type = doc.projectType,
                        stack = doc.stack,
                        architectureSummary = doc.architectureSummary,
                        createdAt = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAt = remoteUpdated.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }
        }

        val remoteMessages = cloudSync.fetchAllMessages().getOrNull().orEmpty()
        for (msg in remoteMessages) {
            if (database.projectDao().getById(msg.projectId) != null && database.chatDao().getById(msg.id) == null) {
                val resolvedSessionId = msg.conversationId.ifBlank { "session_${msg.projectId}" }
                if (database.chatSessionDao().getById(resolvedSessionId) == null) {
                    database.chatSessionDao().upsert(
                        com.example.data.local.ChatSessionEntity(
                            id = resolvedSessionId,
                            projectId = msg.projectId,
                            title = "Synced Session",
                            defaultAgentRole = msg.agentRole.ifBlank { "ARCHITECT" }
                        )
                    )
                }
                database.chatDao().insert(
                    ChatMessageEntity(
                        id = msg.id,
                        projectId = msg.projectId,
                        sessionId = resolvedSessionId,
                        role = msg.role,
                        agentRole = msg.agentRole,
                        providerUsed = msg.providerUsed,
                        content = msg.content,
                        timestamp = msg.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }
        }

        val remoteTasks = cloudSync.fetchAllAgentTasks().getOrNull().orEmpty()
        for (t in remoteTasks) {
            if (database.projectDao().getById(t.projectId) != null) {
                val local = database.agentTaskDao().getById(t.id)
                val remoteUpdated = t.updatedAt?.toDate()?.time ?: 0L
                if (local == null || remoteUpdated > local.updatedAt) {
                    database.agentTaskDao().upsert(
                        AgentTaskEntity(
                            id = t.id,
                            projectId = t.projectId,
                            agentRole = t.agentRole,
                            title = t.title,
                            status = t.status,
                            detail = t.detail,
                            createdAt = t.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            updatedAt = remoteUpdated.takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                    )
                    pulled++
                }
            }
        }

        val remoteSkills = cloudSync.fetchAllSkills().getOrNull().orEmpty()
        for (s in remoteSkills) {
            val local = database.skillDao().getById(s.id)
            val remoteUpdated = s.updatedAt?.toDate()?.time ?: 0L
            if (local == null) {
                database.skillDao().upsert(
                    SkillEntity(
                        id = s.id,
                        name = s.name,
                        category = s.category,
                        description = s.description,
                        instructions = s.instructions,
                        isEnabled = s.enabled,
                        isBuiltIn = s.builtIn,
                        updatedAt = remoteUpdated.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
                pulled++
            } else if (remoteUpdated > local.updatedAt) {
                database.skillDao().upsert(
                    local.copy(
                        name = s.name,
                        category = s.category,
                        description = s.description.ifBlank { local.description },
                        instructions = if (local.roleAndExpertise.isNotBlank()) local.instructions else s.instructions,
                        isEnabled = s.enabled,
                        isBuiltIn = s.builtIn,
                        updatedAt = remoteUpdated
                    )
                )
                pulled++
            }
        }

        val remoteModels = cloudSync.fetchAllModelSettings().getOrNull().orEmpty()
        for (m in remoteModels) {
            val local = database.modelConfigDao().getById(m.id)
            val remoteUpdated = m.updatedAt?.toDate()?.time ?: 0L
            if (local == null || remoteUpdated > local.lastCheckedAt) {
                val merged = local?.copy(
                    providerType = m.providerType,
                    displayName = m.displayName,
                    endpointUrl = m.endpointUrl,
                    modelName = m.modelName,
                    isActive = m.active,
                    lastStatus = m.lastStatus.ifBlank { local.lastStatus },
                    lastCheckedAt = remoteUpdated.takeIf { it > 0L } ?: System.currentTimeMillis()
                ) ?: ModelConfigEntity(
                    id = m.id,
                    providerType = m.providerType,
                    displayName = m.displayName,
                    endpointUrl = m.endpointUrl,
                    modelName = m.modelName,
                    isActive = m.active,
                    lastStatus = m.lastStatus.ifBlank { "Synced" },
                    lastCheckedAt = remoteUpdated.takeIf { it > 0L } ?: System.currentTimeMillis()
                )
                database.modelConfigDao().upsert(merged)
                pulled++
            }
        }

        val remoteVersions = cloudSync.fetchAllProjectVersions().getOrNull().orEmpty()
        for (v in remoteVersions) {
            if (database.projectDao().getById(v.projectId) != null && database.projectVersionDao().getById(v.id) == null) {
                database.projectVersionDao().insert(
                    ProjectVersionEntity(
                        id = v.id,
                        projectId = v.projectId,
                        versionNumber = v.versionNumber,
                        summary = v.summary,
                        fileCount = v.fileCount,
                        changeSource = v.changeSource,
                        createdAt = v.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
                pulled++
            }
        }

        return pulled
    }
}
