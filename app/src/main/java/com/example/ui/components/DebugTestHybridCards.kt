package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Sync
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.DebugFixStatus
import com.example.domain.model.HybridConnectionState
import com.example.domain.model.HybridGatewayState
import com.example.domain.model.ProposedDebugFix
import com.example.domain.model.TestRunStatus
import com.example.domain.model.TestSuiteKind
import com.example.domain.model.TestSuiteResult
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

@Composable
fun PcAgentGatewayCard(
    gateway: HybridGatewayState,
    onPair: (endpointUrl: String, pairingCode: String) -> Unit,
    onVerifyReconnect: (endpointUrl: String) -> Unit,
    onUnpair: () -> Unit,
    onSyncTasks: () -> Unit,
    modifier: Modifier = Modifier
) {
    var urlInput by remember(gateway.endpointUrl) { mutableStateOf(gateway.endpointUrl) }
    var codeInput by remember { mutableStateOf("") }

    val stateColor = when (gateway.connectionState) {
        HybridConnectionState.CONNECTED_LOCAL_PC -> EmeraldPulse
        HybridConnectionState.PAIRING, HybridConnectionState.VERIFYING -> CyberCyan
        HybridConnectionState.CLOUD_FALLBACK -> AmberSignal
        HybridConnectionState.AUTH_FAILED, HybridConnectionState.UNREACHABLE -> CrimsonAlert
        HybridConnectionState.DISCONNECTED -> TextMuted
    }

    IdeCard(borderColor = stateColor.copy(alpha = 0.5f), modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (gateway.connectionState.isPcVerified) Icons.Outlined.Devices else Icons.Outlined.CloudDone,
                        contentDescription = null,
                        tint = stateColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = gateway.pcName.ifBlank { "Local PC Agent Gateway" },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (gateway.deviceId.isNotBlank()) "Device: ${gateway.deviceId}" else "Secure device pairing",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextMuted
                        )
                    }
                }
                StatusPill(text = gateway.connectionState.label.uppercase(), dotColor = stateColor)
            }

            Text(
                text = gateway.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (gateway.connectionState.isPcVerified) EmeraldPulse else TextSecondary
            )

            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("PC Agent Gateway URL (HTTPS or localhost)") },
                placeholder = { Text("https://pc.example.com or http://10.0.2.2:8095") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianVoid,
                    unfocusedContainerColor = ObsidianVoid,
                    focusedBorderColor = CyberCyan,
                    unfocusedBorderColor = HairlineBorder
                ),
                modifier = Modifier.fillMaxWidth().testTag("pc_gateway_url_input")
            )

            if (!gateway.isPaired) {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().take(16) },
                    label = { Text("One-Time Pairing Code") },
                    placeholder = { Text("e.g., DM9K-42PX") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianVoid,
                        unfocusedContainerColor = ObsidianVoid,
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = HairlineBorder
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("pc_gateway_code_input")
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!gateway.isPaired) {
                    Button(
                        onClick = { onPair(urlInput, codeInput) },
                        enabled = !gateway.isBusy && urlInput.isNotBlank() && codeInput.length >= 6,
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pc_gateway_pair_button")
                    ) {
                        if (gateway.isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianVoid)
                        } else {
                            Icon(Icons.Outlined.Devices, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Pair Device", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { onVerifyReconnect(urlInput) },
                        enabled = !gateway.isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPulse, contentColor = ObsidianVoid),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pc_gateway_verify_button")
                    ) {
                        if (gateway.isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianVoid)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Verify / Reconnect", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onSyncTasks,
                    enabled = !gateway.isBusy,
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.height(48.dp).testTag("pc_gateway_sync_button")
                ) {
                    Icon(Icons.Outlined.Sync, contentDescription = "Sync tasks", tint = CyberCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sync", color = CyberCyan)
                }
            }

            if (gateway.isPaired) {
                TextButton(onClick = onUnpair, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Outlined.LinkOff, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Unpair & Clear Keystore Token", color = CrimsonAlert)
                }
            }

            HorizontalDivider(color = HairlineBorder)
            Text("PC Agent Capabilities", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CapabilityBadge("Ollama", gateway.capabilities.ollamaAvailable && gateway.connectionState.isPcVerified)
                CapabilityBadge("Workspace", gateway.capabilities.workspaceAvailable && gateway.connectionState.isPcVerified)
                CapabilityBadge("Code Exec", gateway.capabilities.codeExecAvailable && gateway.connectionState.isPcVerified)
                CapabilityBadge("Files", gateway.capabilities.fileProcessingAvailable && gateway.connectionState.isPcVerified)
                CapabilityBadge("Build Tools", gateway.capabilities.buildToolsAvailable && gateway.connectionState.isPcVerified)
            }

            if (gateway.syncedTasks.isNotEmpty()) {
                Text(
                    text = "Synced Tasks (${gateway.syncedTasks.size}): ${gateway.syncedTasks.first().syncState.label} · ${gateway.syncedTasks.first().targetLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun CapabilityBadge(label: String, available: Boolean) {
    TagBadge(
        text = if (available) "✓ $label" else "○ $label",
        color = if (available) EmeraldPulse else TextMuted,
        containerColor = if (available) EmeraldDim.copy(alpha = 0.7f) else SlateElevated
    )
}

@Composable
fun AutonomousDebugPanel(
    isRunning: Boolean,
    proposedFixes: List<ProposedDebugFix>,
    onAnalyzeErrorLog: (String) -> Unit,
    onApproveFix: (ProposedDebugFix) -> Unit,
    onRejectFix: (ProposedDebugFix) -> Unit,
    modifier: Modifier = Modifier
) {
    var errorLogInput by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IdeCard(borderColor = CyberCyan.copy(alpha = 0.45f)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.BugReport, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                    Text("Autonomous Error-Log Debugger", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                }
                OutlinedTextField(
                    value = errorLogInput,
                    onValueChange = { errorLogInput = it },
                    minLines = 2,
                    maxLines = 4,
                    label = { Text("Paste compiler / runtime error log (optional)") },
                    placeholder = { Text("Leave blank to debug static scan findings automatically") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianVoid,
                        unfocusedContainerColor = ObsidianVoid,
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = HairlineBorder
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("auto_debug_log_input")
                )
                Button(
                    onClick = { onAnalyzeErrorLog(errorLogInput) },
                    enabled = !isRunning,
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("auto_debug_analyze_button")
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianVoid)
                        Spacer(Modifier.width(8.dp))
                        Text("Diagnosing & Generating Fixes...")
                    } else {
                        Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Analyze Root Cause & Propose Fix", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        proposedFixes.forEach { fix ->
            val accent = when (fix.status) {
                DebugFixStatus.PENDING_APPROVAL -> AmberSignal
                DebugFixStatus.APPLIED_VERIFIED -> EmeraldPulse
                DebugFixStatus.APPLIED_STILL_FAILING -> CrimsonAlert
                DebugFixStatus.REJECTED -> TextMuted
            }
            IdeCard(borderColor = accent.copy(alpha = 0.5f)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = fix.filePath,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        TagBadge(fix.status.label.uppercase(), accent, accent.copy(alpha = 0.14f))
                    }
                    Text("Root cause: ${fix.rootCause}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Fix: ${fix.summary}", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                    Text(
                        text = fix.diffPreview.take(420),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp),
                        color = TextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianVoid)
                            .padding(8.dp),
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (fix.verificationNote.isNotBlank()) {
                        Text(fix.verificationNote, style = MaterialTheme.typography.labelSmall, color = accent)
                    }
                    if (fix.status == DebugFixStatus.PENDING_APPROVAL) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onRejectFix(fix) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Reject", color = TextSecondary)
                            }
                            Button(
                                onClick = { onApproveFix(fix) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPulse, contentColor = ObsidianVoid),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("approve_debug_fix_button")
                            ) {
                                Text("Approve & Verify", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TestingSuitePanel(
    selectedKind: TestSuiteKind,
    isRunning: Boolean,
    results: List<TestSuiteResult>,
    onSelectKind: (TestSuiteKind) -> Unit,
    onRunSuite: (TestSuiteKind) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IdeCard(borderColor = EmeraldPulse.copy(alpha = 0.4f)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Science, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(18.dp))
                    Text("Verification & Test Suites (6)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TestSuiteKind.entries.forEach { kind ->
                        FilterChip(
                            selected = kind == selectedKind,
                            onClick = { onSelectKind(kind) },
                            label = { Text(kind.shortLabel, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldDim,
                                selectedLabelColor = EmeraldPulse
                            ),
                            modifier = Modifier.testTag("test_suite_chip_${kind.name.lowercase()}")
                        )
                    }
                }
                Text(selectedKind.description, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Button(
                    onClick = { onRunSuite(selectedKind) },
                    enabled = !isRunning,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPulse, contentColor = ObsidianVoid),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_test_suite_button")
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianVoid)
                        Spacer(Modifier.width(6.dp))
                        Text("Running ${selectedKind.shortLabel}...")
                    } else {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run ${selectedKind.label}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        results.forEach { res ->
            val accent = when (res.status) {
                TestRunStatus.PASSED -> EmeraldPulse
                TestRunStatus.INFRASTRUCTURE_MISSING -> AmberSignal
                TestRunStatus.FAILED -> CrimsonAlert
                else -> CyberCyan
            }
            IdeCard(borderColor = accent.copy(alpha = 0.4f)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (res.status == TestRunStatus.PASSED) Icons.Outlined.CheckCircle else Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(res.kind.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        TagBadge(res.status.label.uppercase(), accent, accent.copy(alpha = 0.14f))
                    }
                    Text(res.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(
                        text = "${res.backendUsed} · ${res.passedCount} passed · ${res.failedCount} failed",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextMuted
                    )
                    if (res.outputLog.isNotBlank()) {
                        Text(
                            text = res.outputLog.take(360),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp),
                            color = if (res.status == TestRunStatus.FAILED) CrimsonAlert else TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (res.status == TestRunStatus.FAILED) CrimsonDim.copy(alpha = 0.35f) else AmberDim.copy(alpha = 0.18f))
                                .padding(8.dp),
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
