package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Verified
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
import com.example.domain.model.ChangeOperation
import com.example.domain.model.ChangeStatus
import com.example.domain.model.CodingStepProgress
import com.example.domain.model.DependencyItem
import com.example.domain.model.FileChangeProposal
import com.example.domain.model.FileVersionSnapshot
import com.example.domain.model.StepExecutionState
import com.example.domain.model.UnifiedDiffGenerator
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun operationColor(op: ChangeOperation): Color = when (op) {
    ChangeOperation.CREATE_FILE -> EmeraldPulse
    ChangeOperation.EDIT_FILE -> CyberCyan
    ChangeOperation.CREATE_FOLDER -> ElectricIndigo
    ChangeOperation.RENAME_FILE -> AmberSignal
    ChangeOperation.DELETE_FILE -> CrimsonAlert
    ChangeOperation.UPDATE_DEPENDENCIES -> Color(0xFF9C7CFA)
}

@Composable
fun CodingWorkflowStepRow(step: CodingStepProgress) {
    val accent = when (step.state) {
        StepExecutionState.RUNNING -> CyberCyan
        StepExecutionState.DONE -> EmeraldPulse
        StepExecutionState.FAILED -> CrimsonAlert
        StepExecutionState.PENDING -> TextMuted
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            when (step.state) {
                StepExecutionState.RUNNING -> CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = accent
                )
                StepExecutionState.DONE -> Icon(Icons.Outlined.CheckCircle, contentDescription = "Done", tint = accent, modifier = Modifier.size(16.dp))
                StepExecutionState.FAILED -> Icon(Icons.Outlined.ErrorOutline, contentDescription = "Failed", tint = accent, modifier = Modifier.size(16.dp))
                StepExecutionState.PENDING -> Icon(Icons.Outlined.Schedule, contentDescription = "Pending", tint = accent, modifier = Modifier.size(15.dp))
            }
        }
        Text(
            text = "${step.stage.order}. ${step.stage.label}",
            style = MaterialTheme.typography.bodySmall,
            color = if (step.state == StepExecutionState.PENDING) TextMuted else TextPrimary,
            fontWeight = if (step.state == StepExecutionState.RUNNING) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        if (step.detail.isNotBlank()) {
            Text(
                text = step.detail,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CodeChangeDiffCard(
    proposal: FileChangeProposal,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember(proposal.id) { mutableStateOf(proposal.status == ChangeStatus.PENDING_REVIEW) }
    val opColor = operationColor(proposal.operation)
    val (addedCount, removedCount) = remember(proposal.diffText) {
        UnifiedDiffGenerator.countStats(proposal.diffText)
    }

    IdeCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("code_change_card_${proposal.id}"),
        borderColor = when {
            proposal.status == ChangeStatus.PENDING_REVIEW && proposal.operation == ChangeOperation.DELETE_FILE -> CrimsonAlert.copy(alpha = 0.75f)
            proposal.status == ChangeStatus.PENDING_REVIEW -> opColor.copy(alpha = 0.6f)
            proposal.status == ChangeStatus.APPLIED -> EmeraldPulse.copy(alpha = 0.45f)
            else -> HairlineBorder
        }
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TagBadge(
                    text = proposal.operation.label,
                    color = opColor,
                    containerColor = opColor.copy(alpha = 0.14f)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (proposal.operation == ChangeOperation.RENAME_FILE && proposal.targetPath.isNotBlank()) {
                            "${proposal.path} → ${proposal.targetPath}"
                        } else proposal.path,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (addedCount > 0) Text("+$addedCount", style = MaterialTheme.typography.labelSmall, color = EmeraldPulse)
                        if (removedCount > 0) Text("-$removedCount", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                        if (proposal.verifiedOnDisk && proposal.status == ChangeStatus.APPLIED) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Outlined.Verified, contentDescription = "Verified on disk", tint = EmeraldPulse, modifier = Modifier.size(12.dp))
                                Text("Verified", style = MaterialTheme.typography.labelSmall, color = EmeraldPulse)
                            }
                        }
                    }
                }
                val statusAccent = when (proposal.status) {
                    ChangeStatus.PENDING_REVIEW -> AmberSignal
                    ChangeStatus.APPLIED -> EmeraldPulse
                    ChangeStatus.REJECTED -> TextMuted
                    ChangeStatus.FAILED -> CrimsonAlert
                }
                TagBadge(
                    text = proposal.status.label.uppercase(),
                    color = statusAccent,
                    containerColor = statusAccent.copy(alpha = 0.14f)
                )
            }

            if (proposal.rationale.isNotBlank()) {
                Text(proposal.rationale, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            if (proposal.operation == ChangeOperation.DELETE_FILE && proposal.status == ChangeStatus.PENDING_REVIEW) {
                Surface(
                    color = CrimsonAlert.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                        Text(
                            "Explicit approval required to permanently delete this file from disk.",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonAlert
                        )
                    }
                }
            }

            if (proposal.errorMessage.isNotBlank()) {
                Text(proposal.errorMessage, style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = CyberCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (expanded) "Hide Diff" else "View Diff", color = CyberCyan)
                }

                if (proposal.status == ChangeStatus.PENDING_REVIEW) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onReject,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reject_change_${proposal.id}"),
                            border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Reject change", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reject")
                        }
                        Button(
                            onClick = onAccept,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("accept_change_${proposal.id}"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (proposal.operation == ChangeOperation.DELETE_FILE) CrimsonAlert else EmeraldPulse,
                                contentColor = ObsidianVoid
                            )
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = "Accept change", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (proposal.operation == ChangeOperation.DELETE_FILE) "Delete" else "Apply", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (expanded && proposal.diffText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianVoid, RoundedCornerShape(8.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Column {
                        proposal.diffText.lines().forEach { line ->
                            val lineColor = when {
                                line.startsWith("+") && !line.startsWith("+++") -> EmeraldPulse
                                line.startsWith("-") && !line.startsWith("---") -> CrimsonAlert
                                line.startsWith("@@") -> CyberCyan
                                else -> TextSecondary
                            }
                            val bgColor = when {
                                line.startsWith("+") && !line.startsWith("+++") -> EmeraldPulse.copy(alpha = 0.10f)
                                line.startsWith("-") && !line.startsWith("---") -> CrimsonAlert.copy(alpha = 0.10f)
                                else -> Color.Transparent
                            }
                            Text(
                                text = line.ifEmpty { " " },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = lineColor,
                                modifier = Modifier.background(bgColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FileVersionHistoryDialog(
    filePath: String,
    versions: List<FileVersionSnapshot>,
    onRestore: (FileVersionSnapshot) -> Unit,
    onDismiss: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = CyberCyan)
                Column {
                    Text("Version History", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(filePath, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = CyberCyan)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (versions.isEmpty()) {
                    Text("No saved snapshots yet for this file.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                    versions.forEachIndexed { idx, snap ->
                        IdeCard {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TagBadge(
                                        text = if (idx == 0) "v${snap.versionNumber} · LATEST" else "v${snap.versionNumber}",
                                        color = if (idx == 0) EmeraldPulse else CyberCyan,
                                        containerColor = (if (idx == 0) EmeraldPulse else CyberCyan).copy(alpha = 0.14f)
                                    )
                                    Text(
                                        formatter.format(Date(snap.createdAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                Text(snap.summary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                Text(
                                    "${snap.changeSource} · ${snap.content.lines().size} lines",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                if (idx > 0) {
                                    TextButton(
                                        onClick = { onRestore(snap) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.Restore, contentDescription = null, tint = AmberSignal, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Restore v${snap.versionNumber}", color = AmberSignal)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Close", color = CyberCyan)
            }
        }
    )
}

@Composable
fun DependenciesDialog(
    dependencies: List<DependencyItem>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = ElectricIndigo)
                Text("Project Dependencies (${dependencies.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (dependencies.isEmpty()) {
                    Text(
                        "No manifest dependencies detected yet. Add build.gradle.kts, libs.versions.toml, package.json, requirements.txt, or Cargo.toml.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    dependencies.forEach { dep ->
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    dep.name,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TagBadge(
                                    text = dep.version,
                                    color = CyberCyan,
                                    containerColor = CyberCyan.copy(alpha = 0.14f)
                                )
                            }
                            Text("${dep.ecosystem} · ${dep.sourceFile}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Close", color = CyberCyan)
            }
        }
    )
}
