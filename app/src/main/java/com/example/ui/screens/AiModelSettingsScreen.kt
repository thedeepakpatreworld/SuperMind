package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ModelConfigEntity
import com.example.domain.model.ModelAvailabilityState
import com.example.domain.model.ModelCategory
import com.example.domain.model.ProviderAdapter
import com.example.domain.model.RoutingPolicy
import com.example.domain.model.RoutingTaskProfile
import com.example.domain.model.SmartModelRouter
import com.example.domain.model.TaskComplexity
import com.example.domain.model.formatContextWindow
import com.example.ui.components.IdeCard
import com.example.ui.components.ProviderConfigDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TagBadge
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiModelSettingsScreen(
    state: DevMindUiState,
    onBack: () -> Unit,
    onSelectActiveModel: (String) -> Unit,
    onAddModelProvider: (ModelConfigEntity, String) -> Unit,
    onUpdateModelConfigWithToken: (ModelConfigEntity, String?, Boolean) -> Unit,
    onRemoveModelProvider: (String) -> Unit,
    onTestConnection: (ModelConfigEntity) -> Unit,
    onCheckAllProviders: () -> Unit,
    onToggleAutoRoute: (Boolean) -> Unit,
    onSelectRoutingPolicy: (RoutingPolicy) -> Unit,
    onOpenLocalPc: () -> Unit,
    onOpenCloudSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingConfig by remember { mutableStateOf<ModelConfigEntity?>(null) }
    var pendingDeleteConfig by remember { mutableStateOf<ModelConfigEntity?>(null) }

    val activePolicy = remember(state.preferences.routingPolicy) {
        RoutingPolicy.fromName(state.preferences.routingPolicy)
    }
    val hasCredentialFor: (String) -> Boolean = remember(state.storedCredentialIds) {
        { id -> id in state.storedCredentialIds }
    }

    val activeConfig = state.activeModelConfig
    val activeUnavailable = activeConfig != null && (
        ModelAvailabilityState.fromName(activeConfig.availabilityState) in setOf(
            ModelAvailabilityState.OFFLINE,
            ModelAvailabilityState.UNAVAILABLE,
            ModelAvailabilityState.NEEDS_AUTH
        ) || (activeConfig.requiresAuth && activeConfig.id !in state.storedCredentialIds)
        )
    val alternatives = remember(activeConfig, state.modelConfigs, state.storedCredentialIds) {
        if (activeConfig != null && activeUnavailable) {
            SmartModelRouter.suggestAlternatives(
                failedConfigId = activeConfig.id,
                configs = state.modelConfigs,
                hasCredentialFor = hasCredentialFor
            )
        } else {
            emptyList()
        }
    }

    val codingPreview = remember(state.modelConfigs, activePolicy, state.hardwareProfile, state.storedCredentialIds) {
        SmartModelRouter.route(
            configs = state.modelConfigs,
            task = RoutingTaskProfile(TaskComplexity.STANDARD, requiresCoding = true, requiresVision = false, estimatedContextTokens = 16_000, policy = activePolicy),
            hardware = state.hardwareProfile,
            hasCredentialFor = hasCredentialFor
        )
    }
    val archPreview = remember(state.modelConfigs, activePolicy, state.hardwareProfile, state.storedCredentialIds) {
        SmartModelRouter.route(
            configs = state.modelConfigs,
            task = RoutingTaskProfile(TaskComplexity.COMPLEX, requiresCoding = true, requiresVision = false, estimatedContextTokens = 36_000, policy = activePolicy),
            hardware = state.hardwareProfile,
            hasCredentialFor = hasCredentialFor
        )
    }
    val visionPreview = remember(state.modelConfigs, activePolicy, state.hardwareProfile, state.storedCredentialIds) {
        SmartModelRouter.route(
            configs = state.modelConfigs,
            task = RoutingTaskProfile(TaskComplexity.STANDARD, requiresCoding = false, requiresVision = true, estimatedContextTokens = 12_000, policy = activePolicy),
            hardware = state.hardwareProfile,
            hasCredentialFor = hasCredentialFor
        )
    }

    Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
        SubScreenTopBar(
            title = "AI Model Manager",
            subtitle = "Free-first routing · Cloud, Open-Weight, Local & Custom",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_provider_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add AI provider",
                        tint = CyberCyan
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Active Engine Overview Card
            item {
                IdeCard(borderColor = if (activeUnavailable) AmberSignal.copy(alpha = 0.6f) else CyberCyan.copy(alpha = 0.4f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ACTIVE DEFAULT ENGINE", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                            activeConfig?.let {
                                TagBadge(
                                    text = if (it.isFreeTier) "FREE-FIRST" else "CUSTOM",
                                    color = if (it.isFreeTier) EmeraldPulse else ElectricIndigo,
                                    containerColor = if (it.isFreeTier) EmeraldPulse.copy(alpha = 0.14f) else ElectricIndigo.copy(alpha = 0.14f)
                                )
                            }
                        }
                        Text(
                            text = activeConfig?.displayName ?: "No model selected",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "${activeConfig?.modelName ?: "-"} · ${activeConfig?.lastStatus ?: "-"}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextSecondary
                        )

                        if (activeUnavailable && activeConfig != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AmberDim,
                                border = BorderStroke(1.dp, AmberSignal.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = AmberSignal, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = if (activeConfig.requiresAuth && activeConfig.id !in state.storedCredentialIds) {
                                                "Missing API key on device. Add a key in Edit or switch to a free available alternative:"
                                            } else {
                                                "Provider currently unavailable (${activeConfig.lastStatus}). Switch to an available alternative:"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimary
                                        )
                                    }
                                    if (alternatives.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            alternatives.forEach { alt ->
                                                Surface(
                                                    onClick = { onSelectActiveModel(alt.id) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = SlateElevated,
                                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f)),
                                                    modifier = Modifier.testTag("switch_alt_${alt.id}")
                                                ) {
                                                    Text(
                                                        text = "Switch: ${alt.displayName.take(22)}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                        color = CyberCyan,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                    )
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

            // Smart Model Router Card
            item {
                IdeCard(borderColor = ElectricIndigo.copy(alpha = 0.4f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = ElectricIndigo, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("Smart Model Router", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = activePolicy.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Switch(
                                checked = state.preferences.autoRouteModels,
                                onCheckedChange = onToggleAutoRoute,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = ElectricIndigo,
                                    uncheckedThumbColor = TextMuted,
                                    uncheckedTrackColor = SlateElevated
                                ),
                                modifier = Modifier.testTag("auto_route_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RoutingPolicy.entries.forEach { policy ->
                                val selected = policy == activePolicy
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectRoutingPolicy(policy) },
                                    label = {
                                        Text(
                                            policy.displayName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricIndigo.copy(alpha = 0.2f),
                                        selectedLabelColor = ElectricIndigo,
                                        containerColor = ObsidianVoid,
                                        labelColor = TextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = HairlineBorder,
                                        selectedBorderColor = ElectricIndigo.copy(alpha = 0.7f)
                                    ),
                                    modifier = Modifier.testTag("routing_policy_${policy.name.lowercase()}")
                                )
                            }
                        }

                        // Device Hardware Headroom Readout
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Memory, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Device: %.1f GB RAM (%.1f GB free) · %d cores · %s".format(
                                    state.hardwareProfile.totalRamGb,
                                    state.hardwareProfile.availableRamGb,
                                    state.hardwareProfile.cpuCores,
                                    state.hardwareProfile.tierLabel()
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = TextMuted
                            )
                        }

                        if (state.preferences.autoRouteModels && state.modelConfigs.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                RouterPreviewLine("Coding", codingPreview?.selectedModel?.displayName, codingPreview?.reason)
                                RouterPreviewLine("Architecture", archPreview?.selectedModel?.displayName, archPreview?.reason)
                                RouterPreviewLine("Vision / PDF", visionPreview?.selectedModel?.displayName, visionPreview?.reason)
                            }
                        }
                    }
                }
            }

            // Section Header + Check All & Add Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Configured Providers (${state.modelConfigs.size})",
                        subtitle = "Free & open-weight models prioritized; no paid API required"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                            modifier = Modifier.weight(1f).testTag("add_provider_cta")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Provider")
                        }
                        OutlinedButton(
                            onClick = onCheckAllProviders,
                            enabled = !state.isCheckingAllModels && state.modelConfigs.isNotEmpty(),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.weight(1f).testTag("check_all_models_button")
                        ) {
                            if (state.isCheckingAllModels) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyberCyan)
                            } else {
                                Icon(Icons.Outlined.NetworkCheck, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isCheckingAllModels) "Checking…" else "Check All", color = TextPrimary)
                        }
                    }
                }
            }

            // Provider Cards
            items(state.modelConfigs, key = { it.id }) { config ->
                val category = ModelCategory.fromName(config.category)
                val adapter = ProviderAdapter.fromName(config.adapter)
                val avail = ModelAvailabilityState.fromName(config.availabilityState)
                val hasKey = config.id in state.storedCredentialIds
                val discoveredCount = state.discoveredModelsByConfig[config.id]?.size ?: 0
                val isTesting = state.testingConfigId == config.id

                val accent = when (category) {
                    ModelCategory.CLOUD_AI -> CyberCyan
                    ModelCategory.OPEN_WEIGHT -> ElectricIndigo
                    ModelCategory.LOCAL_OLLAMA -> EmeraldPulse
                    ModelCategory.FUTURE_CUSTOM -> AmberSignal
                }
                val icon = when (category) {
                    ModelCategory.CLOUD_AI -> Icons.Outlined.Cloud
                    ModelCategory.OPEN_WEIGHT -> Icons.Outlined.OpenInFull
                    ModelCategory.LOCAL_OLLAMA -> Icons.Outlined.Computer
                    ModelCategory.FUTURE_CUSTOM -> Icons.Outlined.Extension
                }
                val statusColor = when (avail) {
                    ModelAvailabilityState.READY, ModelAvailabilityState.ONLINE -> EmeraldPulse
                    ModelAvailabilityState.NEEDS_AUTH -> AmberSignal
                    ModelAvailabilityState.OFFLINE, ModelAvailabilityState.UNAVAILABLE -> CrimsonAlert
                    ModelAvailabilityState.NOT_TESTED -> TextMuted
                }

                IdeCard(
                    borderColor = if (config.isActive) accent.copy(alpha = 0.75f) else HairlineBorder
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = config.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${config.modelName} · ${adapter.name.replace('_', ' ')}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TagBadge(avail.label, statusColor, statusColor.copy(alpha = 0.14f))
                        }

                        // Capability & Tier Badges
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TagBadge(category.badge, accent, accent.copy(alpha = 0.12f))
                            if (config.isFreeTier) TagBadge("FREE", EmeraldPulse, EmeraldPulse.copy(alpha = 0.12f))
                            if (config.isOpenWeight) TagBadge("OPEN-WT", ElectricIndigo, ElectricIndigo.copy(alpha = 0.12f))
                            TagBadge("${formatContextWindow(config.contextWindowTokens)} CTX", TextSecondary, SlateElevated)
                            if (config.supportsCoding) TagBadge("CODE", CyberCyan, CyberCyanDim.copy(alpha = 0.45f))
                            if (config.supportsVision) TagBadge("VISION", AmberSignal, AmberDim)
                            if (config.supportsStreaming) TagBadge("STREAM", TextSecondary, SlateElevated)
                            if (hasKey) {
                                TagBadge("KEY SAVED", EmeraldPulse, EmeraldPulse.copy(alpha = 0.12f))
                            } else if (config.requiresAuth) {
                                TagBadge("NEEDS KEY", AmberSignal, AmberDim)
                            }
                        }

                        if (config.endpointUrl.isNotBlank()) {
                            Text(
                                text = config.endpointUrl,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val latencySuffix = if (config.lastLatencyMs > 0) " · ${config.lastLatencyMs}ms" else ""
                        val discoveredSuffix = if (discoveredCount > 0) " · $discoveredCount models found" else ""
                        Text(
                            text = "${config.lastStatus}$latencySuffix$discoveredSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (config.isActive) {
                                OutlinedButton(
                                    onClick = {},
                                    enabled = false,
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Active", color = accent)
                                }
                            } else {
                                Button(
                                    onClick = { onSelectActiveModel(config.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                                    modifier = Modifier.weight(1f).testTag("select_model_${config.id}")
                                ) {
                                    Text("Use")
                                }
                            }

                            OutlinedButton(
                                onClick = { onTestConnection(config) },
                                enabled = !isTesting && !state.isCheckingAllModels,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.testTag("test_model_${config.id}")
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = CyberCyan)
                                } else {
                                    Icon(Icons.Outlined.NetworkCheck, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("Check", color = TextPrimary)
                            }

                            IconButton(
                                onClick = { editingConfig = config },
                                modifier = Modifier.testTag("edit_model_${config.id}")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit ${config.displayName}", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }

                            if (!config.isBuiltIn || state.modelConfigs.size > 1) {
                                IconButton(
                                    onClick = { pendingDeleteConfig = config },
                                    modifier = Modifier.testTag("remove_model_${config.id}")
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove ${config.displayName}", tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Security note + quick setup bridges
            item {
                IdeCard {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Optional provider keys are encrypted on-device with Android Keystore AES-256-GCM and never synced to Cloud Firestore.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onOpenLocalPc,
                        border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Computer, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Local PC", color = EmeraldPulse)
                    }
                    OutlinedButton(
                        onClick = onOpenCloudSettings,
                        border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Router, contentDescription = null, tint = ElectricIndigo, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cloud Sync", color = ElectricIndigo)
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddDialog) {
        ProviderConfigDialog(
            existingConfig = null,
            hasStoredKey = false,
            onDismiss = { showAddDialog = false },
            onSave = { config, token, _ ->
                showAddDialog = false
                onAddModelProvider(config, token)
            }
        )
    }

    editingConfig?.let { cfg ->
        ProviderConfigDialog(
            existingConfig = cfg,
            hasStoredKey = cfg.id in state.storedCredentialIds,
            onDismiss = { editingConfig = null },
            onSave = { updated, token, clearToken ->
                editingConfig = null
                onUpdateModelConfigWithToken(updated, token.ifBlank { null }, clearToken)
            }
        )
    }

    pendingDeleteConfig?.let { cfg ->
        AlertDialog(
            onDismissRequest = { pendingDeleteConfig = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Remove Provider?", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
            text = {
                Text(
                    text = "Remove '${cfg.displayName}' and delete any encrypted API key stored for it on this device?",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteConfig = null }) { Text("Cancel", color = TextSecondary) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteConfig = null
                        onRemoveModelProvider(cfg.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = ObsidianVoid),
                    modifier = Modifier.testTag("confirm_remove_provider_button")
                ) {
                    Text("Remove")
                }
            }
        )
    }
}

@Composable
private fun RouterPreviewLine(
    taskLabel: String,
    modelName: String?,
    reason: String?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$taskLabel ->",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = "${modelName ?: "None"} ${if (!reason.isNullOrBlank()) "($reason)" else ""}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = CyberCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
