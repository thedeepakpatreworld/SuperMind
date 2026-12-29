package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AgentRole
import com.example.domain.model.AgentStepStatus
import com.example.domain.model.ChangeOperation
import com.example.domain.model.ChangeStatus
import com.example.domain.model.FileChangeProposal
import com.example.domain.model.StepExecutionState
import com.example.ui.components.AgentBadge
import com.example.ui.components.CodeChangeDiffCard
import com.example.ui.components.CodingWorkflowStepRow
import com.example.ui.components.IdeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TagBadge
import com.example.ui.components.agentRoleColor
import com.example.ui.theme.AmberSignal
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

@Composable
fun WorkspaceAgentsTab(
    state: DevMindUiState,
    onRunAutonomousBuild: (String) -> Unit,
    onCancelBuild: () -> Unit,
    onRunCodingEngine: (task: String, requireReview: Boolean) -> Unit,
    onCancelCodingEngine: () -> Unit,
    onAcceptChange: (FileChangeProposal) -> Unit,
    onRejectChange: (FileChangeProposal) -> Unit,
    onAcceptAllSafeChanges: () -> Unit,
    onClearResolvedChanges: () -> Unit,
    onOpenCodeTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val project = state.activeProject
    var briefText by remember(project?.id) {
        mutableStateOf(project?.description.orEmpty())
    }
    var requireReview by remember { mutableStateOf(true) }
    val pendingSafeCount = state.pendingCodeChanges.count {
        it.status == ChangeStatus.PENDING_REVIEW && it.operation != ChangeOperation.DELETE_FILE
    }
    val hasResolvedChanges = state.pendingCodeChanges.any { it.status != ChangeStatus.PENDING_REVIEW }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Primary: 10-Step Autonomous AI Coding Engine
        item {
            IdeCard(borderColor = CyberCyan.copy(alpha = 0.5f)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CyberCyanDim),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Code, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Autonomous AI Coding Engine", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Real sandboxed files · Diff review · Version snapshots", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }

                    OutlinedTextField(
                        value = briefText,
                        onValueChange = { briefText = it },
                        label = { Text("Coding Task or Feature Request") },
                        placeholder = { Text("e.g., Add input validation helper, update UI screen, create unit test, or refactor folder...") },
                        minLines = 3,
                        maxLines = 6,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ObsidianVoid,
                            unfocusedContainerColor = ObsidianVoid,
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = HairlineBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("autonomous_brief_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Review diffs before writing", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            Text("Deletes & edits always stay protected", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Switch(
                            checked = requireReview,
                            onCheckedChange = { requireReview = it },
                            modifier = Modifier.testTag("coding_engine_review_toggle")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (state.isCodingEngineRunning) {
                            OutlinedButton(
                                onClick = onCancelCodingEngine,
                                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("cancel_coding_engine_button")
                            ) {
                                Icon(Icons.Outlined.StopCircle, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Stop Engine", color = CrimsonAlert)
                            }
                        } else {
                            Button(
                                onClick = { onRunCodingEngine(briefText, requireReview) },
                                enabled = briefText.isNotBlank() && project != null && !state.isAutonomousBuilding,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("run_coding_engine_button")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Run Coding Engine", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { if (state.isAutonomousBuilding) onCancelBuild() else onRunAutonomousBuild(briefText) },
                                enabled = briefText.isNotBlank() && project != null,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("run_autonomous_build_button")
                            ) {
                                Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Scaffold", color = CyberCyan)
                            }
                        }
                    }

                    if (state.codingEngineStatus.isNotBlank()) {
                        Text(
                            text = state.codingEngineStatus,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = if (state.isCodingEngineRunning) CyberCyan else EmeraldPulse
                        )
                    }
                }
            }
        }

        // 10-Step Workflow Tracker
        if (state.codingEngineSteps.isNotEmpty()) {
            item {
                IdeCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SectionHeader("10-Step Coding Workflow", "Live workspace execution")
                        Spacer(Modifier.height(4.dp))
                        state.codingEngineSteps.forEach { step ->
                            CodingWorkflowStepRow(step)
                        }
                    }
                }
            }
        }

        // AI Review Notes
        if (state.codingEngineReviewNotes.isNotBlank()) {
            item {
                IdeCard(borderColor = AmberSignal.copy(alpha = 0.45f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Code Reviewer Notes", style = MaterialTheme.typography.titleSmall, color = AmberSignal)
                        Text(state.codingEngineReviewNotes, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
            }
        }

        // Staged Diff Review Queue
        if (state.pendingCodeChanges.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Change Review Queue",
                        subtitle = "${state.pendingCodeChanges.count { it.status == ChangeStatus.PENDING_REVIEW }} pending · ${state.pendingCodeChanges.count { it.verifiedOnDisk }} verified"
                    )
                    if (hasResolvedChanges) {
                        TextButton(onClick = onClearResolvedChanges, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clean", color = TextMuted)
                        }
                    }
                }
            }
            if (pendingSafeCount > 1) {
                item {
                    OutlinedButton(
                        onClick = onAcceptAllSafeChanges,
                        border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldPulse),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("accept_all_safe_changes_button")
                    ) {
                        Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply All Safe Changes ($pendingSafeCount) — Deletes Stay Manual")
                    }
                }
            }
            items(state.pendingCodeChanges, key = { it.id }) { proposal ->
                CodeChangeDiffCard(
                    proposal = proposal,
                    onAccept = { onAcceptChange(proposal) },
                    onReject = { onRejectChange(proposal) }
                )
            }
        }

        // Legacy Scaffold Pipeline Steps (shown when Scaffold button runs)
        if (state.autonomousSteps.isNotEmpty()) {
            item {
                SectionHeader("Scaffold Pipeline", "Architect -> Coder -> Debugger -> Tester")
            }
            items(state.autonomousSteps, key = { it.role.name }) { step ->
                AgentPipelineStepCard(step)
            }
        }

        state.lastBuildPlan?.let { plan ->
            item {
                IdeCard(borderColor = HairlineBorder) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Architecture Blueprint", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            TagBadge(text = "${plan.files.size} FILES", color = CyberCyan, containerColor = CyberCyanDim)
                        }
                        Text(plan.architectureSummary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        OutlinedButton(
                            onClick = onOpenCodeTab,
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Inspect Code Editor", color = CyberCyan)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader("Core Coding Roles", "Linked to the 17-agent orchestrator")
        }
        items(AgentRole.entries, key = { "roster_${it.name}" }) { role ->
            val accent = agentRoleColor(role)
            IdeCard {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(accent))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(role.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            AgentBadge(role)
                        }
                        Text(role.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun AgentPipelineStepCard(step: AgentStepStatus) {
    val borderColor = when (step.state) {
        StepExecutionState.RUNNING -> CyberCyan.copy(alpha = 0.7f)
        StepExecutionState.DONE -> EmeraldPulse.copy(alpha = 0.5f)
        StepExecutionState.FAILED -> CrimsonAlert.copy(alpha = 0.6f)
        StepExecutionState.PENDING -> HairlineBorder
    }
    IdeCard(borderColor = borderColor) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (step.state) {
                StepExecutionState.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(20.dp), color = CyberCyan, strokeWidth = 2.dp)
                StepExecutionState.DONE -> Icon(Icons.Outlined.CheckCircle, contentDescription = "Done", tint = EmeraldPulse, modifier = Modifier.size(20.dp))
                StepExecutionState.FAILED -> Icon(Icons.Outlined.ErrorOutline, contentDescription = "Failed", tint = CrimsonAlert, modifier = Modifier.size(20.dp))
                StepExecutionState.PENDING -> Icon(Icons.Outlined.Schedule, contentDescription = "Pending", tint = TextMuted, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AgentBadge(step.role)
                    Text(step.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                }
                if (step.detail.isNotBlank()) {
                    Text(
                        text = step.detail,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = SlateElevated.takeIf { false } ?: when (step.state) {
                            StepExecutionState.FAILED -> CrimsonAlert
                            StepExecutionState.DONE -> EmeraldPulse
                            StepExecutionState.RUNNING -> AmberSignal
                            else -> TextMuted
                        }
                    )
                }
            }
        }
    }
}
