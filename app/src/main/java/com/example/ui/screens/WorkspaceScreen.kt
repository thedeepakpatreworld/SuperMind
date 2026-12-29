package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import com.example.domain.model.ExecutionEnvironment
import com.example.domain.model.FileChangeProposal
import com.example.domain.model.FileVersionSnapshot
import com.example.domain.model.ProjectType
import com.example.domain.model.ProposedDebugFix
import com.example.domain.model.SandboxLimits
import com.example.domain.model.TestSuiteKind
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.viewmodel.DevMindUiState
import com.example.ui.viewmodel.WorkspaceTab

@Composable
fun WorkspaceScreen(
    state: DevMindUiState,
    activeTab: WorkspaceTab,
    onSelectTab: (WorkspaceTab) -> Unit,
    onBack: () -> Unit,
    onSelectFile: (ProjectFileEntity) -> Unit,
    onOpenFileByPath: (String) -> Unit,
    onCreateFile: (path: String, initialContent: String) -> Unit,
    onCreateFolder: (folderPath: String) -> Unit,
    onRenameFile: (oldPath: String, newPath: String) -> Unit,
    onDeleteFile: (ProjectFileEntity) -> Unit,
    onSearchCode: (String) -> Unit,
    onRestoreVersion: (FileVersionSnapshot) -> Unit,
    onEditorChanged: (String) -> Unit,
    onSaveFile: () -> Unit,
    onRunStaticCheck: () -> Unit,
    onRunAiDebug: () -> Unit,
    onGenerateTests: () -> Unit,
    onRunCommand: (String) -> Unit,
    onClearTerminal: () -> Unit,
    onSelectExecutionEnv: (ExecutionEnvironment) -> Unit,
    onApproveCommand: (Boolean) -> Unit,
    onStopExecution: (String) -> Unit,
    onStopAllExecutions: () -> Unit,
    onSaveSandboxConfig: (url: String, token: String) -> Unit,
    onRemoveSandboxToken: () -> Unit,
    onUpdateSandboxLimits: (SandboxLimits) -> Unit,
    onProbeSandbox: () -> Unit,
    onClearExecutionHistory: () -> Unit,
    onAnalyzeErrorLog: (String) -> Unit,
    onApproveDebugFix: (ProposedDebugFix) -> Unit,
    onRejectDebugFix: (ProposedDebugFix) -> Unit,
    onSelectTestSuite: (TestSuiteKind) -> Unit,
    onRunTestSuite: (TestSuiteKind) -> Unit,
    onRunAutonomousBuild: (String) -> Unit,
    onCancelBuild: () -> Unit,
    onRunCodingEngine: (task: String, requireReview: Boolean) -> Unit,
    onCancelCodingEngine: () -> Unit,
    onAcceptChange: (FileChangeProposal) -> Unit,
    onRejectChange: (FileChangeProposal) -> Unit,
    onAcceptAllSafeChanges: () -> Unit,
    onClearResolvedChanges: () -> Unit,
    onSyncProjectCloud: (ProjectEntity) -> Unit,
    onExportZip: () -> Unit,
    onShareProject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val project = state.activeProject

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        SubScreenTopBar(
            title = project?.name ?: "Project Workspace",
            subtitle = project?.let {
                "${ProjectType.fromName(it.type).shortLabel} · ${state.files.size} files"
            } ?: "Select a project",
            onBack = onBack,
            trailing = {
                if (project != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onSyncProjectCloud(project) },
                            enabled = !state.isCloudSyncing,
                            modifier = Modifier.testTag("workspace_cloud_sync_button")
                        ) {
                            if (state.isCloudSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = CyberCyan
                                )
                            } else {
                                Icon(
                                    Icons.Outlined.CloudUpload,
                                    contentDescription = "Sync snapshot to Cloud",
                                    tint = CyberCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onShareProject,
                            modifier = Modifier.testTag("workspace_share_button")
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = "Share project summary",
                                tint = TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onExportZip,
                            modifier = Modifier.testTag("workspace_export_zip_button")
                        ) {
                            Icon(
                                Icons.Outlined.Download,
                                contentDescription = "Export project ZIP",
                                tint = EmeraldPulse,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        )

        // 5-Tab IDE Ribbon
        ScrollableTabRow(
            selectedTabIndex = activeTab.ordinal,
            containerColor = CarbonSurface,
            contentColor = CyberCyan,
            edgePadding = 8.dp,
            indicator = { positions ->
                if (activeTab.ordinal < positions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(positions[activeTab.ordinal]),
                        color = CyberCyan,
                        height = 2.dp
                    )
                }
            },
            divider = { HorizontalDivider(color = HairlineBorder) }
        ) {
            WorkspaceTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val icon = when (tab) {
                    WorkspaceTab.FILES -> Icons.Outlined.FolderOpen
                    WorkspaceTab.CODE -> Icons.Outlined.Code
                    WorkspaceTab.TERMINAL -> Icons.Outlined.Terminal
                    WorkspaceTab.AGENTS -> Icons.Outlined.SmartToy
                    WorkspaceTab.PREVIEW -> Icons.Outlined.Preview
                }
                Tab(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                text = " ${tab.label}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    },
                    selectedContentColor = CyberCyan,
                    unselectedContentColor = TextMuted,
                    modifier = Modifier.testTag("workspace_tab_${tab.name.lowercase()}")
                )
            }
        }

        if (project == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                EmptyPanelState(
                    icon = Icons.Outlined.Code,
                    title = "No Project Open",
                    subtitle = "Go back to Projects to select or create a workspace."
                )
            }
        } else {
            AnimatedContent(
                targetState = activeTab,
                label = "workspace_panel",
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { tab ->
                when (tab) {
                    WorkspaceTab.FILES -> FileExplorerScreen(
                        state = state,
                        onSelectFile = onSelectFile,
                        onOpenFileByPath = onOpenFileByPath,
                        onCreateFile = onCreateFile,
                        onCreateFolder = onCreateFolder,
                        onRenameFile = onRenameFile,
                        onDeleteFile = onDeleteFile,
                        onSearchCode = onSearchCode,
                        onRestoreVersion = onRestoreVersion
                    )
                    WorkspaceTab.CODE -> WorkspaceEditorTab(
                        state = state,
                        onOpenFileExplorer = { onSelectTab(WorkspaceTab.FILES) },
                        onCreateFile = onCreateFile,
                        onEditorChanged = onEditorChanged,
                        onSaveFile = onSaveFile,
                        onRunStaticCheck = onRunStaticCheck
                    )
                    WorkspaceTab.TERMINAL -> WorkspaceTerminalTab(
                        state = state,
                        onRunCommand = onRunCommand,
                        onClearTerminal = onClearTerminal,
                        onRunStaticCheck = onRunStaticCheck,
                        onRunAiDebug = onRunAiDebug,
                        onGenerateTests = onGenerateTests,
                        onSelectExecutionEnv = onSelectExecutionEnv,
                        onApproveCommand = onApproveCommand,
                        onStopExecution = onStopExecution,
                        onStopAllExecutions = onStopAllExecutions,
                        onSaveSandboxConfig = onSaveSandboxConfig,
                        onRemoveSandboxToken = onRemoveSandboxToken,
                        onUpdateSandboxLimits = onUpdateSandboxLimits,
                        onProbeSandbox = onProbeSandbox,
                        onClearExecutionHistory = onClearExecutionHistory,
                        onAnalyzeErrorLog = onAnalyzeErrorLog,
                        onApproveDebugFix = onApproveDebugFix,
                        onRejectDebugFix = onRejectDebugFix,
                        onSelectTestSuite = onSelectTestSuite,
                        onRunTestSuite = onRunTestSuite
                    )
                    WorkspaceTab.AGENTS -> WorkspaceAgentsTab(
                        state = state,
                        onRunAutonomousBuild = onRunAutonomousBuild,
                        onCancelBuild = onCancelBuild,
                        onRunCodingEngine = onRunCodingEngine,
                        onCancelCodingEngine = onCancelCodingEngine,
                        onAcceptChange = onAcceptChange,
                        onRejectChange = onRejectChange,
                        onAcceptAllSafeChanges = onAcceptAllSafeChanges,
                        onClearResolvedChanges = onClearResolvedChanges,
                        onOpenCodeTab = { onSelectTab(WorkspaceTab.CODE) }
                    )
                    WorkspaceTab.PREVIEW -> LivePreviewScreen(
                        state = state,
                        onOpenCodeTab = { onSelectTab(WorkspaceTab.CODE) },
                        onCreateHtmlStarter = {
                            onCreateFile(
                                "index.html",
                                """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <style>
    body { margin: 0; font-family: system-ui, sans-serif; background: #0A0D12; color: #E6EDF3; padding: 24px; }
    .card { background: #11161F; border: 1px solid #263042; border-radius: 14px; padding: 20px; }
    h1 { color: #00E5FF; margin: 0 0 8px; }
    button { background: #00E5FF; color: #0A0D12; border: none; border-radius: 8px; padding: 10px 16px; font-weight: 600; margin-top: 12px; }
  </style>
</head>
<body>
  <div class="card">
    <h1>${project.name}</h1>
    <p>${project.description}</p>
    <button onclick="document.getElementById('out').innerText='Live JS active at ' + new Date().toLocaleTimeString()">Test Interaction</button>
    <p id="out" style="color:#00E676;margin-top:12px;"></p>
  </div>
</body>
</html>"""
                            )
                        }
                    )
                }
            }
        }
    }
}
