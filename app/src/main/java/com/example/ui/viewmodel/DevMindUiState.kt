package com.example.ui.viewmodel

import com.example.data.cloud.ProjectCloudDoc
import com.example.data.cloud.SyncSummary
import com.example.data.cloud.UserCloudProfile
import com.example.data.local.AgentTaskEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.MemoryItemEntity
import com.example.data.local.ModelConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.SkillEntity
import com.example.data.local.TerminalLogEntity
import com.example.data.prefs.AppPreferences
import com.example.domain.model.AgentMessage
import com.example.domain.model.AgentRole
import com.example.domain.model.AgentStepStatus
import com.example.domain.model.AutonomousBuildPlan
import com.example.domain.model.ChatAttachment
import com.example.domain.model.ChatMode
import com.example.domain.model.CodeSearchHit
import com.example.domain.model.CodingStepProgress
import com.example.domain.model.DebugIssue
import com.example.domain.model.DependencyItem
import com.example.domain.model.DeviceHardwareProfile
import com.example.domain.model.DebugSessionReport
import com.example.domain.model.ExecutionEnvironment
import com.example.domain.model.ExecutionHistoryRecord
import com.example.domain.model.ExecutionOutputLine
import com.example.domain.model.ExecutionProcessInfo
import com.example.domain.model.FileChangeProposal
import com.example.domain.model.FileVersionSnapshot
import com.example.domain.model.HybridGatewayState
import com.example.domain.model.PendingCommandApproval
import com.example.domain.model.ProposedDebugFix
import com.example.domain.model.ProviderCapabilityReport
import com.example.domain.model.SandboxLimits
import com.example.domain.model.TestSuiteKind
import com.example.domain.model.TestSuiteResult
import com.example.domain.model.ModelRoutingDecision
import com.example.domain.model.OllamaModelInfo
import com.example.domain.model.OrchestrationProgress
import com.example.domain.model.OrchestrationTask
import com.example.domain.model.PendingApprovalRequest
import com.example.domain.model.ProjectType
import com.example.domain.model.UniversalBuilderState

enum class WorkspaceTab(val label: String) {
    FILES("Files"),
    CODE("Code"),
    TERMINAL("Terminal"),
    AGENTS("Agents"),
    PREVIEW("Preview")
}

enum class BottomNavTab(val label: String) {
    HOME("Home"),
    CHAT("Chat"),
    PROJECTS("Projects"),
    AGENTS("Agents"),
    SETTINGS("Settings")
}

sealed interface AppRoute {
    // 5 Primary Bottom-Nav Tabs
    data object Dashboard : AppRoute
    data object AiChat : AppRoute
    data object MyProjects : AppRoute
    data object AgentActivity : AppRoute
    data object AppSettings : AppRoute

    // Dedicated Sub-Screens
    data class NewProject(val initialType: ProjectType = ProjectType.ANDROID_APP) : AppRoute
    data class Workspace(val initialTab: WorkspaceTab = WorkspaceTab.CODE) : AppRoute
    data object SkillsLibrary : AppRoute
    data object AiModelSettings : AppRoute
    data object LocalPcConnection : AppRoute
    data object CloudSettings : AppRoute
    data object ProjectHistory : AppRoute
    data object UserProfile : AppRoute
    data object MemoryVault : AppRoute
}

