package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.network.NetworkMonitor
import com.example.core.security.SecureCredentialVault
import com.example.core.validation.DevMindInputValidator
import com.example.data.chat.ChatAttachmentLoader
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.OfflineSyncManager
import com.example.data.cloud.SyncEntityType
import com.example.data.local.ModelConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.data.local.SkillEntity
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.repository.DevMindRepository
import com.example.domain.model.AgentRole
import com.example.domain.model.AgentStepStatus
import com.example.domain.model.ChatMode
import com.example.domain.model.DeviceHardwareProfile
import com.example.domain.model.LogLevel
import com.example.domain.model.ModelAvailabilityState
import com.example.domain.model.ProjectType
import com.example.domain.model.ProviderAdapter
import com.example.domain.model.RoutingPolicy
import com.example.domain.model.RoutingTaskProfile
import com.example.domain.model.SkillAutoRouter
import com.example.domain.model.SkillCodec
import com.example.domain.model.SmartContextBuilder
import com.example.domain.model.SmartModelRouter
import com.example.domain.model.StepExecutionState
import com.example.domain.model.TaskComplexity
import com.example.domain.model.buildAttachmentSummary
import com.example.domain.model.detectLanguageFromPath
import com.example.domain.model.estimateContextTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.example.domain.builder.BuilderPauseController
import com.example.domain.builder.UniversalBuilderGateway
import com.example.domain.builder.UniversalProjectBuilder
import com.example.domain.coding.AutonomousCodingEngine
import com.example.domain.coding.CodingEngineGateway
import com.example.domain.coding.CodingTaskContext
import com.example.domain.model.AgentMessage
import com.example.domain.model.BuilderConfirmationRequest
import com.example.domain.model.ChangeOperation
import com.example.domain.model.ChangeStatus
import com.example.domain.model.CodeSearchHit
import com.example.domain.model.DependencyInspector
import com.example.domain.model.DependencyItem
import com.example.domain.model.FileChangeProposal
import com.example.domain.model.FileVersionSnapshot
import com.example.domain.model.OrchestrationProgress
import com.example.domain.model.OrchestrationTask
import com.example.domain.model.OrchestrationTaskStatus
import com.example.domain.model.PendingApprovalRequest
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.UniversalBuildStatus
import com.example.domain.model.UniversalBuilderState
import com.example.data.remote.PcAgentGatewayClient
import com.example.data.remote.RemoteSandboxExecutionProvider
import com.example.domain.debug.AutonomousDebugEngine
import com.example.domain.debug.DebugEngineGateway
import com.example.domain.execution.LocalWorkspaceCommandProvider
import com.example.domain.execution.SecureExecutionEngine
import com.example.domain.model.CommandSecurityGuard
import com.example.domain.model.DebugFixStatus
import com.example.domain.model.DebugIssue
import com.example.domain.model.ExecutionEnvironment
import com.example.domain.model.ExecutionOutputLine
import com.example.domain.model.ExecutionRequest
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.ExecutionStreamType
import com.example.domain.model.HybridConnectionState
import com.example.domain.model.HybridSyncTask
import com.example.domain.model.PendingCommandApproval
import com.example.domain.model.ProposedDebugFix
import com.example.domain.model.ProviderCapabilityReport
import com.example.domain.model.SandboxLimits
import com.example.domain.model.SpecialistAgentCatalog
import com.example.domain.model.TestRunStatus
import com.example.domain.model.TestSuiteKind
import com.example.domain.model.TestSuiteResult
import com.example.domain.testing.TestingSuiteEngine
import com.example.domain.testing.TestingSuiteGateway
import java.util.UUID
import com.example.domain.orchestration.MissionContext
import com.example.domain.orchestration.MultiAgentOrchestrator
import com.example.domain.orchestration.OrchestratorGateway
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "DevMindViewModel"

