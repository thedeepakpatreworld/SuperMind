package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.ModelConfigEntity
import com.example.domain.model.ProviderType
import com.example.ui.components.IdeCard
import com.example.ui.components.PcAgentGatewayCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TagBadge
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CyberCyan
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
fun LocalPcConnectionScreen(
    state: DevMindUiState,
    onBack: () -> Unit,
    onUpdateHostLabel: (String) -> Unit,
    onUpdateModelConfig: (ModelConfigEntity) -> Unit,
    onSaveCredential: (String, String) -> Unit,
    onRemoveCredential: (String) -> Unit,
    onSelectActiveModel: (String) -> Unit,
    onTestConnection: (ModelConfigEntity) -> Unit,
    onPairPcAgent: (endpointUrl: String, pairingCode: String) -> Unit,
    onVerifyPcAgent: (endpointUrl: String) -> Unit,
    onUnpairPcAgent: () -> Unit,
    onSyncHybridTasks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ollamaConfig = remember(state.modelConfigs) {
        state.modelConfigs.firstOrNull { it.providerType == ProviderType.OLLAMA_LOCAL.name }
    }
    var hostLabel by remember(state.preferences.localPcHostLabel) { mutableStateOf(state.preferences.localPcHostLabel) }
    var endpoint by remember(ollamaConfig?.endpointUrl) { mutableStateOf(ollamaConfig?.endpointUrl ?: "http://10.0.2.2:11434") }
    var modelName by remember(ollamaConfig?.modelName) { mutableStateOf(ollamaConfig?.modelName ?: "qwen2.5-coder:7b") }
    var bearerToken by remember { mutableStateOf("") }
    val hasSavedToken = ollamaConfig != null && ollamaConfig.id in state.storedCredentialIds
    val isTesting = ollamaConfig != null && state.testingConfigId == ollamaConfig.id

    val presets = listOf(
        "Emulator Host" to "http://10.0.2.2:11434",
        "Localhost" to "http://127.0.0.1:11434",
        "Genymotion" to "http://10.0.3.2:11434"
    )

    Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
        SubScreenTopBar(
            title = "Local PC Connection",
            subtitle = "Connect to Ollama running on your workstation",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PcAgentGatewayCard(
                    gateway = state.hybridGateway,
                    onPair = onPairPcAgent,
                    onVerifyReconnect = onVerifyPcAgent,
                    onUnpair = onUnpairPcAgent,
                    onSyncTasks = onSyncHybridTasks
                )
            }
            item {
                IdeCard(borderColor = EmeraldPulse.copy(alpha = 0.4f)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Outlined.Computer, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(24.dp))
                                Column {
                                    Text(hostLabel.ifBlank { "Workstation PC" }, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text("Ollama REST Bridge (/api/tags & /api/chat)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                            StatusPill(
                                text = if (ollamaConfig?.lastStatus?.startsWith("Connected") == true) "ONLINE" else "IDLE",
                                dotColor = if (ollamaConfig?.lastStatus?.startsWith("Connected") == true) EmeraldPulse else TextMuted
                            )
                        }

                        OutlinedTextField(
                            value = hostLabel,
                            onValueChange = { hostLabel = it },
                            label = { Text("Workstation nickname") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianVoid,
                                unfocusedContainerColor = ObsidianVoid,
                                focusedBorderColor = EmeraldPulse,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("local_pc_label_input")
                        )

                        Text("Quick Endpoint Presets", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { (label, url) ->
                                Surface(
                                    onClick = { endpoint = url },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (endpoint == url) EmeraldPulse.copy(alpha = 0.16f) else SlateElevated,
                                    border = BorderStroke(1.dp, if (endpoint == url) EmeraldPulse.copy(alpha = 0.55f) else HairlineBorder)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (endpoint == url) EmeraldPulse else TextSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = endpoint,
                            onValueChange = { endpoint = it },
                            label = { Text("Ollama Base URL") },
                            placeholder = { Text("http://10.0.2.2:11434") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianVoid,
                                unfocusedContainerColor = ObsidianVoid,
                                focusedBorderColor = EmeraldPulse,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("local_pc_url_input")
                        )

                        OutlinedTextField(
                            value = modelName,
                            onValueChange = { modelName = it },
                            label = { Text("Preferred Local Model") },
                            placeholder = { Text("e.g., qwen2.5-coder:7b or codellama") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianVoid,
                                unfocusedContainerColor = ObsidianVoid,
                                focusedBorderColor = EmeraldPulse,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("local_pc_model_input")
                        )

                        OutlinedTextField(
                            value = bearerToken,
                            onValueChange = { bearerToken = it },
                            label = { Text(if (hasSavedToken) "Replace Reverse-Proxy Token (Optional)" else "Reverse-Proxy Bearer Token (Optional)") },
                            placeholder = { Text("Encrypted on-device only") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            leadingIcon = {
                                Icon(Icons.Outlined.Lock, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(18.dp))
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianVoid,
                                unfocusedContainerColor = ObsidianVoid,
                                focusedBorderColor = EmeraldPulse,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("local_pc_token_input")
                        )
                        if (hasSavedToken && ollamaConfig != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Token saved encrypted in Android Keystore.", style = MaterialTheme.typography.labelSmall, color = EmeraldPulse)
                                TextButton(onClick = { onRemoveCredential(ollamaConfig.id) }) {
                                    Text("Clear", color = AmberSignal, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    onUpdateHostLabel(hostLabel)
                                    ollamaConfig?.let {
                                        onUpdateModelConfig(it.copy(endpointUrl = endpoint.trim(), modelName = modelName.trim()))
                                        if (bearerToken.isNotBlank()) {
                                            onSaveCredential(it.id, bearerToken.trim())
                                            bearerToken = ""
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPulse, contentColor = ObsidianVoid),
                                modifier = Modifier.weight(1f).testTag("local_pc_save_button")
                            ) {
                                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Bridge")
                            }

                            OutlinedButton(
                                onClick = {
                                    ollamaConfig?.let {
                                        val updated = it.copy(endpointUrl = endpoint.trim(), modelName = modelName.trim())
                                        onUpdateModelConfig(updated)
                                        if (bearerToken.isNotBlank()) {
                                            onSaveCredential(it.id, bearerToken.trim())
                                            bearerToken = ""
                                        }
                                        onTestConnection(updated)
                                    }
                                },
                                enabled = ollamaConfig != null && !isTesting,
                                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("local_pc_probe_button")
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyberCyan)
                                } else {
                                    Icon(Icons.Outlined.NetworkCheck, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Probe", color = CyberCyan)
                            }
                        }

                        ollamaConfig?.let {
                            Text(
                                text = "Last Probe: ${it.lastStatus}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            if (state.ollamaModels.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Discovered Local Models",
                        subtitle = "Tap any model to bind & activate it"
                    )
                }
                items(state.ollamaModels, key = { it.name }) { model ->
                    val sizeGb = "%.1f GB".format(model.sizeBytes / (1024.0 * 1024.0 * 1024.0))
                    IdeCard(
                        onClick = {
                            modelName = model.name
                            ollamaConfig?.let {
                                onUpdateModelConfig(it.copy(endpointUrl = endpoint.trim(), modelName = model.name))
                                onSelectActiveModel(it.id)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(model.name, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = TextPrimary)
                                Text("Size: $sizeGb", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            TagBadge("SELECT", EmeraldPulse, EmeraldPulse.copy(alpha = 0.14f))
                        }
                    }
                }
            }

            item {
                IdeCard(borderColor = AmberSignal.copy(alpha = 0.4f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = AmberSignal, modifier = Modifier.size(18.dp))
                            Text("Security & Setup Checklist", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        Text(
                            text = "1. Install Ollama on your PC and pull a free coding model (e.g. ollama pull qwen2.5-coder:7b).\n" +
                                "2. Never expose Ollama directly to the public internet without HTTPS and Bearer authentication.\n" +
                                "3. Plain HTTP is blocked for non-local hosts; use HTTPS + a reverse-proxy token for remote access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
