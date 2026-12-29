package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectEntity
import com.example.domain.model.ProjectType
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.IdeCard
import com.example.ui.components.TagBadge
import com.example.ui.components.projectTypeAccent
import com.example.ui.components.projectTypeIcon
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState
import com.example.ui.viewmodel.WorkspaceTab

@Composable
fun MyProjectsScreen(
    state: DevMindUiState,
    onNewProject: () -> Unit,
    onOpenProject: (String, WorkspaceTab) -> Unit,
    onSyncProject: (ProjectEntity) -> Unit,
    onDeleteProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    val categories = remember { listOf("All") + ProjectType.entries.map { it.category }.distinct() }

    val filtered = remember(state.projects, query, categoryFilter) {
        state.projects.filter { p ->
            val type = ProjectType.fromName(p.type)
            val catOk = categoryFilter == "All" || type.category == categoryFilter
            val queryOk = query.isBlank() || p.name.contains(query, true) || p.stack.contains(query, true) || type.displayName.contains(query, true)
            catOk && queryOk
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("My Projects", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text("${state.projects.size} total · ${state.cloudProjects.size} synced · ${if (state.isOnline) "Online" else "Offline"}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Button(
                    onClick = onNewProject,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("projects_new_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search projects, stack, or platform...", style = MaterialTheme.typography.bodySmall, color = TextMuted) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianVoid,
                    unfocusedContainerColor = ObsidianVoid,
                    focusedBorderColor = CyberCyan,
                    unfocusedBorderColor = HairlineBorder
                ),
                modifier = Modifier.fillMaxWidth().testTag("projects_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = cat },
                        label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberCyanDim,
                            selectedLabelColor = CyberCyan
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyPanelState(
                    icon = Icons.Outlined.FolderOpen,
                    title = if (state.projects.isEmpty()) "No Projects Yet" else "No Matches Found",
                    subtitle = if (state.projects.isEmpty()) "Create your first software project to begin coding and running autonomous agents." else "Try adjusting your search query or category filter."
                ) {
                    Button(
                        onClick = onNewProject,
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid)
                    ) {
                        Text("Create Project")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { proj ->
                    val type = ProjectType.fromName(proj.type)
                    val accent = projectTypeAccent(type)
                    val fileCount = state.fileCountByProject[proj.id] ?: 0
                    IdeCard(
                        borderColor = if (proj.id == state.activeProjectId) CyberCyan.copy(alpha = 0.6f) else HairlineBorder,
                        onClick = { onOpenProject(proj.id, WorkspaceTab.CODE) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(accent.copy(alpha = 0.14f))
                                        .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(projectTypeIcon(type), contentDescription = type.displayName, tint = accent, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(proj.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                        TagBadge(type.shortLabel.uppercase(), accent, accent.copy(alpha = 0.14f))
                                    }
                                    Text("$fileCount files · ${proj.stack}", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onSyncProject(proj) }) {
                                    Icon(Icons.Outlined.CloudUpload, contentDescription = "Sync to cloud", tint = CyberCyan, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteProject(proj.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete project", tint = TextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (proj.description.isNotBlank()) {
                                Text(proj.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = { onOpenProject(proj.id, WorkspaceTab.FILES) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = SlateElevated,
                                    border = BorderStroke(1.dp, HairlineBorder)
                                ) {
                                    Text("Files", style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                }
                                Surface(
                                    onClick = { onOpenProject(proj.id, WorkspaceTab.PREVIEW) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = SlateElevated,
                                    border = BorderStroke(1.dp, HairlineBorder)
                                ) {
                                    Text("Preview", style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                }
                                Surface(
                                    onClick = { onOpenProject(proj.id, WorkspaceTab.AGENTS) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = CyberCyanDim.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f))
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(13.dp))
                                        Text("Agents", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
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
