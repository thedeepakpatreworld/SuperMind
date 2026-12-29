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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ExecutionEnvironment
import com.example.domain.model.ExecutionHistoryRecord
import com.example.domain.model.ExecutionProcessInfo
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.PendingCommandApproval
import com.example.domain.model.ProviderCapabilityReport
import com.example.domain.model.SandboxLimits
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonDim
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.EmeraldDim
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

fun executionStatusColor(status: ExecutionStatus): Color = when (status) {
    ExecutionStatus.SUCCEEDED -> EmeraldPulse
    ExecutionStatus.RUNNING, ExecutionStatus.QUEUED -> CyberCyan
    ExecutionStatus.AWAITING_APPROVAL,
    ExecutionStatus.INFRASTRUCTURE_MISSING,
    ExecutionStatus.TIMED_OUT -> AmberSignal
    ExecutionStatus.CANCELLED -> TextMuted
    ExecutionStatus.FAILED, ExecutionStatus.BLOCKED -> CrimsonAlert
}

@Composable
fun CommandApprovalCard(
    pending: PendingCommandApproval,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
    modifier: Modifier = Modifier
) {
    IdeCard(
        borderColor = AmberSignal,
        containerColor = AmberDim.copy(alpha = 0.35f),
        modifier = modifier.testTag("terminal_command_approval_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = AmberSignal, modifier = Modifier.size(20.dp))
                Text(
                    text = "Approval Required: ${pending.request.environment.shortLabel}",
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberSignal,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianVoid)
                    .padding(10.dp)
            ) {
                Text(
                    text = "$ ${pending.request.command}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = TextPrimary
                )
            }
            pending.assessment.reasons.forEach { reason ->
                Text(
                    text = "• $reason",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDeny,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("terminal_deny_command_button"),
                    border = BorderStroke(1.dp, TextMuted)
                ) {
                    Text("Block", color = TextPrimary)
                }
                Button(
                    onClick = onApprove,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("terminal_approve_command_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberSignal, contentColor = ObsidianVoid)
                ) {
                    Text("Approve & Run", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ActiveExecutionProcessCard(
    process: ExecutionProcessInfo,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = executionStatusColor(process.status)
    IdeCard(borderColor = accent.copy(alpha = 0.55f), modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                    Text(
                        text = process.command,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                TagBadge(process.environment.shortLabel, CyberCyan, CyberCyanDim.copy(alpha = 0.65f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${process.providerName} · ${process.limits.cpuCores}vCPU · ${process.limits.memoryMb}MB · ${process.limits.timeoutSeconds}s",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("stop_process_${process.executionId}"),
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.7f))
                ) {
                    Icon(Icons.Outlined.StopCircle, contentDescription = "Stop process", tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop", color = CrimsonAlert)
                }
            }
        }
    }
}

@Composable
fun ExecutionHistoryCard(
    record: ExecutionHistoryRecord,
    timestampLabel: String,
    modifier: Modifier = Modifier
) {
    val accent = executionStatusColor(record.status)
    IdeCard(borderColor = accent.copy(alpha = 0.35f), modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TagBadge(record.status.label.uppercase(), accent, accent.copy(alpha = 0.14f))
                    TagBadge(record.environment.shortLabel, CyberCyan, CyberCyanDim.copy(alpha = 0.5f))
                }
                Text(
                    text = "$timestampLabel · ${record.durationMs}ms",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = TextMuted
                )
            }
            Text(
                text = "$ ${record.command}",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
            val meta = buildString {
                append(record.providerName)
                record.exitCode?.let { append(" · exit $it") }
                append(" · ${record.cpuCores}vCPU/${record.memoryMb}MB")
                if (record.networkAllowed) append(" · net:ON") else append(" · net:OFF")
            }
            Text(meta, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = TextSecondary)
            val preview = record.errorMessage.ifBlank { record.stderrSnippet }.ifBlank { record.stdoutSnippet }
            if (preview.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (record.status == ExecutionStatus.SUCCEEDED) ObsidianVoid else CrimsonDim.copy(alpha = 0.3f))
                        .padding(8.dp)
                ) {
                    Text(
                        text = preview.take(320),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = if (record.status == ExecutionStatus.SUCCEEDED) TextSecondary else accent,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun SandboxConfigPanel(
    runnerUrl: String,
    hasToken: Boolean,
    limits: SandboxLimits,
    capabilities: ProviderCapabilityReport?,
    isProbing: Boolean,
    onSaveConfig: (url: String, token: String) -> Unit,
    onRemoveToken: () -> Unit,
    onUpdateLimits: (SandboxLimits) -> Unit,
    onProbeCapabilities: () -> Unit,
    modifier: Modifier = Modifier
) {
    var urlInput by remember(runnerUrl) { mutableStateOf(runnerUrl) }
    var tokenInput by remember { mutableStateOf("") }

    val cpuOptions = listOf(1, 2, 4)
    val memOptions = listOf(256, 512, 1024, 2048, 4096)
    val timeoutOptions = listOf(15, 30, 60, 180, 600)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        IdeCard(borderColor = CyberCyan.copy(alpha = 0.45f)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Isolated Sandbox Runner", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            "Untrusted code is never executed inside the Android app.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    StatusPill(
                        text = if (capabilities?.isReachable == true) "ONLINE" else "UNCONFIGURED",
                        dotColor = if (capabilities?.isReachable == true) EmeraldPulse else AmberSignal
                    )
                }

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Runner Endpoint (HTTPS or localhost)") },
                    placeholder = { Text("https://runner.example.com or http://10.0.2.2:8090") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = HairlineBorder,
                        focusedContainerColor = ObsidianVoid,
                        unfocusedContainerColor = ObsidianVoid
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("sandbox_url_input")
                )

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text(if (hasToken) "Bearer Token (stored in Keystore)" else "Bearer Token (optional)") },
                    placeholder = { Text(if (hasToken) "Enter new token to replace" else "Stored encrypted via Keystore") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = HairlineBorder,
                        focusedContainerColor = ObsidianVoid,
                        unfocusedContainerColor = ObsidianVoid
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("sandbox_token_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSaveConfig(urlInput, tokenInput)
                            tokenInput = ""
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("sandbox_save_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid)
                    ) {
                        Text("Save & Probe", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onProbeCapabilities,
                        enabled = !isProbing,
                        modifier = Modifier.height(48.dp).testTag("sandbox_probe_button")
                    ) {
                        if (isProbing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyberCyan)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Probe capabilities", tint = CyberCyan, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Probe", color = CyberCyan)
                    }
                }
                if (hasToken) {
                    TextButton(onClick = onRemoveToken, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remove Saved Token", color = CrimsonAlert)
                    }
                }
            }
        }

        // Sandbox Resource Limits
        IdeCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sandbox Resource Limits", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("CPU Cores", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cpuOptions.forEach { cores ->
                        FilterChip(
                            selected = limits.cpuCores == cores,
                            onClick = { onUpdateLimits(limits.copy(cpuCores = cores)) },
                            label = { Text("$cores vCPU") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyanDim, selectedLabelColor = CyberCyan)
                        )
                    }
                }
                Text("Memory Limit", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    memOptions.forEach { mb ->
                        FilterChip(
                            selected = limits.memoryMb == mb,
                            onClick = { onUpdateLimits(limits.copy(memoryMb = mb)) },
                            label = { Text("${mb}MB") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyanDim, selectedLabelColor = CyberCyan)
                        )
                    }
                }
                Text("Execution Timeout", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    timeoutOptions.forEach { sec ->
                        FilterChip(
                            selected = limits.timeoutSeconds == sec,
                            onClick = { onUpdateLimits(limits.copy(timeoutSeconds = sec)) },
                            label = { Text("${sec}s") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberCyanDim, selectedLabelColor = CyberCyan)
                        )
                    }
                }
                HorizontalDivider(color = HairlineBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Allow Network Access", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Text("Off by default to prevent unauthorized egress.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(
                        checked = limits.allowNetwork,
                        onCheckedChange = { onUpdateLimits(limits.copy(allowNetwork = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = AmberSignal, checkedThumbColor = ObsidianVoid),
                        modifier = Modifier.testTag("sandbox_network_switch")
                    )
                }
            }
        }

        // 9-Environment Infrastructure Matrix
        IdeCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Supported Environments (9)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                if (capabilities != null) {
                    Text(capabilities.message, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                ExecutionEnvironment.entries.forEach { env ->
                    val supported = capabilities?.supportedEnvironments?.contains(env) == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SlateElevated.copy(alpha = 0.7f))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (supported) Icons.Outlined.CheckCircle else Icons.Outlined.CloudOff,
                            contentDescription = if (supported) "Supported" else "Missing infrastructure",
                            tint = if (supported) EmeraldPulse else AmberSignal,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(env.label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            Text(
                                text = if (supported) "Ready via ${capabilities?.isolationMode ?: "sandbox"}"
                                else capabilities?.missingInfrastructureByEnv?.get(env) ?: env.infrastructureHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (supported) EmeraldPulse else TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TagBadge(
                            text = if (supported) "READY" else "NEED RUNNER",
                            color = if (supported) EmeraldPulse else AmberSignal,
                            containerColor = if (supported) EmeraldDim.copy(alpha = 0.7f) else AmberDim.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }
    }
}
