package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.data.local.ProjectFileEntity
import com.example.domain.model.FileVersionSnapshot
import com.example.ui.components.DependenciesDialog
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.FileVersionHistoryDialog
import com.example.ui.components.IdeCard
import com.example.ui.components.TagBadge
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CarbonSurface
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

@Composable
fun FileExplorerScreen(
    state: DevMindUiState,
    onSelectFile: (ProjectFileEntity) -> Unit,
    onOpenFileByPath: (String) -> Unit,
    onCreateFile: (path: String, initialContent: String) -> Unit,
    onCreateFolder: (folderPath: String) -> Unit,
    onRenameFile: (oldPath: String, newPath: String) -> Unit,
    onDeleteFile: (ProjectFileEntity) -> Unit,
    onSearchCode: (String) -> Unit,
    onRestoreVersion: (FileVersionSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var codeSearchMode by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showDependenciesDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ProjectFileEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectFileEntity?>(null) }
    var historyFilePath by remember { mutableStateOf<String?>(null) }
    val collapsedFolders = remember { mutableStateMapOf<String, Boolean>() }

    val filteredFiles = remember(state.files, searchQuery, codeSearchMode) {
        val q = searchQuery.trim().lowercase()
        if (codeSearchMode || q.isEmpty()) state.files
        else state.files.filter {
            it.path.lowercase().contains(q) || it.language.lowercase().contains(q)
        }
    }

    val groupedByFolder = remember(filteredFiles, state.workspaceFolders, searchQuery, codeSearchMode) {
        val map = sortedMapOf<String, MutableList<ProjectFileEntity>>()
        if (!codeSearchMode && searchQuery.isBlank()) {
            state.workspaceFolders.forEach { folder ->
                map.getOrPut(folder) { mutableListOf() }
            }
        }
        filteredFiles.sortedBy { it.path.lowercase() }.forEach { file ->
            val idx = file.path.lastIndexOf('/')
            val folder = if (idx == -1) "/" else file.path.substring(0, idx)
            map.getOrPut(folder) { mutableListOf() }.add(file)
        }
        map
    }

    val totalLines = remember(state.files) {
        state.files.sumOf { it.content.count { ch -> ch == '\n' } + 1 }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Explorer header toolbar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Workspace Files", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        text = "${state.files.size} file(s) · ${groupedByFolder.size} folder(s) · $totalLines lines",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextMuted
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showDependenciesDialog = true },
                        modifier = Modifier.testTag("explorer_deps_button")
                    ) {
                        Icon(Icons.Outlined.Inventory2, contentDescription = "View dependencies", tint = ElectricIndigo, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { showNewFolderDialog = true },
                        modifier = Modifier.testTag("explorer_new_folder_button")
                    ) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New folder", tint = AmberSignal, modifier = Modifier.size(20.dp))
                    }
                    Button(
                        onClick = { showNewFileDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                        modifier = Modifier.height(48.dp).testTag("explorer_new_file_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("File", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !codeSearchMode,
                    onClick = { codeSearchMode = false },
                    label = { Text("Files") },
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = codeSearchMode,
                    onClick = {
                        codeSearchMode = true
                        if (searchQuery.isNotBlank()) onSearchCode(searchQuery)
                    },
                    label = { Text("Code Search") },
                    modifier = Modifier.height(48.dp).testTag("explorer_code_search_toggle")
                )
                if (state.detectedDependencies.isNotEmpty()) {
                    TagBadge(
                        text = "${state.detectedDependencies.size} DEPS",
                        color = ElectricIndigo,
                        containerColor = ElectricIndigo.copy(alpha = 0.14f)
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    if (codeSearchMode) onSearchCode(it)
                },
                placeholder = {
                    Text(
                        if (codeSearchMode) "Search inside project source code..." else "Filter by filename or language...",
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            searchQuery = ""
                            onSearchCode("")
                        }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianVoid,
                    unfocusedContainerColor = ObsidianVoid,
                    focusedBorderColor = CyberCyan,
                    unfocusedBorderColor = HairlineBorder
                ),
                modifier = Modifier.fillMaxWidth().testTag("explorer_search_input")
            )
        }

        HorizontalDivider(color = HairlineBorder)

        if (codeSearchMode) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (searchQuery.isBlank()) {
                    item {
                        EmptyPanelState(
                            icon = Icons.Outlined.Search,
                            title = "Search Project Code",
                            subtitle = "Enter a class, function, variable, or string to search across real workspace files."
                        )
                    }
                } else if (state.codeSearchHits.isEmpty()) {
                    item {
                        Text(
                            text = "No code matches for \"$searchQuery\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    items(state.codeSearchHits, key = { "${it.path}:${it.lineNumber}" }) { hit ->
                        IdeCard(
                            onClick = { onOpenFileByPath(hit.path) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        hit.path,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = CyberCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TagBadge(
                                        text = "L${hit.lineNumber}",
                                        color = AmberSignal,
                                        containerColor = AmberSignal.copy(alpha = 0.14f)
                                    )
                                }
                                Text(
                                    hit.lineSnippet,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        } else if (state.files.isEmpty() && state.workspaceFolders.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                EmptyPanelState(
                    icon = Icons.Outlined.FolderOpen,
                    title = "Empty Workspace",
                    subtitle = "Create a file or folder manually, or run the Autonomous AI Coding Engine to build real project files."
                ) {
                    OutlinedButton(
                        onClick = { showNewFileDialog = true },
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create First File", color = TextPrimary)
                    }
                }
            }
        } else if (filteredFiles.isEmpty() && groupedByFolder.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No files match \"$searchQuery\"", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groupedByFolder.forEach { (folder, folderFiles) ->
                    val isCollapsed = collapsedFolders[folder] == true
                    item(key = "folder_$folder") {
                        Surface(
                            onClick = { collapsedFolders[folder] = !isCollapsed },
                            shape = RoundedCornerShape(10.dp),
                            color = CarbonSurface,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth().testTag("folder_row_${folder.replace('/', '_')}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCollapsed) Icons.Outlined.Folder else Icons.Outlined.FolderOpen,
                                    contentDescription = if (isCollapsed) "Expand folder" else "Collapse folder",
                                    tint = CyberCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (folder == "/") "root /" else "$folder/",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TagBadge(
                                    text = if (folderFiles.isEmpty()) "empty" else "${folderFiles.size}",
                                    color = if (folderFiles.isEmpty()) TextMuted else CyberCyan,
                                    containerColor = if (folderFiles.isEmpty()) SlateElevated else CyberCyanDim.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }

                    if (!isCollapsed) {
                        items(folderFiles, key = { it.id }) { file ->
                            val isSelected = file.id == state.selectedFile?.id
                            val fileName = file.path.substringAfterLast('/')
                            val lineCount = file.content.count { it == '\n' } + 1
                            val langAccent = languageAccentColor(file.language)
                            val verCount = state.fileVersions.count { it.path == file.path }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) CyberCyanDim.copy(alpha = 0.45f) else SlateElevated.copy(alpha = 0.45f))
                                    .border(
                                        1.dp,
                                        if (isSelected) CyberCyan.copy(alpha = 0.55f) else HairlineBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onSelectFile(file) }
                                    .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                                    .testTag("explorer_file_${file.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (file.language in setOf("html", "kotlin", "typescript", "python"))
                                        Icons.Outlined.Code else Icons.Outlined.InsertDriveFile,
                                    contentDescription = null,
                                    tint = langAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                                    Text(
                                        text = fileName,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) TextPrimary else TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${file.language.uppercase()} · $lineCount lines${if (verCount > 0) " · v$verCount" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                IconButton(
                                    onClick = { historyFilePath = file.path },
                                    modifier = Modifier.testTag("explorer_history_${file.id}")
                                ) {
                                    Icon(Icons.Outlined.History, contentDescription = "History for ${file.path}", tint = TextMuted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { renameTarget = file },
                                    modifier = Modifier.testTag("explorer_rename_${file.id}")
                                ) {
                                    Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = "Rename ${file.path}", tint = TextMuted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { deleteTarget = file },
                                    modifier = Modifier.testTag("explorer_delete_${file.id}")
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${file.path}", tint = CrimsonAlert.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }

    if (showNewFileDialog) {
        ExplorerNewFileDialog(
            onDismiss = { showNewFileDialog = false },
            onCreate = { path, initial ->
                showNewFileDialog = false
                onCreateFile(path, initial)
            }
        )
    }

    if (showNewFolderDialog) {
        SimplePathDialog(
            title = "Create Workspace Folder",
            label = "Relative folder path",
            placeholder = "e.g. src/features/auth",
            confirmLabel = "Create Folder",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { path ->
                showNewFolderDialog = false
                onCreateFolder(path)
            }
        )
    }

    renameTarget?.let { target ->
        SimplePathDialog(
            title = "Rename File",
            label = "New relative path",
            placeholder = target.path,
            initialValue = target.path,
            confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { newPath ->
                renameTarget = null
                onRenameFile(target.path, newPath)
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = CarbonSurface,
            title = { Text("Approve File Deletion", color = CrimsonAlert) },
            text = {
                Text(
                    "Permanently delete '${target.path}' from the sandboxed workspace? You can still review previous snapshots in version history only before deletion.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        onDeleteFile(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = ObsidianVoid),
                    modifier = Modifier.height(48.dp).testTag("confirm_delete_file_button")
                ) {
                    Text("Delete File", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    historyFilePath?.let { path ->
        val snaps = remember(state.fileVersions, path) {
            state.fileVersions.filter { it.path == path }.sortedByDescending { it.versionNumber }
        }
        FileVersionHistoryDialog(
            filePath = path,
            versions = snaps,
            onRestore = { snap ->
                historyFilePath = null
                onRestoreVersion(snap)
            },
            onDismiss = { historyFilePath = null }
        )
    }

    if (showDependenciesDialog) {
        DependenciesDialog(
            dependencies = state.detectedDependencies,
            onDismiss = { showDependenciesDialog = false }
        )
    }
}

private fun languageAccentColor(lang: String) = when (lang.lowercase()) {
    "kotlin", "java", "csharp" -> EmeraldPulse
    "html", "css", "javascript", "typescript", "tsx", "jsx" -> CyberCyan
    "python", "rust", "go" -> AmberSignal
    "json", "xml", "yaml", "toml" -> ElectricIndigo
    else -> TextSecondary
}

@Composable
private fun SimplePathDialog(
    title: String,
    label: String,
    placeholder: String,
    confirmLabel: String,
    initialValue: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var path by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        title = { Text(title, color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel", color = TextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = { if (path.isNotBlank()) onConfirm(path.trim()) },
                enabled = path.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                modifier = Modifier.height(48.dp)
            ) {
                Text(confirmLabel)
            }
        }
    )
}

@Composable
private fun ExplorerNewFileDialog(
    onDismiss: () -> Unit,
    onCreate: (path: String, initialContent: String) -> Unit
) {
    var path by remember { mutableStateOf("") }
    var template by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Description, contentDescription = null, tint = CyberCyan)
                Text("New Workspace File", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("Relative path") },
                    placeholder = { Text("e.g. web/index.html or src/Main.kt") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("explorer_dialog_path_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("index.html", "Main.kt", "app.py").forEach { quick ->
                        Surface(
                            onClick = {
                                path = quick
                                template = when (quick) {
                                    "index.html" -> "<!DOCTYPE html>\n<html>\n<head><meta charset=\"UTF-8\"><style>body{background:#0A0D12;color:#E6EDF3;font-family:sans-serif;padding:24px;}</style></head>\n<body><h1>Hello from DevMind AI</h1><p>Edit this file in Code tab to see live updates.</p></body>\n</html>"
                                    "Main.kt" -> "fun main() {\n    println(\"DevMind AI Workspace Ready\")\n}\n"
                                    else -> "def main():\n    print(\"DevMind AI Python Module\")\n\nif __name__ == \"__main__\":\n    main()\n"
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Text(
                                text = quick,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = CyberCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } },
        confirmButton = {
            Button(
                onClick = { if (path.isNotBlank()) onCreate(path.trim(), template) },
                enabled = path.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                modifier = Modifier.testTag("explorer_dialog_create_button")
            ) {
                Text("Create")
            }
        }
    )
}
