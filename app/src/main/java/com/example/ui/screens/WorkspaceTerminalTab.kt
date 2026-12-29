package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.DebugIssue
import com.example.domain.model.ExecutionEnvironment
import com.example.domain.model.ExecutionStreamType
import com.example.domain.model.LogLevel
import com.example.domain.model.ProposedDebugFix
import com.example.domain.model.SandboxLimits
import com.example.domain.model.TestSuiteKind
import com.example.ui.components.ActiveExecutionProcessCard
import com.example.ui.components.AutonomousDebugPanel
import com.example.ui.components.CommandApprovalCard
import com.example.ui.components.ExecutionHistoryCard
import com.example.ui.components.IdeCard
import com.example.ui.components.SandboxConfigPanel
import com.example.ui.components.TagBadge
import com.example.ui.components.TestingSuitePanel
import com.example.ui.components.logLevelColor
import com.example.ui.components.severityColors
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TerminalSubTabs = listOf("Console", "Debug & Test", "Processes", "History", "Sandbox")

@Composable
fun WorkspaceTerminalTab(
    state: DevMindUiState,
    onRunCommand: (String) -> Unit,
    onClearTerminal: () -> Unit,
    onRunStaticCheck: () -> Unit,
    onRunAiDebug: () -> Unit,
    onGenerateTests: () -> Unit,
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
    modifier: Modifier = Modifier
) {
    var cmdInput by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .imePadding()
    ) {
        // Environment Selector Row (all 9 required runtimes)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExecutionEnvironment.entries.forEach { env ->
                val isSelected = env == state.selectedExecutionEnv
                val isSupported = state.sandboxCapabilities?.supportedEnvironments?.contains(env) == true
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        onSelectExecutionEnv(env)
                        if (cmdInput.isBlank()) cmdInput = env.defaultCommand
                    },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "●",
                                fontSize = 9.sp,
                                color = if (isSupported) EmeraldPulse else AmberSignal
                            )
                            Text(env.shortLabel, style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyberCyanDim,
                        selectedLabelColor = CyberCyan
                    ),
                    modifier = Modifier.testTag("env_chip_${env.name.lowercase()}")
                )
            }
        }

        // Quick Engineering Actions Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onRunStaticCheck,
                shape = RoundedCornerShape(8.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, AmberSignal.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("terminal_static_check_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = AmberSignal, modifier = Modifier.size(15.dp))
                    Text("Static Check", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }

            Surface(
                onClick = onRunAiDebug,
                enabled = !state.isRunningDebug,
                shape = RoundedCornerShape(8.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f)),
                modifier = Modifier.testTag("terminal_ai_debug_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.isRunningDebug) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = CyberCyan)
                    } else {
                        Icon(Icons.Outlined.BugReport, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(15.dp))
                    }
                    Text("AI Deep Debug", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }

            Surface(
                onClick = onGenerateTests,
                enabled = !state.isGeneratingTests,
                shape = RoundedCornerShape(8.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.5f)),
                modifier = Modifier.testTag("terminal_generate_tests_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.isGeneratingTests) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = EmeraldPulse)
                    } else {
                        Icon(Icons.Outlined.Science, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(15.dp))
                    }
                    Text("Generate Tests", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }

            IconButton(onClick = onClearTerminal, modifier = Modifier.testTag("clear_terminal_button")) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear terminal logs", tint = TextMuted, modifier = Modifier.size(18.dp))
            }
        }

        // Scrollable Sub-Tabs: Console | Issues | Processes | History | Sandbox
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            containerColor = CarbonSurface,
            contentColor = CyberCyan,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = CyberCyan
                    )
                }
            }
        ) {
            TerminalSubTabs.forEachIndexed { index, label ->
                val count = when (index) {
                    0 -> if (state.terminalLogs.isNotEmpty()) " (${state.terminalLogs.size})" else ""
                    1 -> if (state.debugIssues.isNotEmpty()) " (${state.debugIssues.size})" else ""
                    2 -> if (state.activeExecutions.isNotEmpty()) " (${state.activeExecutions.size})" else ""
                    3 -> if (state.executionHistory.isNotEmpty()) " (${state.executionHistory.size})" else ""
                    else -> ""
                }
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    modifier = Modifier.testTag("terminal_tab_${label.lowercase()}"),
                    text = {
                        Text(
                            text = "$label$count",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (selectedTab == index) CyberCyan else TextSecondary
                        )
                    }
                )
            }
        }

        HorizontalDivider(color = HairlineBorder)

        // Dangerous Command Approval Gate (always visible above active output)
        state.pendingCommandApproval?.let { pending ->
            CommandApprovalCard(
                pending = pending,
                onApprove = { onApproveCommand(true) },
                onDeny = { onApproveCommand(false) },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        // Tab Content
        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (state.liveExecutionOutput.isNotEmpty()) {
                    item {
                        TagBadge("LIVE STREAM (${state.liveExecutionOutput.size})", CyberCyan, CyberCyanDim.copy(alpha = 0.6f))
                    }
                    items(state.liveExecutionOutput.takeLast(60), key = { it.id }) { line ->
                        val color = when (line.stream) {
                            ExecutionStreamType.STDERR -> CrimsonAlert
                            ExecutionStreamType.SYSTEM -> AmberSignal
                            ExecutionStreamType.STDOUT -> EmeraldPulse
                        }
                        Text(
                            text = "[${line.stream.prefix}] ${line.text}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            ),
                            color = color
                        )
                    }
                    item { HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 4.dp)) }
                }

                if (state.terminalLogs.isEmpty() && state.liveExecutionOutput.isEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Terminal, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Secure Terminal ready. Type 'help' or 'env-check' — or configure a sandbox runner in Sandbox tab.",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = TextMuted
                            )
                        }
                    }
                } else {
                    items(state.terminalLogs, key = { it.id }) { log ->
                        val level = LogLevel.fromName(log.level)
                        val color = logLevelColor(level)
                        val timeStr = timeFormatter.format(Date(log.timestamp))
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(timeStr, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = TextMuted)
                                Text(
                                    text = "[${level.prefix}]",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = color
                                )
                                Text(log.source, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = TextSecondary)
                            }
                            Text(
                                text = log.message,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                ),
                                color = if (level == LogLevel.ERROR) color else TextPrimary,
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                            )
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AutonomousDebugPanel(
                        isRunning = state.isRunningAutonomousDebug,
                        proposedFixes = state.proposedDebugFixes,
                        onAnalyzeErrorLog = onAnalyzeErrorLog,
                        onApproveFix = onApproveDebugFix,
                        onRejectFix = onRejectDebugFix
                    )
                }
                item {
                    TestingSuitePanel(
                        selectedKind = state.selectedTestSuite,
                        isRunning = state.isRunningTestSuite,
                        results = state.testSuiteResults,
                        onSelectKind = onSelectTestSuite,
                        onRunSuite = onRunTestSuite
                    )
                }
                if (state.debugSummary.isNotBlank()) {
                    item {
                        IdeCard(borderColor = CyberCyan.copy(alpha = 0.35f)) {
                            Text(state.debugSummary, style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
                if (state.testReportSummary.isNotBlank()) {
                    item {
                        IdeCard(borderColor = EmeraldPulse.copy(alpha = 0.4f)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                TagBadge("TEST SUMMARY", EmeraldPulse, EmeraldPulse.copy(alpha = 0.14f))
                                Spacer(Modifier.height(6.dp))
                                Text(state.testReportSummary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }
                    }
                }
                if (state.debugIssues.isNotEmpty()) {
                    items(state.debugIssues, key = { it.id }) { issue -> DiagnosticIssueRow(issue) }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.activeExecutions.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${state.activeExecutions.size} running task(s)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            TextButton(onClick = onStopAllExecutions, modifier = Modifier.height(48.dp)) {
                                Text("Stop All", color = CrimsonAlert)
                            }
                        }
                    }
                    items(state.activeExecutions, key = { it.executionId }) { proc ->
                        ActiveExecutionProcessCard(process = proc, onStop = { onStopExecution(proc.executionId) })
                    }
                } else {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            Text("No active running processes.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                    }
                }
            }

            3 -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.executionHistory.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Execution History (${state.executionHistory.size})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            TextButton(onClick = onClearExecutionHistory, modifier = Modifier.height(48.dp)) {
                                Text("Clear", color = TextMuted)
                            }
                        }
                    }
                    items(state.executionHistory, key = { it.id }) { record ->
                        ExecutionHistoryCard(
                            record = record,
                            timestampLabel = timeFormatter.format(Date(record.startedAt))
                        )
                    }
                } else {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            Text("No command executions recorded yet.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                    }
                }
            }

            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                item {
                    SandboxConfigPanel(
                        runnerUrl = state.sandboxRunnerUrl,
                        hasToken = state.hasSandboxToken,
                        limits = state.sandboxLimits,
                        capabilities = state.sandboxCapabilities,
                        isProbing = state.isProbingSandbox,
                        onSaveConfig = onSaveSandboxConfig,
                        onRemoveToken = onRemoveSandboxToken,
                        onUpdateLimits = onUpdateSandboxLimits,
                        onProbeCapabilities = onProbeSandbox
                    )
                }
            }
        }

        HorizontalDivider(color = HairlineBorder)

        // Command Input Bar + Live Stop Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "$",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = CyberCyan
            )
            OutlinedTextField(
                value = cmdInput,
                onValueChange = { cmdInput = it },
                placeholder = {
                    Text(
                        "${state.selectedExecutionEnv.shortLabel}: help | ls | tree | env-check",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily, color = TextPrimary),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianVoid,
                    unfocusedContainerColor = ObsidianVoid,
                    focusedBorderColor = CyberCyan,
                    unfocusedBorderColor = HairlineBorder
                ),
                modifier = Modifier.weight(1f).testTag("terminal_command_input")
            )
            if (state.activeExecutions.isNotEmpty()) {
                Surface(
                    onClick = onStopAllExecutions,
                    shape = RoundedCornerShape(10.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.7f)),
                    modifier = Modifier.size(48.dp).testTag("terminal_stop_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.StopCircle, contentDescription = "Stop running command", tint = CrimsonAlert, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Surface(
                onClick = {
                    if (cmdInput.isNotBlank()) {
                        val toRun = cmdInput
                        cmdInput = ""
                        selectedTab = 0
                        onRunCommand(toRun)
                    }
                },
                shape = RoundedCornerShape(10.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.size(48.dp).testTag("terminal_run_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Execute command", tint = CyberCyan, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun DiagnosticIssueRow(issue: DebugIssue) {
    val (fg, bg) = severityColors(issue.severity)
    IdeCard(borderColor = fg.copy(alpha = 0.35f)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TagBadge(text = issue.severity.label, color = fg, containerColor = bg)
                    Text(
                        text = "${issue.filePath}:${issue.lineNumber}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextSecondary
                    )
                }
                Text(text = issue.source, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Text(text = issue.message, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text(text = "Fix: ${issue.suggestion}", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
        }
    }
}
