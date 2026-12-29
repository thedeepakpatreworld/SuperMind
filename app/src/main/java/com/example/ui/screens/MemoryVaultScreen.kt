package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.IdeCard
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TagBadge
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState

@Composable
fun MemoryVaultScreen(
    state: DevMindUiState,
    onBack: () -> Unit,
    onAddMemory: (category: String, content: String) -> Unit,
    onTogglePin: (id: String, pinned: Boolean) -> Unit,
    onDeleteMemory: (id: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = listOf("Architecture", "Constraint", "API", "Convention", "Decision")
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var content by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
        SubScreenTopBar(
            title = "Project Memory Vault",
            subtitle = state.activeProject?.let { "Context pinned for ${it.name}" } ?: "Select a project first",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                IdeCard(borderColor = CyberCyan.copy(alpha = 0.35f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Pin Architectural Memory", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categories.forEach { cat ->
                                val selected = selectedCategory == cat
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyberCyanDim,
                                        selectedLabelColor = CyberCyan,
                                        containerColor = SlateElevated,
                                        labelColor = TextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = HairlineBorder,
                                        selectedBorderColor = CyberCyan.copy(alpha = 0.6f)
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = content,
                            onValueChange = { content = it },
                            placeholder = { Text("e.g., Always use StateFlow + sealed UI states and Ktor HTTP client...") },
                            minLines = 2,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianVoid,
                                unfocusedContainerColor = ObsidianVoid,
                                focusedBorderColor = CyberCyan,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("memory_content_input")
                        )
                        Button(
                            onClick = {
                                if (content.isNotBlank()) {
                                    onAddMemory(selectedCategory, content.trim())
                                    content = ""
                                }
                            },
                            enabled = state.activeProject != null && content.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                            modifier = Modifier.fillMaxWidth().testTag("memory_add_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pin to Memory")
                        }
                    }
                }
            }

            if (state.memories.isEmpty()) {
                item {
                    EmptyPanelState(
                        icon = Icons.Outlined.Memory,
                        title = "No Memories Pinned",
                        subtitle = "Pinned decisions are automatically prepended into every AI agent prompt for this project."
                    )
                }
            } else {
                items(state.memories, key = { it.id }) { mem ->
                    IdeCard(borderColor = if (mem.isPinned) AmberSignal.copy(alpha = 0.45f) else HairlineBorder) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                TagBadge(
                                    text = mem.category.uppercase(),
                                    color = if (mem.isPinned) AmberSignal else TextSecondary,
                                    containerColor = (if (mem.isPinned) AmberSignal else TextMuted).copy(alpha = 0.14f)
                                )
                                Text(mem.content, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                            Row {
                                IconButton(onClick = { onTogglePin(mem.id, !mem.isPinned) }) {
                                    Icon(
                                        Icons.Outlined.PushPin,
                                        contentDescription = if (mem.isPinned) "Unpin memory" else "Pin memory",
                                        tint = if (mem.isPinned) AmberSignal else TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete memory",
                                        tint = TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
