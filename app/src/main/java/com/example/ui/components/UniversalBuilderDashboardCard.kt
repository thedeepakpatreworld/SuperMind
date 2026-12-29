package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.BuilderConfirmationRequest
import com.example.domain.model.BuilderStage
import com.example.domain.model.ProjectType
import com.example.domain.model.SpecialistAgentCatalog
import com.example.domain.model.StepExecutionState
import com.example.domain.model.UniversalBuildStatus
import com.example.domain.model.UniversalBuilderState
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonDim
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldDim
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val UniversalPromptPresets = listOf(
    "3D Horse Racing Game" to "Create a realistic 3D horse racing game with a human jockey riding the horse.",
    "REST API Backend" to "Build a backend REST API service with JWT authentication, PostgreSQL schema, and OpenAPI docs.",
    "AI RAG App" to "Create an AI RAG research assistant app with document ingestion, vector search, and citation UI.",
    "Unity VR Experience" to "Build a Unity VR/AR spatial training simulator with hand interactions and HUD feedback.",
    "Desktop Automation" to "Create a cross-platform desktop automation tool with scheduled jobs and encrypted config vault."
)

@Composable
fun UniversalBuilderDashboard(
    state: UniversalBuilderState,
    onStartBuild: (String) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onConfirmDestructive: (Boolean) -> Unit,
    onOpenWorkspace: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var prompt by rememberSaveable { mutableStateOf("") }
    var stagesExpanded by rememberSaveable { mutableStateOf(true) }
    var roadmapExpanded by rememberSaveable { mutableStateOf(false) }

    val statusColor = remember(state.buildStatus) {
        when (state.buildStatus) {
            UniversalBuildStatus.IDLE -> TextSecondary
            UniversalBuildStatus.RUNNING, UniversalBuildStatus.VERIFYING -> CyberCyan
            UniversalBuildStatus.PAUSED,
            UniversalBuildStatus.AWAITING_CONFIRMATION,
            UniversalBuildStatus.COMPLETED_WITH_ISSUES -> AmberSignal
            UniversalBuildStatus.COMPLETED_VERIFIED -> EmeraldPulse
            UniversalBuildStatus.CANCELLED -> TextMuted
            UniversalBuildStatus.FAILED -> CrimsonAlert
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Destructive Confirmation Gate (always pinned at top when awaiting approval)
        state.confirmationRequest?.let { req ->
            item {
                UniversalConfirmationCard(
                    request = req,
                    onApprove = { onConfirmDestructive(true) },
                    onDeny = { onConfirmDestructive(false) }
                )
            }
        }

        // Natural-Language Project Prompt Composer
        item {
            IdeCard(
                borderColor = if (state.buildStatus.isActive()) CyberCyan.copy(alpha = 0.6f) else HairlineBorder
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = CyberCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Universal Project Builder",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(text = state.buildStatus.label.uppercase(), dotColor = statusColor)
                    }

                    Text(
                        text = "Describe any Android, Web, Desktop, AI App, AI Agent, 2D/3D Game, Unity, Unreal, VR/AR, or Backend system in natural language.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UniversalPromptPresets.forEach { (label, fullPrompt) ->
                            FilterChip(
                                selected = prompt == fullPrompt,
                                onClick = { prompt = fullPrompt },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyberCyanDim,
                                    selectedLabelColor = CyberCyan
                                ),
                                modifier = Modifier.testTag("universal_preset_${label.lowercase().replace(' ', '_')}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        enabled = !state.buildStatus.isActive(),
                        minLines = 3,
                        maxLines = 5,
                        label = { Text("Describe your project") },
                        placeholder = { Text("e.g., Create a realistic 3D horse racing game with a human jockey riding the horse.") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = HairlineBorder,
                            focusedContainerColor = ObsidianVoid,
                            unfocusedContainerColor = ObsidianVoid,
                            disabledContainerColor = ObsidianVoid.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("universal_prompt_input")
                    )

                    // Primary Controls: Start OR Pause / Resume / Cancel
                    if (state.buildStatus.isActive()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (state.buildStatus == UniversalBuildStatus.PAUSED) {
                                Button(
                                    onClick = onResume,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("universal_resume_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPulse,
                                        contentColor = ObsidianVoid
                                    )
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Resume build", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Resume", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onPause,
                                    enabled = state.buildStatus == UniversalBuildStatus.RUNNING,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("universal_pause_button"),
                                    border = BorderStroke(1.dp, AmberSignal.copy(alpha = 0.7f))
                                ) {
                                    Icon(Icons.Outlined.Pause, contentDescription = "Pause build", tint = AmberSignal, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pause", color = AmberSignal)
                                }
                            }

                            OutlinedButton(
                                onClick = onCancel,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("universal_cancel_button"),
                                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.7f))
                            ) {
                                Icon(Icons.Outlined.Cancel, contentDescription = "Cancel build", tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cancel", color = CrimsonAlert)
                            }
                        }
                    } else {
                        Button(
                            onClick = { onStartBuild(prompt) },
                            enabled = prompt.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("universal_build_start_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyberCyan,
                                contentColor = ObsidianVoid
                            )
                        ) {
                            Icon(Icons.Outlined.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Build Full Project (14 Stages)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Live Project Dashboard Card
        if (state.buildStatus != UniversalBuildStatus.IDLE || state.projectId != null) {
            item {
                UniversalProjectMetricsCard(
                    state = state,
                    statusColor = statusColor,
                    onOpenWorkspace = onOpenWorkspace
                )
            }
        }

        // Loaded Skills & Supported Platforms Strip
        if (state.selectedSkills.isNotEmpty()) {
            item {
                IdeCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Auto-Loaded Skills (${state.selectedSkills.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.selectedSkills.forEach { skillName ->
                                TagBadge(
                                    text = skillName,
                                    color = ElectricIndigo,
                                    containerColor = ElectricIndigo.copy(alpha = 0.14f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expandable Development Roadmap
        if (state.roadmap.isNotEmpty()) {
            item {
                IdeCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Development Roadmap (${state.roadmap.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            TextButton(
                                onClick = { roadmapExpanded = !roadmapExpanded },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (roadmapExpanded) "Hide" else "Show", color = CyberCyan)
                                Icon(
                                    imageVector = if (roadmapExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (roadmapExpanded) "Collapse roadmap" else "Expand roadmap",
                                    tint = CyberCyan
                                )
                            }
                        }
                        AnimatedVisibility(visible = roadmapExpanded) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                state.roadmap.forEachIndexed { idx, milestone ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        TagBadge(
                                            text = "${idx + 1}",
                                            color = CyberCyan,
                                            containerColor = CyberCyanDim.copy(alpha = 0.6f)
                                        )
                                        Text(
                                            text = milestone,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Expandable 14-Stage Pipeline Checklist
        item {
            IdeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "14-Stage Build Pipeline",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Verified disk existence & static diagnostics before completion",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        TextButton(
                            onClick = { stagesExpanded = !stagesExpanded },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("universal_toggle_stages_button")
                        ) {
                            Text(if (stagesExpanded) "Hide" else "Show", color = CyberCyan)
                            Icon(
                                imageVector = if (stagesExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (stagesExpanded) "Collapse stages" else "Expand stages",
                                tint = CyberCyan
                            )
                        }
                    }

                    AnimatedVisibility(visible = stagesExpanded) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            BuilderStage.entries.forEach { stage ->
                                val stepState = state.stageStates[stage] ?: StepExecutionState.PENDING
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when (stepState) {
                                        StepExecutionState.DONE -> Icon(
                                            Icons.Outlined.CheckCircle,
                                            contentDescription = "Completed",
                                            tint = EmeraldPulse,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        StepExecutionState.RUNNING -> CircularProgressIndicator(
                                            color = CyberCyan,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        StepExecutionState.FAILED -> Icon(
                                            Icons.Outlined.ErrorOutline,
                                            contentDescription = "Failed",
                                            tint = CrimsonAlert,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        StepExecutionState.PENDING -> Icon(
                                            Icons.Outlined.RadioButtonUnchecked,
                                            contentDescription = "Pending",
                                            tint = TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "${stage.order}. ${stage.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = when (stepState) {
                                            StepExecutionState.RUNNING -> CyberCyan
                                            StepExecutionState.DONE -> TextPrimary
                                            StepExecutionState.FAILED -> CrimsonAlert
                                            StepExecutionState.PENDING -> TextSecondary
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (stepState == StepExecutionState.RUNNING) {
                                        TagBadge("ACTIVE", CyberCyan, CyberCyanDim.copy(alpha = 0.65f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UniversalConfirmationCard(
    request: BuilderConfirmationRequest,
    onApprove: () -> Unit,
    onDeny: () -> Unit
) {
    IdeCard(
        borderColor = AmberSignal,
        containerColor = AmberDim.copy(alpha = 0.35f),
        modifier = Modifier.testTag("universal_confirmation_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = AmberSignal, modifier = Modifier.size(20.dp))
                Text(request.title, style = MaterialTheme.typography.titleSmall, color = AmberSignal, fontWeight = FontWeight.Bold)
            }
            Text(request.detail, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianVoid.copy(alpha = 0.7f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                request.affectedPaths.forEach { path ->
                    Text(
                        text = "• $path",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = AmberSignal
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDeny,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("universal_confirm_skip_button"),
                    border = BorderStroke(1.dp, TextMuted)
                ) {
                    Text("Skip (Keep)", color = TextPrimary)
                }
                Button(
                    onClick = onApprove,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("universal_confirm_approve_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberSignal,
                        contentColor = ObsidianVoid
                    )
                ) {
                    Text("Approve Overwrite", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun UniversalProjectMetricsCard(
    state: UniversalBuilderState,
    statusColor: androidx.compose.ui.graphics.Color,
    onOpenWorkspace: (String) -> Unit
) {
    val activeAgent = remember(state.activeAgentId) {
        if (state.activeAgentId.isNotBlank()) SpecialistAgentCatalog.findById(state.activeAgentId) else null
    }
    val category = state.projectCategory ?: ProjectType.WEB_APP

    IdeCard(
        borderColor = statusColor.copy(alpha = 0.45f),
        modifier = Modifier.testTag("universal_project_dashboard_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = state.projectName.ifBlank { "Initializing Project..." },
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = state.technologyStack.ifBlank { category.defaultStack },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = CyberCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                TagBadge(
                    text = category.shortLabel,
                    color = projectTypeAccent(category),
                    containerColor = projectTypeAccent(category).copy(alpha = 0.14f)
                )
            }

            // Progress bar + current stage
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.currentStage?.let { "Stage ${it.order}/14 · ${it.label}" } ?: "Standby",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(state.stageFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = statusColor
                    )
                }
                LinearProgressIndicator(
                    progress = { state.stageFraction },
                    color = statusColor,
                    trackColor = SlateElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }

            if (activeAgent != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TagBadge(activeAgent.shortBadge, CyberCyan, CyberCyanDim.copy(alpha = 0.65f))
                    Text(
                        text = "Active Agent: ${activeAgent.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Task counters: Completed / Pending / Failed
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniCounterTile("Completed", state.completedTasks, EmeraldPulse, Modifier.weight(1f))
                MiniCounterTile("Pending", state.pendingTasks, AmberSignal, Modifier.weight(1f))
                MiniCounterTile("Failed", state.failedTasks, CrimsonAlert, Modifier.weight(1f))
            }

            HorizontalDivider(color = HairlineBorder)

            // Honest verification summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = if (state.buildStatus == UniversalBuildStatus.COMPLETED_VERIFIED) EmeraldPulse else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${state.verifiedFileCount} verified file(s) · ${state.staticErrorCount} error(s) · ${state.fixedErrorCount} fixed",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                if (state.exportManifestReady) {
                    TagBadge("EXPORT READY", EmeraldPulse, EmeraldDim.copy(alpha = 0.7f))
                }
            }

            if (state.statusMessage.isNotBlank()) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.errorMessage != null) CrimsonAlert else TextSecondary
                )
            }

            state.errorMessage?.let { err ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CrimsonDim.copy(alpha = 0.5f))
                        .padding(10.dp)
                ) {
                    Text(err, style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                }
            }

            state.projectId?.let { projectId ->
                OutlinedButton(
                    onClick = { onOpenWorkspace(projectId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("universal_open_workspace_button"),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Project Workspace", color = CyberCyan)
                }
            }
        }
    }
}

@Composable
private fun MiniCounterTile(
    label: String,
    count: Int,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SlateElevated)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1
        )
    }
}
