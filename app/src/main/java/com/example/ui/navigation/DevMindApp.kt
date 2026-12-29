package com.example.ui.navigation

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.ProviderPill
import com.example.ui.screens.AgentActivityScreen
import com.example.ui.screens.AiModelSettingsScreen
import com.example.ui.screens.AppSettingsScreen
import com.example.ui.screens.CloudSettingsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LocalPcConnectionScreen
import com.example.ui.screens.MemoryVaultScreen
import com.example.ui.screens.MyProjectsScreen
import com.example.ui.screens.NewProjectScreen
import com.example.ui.screens.ProjectHistoryScreen
import com.example.ui.screens.SkillsLibraryScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.screens.WorkspaceChatTab
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AppRoute
import com.example.ui.viewmodel.BottomNavTab
import com.example.ui.viewmodel.DevMindUiState
import com.example.ui.viewmodel.DevMindViewModel
import com.example.ui.viewmodel.WorkspaceTab
import kotlinx.coroutines.launch

@Composable
fun DevMindApp(
    viewModel: DevMindViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val routeStack by viewModel.routeStack.collectAsStateWithLifecycle()
    val activeWorkspaceTab by viewModel.activeWorkspaceTab.collectAsStateWithLifecycle()
    val currentRoute = routeStack.lastOrNull() ?: AppRoute.Dashboard

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // SAF zero-permission ZIP export launcher
    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.exportActiveProjectZip(context, uri)
        }
    }

    // Show toast/error messages via snackbar
    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissToast()
        }
    }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissError()
        }
    }

    // Back navigation handler for sub-screens and non-home root tabs
    val canPopBack = routeStack.size > 1 || currentRoute != AppRoute.Dashboard
    BackHandler(enabled = canPopBack) {
        viewModel.popBack()
    }

    val selectedBottomTab: BottomNavTab? = when (currentRoute) {
        AppRoute.Dashboard -> BottomNavTab.HOME
        AppRoute.AiChat -> BottomNavTab.CHAT
        AppRoute.MyProjects -> BottomNavTab.PROJECTS
        AppRoute.AgentActivity -> BottomNavTab.AGENTS
        AppRoute.AppSettings -> BottomNavTab.SETTINGS
        else -> null
    }
    val showPrimaryNav = selectedBottomTab != null

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    val isErr = data.visuals.message.contains("failed", ignoreCase = true) ||
                        data.visuals.message.contains("error", ignoreCase = true)
                    Snackbar(
                        snackbarData = data,
                        containerColor = SlateElevated,
                        contentColor = if (isErr) CrimsonAlert else TextPrimary,
                        modifier = Modifier.border(
                            1.dp,
                            if (isErr) CrimsonAlert.copy(alpha = 0.5f) else CyberCyan.copy(alpha = 0.35f),
                            MaterialTheme.shapes.small
                        )
                    )
                }
            },
            bottomBar = {
                if (showPrimaryNav && !useRail) {
                    DevMindBottomBar(
                        selectedTab = selectedBottomTab ?: BottomNavTab.HOME,
                        onSelectTab = viewModel::selectBottomTab
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showPrimaryNav && useRail) {
                    DevMindNavRail(
                        selectedTab = selectedBottomTab ?: BottomNavTab.HOME,
                        onSelectTab = viewModel::selectBottomTab
                    )
                    VerticalDivider(color = HairlineBorder)
                }

                AnimatedContent(
                    targetState = currentRoute,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                    },
                    label = "route_transition",
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) { route ->
                    when (route) {
                        AppRoute.Dashboard -> DashboardScreen(
                            state = state,
                            onNavigate = viewModel::navigateTo,
                            onOpenProject = { id, tab -> viewModel.openProject(id, tab) },
                            onOpenChat = { viewModel.selectBottomTab(BottomNavTab.CHAT) }
                        )

                        AppRoute.AiChat -> AiChatContainerScreen(
                            state = state,
                            onSelectProject = { id -> viewModel.openProject(id, WorkspaceTab.CODE); viewModel.selectBottomTab(BottomNavTab.CHAT) },
                            onCreateProject = { viewModel.navigateTo(AppRoute.NewProject()) },
                            onOpenModels = { viewModel.navigateTo(AppRoute.AiModelSettings) },
                            onSelectChatMode = viewModel::selectChatMode,
                            onSelectRole = viewModel::selectAgentRole,
                            onCreateSession = { viewModel.createNewChatSession() },
                            onSelectSession = viewModel::selectChatSession,
                            onRenameSession = viewModel::renameChatSession,
                            onDeleteSession = viewModel::deleteChatSession,
                            onAddAttachment = { uri -> viewModel.addChatAttachment(context, uri) },
                            onRemoveAttachment = viewModel::removeChatAttachment,
                            onSendPrompt = { prompt -> viewModel.sendChatPrompt(prompt, context) },
                            onRetryFailed = { viewModel.retryLastFailedPrompt(context) },
                            onSwitchAlternativeModel = { id -> viewModel.switchModelAndRetryChat(id, context) },
                            onDismissChatError = viewModel::dismissChatError,
                            onRegenerateLast = { viewModel.regenerateLastResponse(context) },
                            onStopStreaming = viewModel::stopStreaming,
                            onClearChat = viewModel::clearChat,
                            onApplyCodeBlock = viewModel::applyCodeBlockToFile
                        )

                        AppRoute.MyProjects -> MyProjectsScreen(
                            state = state,
                            onNewProject = { viewModel.navigateTo(AppRoute.NewProject()) },
                            onOpenProject = { id, tab -> viewModel.openProject(id, tab) },
                            onSyncProject = viewModel::syncSingleProjectToCloud,
                            onDeleteProject = viewModel::deleteProject
                        )

                        AppRoute.AgentActivity -> AgentActivityScreen(
                            state = state,
                            onStartUniversalBuild = { prompt -> viewModel.startUniversalBuild(prompt, useActiveProject = false) },
                            onPauseUniversalBuild = viewModel::pauseUniversalBuild,
                            onResumeUniversalBuild = viewModel::resumeUniversalBuild,
                            onCancelUniversalBuild = viewModel::cancelUniversalBuild,
                            onConfirmUniversalDestructive = viewModel::confirmUniversalDestructiveOp,
                            onOpenProjectWorkspace = { projectId -> viewModel.openProject(projectId, WorkspaceTab.FILES) },
                            onRunAutonomousBuild = viewModel::runAutonomousProjectBuild,
                            onCancelBuild = viewModel::cancelAutonomousBuild,
                            onLaunchOrchestration = viewModel::launchMultiAgentMission,
                            onCancelOrchestration = viewModel::cancelOrchestration,
                            onApprovePendingAction = viewModel::approvePendingAction,
                            onRetryTask = viewModel::retryOrchestrationTask,
                            onClearOrchestrationHistory = viewModel::clearOrchestrationHistory,
                            onOpenWorkspaceCode = {
                                if (state.activeProject != null) {
                                    viewModel.navigateTo(AppRoute.Workspace(WorkspaceTab.CODE))
                                } else {
                                    viewModel.navigateTo(AppRoute.NewProject())
                                }
                            },
                            onOpenSkillsLibrary = { viewModel.navigateTo(AppRoute.SkillsLibrary) },
                            onOpenHistory = { viewModel.navigateTo(AppRoute.ProjectHistory) },
                            onOpenChatWithRole = { role ->
                                viewModel.selectAgentRole(role)
                                viewModel.selectBottomTab(BottomNavTab.CHAT)
                            }
                        )

                        AppRoute.AppSettings -> AppSettingsScreen(
                            state = state,
                            onOpenUserProfile = { viewModel.navigateTo(AppRoute.UserProfile) },
                            onOpenAiModels = { viewModel.navigateTo(AppRoute.AiModelSettings) },
                            onOpenLocalPc = { viewModel.navigateTo(AppRoute.LocalPcConnection) },
                            onOpenCloudSettings = { viewModel.navigateTo(AppRoute.CloudSettings) },
                            onOpenSkillsLibrary = { viewModel.navigateTo(AppRoute.SkillsLibrary) },
                            onOpenMemoryVault = { viewModel.navigateTo(AppRoute.MemoryVault) },
                            onOpenHistory = { viewModel.navigateTo(AppRoute.ProjectHistory) },
                            onUpdateFontSize = viewModel::updateEditorFontSize,
                            onToggleShowLineNumbers = viewModel::toggleShowLineNumbers,
                            onToggleAutoAnalyze = viewModel::toggleAutoAnalyze,
                            onToggleStreamResponses = viewModel::toggleStreamResponses,
                            onToggleAutoScrollTerminal = viewModel::toggleAutoScrollTerminal,
                            onToggleCloudAutoSync = viewModel::toggleCloudAutoSync,
                            onToggleCompactCards = viewModel::toggleCompactCards,
                            onReplayOnboarding = viewModel::replayOnboarding
                        )

                        is AppRoute.NewProject -> NewProjectScreen(
                            initialType = route.initialType,
                            onBack = { viewModel.popBack() },
                            onCreate = { name, desc, type, stack, autoBuild ->
                                viewModel.createProject(name, desc, type, stack, autoBuild)
                            },
                            onLaunchUniversal = { desc, type ->
                                viewModel.startUniversalBuild(desc, useActiveProject = false, hintType = type)
                                viewModel.selectBottomTab(BottomNavTab.AGENTS)
                            }
                        )

                        is AppRoute.Workspace -> WorkspaceScreen(
                            state = state,
                            activeTab = activeWorkspaceTab,
                            onSelectTab = viewModel::selectWorkspaceTab,
                            onBack = { viewModel.popBack() },
                            onSelectFile = viewModel::selectFileAndOpenEditor,
                            onOpenFileByPath = viewModel::openFileByPath,
                            onCreateFile = viewModel::createNewFile,
                            onCreateFolder = viewModel::createWorkspaceFolder,
                            onRenameFile = viewModel::renameWorkspaceFile,
                            onDeleteFile = viewModel::deleteFile,
                            onSearchCode = viewModel::searchWorkspaceCode,
                            onRestoreVersion = viewModel::restoreFileVersion,
                            onEditorChanged = viewModel::onEditorContentChanged,
                            onSaveFile = viewModel::saveCurrentFile,
                            onRunStaticCheck = viewModel::runStaticCheck,
                            onRunAiDebug = viewModel::runAiDeepDebug,
                            onGenerateTests = viewModel::generateTestsForProject,
                            onRunCommand = viewModel::runTerminalCommand,
                            onClearTerminal = viewModel::clearTerminal,
                            onSelectExecutionEnv = viewModel::selectExecutionEnvironment,
                            onApproveCommand = viewModel::approvePendingCommand,
                            onStopExecution = viewModel::stopExecution,
                            onStopAllExecutions = viewModel::stopAllExecutions,
                            onSaveSandboxConfig = viewModel::saveSandboxRunnerConfig,
                            onRemoveSandboxToken = viewModel::removeSandboxToken,
                            onUpdateSandboxLimits = viewModel::updateSandboxLimits,
                            onProbeSandbox = viewModel::probeSandboxCapabilities,
                            onClearExecutionHistory = viewModel::clearExecutionHistory,
                            onAnalyzeErrorLog = viewModel::analyzeErrorLogAndProposeFixes,
                            onApproveDebugFix = viewModel::approveAndApplyDebugFix,
                            onRejectDebugFix = viewModel::rejectDebugFix,
                            onSelectTestSuite = viewModel::selectTestSuiteKind,
                            onRunTestSuite = viewModel::runSelectedTestSuite,
                            onRunAutonomousBuild = viewModel::runAutonomousProjectBuild,
                            onCancelBuild = viewModel::cancelAutonomousBuild,
                            onRunCodingEngine = viewModel::runCodingEngineTask,
                            onCancelCodingEngine = viewModel::cancelCodingEngine,
                            onAcceptChange = viewModel::acceptCodeChange,
                            onRejectChange = viewModel::rejectCodeChange,
                            onAcceptAllSafeChanges = viewModel::acceptAllSafeCodeChanges,
                            onClearResolvedChanges = viewModel::clearResolvedCodeChanges,
                            onSyncProjectCloud = viewModel::syncSingleProjectToCloud,
                            onExportZip = {
                                val slug = state.activeProject?.name
                                    ?.lowercase()
                                    ?.replace(Regex("[^a-z0-9]+"), "-")
                                    ?.trim('-')
                                    ?.ifBlank { "devmind-project" }
                                    ?: "devmind-project"
                                exportZipLauncher.launch("$slug.zip")
                            },
                            onShareProject = {
                                scope.launch {
                                    val summary = viewModel.getProjectShareSummary()
                                    if (summary.isNotBlank()) {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, state.activeProject?.name ?: "DevMind AI Project")
                                            putExtra(Intent.EXTRA_TEXT, summary)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Project Summary"))
                                    }
                                }
                            }
                        )

                        AppRoute.SkillsLibrary -> SkillsLibraryScreen(
                            state = state,
                            onBack = { viewModel.popBack() },
                            onToggleSkill = viewModel::toggleSkill,
                            onToggleAutoLoadSkills = viewModel::toggleAutoLoadSkills,
                            onUpsertStructuredSkill = viewModel::upsertStructuredSkill,
                            onImportSkillsUri = { uri -> viewModel.importSkillsFromUri(context, uri) },
                            onExportSkillsUri = { uri, targets, asMd -> viewModel.exportSkillsToUri(context, uri, targets, asMd) },
                            onDeleteCustomSkill = viewModel::deleteCustomSkill
                        )

                        AppRoute.AiModelSettings -> AiModelSettingsScreen(
                            state = state,
                            onBack = { viewModel.popBack() },
                            onSelectActiveModel = viewModel::selectActiveModel,
                            onAddModelProvider = viewModel::addModelProvider,
                            onUpdateModelConfigWithToken = viewModel::updateModelConfigWithToken,
                            onRemoveModelProvider = viewModel::removeModelProvider,
                            onTestConnection = viewModel::testModelConnection,
                            onCheckAllProviders = viewModel::checkAllProvidersAvailability,
                            onToggleAutoRoute = viewModel::toggleAutoRouteModels,
                            onSelectRoutingPolicy = viewModel::selectRoutingPolicy,
                            onOpenLocalPc = { viewModel.navigateTo(AppRoute.LocalPcConnection) },
                            onOpenCloudSettings = { viewModel.navigateTo(AppRoute.CloudSettings) }
                        )

                        AppRoute.LocalPcConnection -> LocalPcConnectionScreen(
                            state = state,
                            onBack = { viewModel.popBack() },
                            onUpdateHostLabel = viewModel::updateLocalPcHostLabel,
                            onUpdateModelConfig = viewModel::updateModelConfig,
                            onSaveCredential = viewModel::saveProviderCredential,
                            onRemoveCredential = viewModel::removeProviderCredential,
                            onSelectActiveModel = viewModel::selectActiveModel,
                            onTestConnection = viewModel::testModelConnection,
                            onPairPcAgent = viewModel::pairPcAgent,
                            onVerifyPcAgent = viewModel::verifyPcAgentConnection,
                            onUnpairPcAgent = viewModel::unpairPcAgent,
                            onSyncHybridTasks = viewModel::syncTasksToHybridGateway
                        )

                        AppRoute.CloudSettings -> CloudSettingsScreen(
                            state = state,
                            onBack = { viewModel.popBack() },
                            onToggleCloudAutoSync = viewModel::toggleCloudAutoSync,
                            onSyncAllProjects = viewModel::syncAllProjectsToCloud,
                            onUpdateModelConfig = viewModel::updateModelConfig,
                            onTestConnection = viewModel::testModelConnection
                        )

                        AppRoute.ProjectHistory -> ProjectHistoryScreen(
                            state = state,
                            onBack = { viewModel.popBack() },
                            onOpenProject = { id -> viewModel.openProject(id, WorkspaceTab.TERMINAL) }
                        )

                        AppRoute.UserProfile -> UserProfileScreen(
                            state = state,
                            onBack = { viewModel.popBack() },
                            onSaveProfile = viewModel::saveUserProfile,
                            onSignOut = onSignOut
                        )

                        AppRoute.MemoryVault -> MemoryVaultScreen(
                            state = state,
                            onBack = { viewModel.popBack() },
                            onAddMemory = viewModel::addMemory,
                            onTogglePin = viewModel::toggleMemoryPin,
                            onDeleteMemory = viewModel::deleteMemory
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiChatContainerScreen(
    state: DevMindUiState,
    onSelectProject: (String) -> Unit,
    onCreateProject: () -> Unit,
    onOpenModels: () -> Unit,
    onSelectChatMode: (com.example.domain.model.ChatMode) -> Unit,
    onSelectRole: (com.example.domain.model.AgentRole) -> Unit,
    onCreateSession: () -> Unit,
    onSelectSession: (String) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onAddAttachment: (android.net.Uri) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onRetryFailed: () -> Unit,
    onSwitchAlternativeModel: (String) -> Unit,
    onDismissChatError: () -> Unit,
    onRegenerateLast: () -> Unit,
    onStopStreaming: () -> Unit,
    onClearChat: () -> Unit,
    onApplyCodeBlock: (String, String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        // Header with active model pill and project switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Chat", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text(
                        text = state.activeProject?.name ?: "No active project",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                state.activeModelConfig?.let { cfg ->
                    ProviderPill(
                        providerType = com.example.domain.model.ProviderType.fromName(cfg.providerType),
                        modelLabel = cfg.modelName.take(14),
                        onClick = onOpenModels
                    )
                }
                IconButton(onClick = onCreateProject, modifier = Modifier.testTag("chat_new_project_button")) {
                    Icon(Icons.Outlined.Add, contentDescription = "New project", tint = CyberCyan)
                }
            }

            if (state.projects.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.projects.forEach { proj ->
                        val selected = proj.id == state.activeProjectId
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectProject(proj.id) },
                            label = { Text(proj.name, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberCyanDim,
                                selectedLabelColor = CyberCyan,
                                containerColor = SlateElevated,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = HairlineBorder,
                                selectedBorderColor = CyberCyan.copy(alpha = 0.6f)
                            )
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = HairlineBorder)

        if (state.activeProject == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                EmptyPanelState(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = "Create a Project to Chat",
                    subtitle = "AI conversations bind directly to your project files, pinned memories, and active skills."
                ) {
                    androidx.compose.material3.Button(
                        onClick = onCreateProject,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = CyberCyan,
                            contentColor = ObsidianVoid
                        )
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create First Project")
                    }
                }
            }
        } else {
            WorkspaceChatTab(
                state = state,
                onSelectChatMode = onSelectChatMode,
                onSelectRole = onSelectRole,
                onCreateSession = onCreateSession,
                onSelectSession = onSelectSession,
                onRenameSession = onRenameSession,
                onDeleteSession = onDeleteSession,
                onAddAttachment = onAddAttachment,
                onRemoveAttachment = onRemoveAttachment,
                onSendPrompt = onSendPrompt,
                onRetryFailed = onRetryFailed,
                onSwitchAlternativeModel = onSwitchAlternativeModel,
                onDismissChatError = onDismissChatError,
                onRegenerateLast = onRegenerateLast,
                onStopStreaming = onStopStreaming,
                onClearChat = onClearChat,
                onApplyCodeBlock = onApplyCodeBlock,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun navIcon(tab: BottomNavTab, selected: Boolean): ImageVector = when (tab) {
    BottomNavTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    BottomNavTab.CHAT -> if (selected) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline
    BottomNavTab.PROJECTS -> if (selected) Icons.Filled.Folder else Icons.Outlined.FolderOpen
    BottomNavTab.AGENTS -> if (selected) Icons.Filled.SmartToy else Icons.Outlined.SmartToy
    BottomNavTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}

@Composable
private fun DevMindBottomBar(
    selectedTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().background(CarbonSurface)) {
        HorizontalDivider(color = HairlineBorder)
        NavigationBar(
            containerColor = CarbonSurface,
            tonalElevation = 0.dp
        ) {
            BottomNavTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = { Icon(navIcon(tab, selected), contentDescription = tab.label) },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CyberCyan,
                        selectedTextColor = CyberCyan,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted,
                        indicatorColor = CyberCyanDim.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.testTag("bottom_nav_${tab.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun DevMindNavRail(
    selectedTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit
) {
    NavigationRail(
        containerColor = CarbonSurface,
        contentColor = TextPrimary
    ) {
        Spacer(Modifier.weight(0.2f))
        BottomNavTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = { Icon(navIcon(tab, selected), contentDescription = tab.label) },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = CyberCyan,
                    selectedTextColor = CyberCyan,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted,
                    indicatorColor = CyberCyanDim.copy(alpha = 0.7f)
                ),
                modifier = Modifier.testTag("rail_nav_${tab.name.lowercase()}")
            )
        }
        Spacer(Modifier.weight(1f))
    }
}
