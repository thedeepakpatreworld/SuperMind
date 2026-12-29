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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ModelConfigEntity
import com.example.domain.model.ProviderType
import com.example.ui.components.IdeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TagBadge
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState

@Composable
fun CloudSettingsScreen(
    state: DevMindUiState,
    onBack: () -> Unit,
    onToggleCloudAutoSync: (Boolean) -> Unit,
    onSyncAllProjects: () -> Unit,
    onUpdateModelConfig: (ModelConfigEntity) -> Unit,
    onTestConnection: (ModelConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dbId = remember(context) { context.getString(R.string.firestore_database_id) }
    val customConfig = remember(state.modelConfigs) {
        state.modelConfigs.firstOrNull { it.providerType == ProviderType.CUSTOM_BACKEND.name }
    }
    var backendUrl by remember(customConfig?.endpointUrl) { mutableStateOf(customConfig?.endpointUrl.orEmpty()) }
    var backendModel by remember(customConfig?.modelName) { mutableStateOf(customConfig?.modelName ?: "remote-default") }
    val isTestingBackend = customConfig != null && state.testingConfigId == customConfig.id

    Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
        SubScreenTopBar(
            title = "Cloud Settings",
            subtitle = "Firebase Firestore sync & custom remote backend",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Firebase Sync Card
            item {
                IdeCard(borderColor = CyberCyan.copy(alpha = 0.4f)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(22.dp))
                                Text("Firebase Cloud Sync", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            StatusPill(
                                text = if (state.isOnline) "ONLINE" else "OFFLINE",
                                dotColor = if (state.isOnline) EmeraldPulse else AmberSignal
                            )
                        }
                        Text(
                            text = "Database: $dbId",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TagBadge(
                                text = "${state.pendingSyncCount} QUEUED",
                                color = if (state.pendingSyncCount > 0) AmberSignal else EmeraldPulse,
                                containerColor = (if (state.pendingSyncCount > 0) AmberSignal else EmeraldPulse).copy(alpha = 0.14f)
                            )
                            TagBadge(
                                text = "${state.projectVersions.size} VERSIONS",
                                color = CyberCyan,
                                containerColor = CyberCyan.copy(alpha = 0.14f)
                            )
                            TagBadge(
                                text = "${state.agentTasks.size} TASKS",
                                color = ElectricIndigo,
                                containerColor = ElectricIndigo.copy(alpha = 0.14f)
                            )
                        }
                        state.lastSyncSummary?.let { sum ->
                            Text(
                                text = "Last sync: ${sum.pushed} pushed · ${sum.pulled} pulled · ${sum.failed} failed",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = TextSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Sync When Online", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("Queues edits offline in Room and flushes automatically", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Switch(
                                checked = state.preferences.cloudAutoSync,
                                onCheckedChange = onToggleCloudAutoSync,
                                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = CyberCyan),
                                modifier = Modifier.testTag("cloud_autosync_switch")
                            )
                        }
                        Button(
                            onClick = onSyncAllProjects,
                            enabled = !state.isCloudSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                            modifier = Modifier.fillMaxWidth().testTag("cloud_sync_all_button")
                        ) {
                            if (state.isCloudSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianVoid)
                            } else {
                                Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(if (state.isOnline) "Sync All Collections (${state.projects.size} projects)" else "Saved Offline — Will Auto-Sync")
                        }
                    }
                }
            }

            // Security Notice
            item {
                IdeCard(borderColor = AmberSignal.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = AmberSignal, modifier = Modifier.size(20.dp))
                        Text(
                            text = context.getString(R.string.backend_secret_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Custom Remote Backend Connector
            item {
                IdeCard(borderColor = ElectricIndigo.copy(alpha = 0.4f)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Custom Remote Backend Server", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "Connect your separately deployed HTTPS gateway exposing /health and /v1/chat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        OutlinedTextField(
                            value = backendUrl,
                            onValueChange = { backendUrl = it },
                            label = { Text("HTTPS Server Base URL") },
                            placeholder = { Text("https://api.your-devmind-server.com") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianVoid,
                                unfocusedContainerColor = ObsidianVoid,
                                focusedBorderColor = ElectricIndigo,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("cloud_backend_url_input")
                        )
                        OutlinedTextField(
                            value = backendModel,
                            onValueChange = { backendModel = it },
                            label = { Text("Remote Model Identifier") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianVoid,
                                unfocusedContainerColor = ObsidianVoid,
                                focusedBorderColor = ElectricIndigo,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    customConfig?.let {
                                        onUpdateModelConfig(it.copy(endpointUrl = backendUrl.trim(), modelName = backendModel.trim()))
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = TextPrimary),
                                modifier = Modifier.weight(1f).testTag("cloud_backend_save_button")
                            ) {
                                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Server")
                            }
                            OutlinedButton(
                                onClick = {
                                    customConfig?.let {
                                        val updated = it.copy(endpointUrl = backendUrl.trim(), modelName = backendModel.trim())
                                        onUpdateModelConfig(updated)
                                        onTestConnection(updated)
                                    }
                                },
                                enabled = customConfig != null && backendUrl.isNotBlank() && !isTestingBackend,
                                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("cloud_backend_test_button")
                            ) {
                                if (isTestingBackend) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyberCyan)
                                } else {
                                    Icon(Icons.Outlined.NetworkCheck, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Health", color = CyberCyan)
                            }
                        }
                        customConfig?.let {
                            Text("Status: ${it.lastStatus}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }

            // Cloud Collections Inventory
            item {
                IdeCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Protected Firestore Collections (8)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            text = "users · projects · conversations · messages · agent_tasks · skills · model_settings · project_versions",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = CyberCyan
                        )
                        Text(
                            text = "All collections enforce owner-only access, strict field validation, and zero credential storage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Cloud Projects List
            item {
                SectionHeader(
                    title = "Cloud Projects (${state.cloudProjects.size})",
                    subtitle = "Synchronized metadata stored under your Google account"
                )
            }
            if (state.cloudProjects.isEmpty()) {
                item {
                    IdeCard {
                        Text(
                            text = "No cloud projects synced yet. Tap Sync All Collections to upload local Room metadata.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(state.cloudProjects, key = { it.id }) { doc ->
                    IdeCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(doc.stack, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            TagBadge("${doc.fileCount} FILES · v${doc.versionCount}", CyberCyan, CyberCyan.copy(alpha = 0.14f))
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
