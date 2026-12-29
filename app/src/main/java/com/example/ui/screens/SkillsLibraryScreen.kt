package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SkillEntity
import com.example.domain.model.ProjectType
import com.example.domain.model.filledSectionCount
import com.example.domain.model.matchesSearchQuery
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.IdeCard
import com.example.ui.components.SkillDetailDialog
import com.example.ui.components.StructuredSkillEditorDialog
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TagBadge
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
fun SkillsLibraryScreen(
    state: DevMindUiState,
    onBack: () -> Unit,
    onToggleSkill: (skillId: String, enabled: Boolean) -> Unit,
    onToggleAutoLoadSkills: (Boolean) -> Unit,
    onUpsertStructuredSkill: (SkillEntity) -> Unit,
    onImportSkillsUri: (Uri) -> Unit,
    onExportSkillsUri: (Uri, List<SkillEntity>, Boolean) -> Unit,
    onDeleteCustomSkill: (skillId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var viewingSkill by remember { mutableStateOf<SkillEntity?>(null) }
    var editingSkill by remember { mutableStateOf<SkillEntity?>(null) }
    var pendingDeleteSkill by remember { mutableStateOf<SkillEntity?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }
    var pendingExportTargets by remember { mutableStateOf<List<SkillEntity>>(emptyList()) }
    var pendingExportMarkdown by remember { mutableStateOf(false) }

    // Zero-permission SAF launchers for import & export (.json / .md)
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportSkillsUri(uri)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && pendingExportTargets.isNotEmpty()) {
            onExportSkillsUri(uri, pendingExportTargets, false)
        }
    }

    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null && pendingExportTargets.isNotEmpty()) {
            onExportSkillsUri(uri, pendingExportTargets, true)
        }
    }

    fun launchExport(targets: List<SkillEntity>, asMarkdown: Boolean, suggestedName: String) {
        pendingExportTargets = targets
        pendingExportMarkdown = asMarkdown
        if (asMarkdown) {
            exportMarkdownLauncher.launch("$suggestedName.md")
        } else {
            exportJsonLauncher.launch("$suggestedName.json")
        }
    }

    val categories = remember(state.skills) {
        listOf("All", "Auto-Matched", "Enabled") + state.skills.map { it.category }.distinct().sorted()
    }
    val filteredSkills = remember(state.skills, selectedFilter, searchQuery, state.autoLoadedSkillIds) {
        state.skills.filter { skill ->
            val filterPass = when (selectedFilter) {
                "All" -> true
                "Auto-Matched" -> skill.id in state.autoLoadedSkillIds
                "Enabled" -> skill.isEnabled
                else -> skill.category == selectedFilter
            }
            filterPass && skill.matchesSearchQuery(searchQuery)
        }
    }

    Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
        SubScreenTopBar(
            title = "Skills Library",
            subtitle = "${state.skills.size} structured skills · ${state.autoLoadedSkillIds.size} auto-matched",
            onBack = onBack,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/markdown", "text/plain")) },
                        modifier = Modifier.testTag("import_skills_button")
                    ) {
                        Icon(Icons.Outlined.FileUpload, contentDescription = "Import skills", tint = EmeraldPulse)
                    }
                    Column {
                        IconButton(
                            onClick = { showExportMenu = true },
                            modifier = Modifier.testTag("export_skills_button")
                        ) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = "Export skills", tint = ElectricIndigo)
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Export All as JSON") },
                                onClick = {
                                    showExportMenu = false
                                    launchExport(state.skills, asMarkdown = false, suggestedName = "devmind-skills")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export All as Markdown") },
                                onClick = {
                                    showExportMenu = false
                                    launchExport(state.skills, asMarkdown = true, suggestedName = "devmind-skills")
                                }
                            )
                        }
                    }
                    IconButton(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("add_skill_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Create custom skill", tint = CyberCyan)
                    }
                }
            }
        )

        // Search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search skills, stacks, checklists…", color = TextMuted) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = CyberCyan) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SlateElevated,
                unfocusedContainerColor = SlateElevated,
                focusedBorderColor = CyberCyan,
                unfocusedBorderColor = HairlineBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("skills_search_input")
        )

        // Category & smart filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                val selected = cat == selectedFilter
                FilterChip(
                    selected = selected,
                    onClick = { selectedFilter = cat },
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
                    ),
                    modifier = Modifier.testTag("skill_filter_${cat.lowercase().replace(' ', '_')}")
                )
            }
        }

        if (filteredSkills.isEmpty()) {
            EmptyPanelState(
                icon = Icons.Outlined.Extension,
                title = "No Matching Skills",
                subtitle = "Try clearing your search or create/import a structured skill."
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Auto-Load AGENTS.md banner
                item(key = "autoload_banner") {
                    val activeType = state.activeProject?.let { ProjectType.fromName(it.type) }
                    IdeCard(borderColor = EmeraldPulse.copy(alpha = 0.4f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        text = "AGENTS.md Auto-Load",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = if (activeType != null) {
                                            "Active: ${activeType.displayName} · ${state.autoLoadedSkillIds.size} skill(s) matched"
                                        } else {
                                            "Main Agent automatically loads skills matching each project type"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Switch(
                                checked = state.preferences.autoLoadSkills,
                                onCheckedChange = onToggleAutoLoadSkills,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = EmeraldPulse,
                                    uncheckedThumbColor = TextMuted,
                                    uncheckedTrackColor = SlateElevated
                                ),
                                modifier = Modifier.testTag("auto_load_skills_switch")
                            )
                        }
                    }
                }

                items(filteredSkills, key = { it.id }) { skill ->
                    val isAuto = skill.id in state.autoLoadedSkillIds
                    val reason = state.autoLoadedSkillReasons[skill.id]
                    val filledCount = skill.filledSectionCount()
                    val accent = when {
                        isAuto -> EmeraldPulse
                        skill.isEnabled -> CyberCyan
                        else -> HairlineBorder
                    }

                    IdeCard(
                        borderColor = if (isAuto || skill.isEnabled) accent.copy(alpha = 0.55f) else HairlineBorder,
                        onClick = { viewingSkill = skill }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = skill.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$filledCount/10 sections · v${skill.version}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = TextMuted
                                    )
                                }
                                Switch(
                                    checked = skill.isEnabled,
                                    onCheckedChange = { onToggleSkill(skill.id, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = ObsidianVoid,
                                        checkedTrackColor = CyberCyan
                                    ),
                                    modifier = Modifier.testTag("skill_toggle_${skill.id}")
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TagBadge(
                                    text = skill.category.uppercase(),
                                    color = if (skill.isBuiltIn) CyberCyan else ElectricIndigo,
                                    containerColor = (if (skill.isBuiltIn) CyberCyan else ElectricIndigo).copy(alpha = 0.14f)
                                )
                                if (isAuto) {
                                    TagBadge(
                                        text = if (!reason.isNullOrBlank()) "AUTO · $reason" else "AUTO",
                                        color = EmeraldPulse,
                                        containerColor = EmeraldPulse.copy(alpha = 0.14f)
                                    )
                                }
                                if (!skill.isBuiltIn) {
                                    TagBadge("CUSTOM", ElectricIndigo, ElectricIndigo.copy(alpha = 0.14f))
                                }
                            }

                            Text(
                                text = skill.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { viewingSkill = skill },
                                    border = BorderStroke(1.dp, HairlineBorder),
                                    modifier = Modifier.weight(1f).testTag("inspect_skill_${skill.id}")
                                ) {
                                    Icon(Icons.Outlined.Visibility, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Inspect", color = TextPrimary)
                                }
                                IconButton(
                                    onClick = { editingSkill = skill },
                                    modifier = Modifier.testTag("edit_skill_${skill.id}")
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit ${skill.name}", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                }
                                if (!skill.isBuiltIn) {
                                    IconButton(
                                        onClick = { pendingDeleteSkill = skill },
                                        modifier = Modifier.testTag("delete_skill_${skill.id}")
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${skill.name}", tint = CrimsonAlert, modifier = Modifier.size(18.dp))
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

    if (showCreateDialog) {
        StructuredSkillEditorDialog(
            existingSkill = null,
            onDismiss = { showCreateDialog = false },
            onSave = { skill ->
                showCreateDialog = false
                onUpsertStructuredSkill(skill)
            }
        )
    }

    viewingSkill?.let { skill ->
        SkillDetailDialog(
            skill = skill,
            autoMatchReason = state.autoLoadedSkillReasons[skill.id],
            onDismiss = { viewingSkill = null },
            onEdit = {
                viewingSkill = null
                editingSkill = skill
            },
            onExportJson = { target ->
                val slug = target.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "skill" }
                launchExport(listOf(target), asMarkdown = false, suggestedName = slug)
            },
            onExportMarkdown = { target ->
                val slug = target.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "skill" }
                launchExport(listOf(target), asMarkdown = true, suggestedName = slug)
            }
        )
    }

    editingSkill?.let { skill ->
        StructuredSkillEditorDialog(
            existingSkill = skill,
            onDismiss = { editingSkill = null },
            onSave = { updated ->
                editingSkill = null
                onUpsertStructuredSkill(updated)
            }
        )
    }

    pendingDeleteSkill?.let { skill ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSkill = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete Custom Skill?", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
            text = {
                Text(
                    "Remove '${skill.name}' from your Skills Library? Built-in skills cannot be deleted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSkill = null }) { Text("Cancel", color = TextSecondary) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteSkill = null
                        onDeleteCustomSkill(skill.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = ObsidianVoid),
                    modifier = Modifier.testTag("confirm_delete_skill_button")
                ) {
                    Text("Delete")
                }
            }
        )
    }
}
