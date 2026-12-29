package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AgentMessage
import com.example.domain.model.AgentMessageKind
import com.example.domain.model.OrchestrationTask
import com.example.domain.model.OrchestrationTaskStatus
import com.example.domain.model.PendingApprovalRequest
import com.example.domain.model.RiskLevel
import com.example.domain.model.SpecialistAgent
import com.example.domain.model.SpecialistAgentCatalog
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

fun taskStatusColor(status: OrchestrationTaskStatus): Color = when (status) {
    OrchestrationTaskStatus.PENDING -> TextMuted
    OrchestrationTaskStatus.PLANNING -> ElectricIndigo
    OrchestrationTaskStatus.RUNNING -> CyberCyan
    OrchestrationTaskStatus.REVIEWING -> AmberSignal
    OrchestrationTaskStatus.TESTING -> Color(0xFF9C7CFA)
    OrchestrationTaskStatus.COMPLETED -> EmeraldPulse
    OrchestrationTaskStatus.FAILED -> CrimsonAlert
}

fun riskColor(risk: RiskLevel): Color = when (risk) {
    RiskLevel.LOW -> EmeraldPulse
    RiskLevel.MEDIUM -> CyberCyan
    RiskLevel.HIGH -> AmberSignal
    RiskLevel.CRITICAL -> CrimsonAlert
}

fun messageKindColor(kind: AgentMessageKind): Color = when (kind) {
    AgentMessageKind.ANALYSIS -> ElectricIndigo
    AgentMessageKind.PLAN -> CyberCyan
    AgentMessageKind.DELEGATE -> TextSecondary
    AgentMessageKind.RESULT -> EmeraldPulse
    AgentMessageKind.REVIEW -> AmberSignal
    AgentMessageKind.TEST -> Color(0xFF9C7CFA)
    AgentMessageKind.APPROVAL -> AmberSignal
    AgentMessageKind.ERROR -> CrimsonAlert
    AgentMessageKind.SUMMARY -> CyberCyan
}

@Composable
private fun OrchestrationTag(label: String, accent: Color) {
    TagBadge(
        text = label,
        color = accent,
        containerColor = accent.copy(alpha = 0.14f)
    )
}