data class DevMindUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val allFiles: List<ProjectFileEntity> = emptyList(),
    val recentAllLogs: List<TerminalLogEntity> = emptyList(),
    val totalMessageCount: Int = 0,
    val agentTasks: List<AgentTaskEntity> = emptyList(),
    val projectVersions: List<ProjectVersionEntity> = emptyList(),

    val activeProjectId: String? = null,
    val activeProject: ProjectEntity? = null,

    val files: List<ProjectFileEntity> = emptyList(),
    val selectedFileId: String? = null,
    val editorBuffer: String = "",
    val isEditorDirty: Boolean = false,

    val chatSessions: List<ChatSessionEntity> = emptyList(),
    val activeSessionId: String? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val selectedChatMode: ChatMode = ChatMode.CODING_ASSISTANT,
    val selectedAgentRole: AgentRole = AgentRole.ARCHITECT,
    val pendingAttachments: List<ChatAttachment> = emptyList(),
    val isLoadingAttachment: Boolean = false,
    val isChatStreaming: Boolean = false,
    val streamingText: String = "",
    val streamingProvider: String = "",
    val chatErrorMessage: String? = null,
    val lastFailedPrompt: String? = null,
    val omittedContextCount: Int = 0,

    val terminalLogs: List<TerminalLogEntity> = emptyList(),
    val selectedExecutionEnv: ExecutionEnvironment = ExecutionEnvironment.PYTHON,
    val sandboxLimits: SandboxLimits = SandboxLimits(),
    val sandboxRunnerUrl: String = "",
    val hasSandboxToken: Boolean = false,
    val sandboxCapabilities: ProviderCapabilityReport? = null,
    val isProbingSandbox: Boolean = false,
    val activeExecutions: List<ExecutionProcessInfo> = emptyList(),
    val executionHistory: List<ExecutionHistoryRecord> = emptyList(),
    val pendingCommandApproval: PendingCommandApproval? = null,
    val liveExecutionOutput: List<ExecutionOutputLine> = emptyList(),
    val debugIssues: List<DebugIssue> = emptyList(),
    val debugSummary: String = "",
    val isRunningDebug: Boolean = false,
    val isGeneratingTests: Boolean = false,
    val testReportSummary: String = "",
    val debugSessionReport: DebugSessionReport? = null,
    val proposedDebugFixes: List<ProposedDebugFix> = emptyList(),
    val isRunningAutonomousDebug: Boolean = false,
    val selectedTestSuite: TestSuiteKind = TestSuiteKind.STATIC_ANALYSIS,
    val testSuiteResults: List<TestSuiteResult> = emptyList(),
    val isRunningTestSuite: Boolean = false,
    val hybridGateway: HybridGatewayState = HybridGatewayState(),

    val isAutonomousBuilding: Boolean = false,
    val autonomousSteps: List<AgentStepStatus> = emptyList(),
    val activeBuildStatus: String = "",
    val lastBuildPlan: AutonomousBuildPlan? = null,

    val isOrchestrating: Boolean = false,
    val orchestrationRunId: String? = null,
    val orchestrationProgress: OrchestrationProgress = OrchestrationProgress(),
    val orchestrationTasks: List<OrchestrationTask> = emptyList(),
    val agentMessages: List<AgentMessage> = emptyList(),
    val pendingApproval: PendingApprovalRequest? = null,
    val orchestrationError: String? = null,

    val isCodingEngineRunning: Boolean = false,
    val codingEngineSteps: List<CodingStepProgress> = emptyList(),
    val codingEngineReviewNotes: String = "",
    val codingEngineStatus: String = "",
    val pendingCodeChanges: List<FileChangeProposal> = emptyList(),
    val fileVersions: List<FileVersionSnapshot> = emptyList(),
    val workspaceFolders: List<String> = emptyList(),
    val codeSearchHits: List<CodeSearchHit> = emptyList(),
    val detectedDependencies: List<DependencyItem> = emptyList(),

    val universalBuilder: UniversalBuilderState = UniversalBuilderState(),

    val memories: List<MemoryItemEntity> = emptyList(),
    val skills: List<SkillEntity> = emptyList(),
    val autoLoadedSkillIds: Set<String> = emptySet(),
    val autoLoadedSkillReasons: Map<String, String> = emptyMap(),

    val modelConfigs: List<ModelConfigEntity> = emptyList(),
    val activeModelConfig: ModelConfigEntity? = null,
    val testingConfigId: String? = null,
    val isCheckingAllModels: Boolean = false,
    val ollamaModels: List<OllamaModelInfo> = emptyList(),
    val discoveredModelsByConfig: Map<String, List<OllamaModelInfo>> = emptyMap(),
    val storedCredentialIds: Set<String> = emptySet(),
    val hardwareProfile: DeviceHardwareProfile = DeviceHardwareProfile(6144, 3072, 4, false),
    val lastRoutingDecision: ModelRoutingDecision? = null,
    val chatFallbackAlternatives: List<ModelConfigEntity> = emptyList(),

    val preferences: AppPreferences = AppPreferences(),
    val cloudProfile: UserCloudProfile? = null,
    val cloudProjects: List<ProjectCloudDoc> = emptyList(),
    val isOnline: Boolean = true,
    val pendingSyncCount: Int = 0,
    val isCloudSyncing: Boolean = false,
    val lastSyncSummary: SyncSummary? = null,

    val errorMessage: String? = null,
    val toastMessage: String? = null
) {
    val selectedFile: ProjectFileEntity?
        get() = files.firstOrNull { it.id == selectedFileId } ?: files.firstOrNull()

    val activeSession: ChatSessionEntity?
        get() = chatSessions.firstOrNull { it.id == activeSessionId } ?: chatSessions.firstOrNull()

    val totalLinesAcrossProjects: Int
        get() = allFiles.sumOf { it.content.count { c -> c == '\n' } + 1 }

    val fileCountByProject: Map<String, Int>
        get() = allFiles.groupingBy { it.projectId }.eachCount()
}
