package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.ModelConfigEntity
import com.example.domain.model.ModelAvailabilityState
import com.example.domain.model.ModelCategory
import com.example.domain.model.ProviderAdapter
import com.example.domain.model.builtInProviderPresets
import com.example.domain.model.isPublicUnencryptedHttp
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.UUID

@Composable
fun ProviderConfigDialog(
    existingConfig: ModelConfigEntity? = null,
    hasStoredKey: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (config: ModelConfigEntity, optionalToken: String, clearToken: Boolean) -> Unit
) {
    val isEditing = existingConfig != null
    var category by remember {
        mutableStateOf(
            existingConfig?.let { ModelCategory.fromName(it.category) } ?: ModelCategory.OPEN_WEIGHT
        )
    }
    var adapter by remember {
        mutableStateOf(
            existingConfig?.let { ProviderAdapter.fromName(it.adapter) } ?: ProviderAdapter.OPENAI_COMPATIBLE
        )
    }
    var displayName by remember { mutableStateOf(existingConfig?.displayName.orEmpty()) }
    var modelName by remember { mutableStateOf(existingConfig?.modelName.orEmpty()) }
    var endpointUrl by remember {
        mutableStateOf(existingConfig?.endpointUrl ?: adapter.defaultEndpoint)
    }
    var contextWindowText by remember {
        mutableStateOf((existingConfig?.contextWindowTokens ?: 32_768).toString())
    }
    var isFreeTier by remember { mutableStateOf(existingConfig?.isFreeTier ?: true) }
    var isOpenWeight by remember { mutableStateOf(existingConfig?.isOpenWeight ?: true) }
    var supportsCoding by remember { mutableStateOf(existingConfig?.supportsCoding ?: true) }
    var supportsVision by remember { mutableStateOf(existingConfig?.supportsVision ?: false) }
    var requiresAuth by remember { mutableStateOf(existingConfig?.requiresAuth ?: (adapter != ProviderAdapter.OLLAMA_LOCAL && adapter != ProviderAdapter.FIREBASE_GEMINI)) }
    var apiKeyInput by remember { mutableStateOf("") }
    var clearExistingKey by remember { mutableStateOf(false) }

    val isManagedCloud = adapter == ProviderAdapter.FIREBASE_GEMINI
    val showsInsecureHttpWarning = !isManagedCloud && isPublicUnencryptedHttp(endpointUrl)
    val canSubmit = displayName.isNotBlank() && modelName.isNotBlank() && !showsInsecureHttpWarning

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = ObsidianVoid,
        unfocusedContainerColor = ObsidianVoid,
        focusedBorderColor = CyberCyan,
        unfocusedBorderColor = HairlineBorder,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isEditing) "Edit AI Provider" else "Add AI Provider",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isEditing) {
                    Text("Quick Presets (Free-First)", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        builtInProviderPresets.forEach { preset ->
                            Surface(
                                onClick = {
                                    category = preset.category
                                    adapter = preset.adapter
                                    displayName = preset.displayName
                                    modelName = preset.modelName
                                    endpointUrl = preset.endpointUrl
                                    contextWindowText = preset.contextWindowTokens.toString()
                                    isFreeTier = preset.isFreeTier
                                    isOpenWeight = preset.isOpenWeight
                                    supportsCoding = preset.supportsCoding
                                    supportsVision = preset.supportsVision
                                    requiresAuth = preset.requiresAuth
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (displayName == preset.displayName) CyberCyanDim else SlateElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (displayName == preset.displayName) CyberCyan.copy(alpha = 0.7f) else HairlineBorder
                                )
                            ) {
                                Text(
                                    text = preset.displayName.substringBefore(" ("),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (displayName == preset.displayName) CyberCyan else TextPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                Text("Model Type", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModelCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.badge, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberCyanDim,
                                selectedLabelColor = CyberCyan,
                                containerColor = SlateElevated,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                if (!isEditing) {
                    Text("Connection Protocol", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ProviderAdapter.entries.forEach { proto ->
                            val shortLabel = when (proto) {
                                ProviderAdapter.FIREBASE_GEMINI -> "Gemini"
                                ProviderAdapter.OLLAMA_LOCAL -> "Ollama"
                                ProviderAdapter.OPENAI_COMPATIBLE -> "OpenAI-Compat"
                                ProviderAdapter.CUSTOM_BACKEND -> "Custom API"
                            }
                            FilterChip(
                                selected = adapter == proto,
                                onClick = {
                                    adapter = proto
                                    if (endpointUrl.isBlank() || endpointUrl.startsWith("http")) {
                                        endpointUrl = proto.defaultEndpoint
                                    }
                                    requiresAuth = proto == ProviderAdapter.OPENAI_COMPATIBLE || proto == ProviderAdapter.CUSTOM_BACKEND
                                },
                                label = { Text(shortLabel, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldPulse.copy(alpha = 0.16f),
                                    selectedLabelColor = EmeraldPulse,
                                    containerColor = SlateElevated,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    placeholder = { Text("e.g., OpenRouter Qwen Free") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("provider_name_input")
                )

                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Model ID") },
                    placeholder = { Text("e.g., qwen2.5-coder:7b") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("provider_model_input")
                )

                if (!isManagedCloud) {
                    OutlinedTextField(
                        value = endpointUrl,
                        onValueChange = { endpointUrl = it },
                        label = { Text("Endpoint URL") },
                        placeholder = { Text("https://... or http://10.0.2.2:11434") },
                        singleLine = true,
                        isError = showsInsecureHttpWarning,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("provider_endpoint_input")
                    )
                    if (showsInsecureHttpWarning) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = AmberSignal, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Use HTTPS for remote hosts. Plain HTTP is restricted to loopback/emulator addresses.",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberSignal
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = contextWindowText,
                    onValueChange = { input -> contextWindowText = input.filter { it.isDigit() }.take(8) },
                    label = { Text("Context Window (tokens)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("provider_context_input")
                )

                if (!isManagedCloud) {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = {
                            apiKeyInput = it
                            if (it.isNotBlank()) clearExistingKey = false
                        },
                        label = {
                            Text(if (hasStoredKey && !clearExistingKey) "Replace API Key / Token (Optional)" else "API Key / Bearer Token (Optional)")
                        },
                        placeholder = { Text("Stored encrypted on-device only") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = fieldColors,
                        leadingIcon = {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("provider_token_input")
                    )
                    Text(
                        text = if (hasStoredKey && !clearExistingKey) {
                            "A key is encrypted in Android Keystore on this device. Leave blank to keep it, never synced to Cloud."
                        } else {
                            "Encrypted locally with Android Keystore AES-256-GCM. Never stored in Cloud Firestore or Room."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    if (hasStoredKey && !clearExistingKey) {
                        TextButton(onClick = { clearExistingKey = true }) {
                            Text("Remove saved device key", color = AmberSignal, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                CapabilityToggleRow("Free / Zero-cost tier", isFreeTier) { isFreeTier = it }
                CapabilityToggleRow("Open-weight model", isOpenWeight) { isOpenWeight = it }
                CapabilityToggleRow("Coding & refactoring tuned", supportsCoding) { supportsCoding = it }
                CapabilityToggleRow("Vision / multimodal input", supportsVision) { supportsVision = it }
                if (!isManagedCloud) {
                    CapabilityToggleRow("Requires API key / Bearer auth", requiresAuth) { requiresAuth = it }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ctxTokens = contextWindowText.toIntOrNull()?.coerceIn(2_048, 2_000_000) ?: 32_768
                    val id = existingConfig?.id ?: "prov_${UUID.randomUUID().toString().take(8)}"
                    val config = ModelConfigEntity(
                        id = id,
                        providerType = adapter.wireProviderType.name,
                        displayName = displayName.trim(),
                        endpointUrl = if (isManagedCloud) "" else endpointUrl.trim(),
                        modelName = modelName.trim(),
                        isActive = existingConfig?.isActive ?: false,
                        lastStatus = existingConfig?.lastStatus ?: "Not tested",
                        lastCheckedAt = existingConfig?.lastCheckedAt ?: 0L,
                        category = category.name,
                        adapter = adapter.name,
                        contextWindowTokens = ctxTokens,
                        supportsVision = supportsVision,
                        supportsCoding = supportsCoding,
                        supportsStreaming = true,
                        isFreeTier = isFreeTier,
                        isOpenWeight = isOpenWeight,
                        isBuiltIn = existingConfig?.isBuiltIn ?: false,
                        requiresAuth = if (isManagedCloud) false else requiresAuth,
                        lastLatencyMs = existingConfig?.lastLatencyMs ?: 0L,
                        availabilityState = existingConfig?.availabilityState ?: ModelAvailabilityState.NOT_TESTED.name
                    )
                    onSave(config, apiKeyInput.trim(), clearExistingKey)
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                modifier = Modifier.testTag("save_provider_button")
            ) {
                Text(if (isEditing) "Save" else "Add Provider")
            }
        }
    )
}

@Composable
private fun CapabilityToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = CyberCyan,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = SlateElevated
            )
        )
    }
}
