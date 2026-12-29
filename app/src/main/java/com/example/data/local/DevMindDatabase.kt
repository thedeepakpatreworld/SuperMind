package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProjectEntity::class,
        ProjectFileEntity::class,
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        TerminalLogEntity::class,
        MemoryItemEntity::class,
        SkillEntity::class,
        ModelConfigEntity::class,
        AgentTaskEntity::class,
        ProjectVersionEntity::class,
        PendingSyncEntity::class,
        OrchestrationTaskEntity::class,
        AgentMessageEntity::class,
        FileVersionEntity::class,
        PendingCodeChangeEntity::class,
        WorkspaceFolderEntity::class,
        ExecutionRecordEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class DevMindDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun fileDao(): ProjectFileDao
    abstract fun chatSessionDao(): ChatSessionDao
    abstract fun chatDao(): ChatMessageDao
    abstract fun terminalDao(): TerminalLogDao
    abstract fun memoryDao(): MemoryDao
    abstract fun skillDao(): SkillDao
    abstract fun modelConfigDao(): ModelConfigDao
    abstract fun agentTaskDao(): AgentTaskDao
    abstract fun projectVersionDao(): ProjectVersionDao
    abstract fun pendingSyncDao(): PendingSyncDao
    abstract fun orchestrationDao(): OrchestrationDao
    abstract fun codingEngineDao(): CodingEngineDao
    abstract fun executionRecordDao(): ExecutionRecordDao

    companion object {
        @Volatile
        private var INSTANCE: DevMindDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agent_tasks` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `projectId` TEXT NOT NULL,
                        `agentRole` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_agent_tasks_projectId` ON `agent_tasks` (`projectId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `project_versions` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `projectId` TEXT NOT NULL,
                        `versionNumber` INTEGER NOT NULL,
                        `summary` TEXT NOT NULL,
                        `fileCount` INTEGER NOT NULL,
                        `changeSource` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_versions_projectId` ON `project_versions` (`projectId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_sync_ops` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `operation` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `lastError` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_pending_sync_ops_entityType_entityId` ON `pending_sync_ops` (`entityType`, `entityId`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `chat_sessions` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `projectId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `chatMode` TEXT NOT NULL,
                        `defaultAgentRole` TEXT NOT NULL,
                        `messageCount` INTEGER NOT NULL,
                        `lastMessagePreview` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_sessions_projectId` ON `chat_sessions` (`projectId`)")

                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `sessionId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `attachmentSummary` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_sessionId` ON `chat_messages` (`sessionId`)")

                // Backfill legacy messages into a default session per project
                db.execSQL("UPDATE `chat_messages` SET `sessionId` = 'session_' || `projectId` WHERE `sessionId` = ''")
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `chat_sessions` (`id`, `projectId`, `title`, `chatMode`, `defaultAgentRole`, `messageCount`, `lastMessagePreview`, `createdAt`, `updatedAt`)
                    SELECT
                        'session_' || m.`projectId`,
                        m.`projectId`,
                        'Main Session',
                        'CODING_ASSISTANT',
                        'ARCHITECT',
                        COUNT(*),
                        '',
                        MIN(m.`timestamp`),
                        MAX(m.`timestamp`)
                    FROM `chat_messages` m
                    GROUP BY m.`projectId`
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `category` TEXT NOT NULL DEFAULT 'CLOUD_AI'")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `adapter` TEXT NOT NULL DEFAULT 'FIREBASE_GEMINI'")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `contextWindowTokens` INTEGER NOT NULL DEFAULT 32768")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `supportsVision` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `supportsCoding` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `supportsStreaming` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `isFreeTier` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `isOpenWeight` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `isBuiltIn` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `requiresAuth` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `lastLatencyMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `model_configs` ADD COLUMN `availabilityState` TEXT NOT NULL DEFAULT 'NOT_TESTED'")

                // Backfill existing seeded rows accurately
                db.execSQL(
                    "UPDATE `model_configs` SET `category` = 'CLOUD_AI', `adapter` = 'FIREBASE_GEMINI', `contextWindowTokens` = 1048576, `supportsVision` = 1, `isFreeTier` = 1, `isBuiltIn` = 1, `availabilityState` = 'READY' WHERE `providerType` = 'FIREBASE_GEMINI'"
                )
                db.execSQL(
                    "UPDATE `model_configs` SET `category` = 'LOCAL_OLLAMA', `adapter` = 'OLLAMA_LOCAL', `contextWindowTokens` = 32768, `isOpenWeight` = 1, `isFreeTier` = 1, `isBuiltIn` = 1 WHERE `providerType` = 'OLLAMA_LOCAL'"
                )
                db.execSQL(
                    "UPDATE `model_configs` SET `category` = 'FUTURE_CUSTOM', `adapter` = 'CUSTOM_BACKEND', `contextWindowTokens` = 32768, `isFreeTier` = 0, `isBuiltIn` = 1 WHERE `providerType` = 'CUSTOM_BACKEND'"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `roleAndExpertise` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `technologyKnowledge` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `architectureGuidelines` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `developmentWorkflow` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `codingStandards` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `bestPractices` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `testingProcedures` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `debuggingProcedures` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `commonMistakes` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `qualityChecklist` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `matchedProjectTypes` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `keywords` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `skills` ADD COLUMN `version` TEXT NOT NULL DEFAULT '1.0.0'")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `orchestration_tasks` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `projectId` TEXT NOT NULL,
                        `runId` TEXT NOT NULL,
                        `agentId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `dependsOnCsv` TEXT NOT NULL,
                        `targetFilePath` TEXT NOT NULL,
                        `riskLevel` TEXT NOT NULL,
                        `requiresApproval` INTEGER NOT NULL,
                        `isCodeTask` INTEGER NOT NULL,
                        `outputSummary` TEXT NOT NULL,
                        `errorMessage` TEXT NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        `maxRetries` INTEGER NOT NULL,
                        `providerUsed` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_orchestration_tasks_projectId` ON `orchestration_tasks` (`projectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_orchestration_tasks_runId` ON `orchestration_tasks` (`runId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agent_messages` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `projectId` TEXT NOT NULL,
                        `runId` TEXT NOT NULL,
                        `fromAgentId` TEXT NOT NULL,
                        `toAgentId` TEXT NOT NULL,
                        `taskId` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_agent_messages_projectId` ON `agent_messages` (`projectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_agent_messages_runId` ON `agent_messages` (`runId`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `file_versions` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `projectId` TEXT NOT NULL,
                        `path` TEXT NOT NULL,
                        `versionNumber` INTEGER NOT NULL,
                        `content` TEXT NOT NULL,
                        `changeSource` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_file_versions_projectId` ON `file_versions` (`projectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_file_versions_projectId_path` ON `file_versions` (`projectId`, `path`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_code_changes` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `runId` TEXT NOT NULL,
                        `projectId` TEXT NOT NULL,
                        `operation` TEXT NOT NULL,
                        `path` TEXT NOT NULL,
                        `targetPath` TEXT NOT NULL,
                        `proposedContent` TEXT NOT NULL,
                        `previousContent` TEXT NOT NULL,
                        `diffText` TEXT NOT NULL,
                        `rationale` TEXT NOT NULL,
                        `agentId` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `verifiedOnDisk` INTEGER NOT NULL,
                        `errorMessage` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_code_changes_projectId` ON `pending_code_changes` (`projectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_code_changes_runId` ON `pending_code_changes` (`runId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workspace_folders` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `projectId` TEXT NOT NULL,
                        `path` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workspace_folders_projectId` ON `workspace_folders` (`projectId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workspace_folders_projectId_path` ON `workspace_folders` (`projectId`, `path`)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `execution_records` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `projectId` TEXT NOT NULL,
                        `environment` TEXT NOT NULL,
                        `command` TEXT NOT NULL,
                        `providerId` TEXT NOT NULL,
                        `providerName` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `exitCode` INTEGER,
                        `stdoutSnippet` TEXT NOT NULL,
                        `stderrSnippet` TEXT NOT NULL,
                        `errorMessage` TEXT NOT NULL,
                        `cpuCores` INTEGER NOT NULL,
                        `memoryMb` INTEGER NOT NULL,
                        `timeoutSeconds` INTEGER NOT NULL,
                        `networkAllowed` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `finishedAt` INTEGER,
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_execution_records_projectId` ON `execution_records` (`projectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_execution_records_startedAt` ON `execution_records` (`startedAt`)")
            }
        }

        fun getInstance(context: Context): DevMindDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DevMindDatabase::class.java,
                    "devmind_ai.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
