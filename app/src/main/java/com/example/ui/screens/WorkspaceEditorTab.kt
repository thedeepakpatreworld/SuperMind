package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.SyntaxHighlightedCodeEditor
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState

@Composable
fun WorkspaceEditorTab(
    state: DevMindUiState,
    onOpenFileExplorer: () -> Unit,
    onCreateFile: (path: String, initialContent: String) -> Unit,
    onEditorChanged: (String) -> Unit,
    onSaveFile: () -> Unit,
    onRunStaticCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewFileDialog by remember { mutableStateOf(false) }
    val selectedFile = state.selectedFile

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // IDE Editor Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onOpenFileExplorer,
                modifier = Modifier.testTag("open_file_explorer_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = "Open file explorer",
                    tint = CyberCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = selectedFile?.path ?: "No file open",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (state.isEditorDirty) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(AmberSignal)
                        )
                    }
                }
                if (selectedFile != null) {
                    Text(
                        text = "${selectedFile.language.uppercase()} · ${state.editorBuffer.lines().size} lines · ${state.preferences.editorFontSizeSp}sp",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            IconButton(
                onClick = { showNewFileDialog = true },
                modifier = Modifier.testTag("new_file_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "New file", tint = CyberCyan, modifier = Modifier.size(20.dp))
            }

            IconButton(
                onClick = onRunStaticCheck,
                modifier = Modifier.testTag("editor_analyze_button")
            ) {
                Icon(Icons.Outlined.BugReport, contentDescription = "Run static analysis", tint = AmberSignal, modifier = Modifier.size(20.dp))
            }

            IconButton(
                onClick = onSaveFile,
                enabled = selectedFile != null && state.isEditorDirty,
                modifier = Modifier.testTag("save_file_button")
            ) {
                Icon(
                    Icons.Outlined.Save,
                    contentDescription = "Save file",
                    tint = if (state.isEditorDirty) EmeraldPulse else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        HorizontalDivider(color = HairlineBorder)

        // Code Editor Canvas
        if (selectedFile == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                EmptyPanelState(
                    icon = Icons.Outlined.Description,
                    title = "No Source Files Yet",
                    subtitle = "Create a file manually or switch to Agents to generate a complete modular architecture."
                ) {
                    OutlinedButton(
                        onClick = { showNewFileDialog = true },
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create File", color = TextPrimary)
                    }
                }
            }
        } else {
            SyntaxHighlightedCodeEditor(
                code = state.editorBuffer,
                language = selectedFile.language,
                onCodeChange = onEditorChanged,
                fontSizeSp = state.preferences.editorFontSizeSp,
                showLineNumbers = state.preferences.showLineNumbers,
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showNewFileDialog) {
        CreateFileDialog(
            onDismiss = { showNewFileDialog = false },
            onCreate = { path, content ->
                showNewFileDialog = false
                onCreateFile(path, content)
            }
        )
    }
}

@Composable
private fun CreateFileDialog(
    onDismiss: () -> Unit,
    onCreate: (path: String, initialContent: String) -> Unit
) {
    var path by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Create Source File", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("Relative file path") },
                    placeholder = { Text("e.g., src/main/App.kt or api/routes.py") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_file_path_input")
                )
                Text(
                    text = "Folders are organized automatically from the path.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } },
        confirmButton = {
            Button(
                onClick = { if (path.isNotBlank()) onCreate(path.trim(), "") },
                enabled = path.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                modifier = Modifier.testTag("confirm_new_file_button")
            ) {
                Text("Create")
            }
        }
    )
}