class DevMindViewModel(
    private val repository: DevMindRepository,
    private val cloudSync: CloudSyncRepository,
    private val syncManager: OfflineSyncManager,
    private val prefsRepo: AppPreferencesRepository,
    private val networkMonitor: NetworkMonitor,
    private val credentialVault: SecureCredentialVault,
    private val hardwareProfile: DeviceHardwareProfile,
    private val currentUserId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DevMindUiState(
            hardwareProfile = hardwareProfile,
            storedCredentialIds = credentialVault.storedProviderIds()
        )
    )
    val uiState: StateFlow<DevMindUiState> = _uiState.asStateFlow()

    private val _routeStack = MutableStateFlow<List<AppRoute>>(listOf(AppRoute.Dashboard))
    val routeStack: StateFlow<List<AppRoute>> = _routeStack.asStateFlow()

    private val _activeWorkspaceTab = MutableStateFlow(WorkspaceTab.CODE)
    val activeWorkspaceTab: StateFlow<WorkspaceTab> = _activeWorkspaceTab.asStateFlow()

    private var projectScopedJob: Job? = null
    private var sessionMessagesJob: Job? = null
    private var chatJob: Job? = null
    private var buildJob: Job? = null
    private var orchestrationJob: Job? = null
    private var codingEngineJob: Job? = null
    private var universalBuildJob: Job? = null
    private val builderPauseController = BuilderPauseController()
    private var builderConfirmDeferred: CompletableDeferred<Boolean>? = null
    private var pendingApprovalDeferred: CompletableDeferred<Boolean>? = null
    private val executionJobs = mutableMapOf<String, Job>()
    private val sandboxTokenKey = "sandbox_runner_token"

    private val localCommandProvider = LocalWorkspaceCommandProvider(
        workspaceFs = repository.getWorkspaceFilesystemOrNull(),
        workspaceInspector = { projectId, cmd -> inspectWorkspaceCommand(projectId, cmd) }
    )
    private val remoteSandboxProvider = RemoteSandboxExecutionProvider(
        baseUrlProvider = { _uiState.value.sandboxRunnerUrl },
        bearerTokenProvider = { credentialVault.getCredential(sandboxTokenKey) },
        workspaceFilesProvider = { projectId -> repository.readWorkspaceFilesSnapshot(projectId) }
    )
    private val executionEngine = SecureExecutionEngine(
        localInspector = localCommandProvider,
        remoteProviders = listOf(remoteSandboxProvider)
    )
    private val pcAgentTokenKey = "pc_agent_device_token"
    private val pcAgentClient = PcAgentGatewayClient()

    private val autonomousDebugEngine = AutonomousDebugEngine(object : DebugEngineGateway {
        override suspend fun getProjectFiles(projectId: String): List<ProjectFileEntity> =
            if (_uiState.value.activeProjectId == projectId) _uiState.value.files else emptyList()

        override suspend fun analyzeWithAi(projectId: String, prompt: String): Pair<String, String> =
            repository.executeOrchestratedAgentPrompt(
                projectId = projectId,
                agent = SpecialistAgentCatalog.DEBUGGING_AGENT,
                userPrompt = prompt
            )

        override suspend fun runStaticAnalysis(files: List<ProjectFileEntity>): List<DebugIssue> =
            repository.runStaticAnalysis(files)

        override suspend fun applyFileFix(projectId: String, path: String, content: String, source: String): Boolean {
            return runCatching {
                repository.saveFile(
                    projectId = projectId,
                    path = path,
                    content = content,
                    changeSource = source,
                    versionSummary = "Applied approved debug fix"
                )
            }.isSuccess
        }
    })

    private val testingSuiteEngine = TestingSuiteEngine(object : TestingSuiteGateway {
        override suspend fun getProjectFiles(projectId: String): List<ProjectFileEntity> =
            if (_uiState.value.activeProjectId == projectId) _uiState.value.files else emptyList()

        override suspend fun runStaticAnalysis(files: List<ProjectFileEntity>): List<DebugIssue> =
            repository.runStaticAnalysis(files)

        override suspend fun executeRemoteSuite(projectId: String, kind: TestSuiteKind, command: String): TestSuiteResult? {
            val state = _uiState.value
            val capMap = state.sandboxCapabilities?.let { mapOf(it.providerId to it) } ?: emptyMap()
            val req = ExecutionRequest(
                projectId = projectId,
                environment = state.selectedExecutionEnv,
                command = command,
                limits = state.sandboxLimits
            )
            val result = executionEngine.execute(request = req, cachedCapabilities = capMap)
            repository.recordExecution(result.historyRecord)
            if (result.process.status == ExecutionStatus.INFRASTRUCTURE_MISSING) return null
            val ok = result.process.status == ExecutionStatus.SUCCEEDED
            return TestSuiteResult(
                kind = kind,
                status = if (ok) TestRunStatus.PASSED else TestRunStatus.FAILED,
                passedCount = if (ok) 1 else 0,
                failedCount = if (ok) 0 else 1,
                summary = "${kind.label}: ${result.process.status.label} (${command})",
                outputLog = result.outputLines.joinToString("\n") { it.text }.take(1500),
                backendUsed = result.process.providerName
            )
        }
    })

    init {
        viewModelScope.launch { repository.ensureDefaultsInitialized() }
        viewModelScope.launch {
            executionEngine.activeProcesses.collectLatest { procs ->
                _uiState.update { it.copy(activeExecutions = procs) }
            }
        }
        viewModelScope.launch {
            prefsRepo.preferences.collectLatest { prefs ->
                var deviceId = prefs.pcAgentDeviceId
                if (deviceId.isBlank()) {
                    deviceId = "devmind-${UUID.randomUUID().toString().take(8)}"
                    prefsRepo.setPcAgentDeviceId(deviceId)
                }
                val hasPcToken = credentialVault.hasCredential(pcAgentTokenKey)
                _uiState.update {
                    it.copy(
                        preferences = prefs,
                        sandboxRunnerUrl = prefs.sandboxRunnerUrl,
                        hasSandboxToken = credentialVault.hasCredential(sandboxTokenKey),
                        sandboxLimits = SandboxLimits(
                            cpuCores = prefs.sandboxCpuLimit,
                            memoryMb = prefs.sandboxMemoryMb,
                            timeoutSeconds = prefs.sandboxTimeoutSec,
                            allowNetwork = prefs.sandboxAllowNetwork
                        ),
                        hybridGateway = it.hybridGateway.copy(
                            endpointUrl = prefs.pcAgentUrl,
                            deviceId = deviceId,
                            isPaired = hasPcToken
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.projects.collectLatest { list ->
                val currentActiveId = _uiState.value.activeProjectId
                val nextActiveId = when {
                    currentActiveId != null && list.any { it.id == currentActiveId } -> currentActiveId
                    else -> list.firstOrNull()?.id
                }
                _uiState.update { state ->
                    state.copy(
                        projects = list,
                        activeProjectId = nextActiveId,
                        activeProject = list.firstOrNull { it.id == nextActiveId }
                    )
                }
                if (nextActiveId != currentActiveId) {
                    subscribeToProject(nextActiveId)
                }
            }
        }
        viewModelScope.launch {
            repository.allFiles.collectLatest { all ->
                _uiState.update { it.copy(allFiles = all) }
            }
        }
        viewModelScope.launch {
            repository.recentLogs.collectLatest { logs ->
                _uiState.update { it.copy(recentAllLogs = logs) }
            }
        }
        viewModelScope.launch {
            repository.totalMessageCount.collectLatest { count ->
                _uiState.update { it.copy(totalMessageCount = count) }
            }
        }
        viewModelScope.launch {
            repository.skills.collectLatest { skills ->
                _uiState.update { state ->
                    val proj = state.activeProject
                    val res = SkillAutoRouter.resolve(
                        allSkills = skills,
                        projectType = proj?.let { ProjectType.fromName(it.type) },
                        projectStack = "${proj?.stack.orEmpty()} ${proj?.description.orEmpty()}",
                        filePaths = state.files.map { it.path },
                        agentRole = state.selectedAgentRole,
                        autoLoadEnabled = state.preferences.autoLoadSkills
                    )
                    state.copy(
                        skills = skills,
                        autoLoadedSkillIds = res.autoLoadedIds,
                        autoLoadedSkillReasons = res.matchReasons
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.modelConfigs.collectLatest { configs ->
                _uiState.update { it.copy(modelConfigs = configs) }
            }
        }
        viewModelScope.launch {
            repository.activeModelConfig.collectLatest { active ->
                _uiState.update { it.copy(activeModelConfig = active) }
            }
        }
        viewModelScope.launch {
            repository.agentTasks.collectLatest { tasks ->
                _uiState.update { it.copy(agentTasks = tasks) }
            }
        }
        viewModelScope.launch {
            repository.projectVersions.collectLatest { versions ->
                _uiState.update { it.copy(projectVersions = versions) }
            }
        }
        viewModelScope.launch {
            repository.pendingSyncCount.collectLatest { pending ->
                _uiState.update { it.copy(pendingSyncCount = pending) }
            }
        }

        // Observe connectivity and auto-sync queued offline changes when internet returns
        viewModelScope.launch {
            var wasOffline = !networkMonitor.checkCurrentlyOnline()
            networkMonitor.isOnline.collectLatest { online ->
                _uiState.update { it.copy(isOnline = online) }
                if (online && currentUserId.isNotBlank() && _uiState.value.preferences.cloudAutoSync) {
                    if (wasOffline || _uiState.value.pendingSyncCount > 0) {
                        runBidirectionalSync(silent = true)
                    }
                }
                wasOffline = !online
            }
        }

        // Auth-gated Firestore observation for signed-in Google user
        if (currentUserId.isNotBlank()) {
            observeCloudState()
        }
    }

    private fun observeCloudState() {
        viewModelScope.launch {
            cloudSync.observeProfile()
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Profile sync warning: ${(fsError ?: error).message}")
                }
                .collectLatest { profile ->
                    _uiState.update { it.copy(cloudProfile = profile) }
                    if (profile == null) {
                        val user = com.example.core.firebase.FirebaseAvailability.currentUserOrNull()
                        if (user != null) {
                            cloudSync.upsertProfile(
                                displayName = user.displayName ?: "Developer",
                                email = user.email.orEmpty(),
                                bio = "Autonomous Software Engineer",
                                preferredRole = AgentRole.ARCHITECT.name,
                                prefs = _uiState.value.preferences
                            )
                        }
                    }
                }
        }
        viewModelScope.launch {
            cloudSync.observeProjects()
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Projects sync warning: ${(fsError ?: error).message}")
                }
                .collectLatest { docs ->
                    _uiState.update { it.copy(cloudProjects = docs) }
                }
        }
    }

    private fun subscribeToProject(projectId: String?) {
        projectScopedJob?.cancel()
        sessionMessagesJob?.cancel()
        if (projectId == null) {
            _uiState.update {
                it.copy(
                    activeProject = null,
                    files = emptyList(),
                    selectedFileId = null,
                    editorBuffer = "",
                    isEditorDirty = false,
                    chatSessions = emptyList(),
                    activeSessionId = null,
                    messages = emptyList(),
                    pendingAttachments = emptyList(),
                    chatErrorMessage = null,
                    lastFailedPrompt = null,
                    omittedContextCount = 0,
                    terminalLogs = emptyList(),
                    memories = emptyList(),
                    debugIssues = emptyList(),
                    debugSummary = "",
                    testReportSummary = "",
                    orchestrationTasks = emptyList(),
                    agentMessages = emptyList(),
                    orchestrationRunId = null,
                    orchestrationProgress = OrchestrationProgress(),
                    orchestrationError = null,
                    pendingCodeChanges = emptyList(),
                    fileVersions = emptyList(),
                    workspaceFolders = emptyList(),
                    codeSearchHits = emptyList(),
                    detectedDependencies = emptyList(),
                    codingEngineSteps = emptyList(),
                    codingEngineReviewNotes = "",
                    codingEngineStatus = ""
                )
            }
            return
        }

        projectScopedJob = viewModelScope.launch {
            launch {
                repository.observeProject(projectId).collectLatest { project ->
                    _uiState.update { state ->
                        val res = SkillAutoRouter.resolve(
                            allSkills = state.skills,
                            projectType = project?.let { ProjectType.fromName(it.type) },
                            projectStack = "${project?.stack.orEmpty()} ${project?.description.orEmpty()}",
                            filePaths = state.files.map { it.path },
                            agentRole = state.selectedAgentRole,
                            autoLoadEnabled = state.preferences.autoLoadSkills
                        )
                        state.copy(
                            activeProject = project,
                            autoLoadedSkillIds = res.autoLoadedIds,
                            autoLoadedSkillReasons = res.matchReasons
                        )
                    }
                }
            }
            launch {
                repository.observeFiles(projectId).collectLatest { files ->
                    _uiState.update { state ->
                        val keepSelected = files.firstOrNull { it.id == state.selectedFileId }
                        val resolved = keepSelected ?: files.firstOrNull()
                        val shouldReplaceBuffer = resolved != null && (
                            resolved.id != state.selectedFileId || !state.isEditorDirty
                        )
                        val proj = state.activeProject
                        val res = SkillAutoRouter.resolve(
                            allSkills = state.skills,
                            projectType = proj?.let { ProjectType.fromName(it.type) },
                            projectStack = "${proj?.stack.orEmpty()} ${proj?.description.orEmpty()}",
                            filePaths = files.map { it.path },
                            agentRole = state.selectedAgentRole,
                            autoLoadEnabled = state.preferences.autoLoadSkills
                        )
                        state.copy(
                            files = files,
                            selectedFileId = resolved?.id,
                            editorBuffer = if (shouldReplaceBuffer) resolved?.content.orEmpty() else state.editorBuffer,
                            isEditorDirty = if (shouldReplaceBuffer) false else state.isEditorDirty,
                            autoLoadedSkillIds = res.autoLoadedIds,
                            autoLoadedSkillReasons = res.matchReasons,
                            detectedDependencies = DependencyInspector.detect(files.map { it.path to it.content })
                        )
                    }
                }
            }
            launch {
                val ensured = repository.ensureDefaultSession(
                    projectId = projectId,
                    chatMode = _uiState.value.selectedChatMode,
                    agentRole = _uiState.value.selectedAgentRole
                )
                repository.observeSessions(projectId).collectLatest { sessions ->
                    val currentSessionId = _uiState.value.activeSessionId
                    val resolved = sessions.firstOrNull { it.id == currentSessionId }
                        ?: sessions.firstOrNull()
                        ?: ensured
                    _uiState.update { state ->
                        state.copy(
                            chatSessions = sessions,
                            activeSessionId = resolved.id,
                            selectedChatMode = if (resolved.id != currentSessionId) ChatMode.fromName(resolved.chatMode) else state.selectedChatMode,
                            selectedAgentRole = if (resolved.id != currentSessionId) AgentRole.fromName(resolved.defaultAgentRole) else state.selectedAgentRole
                        )
                    }
                    if (resolved.id != currentSessionId || sessionMessagesJob?.isActive != true) {
                        subscribeToSessionMessages(resolved.id)
                    }
                }
            }
            launch {
                repository.observeTerminalLogs(projectId).collectLatest { logs ->
                    _uiState.update { it.copy(terminalLogs = logs) }
                }
            }
            launch {
                repository.observeExecutionHistory(projectId).collectLatest { history ->
                    _uiState.update { it.copy(executionHistory = history) }
                }
            }
            launch {
                repository.observeMemories(projectId).collectLatest { mems ->
                    _uiState.update { it.copy(memories = mems) }
                }
            }
            launch {
                repository.observeOrchestrationTasks(projectId).collectLatest { tasks ->
                    _uiState.update { state ->
                        val activeRun = state.orchestrationRunId ?: tasks.lastOrNull()?.runId
                        val filtered = if (activeRun != null) tasks.filter { it.runId == activeRun } else tasks
                        val done = filtered.count { it.status == OrchestrationTaskStatus.COMPLETED }
                        val failed = filtered.count { it.status == OrchestrationTaskStatus.FAILED }
                        val total = filtered.size
                        val frac = if (total > 0) (done + failed).toFloat() / total.toFloat() else 0f
                        state.copy(
                            orchestrationTasks = tasks,
                            orchestrationRunId = state.orchestrationRunId ?: activeRun,
                            orchestrationProgress = if (state.isOrchestrating) {
                                state.orchestrationProgress.copy(
                                    completed = done,
                                    failed = failed,
                                    total = total,
                                    fraction = frac.coerceIn(0f, 1f)
                                )
                            } else {
                                OrchestrationProgress(
                                    completed = done,
                                    failed = failed,
                                    total = total,
                                    fraction = frac.coerceIn(0f, 1f),
                                    currentStage = if (total > 0) "Last run: $done/$total completed" else "Idle"
                                )
                            }
                        )
                    }
                }
            }
            launch {
                repository.observeAgentMessages(projectId).collectLatest { msgs ->
                    _uiState.update { it.copy(agentMessages = msgs) }
                }
            }
            launch {
                repository.observeFileVersions(projectId).collectLatest { versions ->
                    _uiState.update { it.copy(fileVersions = versions) }
                }
            }
            launch {
                repository.observePendingCodeChanges(projectId).collectLatest { changes ->
                    _uiState.update { it.copy(pendingCodeChanges = changes) }
                }
            }
            launch {
                repository.observeWorkspaceFolders(projectId).collectLatest { folders ->
                    _uiState.update { it.copy(workspaceFolders = folders) }
                }
            }
        }
    }

    private fun subscribeToSessionMessages(sessionId: String) {
        sessionMessagesJob?.cancel()
        sessionMessagesJob = viewModelScope.launch {
            repository.observeSessionMessages(sessionId).collectLatest { msgs ->
                val trimmed = SmartContextBuilder.trimHistory(msgs)
                _uiState.update {
                    it.copy(
                        messages = msgs,
                        omittedContextCount = trimmed.omittedCount
                    )
                }
            }
        }
    }

    // --- Navigation Stack ---

    fun selectBottomTab(tab: BottomNavTab) {
        val target: AppRoute = when (tab) {
            BottomNavTab.HOME -> AppRoute.Dashboard
            BottomNavTab.CHAT -> AppRoute.AiChat
            BottomNavTab.PROJECTS -> AppRoute.MyProjects
            BottomNavTab.AGENTS -> AppRoute.AgentActivity
            BottomNavTab.SETTINGS -> AppRoute.AppSettings
        }
        _routeStack.value = listOf(target)
    }

    fun navigateTo(route: AppRoute) {
        if (route is AppRoute.Workspace) {
            _activeWorkspaceTab.value = route.initialTab
        }
        _routeStack.update { stack ->
            if (stack.lastOrNull() == route) stack else stack + route
        }
    }

    fun popBack(): Boolean {
        val current = _routeStack.value
        return if (current.size > 1) {
            _routeStack.value = current.dropLast(1)
            true
        } else if (current.lastOrNull() != AppRoute.Dashboard) {
            _routeStack.value = listOf(AppRoute.Dashboard)
            true
        } else {
            false
        }
    }

    fun selectWorkspaceTab(tab: WorkspaceTab) {
        _activeWorkspaceTab.value = tab
    }

    fun openProject(projectId: String, tab: WorkspaceTab = WorkspaceTab.CODE) {
        _uiState.update {
            it.copy(
                activeProjectId = projectId,
                activeProject = it.projects.firstOrNull { p -> p.id == projectId },
                debugIssues = emptyList(),
                debugSummary = "",
                testReportSummary = "",
                autonomousSteps = emptyList()
            )
        }
        subscribeToProject(projectId)
        navigateTo(AppRoute.Workspace(tab))
    }

    fun createProject(
        name: String,
        description: String,
        type: ProjectType,
        stackOverride: String? = null,
        launchAutonomousBuild: Boolean = false
    ) {
        if (name.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a project name.") }
            return
        }
        viewModelScope.launch {
            try {
                val created = repository.createProject(name, description, type, stackOverride)
                _uiState.update {
                    it.copy(
                        activeProjectId = created.id,
                        activeProject = created,
                        toastMessage = "Created ${created.name}"
                    )
                }
                subscribeToProject(created.id)
                if (_uiState.value.preferences.cloudAutoSync && _uiState.value.isOnline && currentUserId.isNotBlank()) {
                    cloudSync.upsertProject(created, 0, 1)
                }
                val nextTab = if (launchAutonomousBuild) WorkspaceTab.AGENTS else WorkspaceTab.CODE
                _routeStack.update { listOf(AppRoute.MyProjects, AppRoute.Workspace(nextTab)) }
                _activeWorkspaceTab.value = nextTab
                if (launchAutonomousBuild && description.isNotBlank()) {
                    runAutonomousProjectBuild(description)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create project", e)
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to create project.") }
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            try {
                repository.deleteProject(projectId)
                if (_uiState.value.isOnline && currentUserId.isNotBlank()) {
                    cloudSync.deleteProject(projectId)
                }
                _uiState.update { it.copy(toastMessage = "Project deleted") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Delete failed.") }
            }
        }
    }

    // --- File Explorer & Code Editor ---

    fun selectFileAndOpenEditor(file: ProjectFileEntity) {
        _uiState.update {
            it.copy(
                selectedFileId = file.id,
                editorBuffer = file.content,
                isEditorDirty = false
            )
        }
        _activeWorkspaceTab.value = WorkspaceTab.CODE
    }

    fun onEditorContentChanged(newContent: String) {
        _uiState.update {
            it.copy(editorBuffer = newContent, isEditorDirty = true)
        }
    }

    fun saveCurrentFile() {
        val projectId = _uiState.value.activeProjectId ?: return
        val file = _uiState.value.selectedFile ?: return
        val content = _uiState.value.editorBuffer
        viewModelScope.launch {
            try {
                repository.saveFile(projectId, file.path, content, file.language)
                repository.logTerminal(projectId, LogLevel.SUCCESS, "Editor", "Saved ${file.path} (${content.lines().size} lines)")
                if (_uiState.value.preferences.autoAnalyzeOnSave) {
                    val all = repository.getFiles(projectId)
                    val issues = repository.runStaticAnalysis(all)
                    _uiState.update { it.copy(debugIssues = issues) }
                }
                _uiState.update { it.copy(isEditorDirty = false, toastMessage = "Saved ${file.path}") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to save file.") }
            }
        }
    }

    fun createNewFile(path: String, initialContent: String = "") {
        val projectId = _uiState.value.activeProjectId ?: return
        val trimmed = path.trim().trimStart('/')
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter a valid relative file path.") }
            return
        }
        viewModelScope.launch {
            try {
                val created = repository.saveFile(projectId, trimmed, initialContent, detectLanguageFromPath(trimmed))
                repository.logTerminal(projectId, LogLevel.INFO, "FileSystem", "Created $trimmed")
                _uiState.update {
                    it.copy(
                        selectedFileId = created.id,
                        editorBuffer = created.content,
                        isEditorDirty = false,
                        toastMessage = "Created $trimmed"
                    )
                }
                _activeWorkspaceTab.value = WorkspaceTab.CODE
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to create file.") }
            }
        }
    }

    fun applyCodeBlockToFile(path: String, code: String) {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            try {
                val saved = repository.saveFile(projectId, path, code, detectLanguageFromPath(path))
                repository.logTerminal(projectId, LogLevel.AGENT, "ApplyCode", "Applied AI code block to ${saved.path}")
                _uiState.update {
                    it.copy(
                        selectedFileId = saved.id,
                        editorBuffer = saved.content,
                        isEditorDirty = false,
                        toastMessage = "Applied to ${saved.path}"
                    )
                }
                navigateTo(AppRoute.Workspace(WorkspaceTab.CODE))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to apply code.") }
            }
        }
    }

    fun deleteFile(file: ProjectFileEntity) {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            repository.deleteFile(projectId, file)
            _uiState.update { it.copy(toastMessage = "Deleted ${file.path}") }
        }
    }

    // --- AI Chat Engine (Multi-Session, Modes, Attachments, Streaming, Retry & Regenerate) ---

    fun selectAgentRole(role: AgentRole) {
        _uiState.update { it.copy(selectedAgentRole = role) }
        val sessionId = _uiState.value.activeSessionId ?: return
        viewModelScope.launch { repository.updateSessionAgentRole(sessionId, role) }
    }

    fun selectChatMode(mode: ChatMode) {
        _uiState.update { it.copy(selectedChatMode = mode) }
        val sessionId = _uiState.value.activeSessionId ?: return
        viewModelScope.launch { repository.updateSessionChatMode(sessionId, mode) }
    }

    fun createNewChatSession(title: String = "New Chat") {
        val projectId = _uiState.value.activeProjectId ?: run {
            _uiState.update { it.copy(errorMessage = "Create or select a project first.") }
            return
        }
        viewModelScope.launch {
            val session = repository.createChatSession(
                projectId = projectId,
                title = title,
                chatMode = _uiState.value.selectedChatMode,
                agentRole = _uiState.value.selectedAgentRole
            )
            _uiState.update {
                it.copy(
                    activeSessionId = session.id,
                    messages = emptyList(),
                    pendingAttachments = emptyList(),
                    chatErrorMessage = null,
                    lastFailedPrompt = null,
                    omittedContextCount = 0,
                    toastMessage = "Started new session"
                )
            }
            subscribeToSessionMessages(session.id)
        }
    }

    fun selectChatSession(sessionId: String) {
        val target = _uiState.value.chatSessions.firstOrNull { it.id == sessionId } ?: return
        chatJob?.cancel()
        _uiState.update {
            it.copy(
                activeSessionId = target.id,
                selectedChatMode = ChatMode.fromName(target.chatMode),
                selectedAgentRole = AgentRole.fromName(target.defaultAgentRole),
                pendingAttachments = emptyList(),
                isChatStreaming = false,
                streamingText = "",
                chatErrorMessage = null,
                lastFailedPrompt = null
            )
        }
        subscribeToSessionMessages(target.id)
    }

    fun renameChatSession(sessionId: String, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            repository.renameChatSession(sessionId, newTitle)
            _uiState.update { it.copy(toastMessage = "Session renamed") }
        }
    }

    fun deleteChatSession(sessionId: String) {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            repository.deleteChatSession(sessionId)
            val remaining = repository.getSessions(projectId)
            val next = remaining.firstOrNull() ?: repository.ensureDefaultSession(
                projectId = projectId,
                chatMode = _uiState.value.selectedChatMode,
                agentRole = _uiState.value.selectedAgentRole
            )
            _uiState.update {
                it.copy(
                    activeSessionId = next.id,
                    selectedChatMode = ChatMode.fromName(next.chatMode),
                    selectedAgentRole = AgentRole.fromName(next.defaultAgentRole),
                    chatErrorMessage = null,
                    lastFailedPrompt = null,
                    toastMessage = "Session deleted"
                )
            }
            subscribeToSessionMessages(next.id)
        }
    }

    fun addChatAttachment(context: Context, uri: Uri) {
        if (_uiState.value.pendingAttachments.size >= 5) {
            _uiState.update { it.copy(errorMessage = "Attach up to 5 files per message.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAttachment = true) }
            val result = ChatAttachmentLoader.loadMetadata(context, uri)
            result.onSuccess { attachment ->
                _uiState.update { state ->
                    state.copy(
                        pendingAttachments = state.pendingAttachments + attachment,
                        isLoadingAttachment = false,
                        chatErrorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingAttachment = false,
                        errorMessage = err.localizedMessage ?: "Failed to attach file."
                    )
                }
            }
        }
    }

    fun removeChatAttachment(attachmentId: String) {
        _uiState.update { state ->
            state.copy(pendingAttachments = state.pendingAttachments.filterNot { it.id == attachmentId })
        }
    }

    fun sendChatPrompt(rawPrompt: String, context: Context? = null) {
        val prompt = rawPrompt.trim()
        val projectId = _uiState.value.activeProjectId ?: run {
            _uiState.update { it.copy(errorMessage = "Create or select a project first.") }
            return
        }
        val attachmentsToSend = _uiState.value.pendingAttachments
        if ((prompt.isEmpty() && attachmentsToSend.isEmpty()) || _uiState.value.isChatStreaming) return
        val effectivePrompt = prompt.ifEmpty { "Analyze the attached file(s) and provide actionable engineering feedback." }

        executeChatTurn(
            context = context,
            projectId = projectId,
            prompt = effectivePrompt,
            attachments = attachmentsToSend,
            appendUserMessage = true
        )
    }

    fun retryLastFailedPrompt(context: Context? = null) {
        val projectId = _uiState.value.activeProjectId ?: return
        val retryPrompt = _uiState.value.lastFailedPrompt ?: return
        if (_uiState.value.isChatStreaming) return
        executeChatTurn(
            context = context,
            projectId = projectId,
            prompt = retryPrompt,
            attachments = _uiState.value.pendingAttachments,
            appendUserMessage = false
        )
    }

    fun regenerateLastResponse(context: Context? = null) {
        val projectId = _uiState.value.activeProjectId ?: return
        val sessionId = _uiState.value.activeSessionId ?: return
        if (_uiState.value.isChatStreaming) return
        viewModelScope.launch {
            val msgs = repository.getSessionMessages(sessionId)
            val last = msgs.lastOrNull() ?: return@launch
            val promptToReplay: String
            if (last.role == "model") {
                val previousUser = msgs.dropLast(1).lastOrNull { it.role == "user" } ?: return@launch
                repository.deleteMessageById(last.id, sessionId)
                promptToReplay = previousUser.content
            } else if (last.role == "user") {
                promptToReplay = last.content
            } else {
                return@launch
            }
            executeChatTurn(
                context = context,
                projectId = projectId,
                prompt = promptToReplay,
                attachments = emptyList(),
                appendUserMessage = false
            )
        }
    }

    private fun executeChatTurn(
        context: Context?,
        projectId: String,
        prompt: String,
        attachments: List<com.example.domain.model.ChatAttachment>,
        appendUserMessage: Boolean
    ) {
        val role = _uiState.value.selectedAgentRole
        val mode = _uiState.value.selectedChatMode
        val snapshotConfigs = _uiState.value.modelConfigs
        val prefs = _uiState.value.preferences
        val requiresVision = attachments.any { it.isImage || it.isPdf }

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            val sessionId = _uiState.value.activeSessionId
                ?: repository.ensureDefaultSession(projectId, mode, role).id
            _uiState.update {
                it.copy(
                    activeSessionId = sessionId,
                    isChatStreaming = true,
                    streamingText = "",
                    streamingProvider = _uiState.value.activeModelConfig?.displayName ?: "Cloud AI",
                    chatErrorMessage = null,
                    lastFailedPrompt = null,
                    chatFallbackAlternatives = emptyList(),
                    errorMessage = null
                )
            }
            var attemptedConfig: ModelConfigEntity? = _uiState.value.activeModelConfig
            try {
                // Capture prior history BEFORE inserting current prompt so startChat doesn't duplicate it
                val priorHistory = repository.getSessionMessages(sessionId).let { existing ->
                    if (!appendUserMessage && existing.lastOrNull()?.role == "user") existing.dropLast(1) else existing
                }

                if (appendUserMessage) {
                    val summary = buildAttachmentSummary(attachments)
                    repository.appendMessage(
                        projectId = projectId,
                        role = "user",
                        agentRole = role,
                        providerUsed = "User",
                        content = prompt,
                        sessionId = sessionId,
                        attachmentSummary = summary
                    )
                    _uiState.update { it.copy(pendingAttachments = emptyList()) }
                }

                // Resolve binary/text attachment payloads safely off main thread
                val bitmaps = mutableListOf<android.graphics.Bitmap>()
                val inlineBlobs = mutableListOf<Pair<ByteArray, String>>()
                val textFiles = mutableListOf<Pair<String, String>>()
                attachments.forEach { att ->
                    when {
                        att.isImage && context != null -> {
                            val bmp = ChatAttachmentLoader.loadDownsampledBitmap(context, att.uriString)
                                ?: throw IllegalStateException("Could not decode image '${att.displayName}'.")
                            bitmaps.add(bmp)
                        }
                        att.isPdf && context != null -> {
                            val bytes = ChatAttachmentLoader.loadInlineBytes(
                                context,
                                att.uriString,
                                ChatAttachmentLoader.MAX_PDF_BYTES
                            ) ?: throw IllegalStateException("Could not read PDF '${att.displayName}'.")
                            inlineBlobs.add(bytes to att.mimeType)
                        }
                        att.textContent != null -> {
                            textFiles.add(att.displayName to att.textContent)
                        }
                    }
                }

                // Smart Model Routing (respects Free-First / Local-First / Balanced / Max Capability)
                val routedDecision = if (prefs.autoRouteModels && snapshotConfigs.isNotEmpty()) {
                    val complexity = when {
                        mode == ChatMode.SOFTWARE_ARCHITECT || role == AgentRole.ARCHITECT -> TaskComplexity.COMPLEX
                        mode == ChatMode.GENERAL_ASSISTANT && prompt.length < 180 && !requiresVision -> TaskComplexity.LIGHT
                        else -> TaskComplexity.STANDARD
                    }
                    val requiresCoding = mode != ChatMode.GENERAL_ASSISTANT ||
                        prompt.contains("code", ignoreCase = true) ||
                        prompt.contains("kotlin", ignoreCase = true) ||
                        prompt.contains("bug", ignoreCase = true)
                    val totalChars = prompt.length + textFiles.sumOf { it.second.length }
                    val profile = RoutingTaskProfile(
                        complexity = complexity,
                        requiresCoding = requiresCoding,
                        requiresVision = requiresVision,
                        estimatedContextTokens = estimateContextTokens(totalChars, priorHistory.size),
                        policy = RoutingPolicy.fromName(prefs.routingPolicy)
                    )
                    SmartModelRouter.route(
                        configs = snapshotConfigs,
                        task = profile,
                        hardware = hardwareProfile,
                        hasCredentialFor = { credentialVault.hasCredential(it) }
                    )
                } else null

                attemptedConfig = routedDecision?.selectedModel ?: _uiState.value.activeModelConfig
                if (routedDecision != null) {
                    _uiState.update {
                        it.copy(
                            lastRoutingDecision = routedDecision,
                            streamingProvider = routedDecision.selectedModel.displayName
                        )
                    }
                    repository.logTerminal(
                        projectId,
                        LogLevel.INFO,
                        "ModelRouter",
                        "Selected ${routedDecision.selectedModel.displayName} (${routedDecision.reason})"
                    )
                }

                repository.logTerminal(
                    projectId,
                    LogLevel.AGENT,
                    "${mode.shortLabel}/${role.displayName}",
                    "Prompt dispatched (${prompt.length} chars, ${attachments.size} attachment(s))"
                )

                val skillRes = repository.resolveSkillsForProject(
                    projectId = projectId,
                    agentRole = role,
                    promptText = prompt,
                    autoLoadEnabled = prefs.autoLoadSkills
                )
                if (skillRes.selectedSkills.isNotEmpty()) {
                    repository.logTerminal(
                        projectId,
                        LogLevel.INFO,
                        "SkillRouter",
                        "Loaded ${skillRes.selectedSkills.size} skill(s): ${skillRes.selectedSkills.joinToString(", ") { it.name }}"
                    )
                }

                val (finalText, usedProvider) = repository.streamAgentChat(
                    projectId = projectId,
                    sessionId = sessionId,
                    chatMode = mode,
                    agentRole = role,
                    userPrompt = prompt,
                    configOverride = routedDecision?.selectedModel,
                    autoLoadSkills = prefs.autoLoadSkills,
                    historyOverride = priorHistory,
                    attachmentBitmaps = bitmaps,
                    attachmentTexts = textFiles,
                    inlineBlobs = inlineBlobs
                ) { accumulated, providerLabel ->
                    _uiState.update {
                        it.copy(streamingText = accumulated, streamingProvider = providerLabel)
                    }
                }

                repository.appendMessage(
                    projectId = projectId,
                    role = "model",
                    agentRole = role,
                    providerUsed = usedProvider,
                    content = finalText,
                    sessionId = sessionId
                )
                repository.logTerminal(projectId, LogLevel.SUCCESS, role.displayName, "Response complete via $usedProvider")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                val alternatives = SmartModelRouter.suggestAlternatives(
                    failedConfigId = attemptedConfig?.id.orEmpty(),
                    configs = _uiState.value.modelConfigs,
                    requiresVision = requiresVision,
                    hasCredentialFor = { credentialVault.hasCredential(it) }
                )
                val altHint = if (alternatives.isNotEmpty()) " Switch to an available model below." else " Check connection and retry."
                val msg = "${attemptedConfig?.displayName ?: "Selected provider"} timed out.$altHint"
                repository.logTerminal(projectId, LogLevel.ERROR, role.displayName, msg)
                _uiState.update {
                    it.copy(
                        chatErrorMessage = msg,
                        lastFailedPrompt = prompt,
                        chatFallbackAlternatives = alternatives
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                val alternatives = SmartModelRouter.suggestAlternatives(
                    failedConfigId = attemptedConfig?.id.orEmpty(),
                    configs = _uiState.value.modelConfigs,
                    requiresVision = requiresVision,
                    hasCredentialFor = { credentialVault.hasCredential(it) }
                )
                val rawErr = e.localizedMessage?.take(180) ?: "Provider request failed."
                val altHint = if (alternatives.isNotEmpty()) " Pick an available alternative below." else ""
                val msg = "${attemptedConfig?.displayName ?: "AI provider"} unavailable: $rawErr$altHint"
                repository.logTerminal(projectId, LogLevel.ERROR, role.displayName, msg)
                _uiState.update {
                    it.copy(
                        chatErrorMessage = msg,
                        lastFailedPrompt = prompt,
                        chatFallbackAlternatives = alternatives
                    )
                }
            } finally {
                _uiState.update { it.copy(isChatStreaming = false, streamingText = "", streamingProvider = "") }
            }
        }
    }

    fun stopStreaming() {
        val partial = _uiState.value.streamingText.trim()
        val provider = _uiState.value.streamingProvider.ifBlank { "Stopped" }
        val projectId = _uiState.value.activeProjectId
        val sessionId = _uiState.value.activeSessionId
        val role = _uiState.value.selectedAgentRole

        chatJob?.cancel()
        _uiState.update { it.copy(isChatStreaming = false, streamingText = "", streamingProvider = "") }

        if (partial.isNotEmpty() && projectId != null && !sessionId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.appendMessage(
                    projectId = projectId,
                    role = "model",
                    agentRole = role,
                    providerUsed = "$provider (stopped)",
                    content = partial,
                    sessionId = sessionId
                )
            }
        }
    }

    fun dismissChatError() {
        _uiState.update { it.copy(chatErrorMessage = null) }
    }

    fun clearChat() {
        val sessionId = _uiState.value.activeSessionId ?: return
        viewModelScope.launch {
            repository.clearSessionChat(sessionId)
            _uiState.update {
                it.copy(
                    chatErrorMessage = null,
                    lastFailedPrompt = null,
                    omittedContextCount = 0,
                    toastMessage = "Conversation cleared"
                )
            }
        }
    }

    // --- Autonomous Multi-Agent Builder ---

    fun runAutonomousProjectBuild(brief: String) {
        val project = _uiState.value.activeProject ?: run {
            _uiState.update { it.copy(errorMessage = "Select or create a project first.") }
            return
        }
        val cleanBrief = brief.trim().ifBlank { project.description }
        if (cleanBrief.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Describe what the autonomous agents should build.") }
            return
        }
        if (_uiState.value.isAutonomousBuilding) return

        buildJob?.cancel()
        buildJob = viewModelScope.launch {
            val initialSteps = listOf(
                AgentStepStatus(AgentRole.ARCHITECT, "Design architecture & file graph", StepExecutionState.RUNNING),
                AgentStepStatus(AgentRole.CODER, "Generate production source files", StepExecutionState.PENDING),
                AgentStepStatus(AgentRole.DEBUGGER, "Run static syntax & security audit", StepExecutionState.PENDING),
                AgentStepStatus(AgentRole.TESTER, "Generate automated test suite", StepExecutionState.PENDING)
            )
            _uiState.update {
                it.copy(
                    isAutonomousBuilding = true,
                    autonomousSteps = initialSteps,
                    activeBuildStatus = "Architect agent designing ${project.name}...",
                    errorMessage = null
                )
            }

            try {
                repository.logTerminal(project.id, LogLevel.AGENT, "Architect", "Planning project structure...")
                val plan = repository.generateProjectPlan(project, cleanBrief)
                updateStep(AgentRole.ARCHITECT, StepExecutionState.DONE, "${plan.files.size} files planned")
                repository.logTerminal(project.id, LogLevel.SUCCESS, "Architect", "Planned ${plan.files.size} files.")
                _uiState.update { it.copy(lastBuildPlan = plan) }

                updateStep(AgentRole.CODER, StepExecutionState.RUNNING, "0/${plan.files.size} generated")
                plan.files.forEachIndexed { index, spec ->
                    _uiState.update {
                        it.copy(activeBuildStatus = "Coder writing ${spec.path} (${index + 1}/${plan.files.size})...")
                    }
                    repository.logTerminal(project.id, LogLevel.AGENT, "Coder", "Generating ${spec.path}...")
                    val (_, providerUsed) = repository.generateFileCode(project.id, spec, plan.architectureSummary, cleanBrief)
                    repository.logTerminal(project.id, LogLevel.SUCCESS, "Coder", "Wrote ${spec.path} via $providerUsed")
                    updateStep(AgentRole.CODER, StepExecutionState.RUNNING, "${index + 1}/${plan.files.size} generated")
                }
                updateStep(AgentRole.CODER, StepExecutionState.DONE, "${plan.files.size} source files saved")

                updateStep(AgentRole.DEBUGGER, StepExecutionState.RUNNING, "Scanning generated code...")
                val latestFiles = repository.getFiles(project.id)
                val staticIssues = repository.runStaticAnalysis(latestFiles)
                val errCount = staticIssues.count { it.severity.name == "ERROR" }
                _uiState.update {
                    it.copy(
                        debugIssues = staticIssues,
                        debugSummary = "Static scan: ${latestFiles.size} file(s), $errCount error(s)."
                    )
                }
                updateStep(AgentRole.DEBUGGER, StepExecutionState.DONE, "$errCount error(s), ${staticIssues.size - errCount} warn/info")

                updateStep(AgentRole.TESTER, StepExecutionState.RUNNING, "Authoring unit test suite...")
                val (testSummary, testFiles) = repository.generateTestSuite(project.id)
                _uiState.update { it.copy(testReportSummary = "$testSummary (${testFiles.size} file(s) created)") }
                updateStep(AgentRole.TESTER, StepExecutionState.DONE, "${testFiles.size} test file(s) added")

                val totalBuiltFiles = latestFiles.size + testFiles.size
                repository.createProjectVersion(
                    projectId = project.id,
                    summary = "Autonomous build generated $totalBuiltFiles files",
                    changeSource = "Multi-Agent Builder"
                )
                repository.recordAgentTask(
                    projectId = project.id,
                    agentRole = AgentRole.ARCHITECT,
                    title = "Build ${project.name}",
                    status = "DONE",
                    detail = "$totalBuiltFiles files scaffolded & tested"
                )

                if (_uiState.value.preferences.cloudAutoSync && _uiState.value.isOnline && currentUserId.isNotBlank()) {
                    runBidirectionalSync(silent = true)
                }

                _uiState.update {
                    it.copy(
                        activeBuildStatus = "Autonomous build finished — $totalBuiltFiles files ready.",
                        toastMessage = "Built $totalBuiltFiles files!"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                failRunningStep("Timed out")
                _uiState.update { it.copy(errorMessage = "Build timed out. Retry or inspect generated files.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Autonomous build failed."
                failRunningStep(msg.take(40))
                repository.logTerminal(project.id, LogLevel.ERROR, "Pipeline", msg)
                _uiState.update { it.copy(errorMessage = msg) }
            } finally {
                _uiState.update { it.copy(isAutonomousBuilding = false) }
            }
        }
    }

    private fun updateStep(role: AgentRole, newState: StepExecutionState, detail: String) {
        _uiState.update { state ->
            state.copy(
                autonomousSteps = state.autonomousSteps.map { step ->
                    if (step.role == role) step.copy(state = newState, detail = detail) else step
                }
            )
        }
    }

    private fun failRunningStep(detail: String) {
        _uiState.update { state ->
            state.copy(
                autonomousSteps = state.autonomousSteps.map { step ->
                    if (step.state == StepExecutionState.RUNNING) step.copy(state = StepExecutionState.FAILED, detail = detail) else step
                }
            )
        }
    }

    fun cancelAutonomousBuild() {
        buildJob?.cancel()
        _uiState.update { it.copy(isAutonomousBuilding = false, activeBuildStatus = "Cancelled by user.") }
    }

    // --- 17-Agent Stateful Orchestration Engine ---

    private fun buildOrchestrator(): MultiAgentOrchestrator {
        val gateway = object : OrchestratorGateway {
            override suspend fun executeAgentLlm(
                agent: SpecialistAgent,
                projectId: String,
                userPrompt: String
            ): Pair<String, String> = repository.executeOrchestratedAgentPrompt(
                projectId = projectId,
                agent = agent,
                userPrompt = userPrompt,
                autoLoadSkills = _uiState.value.preferences.autoLoadSkills
            )

            override suspend fun fileExists(projectId: String, path: String): Boolean =
                repository.fileExists(projectId, path)

            override suspend fun writeFile(projectId: String, path: String, content: String): Boolean {
                repository.saveFile(projectId, path, content, detectLanguageFromPath(path))
                return true
            }

            override suspend fun deleteFile(projectId: String, path: String): Boolean =
                repository.deleteFileByPath(projectId, path)

            override suspend fun runStaticScan(projectId: String): Pair<Int, String> {
                val files = repository.getFiles(projectId)
                val issues = repository.runStaticAnalysis(files)
                val errCount = issues.count { it.severity.name == "ERROR" }
                _uiState.update {
                    it.copy(
                        debugIssues = issues,
                        debugSummary = "Static scan: ${files.size} file(s), $errCount error(s)."
                    )
                }
                val summary = if (issues.isEmpty()) {
                    "No static issues across ${files.size} file(s)."
                } else {
                    issues.take(4).joinToString("; ") { "${it.filePath}:${it.lineNumber} ${it.message}" }
                }
                return errCount to summary
            }

            override suspend fun persistTask(task: OrchestrationTask) {
                val projectId = _uiState.value.activeProjectId ?: return
                repository.upsertOrchestrationTask(projectId, task)
            }

            override suspend fun recordMessage(message: AgentMessage) {
                repository.insertAgentMessage(message)
            }

            override suspend fun logEvent(projectId: String, level: String, source: String, message: String) {
                repository.logTerminal(projectId, LogLevel.fromName(level), source, message)
            }

            override suspend fun requestUserApproval(request: PendingApprovalRequest): Boolean {
                val deferred = CompletableDeferred<Boolean>()
                pendingApprovalDeferred?.cancel()
                pendingApprovalDeferred = deferred
                _uiState.update { it.copy(pendingApproval = request) }
                return try {
                    deferred.await()
                } finally {
                    if (pendingApprovalDeferred === deferred) {
                        pendingApprovalDeferred = null
                        _uiState.update { it.copy(pendingApproval = null) }
                    }
                }
            }
        }
        return MultiAgentOrchestrator(gateway = gateway)
    }

    fun launchMultiAgentMission(brief: String) {
        val project = _uiState.value.activeProject ?: run {
            _uiState.update { it.copy(errorMessage = "Select or create a project first.") }
            return
        }
        val cleanBrief = brief.trim().ifBlank { project.description }
        if (cleanBrief.isBlank()) {
            _uiState.update { it.copy(orchestrationError = "Enter an objective for the multi-agent team.") }
            return
        }
        if (_uiState.value.isOrchestrating) return

        orchestrationJob?.cancel()
        val missionCtx = MissionContext(
            projectId = project.id,
            projectName = project.name,
            projectType = ProjectType.fromName(project.type),
            stack = project.stack,
            existingFilePaths = _uiState.value.files.map { it.path },
            userRequest = cleanBrief
        )
        orchestrationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isOrchestrating = true,
                    orchestrationRunId = missionCtx.runId,
                    orchestrationError = null,
                    pendingApproval = null,
                    orchestrationProgress = OrchestrationProgress(
                        currentStage = "Starting multi-agent orchestration..."
                    )
                )
            }
            try {
                val orchestrator = buildOrchestrator()
                val result = orchestrator.runMission(
                    context = missionCtx,
                    onStageChanged = { stage ->
                        _uiState.update { s ->
                            s.copy(
                                orchestrationProgress = s.orchestrationProgress.copy(currentStage = stage),
                                activeBuildStatus = stage
                            )
                        }
                    },
                    onProgress = { progress ->
                        _uiState.update { s -> s.copy(orchestrationProgress = progress) }
                    }
                )
                if (result.filesWritten.isNotEmpty()) {
                    repository.createProjectVersion(
                        projectId = project.id,
                        summary = "Multi-agent run wrote ${result.filesWritten.size} file(s)",
                        changeSource = "Multi-Agent Orchestrator"
                    )
                }
                repository.recordAgentTask(
                    projectId = project.id,
                    agentRole = AgentRole.ARCHITECT,
                    title = "Orchestration: ${cleanBrief.take(48)}",
                    status = if (result.failedCount == 0) "DONE" else "FAILED",
                    detail = "${result.completedCount}/${result.tasks.size} tasks completed"
                )
                if (_uiState.value.preferences.cloudAutoSync && _uiState.value.isOnline && currentUserId.isNotBlank()) {
                    runBidirectionalSync(silent = true)
                }
                _uiState.update {
                    it.copy(
                        toastMessage = "Mission complete: ${result.completedCount}/${result.tasks.size} tasks done",
                        activeBuildStatus = "Mission complete (${result.completedCount} done, ${result.failedCount} failed)."
                    )
                }
            } catch (ce: CancellationException) {
                _uiState.update {
                    it.copy(
                        orchestrationProgress = it.orchestrationProgress.copy(currentStage = "Cancelled by user"),
                        activeBuildStatus = "Orchestration cancelled."
                    )
                }
                throw ce
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Multi-agent orchestration failed."
                Log.e(TAG, "Orchestration failed", e)
                repository.logTerminal(project.id, LogLevel.ERROR, "Orchestrator", msg)
                _uiState.update {
                    it.copy(
                        orchestrationError = msg,
                        orchestrationProgress = it.orchestrationProgress.copy(currentStage = "Failed: ${msg.take(60)}")
                    )
                }
            } finally {
                pendingApprovalDeferred?.complete(false)
                pendingApprovalDeferred = null
                _uiState.update { it.copy(isOrchestrating = false, pendingApproval = null) }
            }
        }
    }

    fun approvePendingAction(approved: Boolean) {
        val deferred = pendingApprovalDeferred ?: return
        _uiState.update { it.copy(pendingApproval = null) }
        deferred.complete(approved)
    }

    fun retryOrchestrationTask(taskId: String) {
        val project = _uiState.value.activeProject ?: return
        val targetTask = _uiState.value.orchestrationTasks.firstOrNull { it.id == taskId } ?: return
        if (_uiState.value.isOrchestrating) {
            _uiState.update { it.copy(toastMessage = "Wait for the active mission to finish before retrying.") }
            return
        }
        val completedOutputs = _uiState.value.orchestrationTasks
            .filter { it.runId == targetTask.runId && it.status == OrchestrationTaskStatus.COMPLETED }
            .associate { it.id to it.outputSummary }
        val missionCtx = MissionContext(
            runId = targetTask.runId,
            projectId = project.id,
            projectName = project.name,
            projectType = ProjectType.fromName(project.type),
            stack = project.stack,
            existingFilePaths = _uiState.value.files.map { it.path },
            userRequest = targetTask.title
        )
        orchestrationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isOrchestrating = true,
                    orchestrationRunId = targetTask.runId,
                    orchestrationError = null,
                    orchestrationProgress = it.orchestrationProgress.copy(
                        currentStage = "Retrying: ${targetTask.title}"
                    )
                )
            }
            try {
                val updated = buildOrchestrator().retryTask(
                    context = missionCtx,
                    task = targetTask,
                    completedOutputs = completedOutputs,
                    onStageChanged = { stage ->
                        _uiState.update { s ->
                            s.copy(orchestrationProgress = s.orchestrationProgress.copy(currentStage = stage))
                        }
                    }
                )
                _uiState.update {
                    it.copy(
                        toastMessage = if (updated.status == OrchestrationTaskStatus.COMPLETED) {
                            "Task retry succeeded!"
                        } else {
                            "Retry failed: ${updated.errorMessage.take(60)}"
                        }
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(orchestrationError = e.localizedMessage ?: "Retry failed.") }
            } finally {
                pendingApprovalDeferred?.complete(false)
                pendingApprovalDeferred = null
                _uiState.update { it.copy(isOrchestrating = false, pendingApproval = null) }
            }
        }
    }

    fun cancelOrchestration() {
        pendingApprovalDeferred?.complete(false)
        pendingApprovalDeferred = null
        orchestrationJob?.cancel()
        _uiState.update {
            it.copy(
                isOrchestrating = false,
                pendingApproval = null,
                orchestrationProgress = it.orchestrationProgress.copy(currentStage = "Cancelled by user.")
            )
        }
    }

    fun clearOrchestrationHistory() {
        val projectId = _uiState.value.activeProjectId ?: return
        if (_uiState.value.isOrchestrating) return
        viewModelScope.launch {
            repository.clearOrchestrationHistory(projectId)
            _uiState.update {
                it.copy(
                    orchestrationRunId = null,
                    orchestrationError = null,
                    orchestrationProgress = OrchestrationProgress(),
                    toastMessage = "Orchestration history cleared"
                )
            }
        }
    }

    // --- Autonomous AI Coding Engine (10-Step Real Filesystem & Diff Workflow) ---

    fun runCodingEngineTask(userTask: String, requireReviewBeforeApply: Boolean = true) {
        val project = _uiState.value.activeProject ?: run {
            _uiState.update { it.copy(errorMessage = "Select or create a project first.") }
            return
        }
        val cleanTask = userTask.trim().ifBlank { project.description }
        if (cleanTask.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Describe the code change for the AI Coding Engine.") }
            return
        }
        if (_uiState.value.isCodingEngineRunning) return

        codingEngineJob?.cancel()
        codingEngineJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCodingEngineRunning = true,
                    codingEngineStatus = "Starting 10-step autonomous coding engine...",
                    codingEngineReviewNotes = "",
                    errorMessage = null
                )
            }
            try {
                val gateway = object : CodingEngineGateway {
                    override suspend fun readProjectTree(projectId: String): String =
                        repository.readProjectTreeSummary(projectId)

                    override suspend fun listProjectFiles(projectId: String): List<String> =
                        repository.getFiles(projectId).map { it.path }

                    override suspend fun readFile(projectId: String, path: String): String? =
                        repository.readFileContent(projectId, path)

                    override suspend fun fileExists(projectId: String, path: String): Boolean =
                        repository.fileExists(projectId, path)

                    override suspend fun searchCode(projectId: String, query: String): List<CodeSearchHit> =
                        repository.searchProjectCode(projectId, query)

                    override suspend fun detectDependencies(projectId: String): List<DependencyItem> =
                        repository.detectProjectDependencies(projectId)

                    override suspend fun resolveSkillsSummary(projectId: String, prompt: String): List<String> =
                        repository.resolveSkillsForProject(
                            projectId = projectId,
                            promptText = prompt,
                            autoLoadEnabled = _uiState.value.preferences.autoLoadSkills
                        ).selectedSkills.map { it.name }

                    override suspend fun executeAgentLlm(
                        agent: SpecialistAgent,
                        projectId: String,
                        prompt: String
                    ): Pair<String, String> = repository.executeOrchestratedAgentPrompt(
                        projectId = projectId,
                        agent = agent,
                        userPrompt = prompt,
                        autoLoadSkills = _uiState.value.preferences.autoLoadSkills
                    )

                    override suspend fun stageChangeProposal(proposal: FileChangeProposal) {
                        repository.upsertPendingCodeChange(proposal)
                    }

                    override suspend fun applyChangeProposal(proposal: FileChangeProposal): FileChangeProposal =
                        repository.applyPendingCodeChange(proposal)

                    override suspend fun runStaticChecks(projectId: String): Pair<Int, String> {
                        val files = repository.getFiles(projectId)
                        val issues = repository.runStaticAnalysis(files)
                        val errCount = issues.count { it.severity.name == "ERROR" }
                        _uiState.update {
                            it.copy(
                                debugIssues = issues,
                                debugSummary = "Static scan: ${files.size} file(s), $errCount error(s)."
                            )
                        }
                        val detail = if (issues.isEmpty()) "All checks clean." else issues.take(3).joinToString("; ") { "${it.filePath}:${it.lineNumber} ${it.message}" }
                        return errCount to detail
                    }

                    override suspend fun logEvent(projectId: String, level: String, source: String, message: String) {
                        repository.logTerminal(projectId, LogLevel.fromName(level), source, message)
                    }
                }
                val report = AutonomousCodingEngine(gateway).execute(
                    context = CodingTaskContext(
                        projectId = project.id,
                        projectName = project.name,
                        projectType = ProjectType.fromName(project.type),
                        stack = project.stack,
                        userTask = cleanTask,
                        requireReviewBeforeApply = requireReviewBeforeApply
                    ),
                    onStepsUpdated = { steps ->
                        val active = steps.firstOrNull { it.state == StepExecutionState.RUNNING }?.stage?.label
                        _uiState.update {
                            it.copy(
                                codingEngineSteps = steps,
                                codingEngineStatus = active ?: it.codingEngineStatus
                            )
                        }
                    }
                )
                _uiState.update {
                    it.copy(
                        codingEngineStatus = report.summary,
                        codingEngineReviewNotes = report.reviewNotes,
                        toastMessage = if (report.pendingReviewCount > 0) {
                            "${report.pendingReviewCount} file change(s) ready for review"
                        } else {
                            "${report.appliedVerifiedPaths.size} file(s) created & verified"
                        }
                    )
                }
            } catch (ce: CancellationException) {
                _uiState.update { it.copy(codingEngineStatus = "Coding engine cancelled.") }
                throw ce
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Coding engine failed."
                repository.logTerminal(project.id, LogLevel.ERROR, "CodingEngine", msg)
                _uiState.update { it.copy(errorMessage = msg, codingEngineStatus = "Failed: $msg") }
            } finally {
                _uiState.update { it.copy(isCodingEngineRunning = false) }
            }
        }
    }

    fun cancelCodingEngine() {
        codingEngineJob?.cancel()
        _uiState.update { it.copy(isCodingEngineRunning = false, codingEngineStatus = "Cancelled by user.") }
    }

    fun acceptCodeChange(proposal: FileChangeProposal) {
        viewModelScope.launch {
            val result = repository.applyPendingCodeChange(proposal)
            val msg = if (result.status == ChangeStatus.APPLIED && result.verifiedOnDisk) {
                "Applied & verified: ${if (result.operation == ChangeOperation.RENAME_FILE) result.targetPath else result.path}"
            } else {
                "Failed: ${result.errorMessage}"
            }
            _uiState.update { it.copy(toastMessage = msg) }
        }
    }

    fun rejectCodeChange(proposal: FileChangeProposal) {
        viewModelScope.launch {
            repository.rejectPendingCodeChange(proposal)
            _uiState.update { it.copy(toastMessage = "Rejected change for ${proposal.path}") }
        }
    }

    fun acceptAllSafeCodeChanges() {
        val safePending = _uiState.value.pendingCodeChanges.filter {
            it.status == ChangeStatus.PENDING_REVIEW && it.operation != ChangeOperation.DELETE_FILE
        }
        if (safePending.isEmpty()) return
        viewModelScope.launch {
            var appliedCount = 0
            for (proposal in safePending) {
                val res = repository.applyPendingCodeChange(proposal)
                if (res.status == ChangeStatus.APPLIED && res.verifiedOnDisk) appliedCount++
            }
            _uiState.update { it.copy(toastMessage = "Applied & verified $appliedCount/${safePending.size} change(s)") }
        }
    }

    fun clearResolvedCodeChanges() {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            repository.clearResolvedCodeChanges(projectId)
            _uiState.update { it.copy(toastMessage = "Cleared resolved diffs") }
        }
    }

    fun createWorkspaceFolder(folderPath: String) {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            runCatching { repository.createFolder(projectId, folderPath) }
                .onSuccess { ok ->
                    _uiState.update { it.copy(toastMessage = if (ok) "Folder created: $folderPath" else "Could not create folder") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(errorMessage = e.message ?: "Invalid folder path") }
                }
        }
    }

    fun renameWorkspaceFile(oldPath: String, newPath: String) {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            runCatching { repository.renameFile(projectId, oldPath, newPath) }
                .onSuccess { renamed ->
                    if (renamed != null) {
                        _uiState.update { it.copy(selectedFileId = renamed.id, toastMessage = "Renamed to ${renamed.path}") }
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(errorMessage = e.message ?: "Rename failed") }
                }
        }
    }

    fun searchWorkspaceCode(query: String) {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            val hits = if (query.isBlank()) emptyList() else repository.searchProjectCode(projectId, query)
            _uiState.update { it.copy(codeSearchHits = hits) }
        }
    }

    fun openFileByPath(path: String) {
        val target = _uiState.value.files.firstOrNull { it.path == path } ?: return
        selectFileAndOpenEditor(target)
    }

    fun restoreFileVersion(snapshot: FileVersionSnapshot) {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            runCatching { repository.restoreFileVersion(projectId, snapshot) }
                .onSuccess { restored ->
                    _uiState.update {
                        it.copy(
                            selectedFileId = restored.id,
                            editorBuffer = restored.content,
                            isEditorDirty = false,
                            toastMessage = "Restored ${snapshot.path} to v${snapshot.versionNumber}"
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(errorMessage = e.message ?: "Restore failed") }
                }
        }
    }

    // --- Universal Autonomous Project Builder (14-Step Verified Pipeline) ---

    fun startUniversalBuild(
        description: String,
        useActiveProject: Boolean = false,
        hintType: ProjectType? = null
    ) {
        val cleanPrompt = description.trim()
        if (cleanPrompt.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Describe the software project you want to build.") }
            return
        }
        if (_uiState.value.universalBuilder.buildStatus.isActive()) return

        universalBuildJob?.cancel()
        builderPauseController.reset()
        val existingId = if (useActiveProject) _uiState.value.activeProjectId else null

        universalBuildJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    universalBuilder = UniversalBuilderState(
                        projectId = existingId,
                        buildStatus = UniversalBuildStatus.RUNNING,
                        statusMessage = "Initializing Universal Autonomous Project Builder..."
                    ),
                    errorMessage = null
                )
            }
            val gateway = object : UniversalBuilderGateway {
                override suspend fun ensureProject(
                    existingProjectId: String?,
                    name: String,
                    description: String,
                    category: ProjectType,
                    stack: String
                ): String {
                    if (!existingProjectId.isNullOrBlank()) return existingProjectId
                    val created = repository.createProject(name, description, category, stack)
                    _uiState.update { it.copy(activeProjectId = created.id, activeProject = created) }
                    subscribeToProject(created.id)
                    return created.id
                }

                override suspend fun updateProjectArchitecture(projectId: String, summary: String) {
                    repository.updateProjectArchitecture(projectId, summary)
                }

                override suspend fun resolveSkills(
                    projectId: String,
                    category: ProjectType,
                    stack: String,
                    prompt: String
                ): List<String> = repository.resolveSkillsForProject(
                    projectId = projectId,
                    promptText = "$category $stack $prompt",
                    autoLoadEnabled = _uiState.value.preferences.autoLoadSkills
                ).selectedSkills.map { it.name }

                override suspend fun executeAgentLlm(
                    agent: SpecialistAgent,
                    projectId: String,
                    prompt: String
                ): Pair<String, String> = repository.executeOrchestratedAgentPrompt(
                    projectId = projectId,
                    agent = agent,
                    userPrompt = prompt,
                    autoLoadSkills = _uiState.value.preferences.autoLoadSkills
                )

                override suspend fun createFolder(projectId: String, path: String): Boolean =
                    repository.createFolder(projectId, path)

                override suspend fun fileExists(projectId: String, path: String): Boolean =
                    repository.fileExists(projectId, path)

                override suspend fun readFile(projectId: String, path: String): String? =
                    repository.readFileContent(projectId, path)

                override suspend fun writeFile(projectId: String, path: String, content: String, source: String): Boolean {
                    repository.saveFile(projectId, path, content, detectLanguageFromPath(path), changeSource = source)
                    return repository.fileExists(projectId, path)
                }

                override suspend fun runStaticScan(projectId: String): Pair<Int, List<Pair<String, String>>> {
                    val files = repository.getFiles(projectId)
                    val issues = repository.runStaticAnalysis(files)
                    val errors = issues.filter { it.severity.name == "ERROR" }
                    _uiState.update {
                        it.copy(
                            debugIssues = issues,
                            debugSummary = "Static scan: ${files.size} file(s), ${errors.size} error(s)."
                        )
                    }
                    return errors.size to errors.map { it.filePath to "L${it.lineNumber}: ${it.message}" }
                }

                override suspend fun generateTestFiles(projectId: String): List<String> {
                    val (summary, saved) = repository.generateTestSuite(projectId)
                    _uiState.update { it.copy(testReportSummary = "$summary (${saved.size} file(s))") }
                    return saved.map { it.path }
                }

                override suspend fun createVersionSnapshot(projectId: String, summary: String, source: String) {
                    repository.createProjectVersion(projectId, summary, source)
                }

                override suspend fun recordAgentTask(
                    projectId: String,
                    agent: SpecialistAgent,
                    title: String,
                    status: String,
                    detail: String
                ) {
                    repository.recordAgentTask(projectId, agent.linkedChatRole, title, status, detail)
                }

                override suspend fun logEvent(projectId: String, level: String, source: String, message: String) {
                    repository.logTerminal(projectId, LogLevel.fromName(level), source, message)
                }

                override suspend fun requestConfirmation(request: BuilderConfirmationRequest): Boolean {
                    val deferred = CompletableDeferred<Boolean>()
                    builderConfirmDeferred?.cancel()
                    builderConfirmDeferred = deferred
                    return try {
                        deferred.await()
                    } finally {
                        if (builderConfirmDeferred === deferred) {
                            builderConfirmDeferred = null
                        }
                    }
                }
            }

            try {
                val result = UniversalProjectBuilder(gateway, builderPauseController).build(
                    userPrompt = cleanPrompt,
                    existingProjectId = existingId,
                    hintType = hintType,
                    onStateChanged = { builderState ->
                        _uiState.update { it.copy(universalBuilder = builderState) }
                    }
                )
                if (_uiState.value.preferences.cloudAutoSync && _uiState.value.isOnline && currentUserId.isNotBlank()) {
                    runBidirectionalSync(silent = true)
                }
                _uiState.update {
                    it.copy(
                        toastMessage = if (result.buildStatus == UniversalBuildStatus.COMPLETED_VERIFIED) {
                            "Verified! ${result.verifiedFileCount} files ready."
                        } else {
                            "Build finished (${result.staticErrorCount} error(s) to check)"
                        }
                    )
                }
            } catch (ce: CancellationException) {
                _uiState.update {
                    it.copy(
                        universalBuilder = it.universalBuilder.copy(
                            buildStatus = UniversalBuildStatus.CANCELLED,
                            confirmationRequest = null,
                            statusMessage = "Build cancelled by user."
                        )
                    )
                }
                throw ce
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Universal build failed."
                _uiState.update {
                    it.copy(
                        errorMessage = msg,
                        universalBuilder = it.universalBuilder.copy(
                            buildStatus = UniversalBuildStatus.FAILED,
                            confirmationRequest = null,
                            errorMessage = msg,
                            statusMessage = msg
                        )
                    )
                }
            } finally {
                builderConfirmDeferred?.complete(false)
                builderConfirmDeferred = null
                builderPauseController.reset()
            }
        }
    }

    fun pauseUniversalBuild() {
        if (!_uiState.value.universalBuilder.buildStatus.isActive()) return
        builderPauseController.pause()
        _uiState.update {
            it.copy(
                universalBuilder = it.universalBuilder.copy(
                    buildStatus = UniversalBuildStatus.PAUSED,
                    statusMessage = "Pausing after current step..."
                )
            )
        }
    }

    fun resumeUniversalBuild() {
        builderPauseController.resume()
        _uiState.update {
            it.copy(
                universalBuilder = it.universalBuilder.copy(
                    buildStatus = UniversalBuildStatus.RUNNING,
                    statusMessage = "Resuming build..."
                )
            )
        }
    }

    fun cancelUniversalBuild() {
        builderPauseController.resume()
        builderConfirmDeferred?.complete(false)
        builderConfirmDeferred = null
        universalBuildJob?.cancel()
        _uiState.update {
            it.copy(
                universalBuilder = it.universalBuilder.copy(
                    buildStatus = UniversalBuildStatus.CANCELLED,
                    confirmationRequest = null,
                    statusMessage = "Build cancelled by user."
                )
            )
        }
    }

    fun confirmUniversalDestructiveOp(approved: Boolean) {
        val deferred = builderConfirmDeferred ?: return
        _uiState.update {
            it.copy(
                universalBuilder = it.universalBuilder.copy(confirmationRequest = null)
            )
        }
        deferred.complete(approved)
    }

    // --- Debugging, Testing & Terminal ---

    fun runStaticCheck() {
        val projectId = _uiState.value.activeProjectId ?: return
        val files = _uiState.value.files
        if (files.isEmpty()) {
            _uiState.update { it.copy(toastMessage = "No files to analyze yet.") }
            return
        }
        viewModelScope.launch {
            val issues = repository.runStaticAnalysis(files)
            val errCount = issues.count { it.severity.name == "ERROR" }
            val warnCount = issues.count { it.severity.name == "WARNING" }
            val summary = "Static scan: ${files.size} file(s), $errCount error(s), $warnCount warning(s)."
            repository.logTerminal(projectId, if (errCount > 0) LogLevel.WARN else LogLevel.SUCCESS, "StaticAnalyzer", summary)
            _uiState.update { it.copy(debugIssues = issues, debugSummary = summary) }
            _activeWorkspaceTab.value = WorkspaceTab.TERMINAL
        }
    }

    fun runAiDeepDebug() {
        val projectId = _uiState.value.activeProjectId ?: return
        if (_uiState.value.files.isEmpty() || _uiState.value.isRunningDebug) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningDebug = true, errorMessage = null) }
            _activeWorkspaceTab.value = WorkspaceTab.TERMINAL
            try {
                val staticIssues = repository.runStaticAnalysis(_uiState.value.files)
                repository.logTerminal(projectId, LogLevel.AGENT, "Debugger", "Running AI deep bug & security audit...")
                val (summary, aiIssues) = repository.runAiDeepDebugAudit(projectId)
                repository.logTerminal(projectId, LogLevel.SUCCESS, "Debugger", "Audit complete: ${staticIssues.size + aiIssues.size} findings.")
                _uiState.update { it.copy(debugIssues = staticIssues + aiIssues, debugSummary = summary) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "AI debug failed.") }
            } finally {
                _uiState.update { it.copy(isRunningDebug = false) }
            }
        }
    }

    fun generateTestsForProject() {
        val projectId = _uiState.value.activeProjectId ?: return
        if (_uiState.value.files.isEmpty() || _uiState.value.isGeneratingTests) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingTests = true, errorMessage = null) }
            _activeWorkspaceTab.value = WorkspaceTab.TERMINAL
            try {
                repository.logTerminal(projectId, LogLevel.AGENT, "Tester", "Generating unit test suite...")
                val (summary, savedFiles) = repository.generateTestSuite(projectId)
                val msg = "$summary — saved ${savedFiles.joinToString { it.path }}"
                repository.logTerminal(projectId, LogLevel.SUCCESS, "Tester", msg)
                _uiState.update { it.copy(testReportSummary = msg, toastMessage = "Created ${savedFiles.size} test file(s)") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Test generation failed.") }
            } finally {
                _uiState.update { it.copy(isGeneratingTests = false) }
            }
        }
    }

    // --- PART A: Autonomous Debugging Engine ---

    fun analyzeErrorLogAndProposeFixes(rawErrorLog: String) {
        val projectId = _uiState.value.activeProjectId ?: return
        if (_uiState.value.isRunningAutonomousDebug) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningAutonomousDebug = true, errorMessage = null) }
            try {
                repository.logTerminal(projectId, LogLevel.AGENT, "AutoDebug", "Analyzing error logs & locating root causes...")
                val report = autonomousDebugEngine.analyzeAndProposeFixes(projectId, rawErrorLog)
                _uiState.update {
                    it.copy(
                        debugSessionReport = report,
                        proposedDebugFixes = report.proposedFixes,
                        debugSummary = report.rootCauseSummary,
                        toastMessage = if (report.proposedFixes.isNotEmpty()) {
                            "Proposed ${report.proposedFixes.size} fix(es) awaiting approval"
                        } else "Root-cause analysis complete"
                    )
                }
                repository.logTerminal(
                    projectId,
                    if (report.verifiedClean) LogLevel.SUCCESS else LogLevel.WARN,
                    "AutoDebug",
                    report.rootCauseSummary.take(400)
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Autonomous debugging failed.") }
            } finally {
                _uiState.update { it.copy(isRunningAutonomousDebug = false) }
            }
        }
    }

    fun approveAndApplyDebugFix(fix: ProposedDebugFix) {
        viewModelScope.launch {
            val verified = autonomousDebugEngine.applyApprovedFixAndVerify(fix)
            _uiState.update { st ->
                st.copy(
                    proposedDebugFixes = st.proposedDebugFixes.map { if (it.id == fix.id) verified else it },
                    toastMessage = verified.verificationNote
                )
            }
            repository.logTerminal(
                fix.projectId,
                if (verified.status == DebugFixStatus.APPLIED_VERIFIED) LogLevel.SUCCESS else LogLevel.WARN,
                "AutoDebug",
                verified.verificationNote
            )
        }
    }

    fun rejectDebugFix(fix: ProposedDebugFix) {
        _uiState.update { st ->
            st.copy(
                proposedDebugFixes = st.proposedDebugFixes.map {
                    if (it.id == fix.id) it.copy(status = DebugFixStatus.REJECTED) else it
                }
            )
        }
    }

    // --- PART B: 6-Mode Testing Suite ---

    fun selectTestSuiteKind(kind: TestSuiteKind) {
        _uiState.update { it.copy(selectedTestSuite = kind) }
    }

    fun runSelectedTestSuite(kind: TestSuiteKind = _uiState.value.selectedTestSuite) {
        val projectId = _uiState.value.activeProjectId ?: return
        if (_uiState.value.isRunningTestSuite) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningTestSuite = true, selectedTestSuite = kind) }
            try {
                val gw = _uiState.value.hybridGateway
                val result = testingSuiteEngine.runSuite(
                    projectId = projectId,
                    kind = kind,
                    pcConnectionState = gw.connectionState,
                    pcCapabilities = gw.capabilities,
                    sandboxReachable = _uiState.value.sandboxCapabilities?.isReachable == true
                )
                _uiState.update { st ->
                    st.copy(
                        testSuiteResults = (listOf(result) + st.testSuiteResults.filterNot { it.kind == kind }).take(12),
                        testReportSummary = result.summary
                    )
                }
                val level = when (result.status) {
                    TestRunStatus.PASSED -> LogLevel.SUCCESS
                    TestRunStatus.INFRASTRUCTURE_MISSING -> LogLevel.WARN
                    else -> LogLevel.ERROR
                }
                repository.logTerminal(projectId, level, kind.label, result.summary)
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _uiState.update { it.copy(isRunningTestSuite = false) }
            }
        }
    }

    // --- PART C: Secure Hybrid Local PC Agent Gateway ---

    fun pairPcAgent(endpointUrl: String, pairingCode: String) {
        val cleanUrl = endpointUrl.trim()
        val deviceId = _uiState.value.hybridGateway.deviceId.ifBlank { "devmind-${UUID.randomUUID().toString().take(8)}" }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    hybridGateway = it.hybridGateway.copy(
                        endpointUrl = cleanUrl,
                        deviceId = deviceId,
                        isBusy = true,
                        connectionState = HybridConnectionState.PAIRING,
                        statusMessage = "Exchanging pairing code securely..."
                    )
                )
            }
            val result = pcAgentClient.pairDevice(cleanUrl, pairingCode, deviceId)
            if (result.success && !result.deviceToken.isNullOrBlank()) {
                prefsRepo.setPcAgentUrl(cleanUrl)
                prefsRepo.setPcAgentDeviceId(deviceId)
                credentialVault.saveCredential(pcAgentTokenKey, result.deviceToken)
                _uiState.update {
                    it.copy(
                        hybridGateway = it.hybridGateway.copy(
                            endpointUrl = cleanUrl,
                            deviceId = deviceId,
                            pcName = result.pcName,
                            isPaired = true,
                            isBusy = false,
                            connectionState = HybridConnectionState.CONNECTED_LOCAL_PC,
                            capabilities = result.capabilities,
                            lastVerifiedAt = System.currentTimeMillis(),
                            lastLatencyMs = result.latencyMs,
                            statusMessage = result.message
                        ),
                        toastMessage = "Paired with ${result.pcName}"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        hybridGateway = it.hybridGateway.copy(
                            isBusy = false,
                            connectionState = HybridConnectionState.CLOUD_FALLBACK,
                            statusMessage = result.message
                        ),
                        errorMessage = result.message
                    )
                }
            }
        }
    }

    fun verifyPcAgentConnection(overrideUrl: String? = null) {
        val url = (overrideUrl ?: _uiState.value.hybridGateway.endpointUrl).trim()
        val deviceId = _uiState.value.hybridGateway.deviceId
        viewModelScope.launch {
            prefsRepo.setPcAgentUrl(url)
            _uiState.update {
                it.copy(
                    hybridGateway = it.hybridGateway.copy(
                        endpointUrl = url,
                        isBusy = true,
                        connectionState = HybridConnectionState.VERIFYING,
                        statusMessage = "Verifying authenticated PC handshake..."
                    )
                )
            }
            val token = credentialVault.getCredential(pcAgentTokenKey)
            val verified = pcAgentClient.verifyConnection(url, token, deviceId)
            _uiState.update {
                it.copy(
                    hybridGateway = it.hybridGateway.copy(
                        isBusy = false,
                        connectionState = verified.connectionState,
                        pcName = verified.pcName.ifBlank { it.hybridGateway.pcName },
                        capabilities = verified.capabilities,
                        lastLatencyMs = verified.latencyMs,
                        lastVerifiedAt = if (verified.connectionState.isPcVerified) System.currentTimeMillis() else it.hybridGateway.lastVerifiedAt,
                        statusMessage = verified.message
                    )
                )
            }
        }
    }

    fun unpairPcAgent() {
        credentialVault.removeCredential(pcAgentTokenKey)
        _uiState.update {
            it.copy(
                hybridGateway = it.hybridGateway.copy(
                    isPaired = false,
                    pcName = "",
                    connectionState = HybridConnectionState.CLOUD_FALLBACK,
                    statusMessage = "Device unpaired and Keystore token cleared. Using Cloud Mode."
                ),
                toastMessage = "PC Agent unpaired."
            )
        }
    }

    fun syncTasksToHybridGateway() {
        val projectId = _uiState.value.activeProjectId ?: return
        val gw = _uiState.value.hybridGateway
        val tasksToSync = _uiState.value.orchestrationTasks.take(10).map {
            HybridSyncTask(
                id = it.id,
                projectId = projectId,
                title = it.title,
                kind = it.agentId
            )
        }.ifEmpty {
            listOf(
                HybridSyncTask(
                    projectId = projectId,
                    title = "Workspace Context Snapshot",
                    kind = "sync"
                )
            )
        }
        viewModelScope.launch {
            val token = credentialVault.getCredential(pcAgentTokenKey)
            val synced = pcAgentClient.syncTasks(gw.endpointUrl, token, gw.deviceId, tasksToSync)
            _uiState.update {
                it.copy(
                    hybridGateway = it.hybridGateway.copy(
                        syncedTasks = synced,
                        statusMessage = if (synced.any { t -> t.syncState.name == "SYNCED_PC" }) {
                            "Synced ${synced.size} task(s) to ${gw.pcName.ifBlank { "PC Agent" }}."
                        } else {
                            "PC unavailable — queued ${synced.size} task(s) under Cloud Mode."
                        }
                    )
                )
            }
        }
    }

    // --- Secure Code Execution & Terminal Engine ---

    private suspend fun inspectWorkspaceCommand(projectId: String, rawCmd: String): Pair<Boolean, String>? {
        val parts = rawCmd.trim().split(Regex("\\s+"), limit = 2)
        return when (parts[0].lowercase()) {
            "help" -> true to "Read-only: help | ls | tree | cat <path> | check | stats | status | env-check | clear\nSandboxed runtimes (Python, JS, TS, Node, Java, Kotlin, Gradle, Unity, Unreal) require a configured remote sandbox runner."
            "ls" -> {
                val files = _uiState.value.files
                val body = if (files.isEmpty()) "(workspace empty)" else files.joinToString("\n") { "  ${it.path} (${it.content.lines().size} lines)" }
                true to body
            }
            "cat" -> {
                val target = parts.getOrNull(1)?.trim().orEmpty()
                val match = _uiState.value.files.firstOrNull { it.path == target || it.path.endsWith(target) }
                if (match == null) false to "File not found: $target"
                else true to match.content.lines().take(32).joinToString("\n")
            }
            "check" -> {
                val issues = repository.runStaticAnalysis(_uiState.value.files)
                _uiState.update { it.copy(debugIssues = issues) }
                true to "Found ${issues.size} diagnostic finding(s)."
            }
            "stats" -> {
                val files = _uiState.value.files
                true to "Files: ${files.size} | Lines: ${files.sumOf { it.content.lines().size }} | Memories: ${_uiState.value.memories.size} | Skills: ${_uiState.value.skills.count { it.isEnabled }}"
            }
            "status" -> {
                val cfg = _uiState.value.activeModelConfig
                val cap = _uiState.value.sandboxCapabilities
                true to "AI: ${cfg?.displayName ?: "none"} (${cfg?.modelName ?: "-"}) | Sandbox: ${cap?.message ?: "Not probed"}"
            }
            "clear" -> {
                repository.clearTerminal(projectId)
                _uiState.update { it.copy(liveExecutionOutput = emptyList()) }
                true to ""
            }
            else -> null
        }
    }

    fun selectExecutionEnvironment(env: ExecutionEnvironment) {
        _uiState.update { state ->
            state.copy(
                selectedExecutionEnv = env,
                sandboxLimits = state.sandboxLimits.copy(
                    cpuCores = env.recommendedCpuCores,
                    memoryMb = env.recommendedMemoryMb,
                    timeoutSeconds = env.recommendedTimeoutSec
                )
            )
        }
    }

    fun updateSandboxLimits(limits: SandboxLimits) {
        val clamped = limits.clamped()
        _uiState.update { it.copy(sandboxLimits = clamped) }
        viewModelScope.launch {
            prefsRepo.setSandboxLimits(
                cpuCores = clamped.cpuCores,
                memoryMb = clamped.memoryMb,
                timeoutSec = clamped.timeoutSeconds,
                allowNetwork = clamped.allowNetwork
            )
        }
    }

    fun saveSandboxRunnerConfig(url: String, bearerToken: String) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isNotBlank()) {
            val valid = DevMindInputValidator.validateEndpointUrl(trimmedUrl, allowLoopbackHttp = true)
            val allowed = valid.isSuccess && (
                trimmedUrl.startsWith("https://") ||
                    trimmedUrl.startsWith("http://localhost") ||
                    trimmedUrl.startsWith("http://127.0.0.1") ||
                    trimmedUrl.startsWith("http://10.0.2.2")
                )
            if (!allowed) {
                _uiState.update {
                    it.copy(errorMessage = "Sandbox runner must use HTTPS (HTTP allowed only for localhost / 127.0.0.1 / 10.0.2.2).")
                }
                return
            }
        }
        viewModelScope.launch {
            prefsRepo.setSandboxRunnerUrl(trimmedUrl)
            val cleanToken = bearerToken.trim()
            if (cleanToken.isNotEmpty()) {
                credentialVault.saveCredential(sandboxTokenKey, cleanToken)
            }
            _uiState.update {
                it.copy(
                    sandboxRunnerUrl = trimmedUrl,
                    hasSandboxToken = credentialVault.hasCredential(sandboxTokenKey),
                    toastMessage = "Sandbox runner configuration saved."
                )
            }
            probeSandboxCapabilities()
        }
    }

    fun removeSandboxToken() {
        credentialVault.removeCredential(sandboxTokenKey)
        _uiState.update {
            it.copy(hasSandboxToken = false, toastMessage = "Sandbox bearer token removed from Keystore.")
        }
    }

    fun probeSandboxCapabilities() {
        if (_uiState.value.isProbingSandbox) return
        viewModelScope.launch {
            _uiState.update { it.copy(isProbingSandbox = true) }
            try {
                val report = remoteSandboxProvider.probeCapabilities()
                _uiState.update { it.copy(sandboxCapabilities = report, isProbingSandbox = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isProbingSandbox = false,
                        errorMessage = e.localizedMessage ?: "Failed to probe sandbox runner."
                    )
                }
            }
        }
    }

    fun runTerminalCommand(rawCmd: String) {
        executeSecureCommand(rawCmd, approvedByUser = false)
    }

    fun executeSecureCommand(rawCmd: String, approvedByUser: Boolean = false) {
        val cmd = rawCmd.trim()
        val projectId = _uiState.value.activeProjectId ?: return
        if (cmd.isEmpty()) return

        if (cmd.equals("clear", ignoreCase = true)) {
            clearTerminal()
            return
        }

        val state = _uiState.value
        val request = ExecutionRequest(
            projectId = projectId,
            environment = state.selectedExecutionEnv,
            command = cmd,
            limits = state.sandboxLimits,
            approvedByUser = approvedByUser
        )

        // Check safety immediately so dangerous commands pause for user approval
        val safety = CommandSecurityGuard.assess(cmd, state.sandboxLimits)
        if (safety.requiresApproval && !approvedByUser) {
            _uiState.update { it.copy(pendingCommandApproval = PendingCommandApproval(request, safety)) }
            return
        }

        val job = viewModelScope.launch {
            repository.logTerminal(projectId, LogLevel.CMD, state.selectedExecutionEnv.shortLabel, "$ $cmd")
            val capMap = state.sandboxCapabilities?.let { mapOf(it.providerId to it) } ?: emptyMap()
            val result = executionEngine.execute(
                request = request,
                cachedCapabilities = capMap,
                onOutputLine = { line ->
                    _uiState.update { st ->
                        st.copy(liveExecutionOutput = (st.liveExecutionOutput + line).takeLast(250))
                    }
                }
            )
            repository.recordExecution(result.historyRecord)

            val level = when (result.process.status) {
                ExecutionStatus.SUCCEEDED -> LogLevel.SUCCESS
                ExecutionStatus.INFRASTRUCTURE_MISSING,
                ExecutionStatus.TIMED_OUT,
                ExecutionStatus.CANCELLED -> LogLevel.WARN
                ExecutionStatus.BLOCKED,
                ExecutionStatus.FAILED -> LogLevel.ERROR
                else -> LogLevel.INFO
            }
            val summaryText = result.outputLines
                .joinToString("\n") { it.text }
                .ifBlank { result.process.statusNote }
                .take(1200)
            if (summaryText.isNotBlank()) {
                repository.logTerminal(
                    projectId,
                    level,
                    "${result.process.environment.shortLabel} · ${result.process.status.label}",
                    summaryText
                )
            }
            executionJobs.remove(request.executionId)
        }
        executionJobs[request.executionId] = job
    }

    fun approvePendingCommand(approved: Boolean) {
        val pending = _uiState.value.pendingCommandApproval ?: return
        _uiState.update { it.copy(pendingCommandApproval = null) }
        if (approved) {
            executeSecureCommand(pending.request.command, approvedByUser = true)
        } else {
            val projectId = pending.request.projectId
            viewModelScope.launch {
                repository.logTerminal(projectId, LogLevel.WARN, "SecurityGuard", "User blocked command: ${pending.request.command}")
            }
        }
    }

    fun stopExecution(executionId: String) {
        executionJobs.remove(executionId)?.cancel()
        viewModelScope.launch {
            executionEngine.stopTask(executionId)
            _uiState.update { it.copy(toastMessage = "Stopped running task.") }
        }
    }

    fun stopAllExecutions() {
        val ids = executionJobs.keys.toList()
        ids.forEach { id -> executionJobs.remove(id)?.cancel() }
        viewModelScope.launch {
            ids.forEach { executionEngine.stopTask(it) }
            _uiState.update { it.copy(toastMessage = "Stopped all running executions.") }
        }
    }

    fun clearExecutionHistory() {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            repository.clearExecutionHistory(projectId)
            _uiState.update { it.copy(toastMessage = "Execution history cleared.") }
        }
    }

    fun clearTerminal() {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            repository.clearTerminal(projectId)
            _uiState.update { it.copy(liveExecutionOutput = emptyList()) }
        }
    }

    // --- Memory & Skills ---

    fun addMemory(category: String, content: String) {
        val projectId = _uiState.value.activeProjectId ?: return
        if (content.isBlank()) return
        viewModelScope.launch {
            repository.addMemory(projectId, category, content)
            _uiState.update { it.copy(toastMessage = "Memory pinned") }
        }
    }

    fun toggleMemoryPin(id: String, pinned: Boolean) {
        viewModelScope.launch { repository.toggleMemoryPin(id, pinned) }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun toggleSkill(skillId: String, enabled: Boolean) {
        viewModelScope.launch { repository.toggleSkill(skillId, enabled) }
    }

    fun addCustomSkill(name: String, category: String, description: String, instructions: String) {
        if (name.isBlank() || instructions.isBlank()) return
        viewModelScope.launch {
            repository.addCustomSkill(name, category, description, instructions)
            _uiState.update { it.copy(toastMessage = "Skill '$name' added") }
        }
    }

    fun upsertStructuredSkill(skill: SkillEntity) {
        if (skill.name.isBlank()) return
        viewModelScope.launch {
            repository.upsertStructuredSkill(skill)
            _uiState.update { it.copy(toastMessage = "Saved skill '${skill.name}'") }
        }
    }

    fun importSkillsFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val out = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(4096)
                        var total = 0
                        while (true) {
                            val n = stream.read(chunk)
                            if (n <= 0) break
                            total += n
                            if (total > SkillCodec.MAX_IMPORT_BYTES) {
                                throw IllegalArgumentException("Skill file exceeds the 256 KB safety limit.")
                            }
                            out.write(chunk, 0, n)
                        }
                        out.toString(Charsets.UTF_8.name())
                    } ?: throw IllegalStateException("Could not open selected skill file.")
                }
                val parsed = SkillCodec.importFromText(raw)
                parsed.onSuccess { list ->
                    val count = repository.importSkills(list)
                    _uiState.update { it.copy(toastMessage = "Imported $count skill(s)") }
                }.onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Invalid skill file format.") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to import skills.") }
            }
        }
    }

    fun exportSkillsToUri(context: Context, uri: Uri, skills: List<SkillEntity>, asMarkdown: Boolean) {
        if (skills.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "No skills selected to export.") }
            return
        }
        viewModelScope.launch {
            try {
                val payload = if (asMarkdown) {
                    SkillCodec.exportToMarkdownBundle(skills)
                } else {
                    SkillCodec.exportToJson(skills)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: throw IllegalStateException("Could not write export file.")
                }
                val label = if (asMarkdown) "Markdown" else "JSON"
                _uiState.update { it.copy(toastMessage = "Exported ${skills.size} skill(s) as $label") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Export failed.") }
            }
        }
    }

    fun deleteCustomSkill(skillId: String) {
        viewModelScope.launch {
            repository.deleteCustomSkill(skillId)
            _uiState.update { it.copy(toastMessage = "Removed custom skill") }
        }
    }

    // --- Models & Hybrid Connections ---

    fun selectActiveModel(configId: String) {
        viewModelScope.launch {
            repository.setActiveModel(configId)
            val chosen = _uiState.value.modelConfigs.firstOrNull { it.id == configId }
            _uiState.update {
                it.copy(
                    lastRoutingDecision = null,
                    toastMessage = "Active model: ${chosen?.displayName ?: configId}"
                )
            }
        }
    }

    fun addModelProvider(config: ModelConfigEntity, optionalToken: String) {
        val adapter = ProviderAdapter.fromName(config.adapter)
        val allowLoopback = adapter.supportsLocalHttp
        val urlCheck = DevMindInputValidator.validateEndpointUrl(config.endpointUrl, allowLoopbackHttp = allowLoopback)
        if (urlCheck.isFailure) {
            _uiState.update { it.copy(errorMessage = urlCheck.exceptionOrNull()?.message) }
            return
        }
        val cleanToken = optionalToken.trim()
        val savedKey = if (cleanToken.isNotEmpty()) {
            credentialVault.saveCredential(config.id, cleanToken)
        } else {
            false
        }
        val hasKey = savedKey || credentialVault.hasCredential(config.id)
        val initialState = when {
            adapter == ProviderAdapter.FIREBASE_GEMINI -> ModelAvailabilityState.READY
            config.requiresAuth && !hasKey -> ModelAvailabilityState.NEEDS_AUTH
            else -> ModelAvailabilityState.NOT_TESTED
        }
        val validatedConfig = config.copy(
            endpointUrl = urlCheck.getOrThrow(),
            availabilityState = initialState.name,
            lastStatus = when (initialState) {
                ModelAvailabilityState.READY -> "Ready via Firebase App Check"
                ModelAvailabilityState.NEEDS_AUTH -> "API key required in Keystore"
                else -> "Added — tap Check to verify"
            }
        )
        viewModelScope.launch {
            repository.addModelConfig(validatedConfig)
            _uiState.update {
                it.copy(
                    storedCredentialIds = credentialVault.storedProviderIds(),
                    toastMessage = "Added ${validatedConfig.displayName}"
                )
            }
        }
    }

    fun updateModelConfig(config: ModelConfigEntity) {
        updateModelConfigWithToken(config, optionalToken = null, clearToken = false)
    }

    fun updateModelConfigWithToken(
        config: ModelConfigEntity,
        optionalToken: String?,
        clearToken: Boolean = false
    ) {
        val adapter = ProviderAdapter.fromName(config.adapter)
        val urlCheck = DevMindInputValidator.validateEndpointUrl(
            config.endpointUrl,
            allowLoopbackHttp = adapter.supportsLocalHttp
        )
        if (urlCheck.isFailure) {
            _uiState.update { it.copy(errorMessage = urlCheck.exceptionOrNull()?.message) }
            return
        }
        when {
            clearToken -> credentialVault.removeCredential(config.id)
            !optionalToken.isNullOrBlank() -> credentialVault.saveCredential(config.id, optionalToken)
        }
        val hasKey = credentialVault.hasCredential(config.id)
        val nextAvailability = when {
            config.requiresAuth && !hasKey && adapter != ProviderAdapter.FIREBASE_GEMINI ->
                ModelAvailabilityState.NEEDS_AUTH.name
            config.availabilityState == ModelAvailabilityState.NEEDS_AUTH.name && hasKey ->
                ModelAvailabilityState.NOT_TESTED.name
            else -> config.availabilityState
        }
        val cleaned = config.copy(
            endpointUrl = urlCheck.getOrThrow(),
            availabilityState = nextAvailability
        )
        viewModelScope.launch {
            repository.updateModelConfig(cleaned)
            _uiState.update {
                it.copy(
                    storedCredentialIds = credentialVault.storedProviderIds(),
                    toastMessage = "Saved ${cleaned.displayName}"
                )
            }
        }
    }

    fun removeModelProvider(configId: String) {
        val target = _uiState.value.modelConfigs.firstOrNull { it.id == configId } ?: return
        val remainingCount = _uiState.value.modelConfigs.size
        if (remainingCount <= 1) {
            _uiState.update { it.copy(errorMessage = "Keep at least one AI provider configured.") }
            return
        }
        viewModelScope.launch {
            repository.removeModelConfig(configId)
            credentialVault.removeCredential(configId)
            _uiState.update { state ->
                state.copy(
                    storedCredentialIds = credentialVault.storedProviderIds(),
                    discoveredModelsByConfig = state.discoveredModelsByConfig - configId,
                    toastMessage = "Removed ${target.displayName}"
                )
            }
        }
    }

    fun saveProviderCredential(configId: String, token: String) {
        val ok = credentialVault.saveCredential(configId, token)
        _uiState.update {
            if (ok) {
                it.copy(
                    storedCredentialIds = credentialVault.storedProviderIds(),
                    toastMessage = if (token.isBlank()) "Removed stored credential" else "Encrypted key saved in Android Keystore"
                )
            } else {
                it.copy(errorMessage = "Could not store credential securely in Keystore.")
            }
        }
    }

    fun removeProviderCredential(configId: String) {
        credentialVault.removeCredential(configId)
        _uiState.update {
            it.copy(
                storedCredentialIds = credentialVault.storedProviderIds(),
                toastMessage = "Removed stored credential"
            )
        }
    }

    fun testModelConnection(config: ModelConfigEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(testingConfigId = config.id, errorMessage = null) }
            try {
                val health = repository.testModelConnection(config)
                _uiState.update { state ->
                    val updatedMap = if (health.models.isNotEmpty()) {
                        state.discoveredModelsByConfig + (config.id to health.models)
                    } else {
                        state.discoveredModelsByConfig
                    }
                    val nextOllama = if (config.adapter == ProviderAdapter.OLLAMA_LOCAL.name && health.models.isNotEmpty()) {
                        health.models
                    } else {
                        state.ollamaModels
                    }
                    state.copy(
                        ollamaModels = nextOllama,
                        discoveredModelsByConfig = updatedMap,
                        toastMessage = if (health.isReachable) "${health.message} (${health.latencyMs}ms)" else null,
                        errorMessage = if (!health.isReachable) health.message else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Connection test failed.") }
            } finally {
                _uiState.update { it.copy(testingConfigId = null) }
            }
        }
    }

    fun checkAllProvidersAvailability() {
        val configs = _uiState.value.modelConfigs
        if (configs.isEmpty() || _uiState.value.isCheckingAllModels) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingAllModels = true, errorMessage = null) }
            var onlineCount = 0
            try {
                for (cfg in configs) {
                    _uiState.update { it.copy(testingConfigId = cfg.id) }
                    try {
                        val health = repository.testModelConnection(cfg)
                        if (health.isReachable) onlineCount++
                        _uiState.update { state ->
                            val map = if (health.models.isNotEmpty()) {
                                state.discoveredModelsByConfig + (cfg.id to health.models)
                            } else {
                                state.discoveredModelsByConfig
                            }
                            val nextOllama = if (cfg.adapter == ProviderAdapter.OLLAMA_LOCAL.name && health.models.isNotEmpty()) {
                                health.models
                            } else {
                                state.ollamaModels
                            }
                            state.copy(discoveredModelsByConfig = map, ollamaModels = nextOllama)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Check failed for ${cfg.displayName}: ${e.message}")
                    }
                }
                _uiState.update {
                    it.copy(toastMessage = "Checked ${configs.size} provider(s): $onlineCount available")
                }
            } finally {
                _uiState.update { it.copy(isCheckingAllModels = false, testingConfigId = null) }
            }
        }
    }

    fun switchModelAndRetryChat(configId: String, context: Context?) {
        val failedPrompt = _uiState.value.lastFailedPrompt
        val projectId = _uiState.value.activeProjectId
        viewModelScope.launch {
            repository.setActiveModel(configId)
            val chosen = _uiState.value.modelConfigs.firstOrNull { it.id == configId }
            _uiState.update {
                it.copy(
                    chatErrorMessage = null,
                    chatFallbackAlternatives = emptyList(),
                    lastRoutingDecision = null,
                    toastMessage = "Switched to ${chosen?.displayName ?: "alternative model"}"
                )
            }
            if (failedPrompt != null && projectId != null) {
                executeChatTurn(
                    context = context,
                    projectId = projectId,
                    prompt = failedPrompt,
                    attachments = emptyList(),
                    appendUserMessage = false
                )
            }
        }
    }

    // --- Cloud Sync, Offline Queue & User Profile ---

    fun syncAllProjectsToCloud() {
        if (currentUserId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Sign in with Google to sync to Cloud.") }
            return
        }
        if (!_uiState.value.isOnline) {
            _uiState.update { it.copy(toastMessage = "Offline — changes saved in Room cache and will sync automatically.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudSyncing = true) }
            try {
                val res = syncManager.pushAllLocalState()
                res.onSuccess { summary ->
                    _uiState.update {
                        it.copy(
                            lastSyncSummary = summary,
                            toastMessage = "Synced ${summary.pushed} records across all cloud collections"
                        )
                    }
                }.onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Cloud sync failed") }
                }
            } finally {
                _uiState.update { it.copy(isCloudSyncing = false) }
            }
        }
    }

    fun runBidirectionalSync(silent: Boolean = false) {
        if (currentUserId.isBlank() || !_uiState.value.isOnline) return
        viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(isCloudSyncing = true) }
            try {
                syncManager.syncBidirectional().onSuccess { summary ->
                    _uiState.update { state ->
                        state.copy(
                            lastSyncSummary = summary,
                            toastMessage = if (!silent) "Sync complete (${summary.pushed} pushed, ${summary.pulled} pulled)" else state.toastMessage
                        )
                    }
                }.onFailure { err ->
                    if (!silent) _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Sync failed") }
                }
            } finally {
                if (!silent) _uiState.update { it.copy(isCloudSyncing = false) }
            }
        }
    }

    fun syncSingleProjectToCloud(project: ProjectEntity) {
        if (currentUserId.isBlank()) return
        if (!_uiState.value.isOnline) {
            viewModelScope.launch {
                syncManager.enqueue(SyncEntityType.PROJECT, project.id)
                _uiState.update { it.copy(toastMessage = "Offline — queued ${project.name} for sync") }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudSyncing = true) }
            val count = _uiState.value.fileCountByProject[project.id] ?: 0
            val versions = _uiState.value.projectVersions.count { it.projectId == project.id }
            val result = cloudSync.upsertProject(project, count, versions)
            _uiState.update {
                if (result.isSuccess) it.copy(isCloudSyncing = false, toastMessage = "Synced ${project.name}")
                else it.copy(isCloudSyncing = false, errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Sync failed")
            }
        }
    }

    fun saveUserProfile(displayName: String, bio: String, preferredRole: AgentRole) {
        val validName = DevMindInputValidator.validateDisplayName(displayName)
        if (validName.isFailure) {
            _uiState.update { it.copy(errorMessage = validName.exceptionOrNull()?.message) }
            return
        }
        val validBio = DevMindInputValidator.validateBio(bio)
        if (validBio.isFailure) {
            _uiState.update { it.copy(errorMessage = validBio.exceptionOrNull()?.message) }
            return
        }
        val email = com.example.core.firebase.FirebaseAvailability.currentUserOrNull()?.email.orEmpty()
        viewModelScope.launch {
            val result = cloudSync.upsertProfile(
                displayName = validName.getOrThrow(),
                email = email,
                bio = validBio.getOrThrow(),
                preferredRole = preferredRole.name,
                prefs = _uiState.value.preferences
            )
            _uiState.update {
                if (result.isSuccess) it.copy(toastMessage = "Profile saved to Cloud")
                else it.copy(errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Profile update failed")
            }
        }
    }

    // --- App Preferences (DataStore + Cloud Sync Queue) ---

    private fun queuePrefsSync() {
        viewModelScope.launch { syncManager.enqueue(SyncEntityType.USER_PREFS, "current_user") }
    }

    fun updateEditorFontSize(sizeSp: Int) { viewModelScope.launch { prefsRepo.setEditorFontSize(sizeSp); queuePrefsSync() } }
    fun toggleAutoAnalyze(enabled: Boolean) { viewModelScope.launch { prefsRepo.setAutoAnalyzeOnSave(enabled); queuePrefsSync() } }
    fun toggleStreamResponses(enabled: Boolean) { viewModelScope.launch { prefsRepo.setStreamResponses(enabled); queuePrefsSync() } }
    fun toggleAutoScrollTerminal(enabled: Boolean) { viewModelScope.launch { prefsRepo.setAutoScrollTerminal(enabled); queuePrefsSync() } }
    fun toggleCloudAutoSync(enabled: Boolean) { viewModelScope.launch { prefsRepo.setCloudAutoSync(enabled); queuePrefsSync() } }
    fun toggleShowLineNumbers(enabled: Boolean) { viewModelScope.launch { prefsRepo.setShowLineNumbers(enabled); queuePrefsSync() } }
    fun toggleCompactCards(enabled: Boolean) { viewModelScope.launch { prefsRepo.setCompactCards(enabled); queuePrefsSync() } }
    fun updateLocalPcHostLabel(label: String) { viewModelScope.launch { prefsRepo.setLocalPcHostLabel(label); queuePrefsSync() } }
    fun toggleAutoRouteModels(enabled: Boolean) { viewModelScope.launch { prefsRepo.setAutoRouteModels(enabled) } }
    fun selectRoutingPolicy(policy: RoutingPolicy) {
        viewModelScope.launch {
            prefsRepo.setRoutingPolicy(policy.name)
            _uiState.update { it.copy(toastMessage = "Routing policy: ${policy.displayName}") }
        }
    }
    fun toggleAutoLoadSkills(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoLoadSkills(enabled)
            _uiState.update { state ->
                val proj = state.activeProject
                val res = SkillAutoRouter.resolve(
                    allSkills = state.skills,
                    projectType = proj?.let { ProjectType.fromName(it.type) },
                    projectStack = "${proj?.stack.orEmpty()} ${proj?.description.orEmpty()}",
                    filePaths = state.files.map { it.path },
                    agentRole = state.selectedAgentRole,
                    autoLoadEnabled = enabled
                )
                state.copy(
                    autoLoadedSkillIds = res.autoLoadedIds,
                    autoLoadedSkillReasons = res.matchReasons,
                    toastMessage = if (enabled) "Auto-load skills enabled" else "Auto-load skills paused"
                )
            }
        }
    }
    fun replayOnboarding() { viewModelScope.launch { prefsRepo.setOnboardingCompleted(false) } }

    // --- Export ---

    fun exportActiveProjectZip(context: Context, uri: Uri) {
        val projectId = _uiState.value.activeProjectId ?: return
        viewModelScope.launch {
            try {
                val count = repository.exportProjectZip(context, uri, projectId)
                _uiState.update { it.copy(toastMessage = "Exported ZIP ($count entries)") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Export failed.") }
            }
        }
    }

    suspend fun getProjectShareSummary(): String {
        val projectId = _uiState.value.activeProjectId ?: return ""
        return repository.buildShareSummary(projectId)
    }

    fun dismissError() { _uiState.update { it.copy(errorMessage = null) } }
    fun dismissToast() { _uiState.update { it.copy(toastMessage = null) } }

    override fun onCleared() {
        projectScopedJob?.cancel()
        sessionMessagesJob?.cancel()
        chatJob?.cancel()
        buildJob?.cancel()
        orchestrationJob?.cancel()
        codingEngineJob?.cancel()
        universalBuildJob?.cancel()
        executionJobs.values.forEach { it.cancel() }
        executionJobs.clear()
        super.onCleared()
    }
}
