package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAll(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Query("UPDATE projects SET updatedAt = :timestamp WHERE id = :id")
    suspend fun touch(id: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE projects SET architectureSummary = :summary, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateArchitecture(id: String, summary: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ProjectFileDao {
    @Query("SELECT * FROM project_files WHERE projectId = :projectId ORDER BY path ASC")
    fun observeByProject(projectId: String): Flow<List<ProjectFileEntity>>

    @Query("SELECT * FROM project_files WHERE projectId = :projectId ORDER BY path ASC")
    suspend fun getByProject(projectId: String): List<ProjectFileEntity>

    @Query("SELECT * FROM project_files WHERE projectId = :projectId AND path = :path LIMIT 1")
    suspend fun getByPath(projectId: String, path: String): ProjectFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(file: ProjectFileEntity)

    @Query("DELETE FROM project_files WHERE id = :fileId")
    suspend fun deleteById(fileId: String)

    @Query("SELECT COUNT(*) FROM project_files WHERE projectId = :projectId")
    fun observeFileCount(projectId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM project_files WHERE projectId = :projectId")
    suspend fun getFileCount(projectId: String): Int

    @Query("SELECT * FROM project_files ORDER BY updatedAt DESC")
    fun observeAllFiles(): Flow<List<ProjectFileEntity>>
}

@Dao
interface ChatSessionDao {
    @Query("SELECT * FROM chat_sessions WHERE projectId = :projectId ORDER BY updatedAt DESC")
    fun observeByProject(projectId: String): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE projectId = :projectId ORDER BY updatedAt DESC")
    suspend fun getByProject(projectId: String): List<ChatSessionEntity>

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getById(sessionId: String): ChatSessionEntity?

    @Query("SELECT * FROM chat_sessions ORDER BY updatedAt DESC")
    suspend fun getAll(): List<ChatSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: ChatSessionEntity)

    @Query("UPDATE chat_sessions SET title = :title, updatedAt = :timestamp WHERE id = :sessionId")
    suspend fun rename(sessionId: String, title: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE chat_sessions SET chatMode = :chatMode, updatedAt = :timestamp WHERE id = :sessionId")
    suspend fun updateMode(sessionId: String, chatMode: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE chat_sessions SET defaultAgentRole = :agentRole, updatedAt = :timestamp WHERE id = :sessionId")
    suspend fun updateAgentRole(sessionId: String, agentRole: String, timestamp: Long = System.currentTimeMillis())

    @Query(
        "UPDATE chat_sessions SET messageCount = :count, lastMessagePreview = :preview, updatedAt = :timestamp WHERE id = :sessionId"
    )
    suspend fun updateSummary(
        sessionId: String,
        count: Int,
        preview: String,
        timestamp: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteById(sessionId: String)
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE projectId = :projectId ORDER BY timestamp ASC")
    fun observeByProject(projectId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun observeBySession(sessionId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT COUNT(*) FROM chat_messages")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM chat_messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ChatMessageEntity?

    @Query("SELECT * FROM chat_messages WHERE projectId = :projectId ORDER BY timestamp ASC")
    suspend fun getByProject(projectId: String): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    suspend fun getBySession(sessionId: String): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLastBySession(sessionId: String): ChatMessageEntity?

    @Query("SELECT COUNT(*) FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun countBySession(sessionId: String): Int

    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    suspend fun getAll(): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun clearSession(sessionId: String)

    @Query("DELETE FROM chat_messages WHERE projectId = :projectId")
    suspend fun clearProject(projectId: String)
}

@Dao
interface TerminalLogDao {
    @Query("SELECT * FROM terminal_logs WHERE projectId = :projectId ORDER BY timestamp ASC")
    fun observeByProject(projectId: String): Flow<List<TerminalLogEntity>>

    @Query("SELECT * FROM terminal_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeRecentAll(): Flow<List<TerminalLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: TerminalLogEntity)

    @Query("DELETE FROM terminal_logs WHERE projectId = :projectId")
    suspend fun clearProject(projectId: String)
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM project_memories WHERE projectId = :projectId ORDER BY isPinned DESC, updatedAt DESC")
    fun observeByProject(projectId: String): Flow<List<MemoryItemEntity>>

    @Query("SELECT * FROM project_memories WHERE projectId = :projectId AND isPinned = 1 ORDER BY updatedAt DESC")
    suspend fun getPinnedForProject(projectId: String): List<MemoryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MemoryItemEntity)

    @Query("UPDATE project_memories SET isPinned = :pinned, updatedAt = :timestamp WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM project_memories WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SkillDao {
    @Query("SELECT * FROM skills ORDER BY isEnabled DESC, isBuiltIn DESC, name ASC")
    fun observeAll(): Flow<List<SkillEntity>>

    @Query("SELECT * FROM skills ORDER BY name ASC")
    suspend fun getAll(): List<SkillEntity>

    @Query("SELECT * FROM skills WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SkillEntity?

    @Query("SELECT * FROM skills WHERE isEnabled = 1 ORDER BY name ASC")
    suspend fun getEnabled(): List<SkillEntity>

    @Query("SELECT COUNT(*) FROM skills")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(skill: SkillEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(skills: List<SkillEntity>)

    @Query("UPDATE skills SET isEnabled = :enabled, updatedAt = :timestamp WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM skills WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomById(id: String)
}

@Dao
interface ModelConfigDao {
    @Query("SELECT * FROM model_configs ORDER BY providerType ASC, displayName ASC")
    fun observeAll(): Flow<List<ModelConfigEntity>>

    @Query("SELECT * FROM model_configs ORDER BY providerType ASC, displayName ASC")
    suspend fun getAll(): List<ModelConfigEntity>

    @Query("SELECT * FROM model_configs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ModelConfigEntity?

    @Query("SELECT * FROM model_configs WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): ModelConfigEntity?

    @Query("SELECT * FROM model_configs WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<ModelConfigEntity?>

    @Query("SELECT COUNT(*) FROM model_configs")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: ModelConfigEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(configs: List<ModelConfigEntity>)

    @Query("UPDATE model_configs SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END")
    suspend fun setActive(activeId: String)

    @Update
    suspend fun update(config: ModelConfigEntity)

    @Query("DELETE FROM model_configs WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface AgentTaskDao {
    @Query("SELECT * FROM agent_tasks WHERE projectId = :projectId ORDER BY updatedAt DESC")
    fun observeByProject(projectId: String): Flow<List<AgentTaskEntity>>

    @Query("SELECT * FROM agent_tasks ORDER BY updatedAt DESC LIMIT 100")
    fun observeAllRecent(): Flow<List<AgentTaskEntity>>

    @Query("SELECT * FROM agent_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AgentTaskEntity?

    @Query("SELECT * FROM agent_tasks ORDER BY updatedAt DESC")
    suspend fun getAll(): List<AgentTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: AgentTaskEntity)

    @Query("DELETE FROM agent_tasks WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ProjectVersionDao {
    @Query("SELECT * FROM project_versions WHERE projectId = :projectId ORDER BY versionNumber DESC")
    fun observeByProject(projectId: String): Flow<List<ProjectVersionEntity>>

    @Query("SELECT * FROM project_versions ORDER BY createdAt DESC LIMIT 100")
    fun observeAllRecent(): Flow<List<ProjectVersionEntity>>

    @Query("SELECT * FROM project_versions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectVersionEntity?

    @Query("SELECT * FROM project_versions ORDER BY createdAt DESC")
    suspend fun getAll(): List<ProjectVersionEntity>

    @Query("SELECT COALESCE(MAX(versionNumber), 0) FROM project_versions WHERE projectId = :projectId")
    suspend fun getMaxVersionNumber(projectId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(version: ProjectVersionEntity)
}

@Dao
interface PendingSyncDao {
    @Query("SELECT * FROM pending_sync_ops ORDER BY createdAt ASC")
    suspend fun getAllPending(): List<PendingSyncEntity>

    @Query("SELECT COUNT(*) FROM pending_sync_ops")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(op: PendingSyncEntity)

    @Query("DELETE FROM pending_sync_ops WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE pending_sync_ops SET attempts = attempts + 1, lastError = :error WHERE id = :id")
    suspend fun recordFailure(id: String, error: String)

    @Query("DELETE FROM pending_sync_ops")
    suspend fun clearAll()
}

@Dao
interface OrchestrationDao {
    @Query("SELECT * FROM orchestration_tasks WHERE projectId = :projectId ORDER BY updatedAt ASC")
    fun observeTasksByProject(projectId: String): Flow<List<OrchestrationTaskEntity>>

    @Query("SELECT * FROM orchestration_tasks WHERE runId = :runId ORDER BY updatedAt ASC")
    suspend fun getTasksByRun(runId: String): List<OrchestrationTaskEntity>

    @Query("SELECT * FROM orchestration_tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: String): OrchestrationTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: OrchestrationTaskEntity)

    @Query("DELETE FROM orchestration_tasks WHERE projectId = :projectId")
    suspend fun clearTasksForProject(projectId: String)

    @Query("SELECT * FROM agent_messages WHERE projectId = :projectId ORDER BY timestamp ASC")
    fun observeMessagesByProject(projectId: String): Flow<List<AgentMessageEntity>>

    @Query("SELECT * FROM agent_messages WHERE runId = :runId ORDER BY timestamp ASC")
    suspend fun getMessagesByRun(runId: String): List<AgentMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: AgentMessageEntity)

    @Query("DELETE FROM agent_messages WHERE projectId = :projectId")
    suspend fun clearMessagesForProject(projectId: String)
}

@Dao
interface CodingEngineDao {
    @Query("SELECT * FROM file_versions WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeVersionsForProject(projectId: String): Flow<List<FileVersionEntity>>

    @Query("SELECT * FROM file_versions WHERE projectId = :projectId AND path = :path ORDER BY versionNumber DESC")
    suspend fun getVersionsForFile(projectId: String, path: String): List<FileVersionEntity>

    @Query("SELECT COALESCE(MAX(versionNumber), 0) FROM file_versions WHERE projectId = :projectId AND path = :path")
    suspend fun getMaxFileVersion(projectId: String, path: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFileVersion(version: FileVersionEntity)

    @Query("SELECT * FROM pending_code_changes WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeChangesForProject(projectId: String): Flow<List<PendingCodeChangeEntity>>

    @Query("SELECT * FROM pending_code_changes WHERE id = :id LIMIT 1")
    suspend fun getChangeById(id: String): PendingCodeChangeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChange(change: PendingCodeChangeEntity)

    @Query("DELETE FROM pending_code_changes WHERE projectId = :projectId AND status != 'PENDING_REVIEW'")
    suspend fun clearResolvedChanges(projectId: String)

    @Query("DELETE FROM pending_code_changes WHERE projectId = :projectId")
    suspend fun clearAllChanges(projectId: String)

    @Query("SELECT * FROM workspace_folders WHERE projectId = :projectId ORDER BY path ASC")
    fun observeFolders(projectId: String): Flow<List<WorkspaceFolderEntity>>

    @Query("SELECT * FROM workspace_folders WHERE projectId = :projectId ORDER BY path ASC")
    suspend fun getFolders(projectId: String): List<WorkspaceFolderEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFolder(folder: WorkspaceFolderEntity)

    @Query("DELETE FROM workspace_folders WHERE projectId = :projectId AND path = :path")
    suspend fun deleteFolder(projectId: String, path: String)
}

@Dao
interface ExecutionRecordDao {
    @Query("SELECT * FROM execution_records WHERE projectId = :projectId ORDER BY startedAt DESC LIMIT 100")
    fun observeByProject(projectId: String): Flow<List<ExecutionRecordEntity>>

    @Query("SELECT * FROM execution_records WHERE projectId = :projectId ORDER BY startedAt DESC LIMIT 100")
    suspend fun getByProject(projectId: String): List<ExecutionRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: ExecutionRecordEntity)

    @Query("DELETE FROM execution_records WHERE projectId = :projectId")
    suspend fun clearProject(projectId: String)
}