@Composable
fun ApprovalGateCard(
    request: PendingApprovalRequest,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = riskColor(request.riskLevel)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("approval_gate_card"),
        shape = RoundedCornerShape(14.dp),
        color = CarbonSurface,
        border = BorderStroke(1.5.dp, accent)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Outlined.WarningAmber,
                        contentDescription = "Approval required",
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Approval Required",
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                OrchestrationTag(label = "${request.riskLevel.label.uppercase()} RISK", accent = accent)
            }

            Text(
                text = request.actionTitle,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = "${request.agentName} · ${request.detail}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            if (request.targetPath.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianVoid, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Code, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(14.dp))
                    Text(
                        text = request.targetPath,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = CyberCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (request.previewSnippet.isNotBlank()) {
                Text(
                    text = request.previewSnippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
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
                        .testTag("approval_deny_button"),
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                ) {
                    Text("Deny", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onApprove,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("approval_approve_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPulse, contentColor = ObsidianVoid)
                ) {
                    Text("Approve", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrchestrationTaskCard(
    task: OrchestrationTask,
    allTaskTitles: Map<String, String>,
    canRetry: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember(task.id) { mutableStateOf(false) }
    val agent = SpecialistAgentCatalog.findById(task.agentId)
    val statusColor = taskStatusColor(task.status)

    IdeCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("orchestration_task_${task.id}"),
        borderColor = if (task.status.isActive()) statusColor.copy(alpha = 0.7f) else HairlineBorder
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    when {
                        task.status.isActive() -> CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = statusColor
                        )
                        task.status == OrchestrationTaskStatus.COMPLETED -> Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = "Completed",
                            tint = EmeraldPulse,
                            modifier = Modifier.size(18.dp)
                        )
                        task.status == OrchestrationTaskStatus.FAILED -> Icon(
                            Icons.Outlined.ErrorOutline,
                            contentDescription = "Failed",
                            tint = CrimsonAlert,
                            modifier = Modifier.size(18.dp)
                        )
                        else -> Icon(
                            Icons.Outlined.Schedule,
                            contentDescription = "Pending",
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${agent.name} (${agent.shortBadge})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                OrchestrationTag(label = task.status.label.uppercase(), accent = statusColor)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (task.riskLevel != RiskLevel.LOW || task.requiresApproval) {
                    OrchestrationTag(
                        label = if (task.requiresApproval) "${task.riskLevel.label.uppercase()} · GATE" else task.riskLevel.label.uppercase(),
                        accent = riskColor(task.riskLevel)
                    )
                }
                if (task.retryCount > 0) {
                    OrchestrationTag(label = "RETRY ${task.retryCount}/${task.maxRetries}", accent = AmberSignal)
                }
                if (task.targetFilePath.isNotBlank()) {
                    OrchestrationTag(label = task.targetFilePath.substringAfterLast('/'), accent = CyberCyan)
                }
            }

            if (task.dependsOnTaskIds.isNotEmpty()) {
                val depNames = task.dependsOnTaskIds.mapNotNull { allTaskTitles[it] }.take(2)
                if (depNames.isNotEmpty()) {
                    Text(
                        text = "Depends on: ${depNames.joinToString(", ")}${if (task.dependsOnTaskIds.size > 2) " +${task.dependsOnTaskIds.size - 2}" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (task.errorMessage.isNotBlank()) {
                Text(
                    text = task.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = CrimsonAlert
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (task.outputSummary.isNotBlank() || task.description.isNotBlank()) {
                    TextButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (expanded) "Collapse details" else "Expand details",
                            tint = CyberCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (expanded) "Hide Output" else "Inspect Output", color = CyberCyan)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                if (task.status == OrchestrationTaskStatus.FAILED && canRetry) {
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("retry_task_${task.id}"),
                        border = BorderStroke(1.dp, AmberSignal.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberSignal)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry")
                    }
                }
            }

            if (expanded) {
                HorizontalDivider(color = HairlineBorder)
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                if (task.outputSummary.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianVoid, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = task.outputSummary,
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

@Composable
fun AgentMessageCard(
    message: AgentMessage,
    timestampLabel: String,
    modifier: Modifier = Modifier
) {
    val fromLabel = if (message.fromAgentId == "user") "USER" else SpecialistAgentCatalog.findById(message.fromAgentId).shortBadge
    val toLabel = if (message.toAgentId == "user") "USER" else SpecialistAgentCatalog.findById(message.toAgentId).shortBadge
    val accent = messageKindColor(message.kind)

    IdeCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OrchestrationTag(label = fromLabel, accent = ElectricIndigo)
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = "to",
                        tint = TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    OrchestrationTag(label = toLabel, accent = CyberCyan)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OrchestrationTag(label = message.kind.label, accent = accent)
                    Text(
                        text = timestampLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextMuted
                    )
                }
            }
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                maxLines = 12,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SpecialistAgentCard(
    agent: SpecialistAgent,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeAccent = if (agent.isRiskyByDefault) AmberSignal else CyberCyan
    IdeCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .testTag("specialist_agent_${agent.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(badgeAccent.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = agent.shortBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = badgeAccent,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = agent.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = agent.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${agent.group} · ${agent.tools.size} tools · ${agent.permissions.size} perms",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            if (agent.isRiskyByDefault) {
                Icon(
                    Icons.Outlined.Shield,
                    contentDescription = "Approval gate enabled for risky writes",
                    tint = AmberSignal,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    Icons.Outlined.Security,
                    contentDescription = "Least-privilege agent",
                    tint = EmeraldPulse,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpecialistAgentDetailDialog(
    agent: SpecialistAgent,
    onDismiss: () -> Unit,
    onOpenChat: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrchestrationTag(label = agent.shortBadge, accent = if (agent.isRiskyByDefault) AmberSignal else CyberCyan)
                Text(agent.name, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(agent.description, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                Text("Responsibilities", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                agent.responsibilities.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Text("Tools (${agent.tools.size})", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    agent.tools.forEach { tool ->
                        OrchestrationTag(label = tool.label, accent = ElectricIndigo)
                    }
                }
                Text("Permissions (${agent.permissions.size})", style = MaterialTheme.typography.labelMedium, color = AmberSignal)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    agent.permissions.forEach { perm ->
                        OrchestrationTag(label = perm.label, accent = if (perm.name.contains("DELETE") || perm.name.contains("OVERWRITE")) AmberSignal else EmeraldPulse)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenChat,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Chat with Role")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Close", color = TextSecondary)
            }
        }
    )
}
