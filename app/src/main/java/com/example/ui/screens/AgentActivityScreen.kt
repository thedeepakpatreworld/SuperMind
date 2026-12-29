package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AgentRole
import com.example.domain.model.LogLevel
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.SpecialistAgentCatalog
import com.example.ui.components.AgentMessageCard
import com.example.ui.components.ApprovalGateCard
import com.example.ui.components.IdeCard
import com.example.ui.components.OrchestrationTaskCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SpecialistAgentCard
import com.example.ui.components.SpecialistAgentDetailDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.TagBadge
import com.example.ui.components.UniversalBuilderDashboard
import com.example.ui.components.logLevelColor
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AgentTabs = listOf("Builder", "Mission", "Comms", "Agents", "Trace")

@Composable
fun AgentActivityScreen(
    state: DevMindUiState,
    onStartUniversalBuild: (String) -> Unit,
    onPauseUniversalBuild: () -> Unit,
    onResumeUniversalBuild: () -> Unit,
    onCancelUniversalBuild: () -> Unit,
    onConfirmUniversalDestructive: (Boolean) -> Unit,
    onOpenProjectWorkspace: (String) -> Unit,
    onRunAutonomousBuild: (String) -> Unit,
    onCancelBuild: () -> Unit,
    onLaunchOrchestration: (String) -> Unit,
    onCancelOrchestration: () -> Unit,
    onApprovePendingAction: (Boolean) -> Unit,
    onRetryTask: (String) -> Unit,
    onClearOrchestrationHistory: () -> Unit,
    onOpenWorkspaceCode: () -> Unit,
    onOpenSkillsLibrary: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenChatWithRole: (AgentRole) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeProject = state.activeProject
    var brief by remember(activeProject?.id) { mutableStateOf(activeProject?.description.orEmpty()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var inspectedAgent by remember { mutableStateOf<SpecialistAgent?>(null) }

    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val projectNames = remember(state.projects) { state.projects.associate { it.id to it.name } }
    val taskTitleMap = remember(state.orchestrationTasks) {
        state.orchestrationTasks.associate { it.id to it.title }
    }
    val orderedTasks = remember(state.orchestrationTasks) {
        val activeRun = state.orchestrationRunId ?: state.orchestrationTasks.lastOrNull()?.runId
        if (activeRun != null) {
            state.orchestrationTasks.filter { it.runId == activeRun }
        } else {
            state.orchestrationTasks
        }
    }
    val isBusy = state.isOrchestrating || state.isAutonomousBuilding || state.universalBuilder.buildStatus.isActive()
    val statusLabel = when {
        state.pendingApproval != null || state.universalBuilder.confirmationRequest != null -> "APPROVAL"
        state.universalBuilder.buildStatus.isActive() -> state.universalBuilder.buildStatus.label.uppercase()
        state.isOrchestrating -> "ORCHESTRATING"
        state.isAutonomousBuilding -> "BUILDING"
        else -> "STANDBY"
    }
    val statusColor = when {
        state.pendingApproval != null || state.universalBuilder.confirmationRequest != null -> AmberSignal
        isBusy -> CyberCyan
        else -> EmeraldPulse
    }

    inspectedAgent?.let { agent ->
        SpecialistAgentDetailDialog(
            agent = agent,
            onDismiss = { inspectedAgent = null },
            onOpenChat = {
                val role = agent.linkedChatRole
                inspectedAgent = null
                onOpenChatWithRole(role)
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Multi-Agent Studio", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text(
                        text = "${SpecialistAgentCatalog.all.size} specialist agents · ${state.skills.count { it.isEnabled }} skills active",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                StatusPill(text = statusLabel, dotColor = statusColor)
            }
        }

        // Sub-Tabs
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
            AgentTabs.forEachIndexed { index, label ->
                val countSuffix = when (index) {
                    1 -> if (orderedTasks.isNotEmpty()) " (${orderedTasks.size})" else ""
                    2 -> if (state.agentMessages.isNotEmpty()) " (${state.agentMessages.size})" else ""
                    3 -> " (${SpecialistAgentCatalog.all.size})"
                    else -> ""
                }
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    modifier = Modifier.testTag("agent_tab_${label.lowercase()}"),
                    text = {
                        Text(
                            text = "$label$countSuffix",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (selectedTab == index) CyberCyan else TextSecondary
                        )
                    }
                )
            }
        }

        // Always surface pending risky-operation approval gate above tabs
        state.pendingApproval?.let { request ->
            ApprovalGateCard(
                request = request,
                onApprove = { onApprovePendingAction(true) },
                onDeny = { onApprovePendingAction(false) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }

        when (selectedTab) {
            0 -> UniversalBuilderDashboard(
                state = state.universalBuilder,
                onStartBuild = onStartUniversalBuild,
                onPause = onPauseUniversalBuild,
                onResume = onResumeUniversalBuild,
                onCancel = onCancelUniversalBuild,
                onConfirmDestructive = onConfirmUniversalDestructive,
                onOpenWorkspace = onOpenProjectWorkspace,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            1 -> LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    IdeCard(
                        borderColor = if (isBusy) CyberCyan.copy(alpha = 0.6f) else HairlineBorder
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (activeProject != null) "Mission: ${activeProject.name}" else "No Active Project",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TextButton(
                                    onClick = onOpenWorkspaceCode,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(if (activeProject != null) "Open IDE" else "Create Project", color = CyberCyan)
                                }
                            }

                            OutlinedTextField(
                                value = brief,
                                onValueChange = { brief = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("agent_mission_brief_input"),
                                minLines = 2,
                                maxLines = 4,
                                label = { Text("Mission objective for Main Assistant Agent") },
                                placeholder = { Text("e.g., Architect authentication, implement ViewModel, run security audit & tests") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyberCyan,
                                    unfocusedBorderColor = HairlineBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    focusedLabelColor = CyberCyan,
                                    unfocusedLabelColor = TextMuted
                                )
                            )

                            if (state.orchestrationProgress.total > 0 || state.isOrchestrating) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = state.orchestrationProgress.currentStage,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyberCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${state.orchestrationProgress.completed}/${state.orchestrationProgress.total}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = TextSecondary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { state.orchestrationProgress.fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = if (state.orchestrationProgress.failed > 0) AmberSignal else CyberCyan,
                                        trackColor = HairlineBorder
                                    )
                                }
                            }

                            state.orchestrationError?.let { err ->
                                Surface(
                                    color = CrimsonAlert.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CrimsonAlert,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (state.isOrchestrating) {
                                    OutlinedButton(
                                        onClick = onCancelOrchestration,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("cancel_orchestration_button"),
                                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.7f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                                    ) {
                                        Icon(Icons.Outlined.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Cancel Mission")
                                    }
                                } else {
                                    Button(
                                        onClick = { onLaunchOrchestration(brief) },
                                        enabled = activeProject != null && !state.isAutonomousBuilding,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("launch_orchestration_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CyberCyan,
                                            contentColor = ObsidianVoid
                                        )
                                    ) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Launch Team", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { if (state.isAutonomousBuilding) onCancelBuild() else onRunAutonomousBuild(brief) },
                                        enabled = activeProject != null,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("quick_scaffold_button"),
                                        border = BorderStroke(1.dp, CyberCyanDim)
                                    ) {
                                        Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Scaffold", color = CyberCyan)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader("Task Dependency Graph", "${orderedTasks.size} node(s)")
                        if (orderedTasks.isNotEmpty() && !isBusy) {
                            TextButton(
                                onClick = onClearOrchestrationHistory,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("clear_orchestration_button")
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear run", tint = TextMuted, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear", color = TextMuted)
                            }
                        }
                    }
                }

                if (orderedTasks.isEmpty()) {
                    item {
                        IdeCard {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = TextMuted, modifier = Modifier.size(28.dp))
                                Text("No orchestration tasks yet", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    "Launch the team above to have Main Assistant analyze your request, Project Planner build a dependency DAG, and specialists execute real tasks.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(orderedTasks, key = { it.id }) { task ->
                        OrchestrationTaskCard(
                            task = task,
                            allTaskTitles = taskTitleMap,
                            canRetry = !isBusy,
                            onRetry = { onRetryTask(task.id) }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenSkillsLibrary,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Extension, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Skills (${state.skills.size})")
                        }
                        OutlinedButton(
                            onClick = onOpenHistory,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("History")
                        }
                    }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.agentMessages.isEmpty()) {
                    item {
                        IdeCard {
                            Text(
                                "Inter-agent communication logs appear here live as Main Assistant delegates tasks, specialists return outputs, reviewers audit code, and risky actions request your approval.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    items(state.agentMessages.asReversed(), key = { it.id }) { message ->
                        AgentMessageCard(
                            message = message,
                            timestampLabel = timeFormatter.format(Date(message.timestamp))
                        )
                    }
                }
            }

            3 -> LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    SectionHeader(
                        title = "17 Defined Specialist Agents",
                        subtitle = "Tap any agent to inspect tools, permissions & approval rules"
                    )
                }
                items(SpecialistAgentCatalog.all, key = { it.id }) { agent ->
                    SpecialistAgentCard(
                        agent = agent,
                        onInspect = { inspectedAgent = agent }
                    )
                }
            }

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    SectionHeader("Cross-Project Execution Trace", "Latest terminal & agent events")
                }
                val recent = state.recentAllLogs.take(40)
                if (recent.isEmpty()) {
                    item {
                        IdeCard {
                            Text("No execution trace entries yet.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                } else {
                    items(recent, key = { it.id }) { log ->
                        val lvl = LogLevel.fromName(log.level)
                        val accent = logLevelColor(lvl)
                        IdeCard {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        TagBadge(text = lvl.prefix, color = accent, containerColor = accent.copy(alpha = 0.14f))
                                        Text(
                                            text = "${projectNames[log.projectId] ?: "Project"} · ${log.source}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Text(
                                        text = timeFormatter.format(Date(log.timestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = TextMuted
                                    )
                                }
                                Text(
                                    text = log.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
