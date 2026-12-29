package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.SkillEntity
import com.example.domain.model.structuredSections
import com.example.domain.model.toExportMarkdown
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
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillDetailDialog(
    skill: SkillEntity,
    autoMatchReason: String?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onExportJson: (SkillEntity) -> Unit,
    onExportMarkdown: (SkillEntity) -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(skill.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TagBadge(skill.category.uppercase(), CyberCyan, CyberCyanDim.copy(alpha = 0.55f))
                    TagBadge("v${skill.version}", TextSecondary, SlateElevated)
                    TagBadge(
                        text = if (skill.isBuiltIn) "BUILT-IN" else "CUSTOM",
                        color = if (skill.isBuiltIn) ElectricIndigo else EmeraldPulse,
                        containerColor = (if (skill.isBuiltIn) ElectricIndigo else EmeraldPulse).copy(alpha = 0.14f)
                    )
                    if (!autoMatchReason.isNullOrBlank()) {
                        TagBadge("AUTO · $autoMatchReason", EmeraldPulse, EmeraldPulse.copy(alpha = 0.14f))
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(skill.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)

                if (skill.matchedProjectTypes.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Auto-loads for: ${skill.matchedProjectTypes}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = EmeraldPulse
                        )
                    }
                }

                skill.structuredSections().forEach { (sectionTitle, body) ->
                    if (body.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = sectionTitle.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = CyberCyan
                                )
                                Text(
                                    text = body.trim(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                if (skill.structuredSections().all { it.second.isBlank() } && skill.instructions.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SlateElevated,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("INSTRUCTIONS", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                            Text(skill.instructions, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(skill.toExportMarkdown()))
                            Toast.makeText(context, "Copied Markdown skill", Toast.LENGTH_SHORT).show()
                        },
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy MD", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = { onExportJson(skill) },
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null, tint = ElectricIndigo, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JSON", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = { onExportMarkdown(skill) },
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("MD", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        },
        confirmButton = {
            Button(
                onClick = onEdit,
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                modifier = Modifier.testTag("detail_edit_skill_button")
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Edit")
            }
        }
    )
}

@Composable
fun StructuredSkillEditorDialog(
    existingSkill: SkillEntity? = null,
    onDismiss: () -> Unit,
    onSave: (SkillEntity) -> Unit
) {
    val isEditing = existingSkill != null
    var name by remember { mutableStateOf(existingSkill?.name.orEmpty()) }
    var category by remember { mutableStateOf(existingSkill?.category ?: "Custom") }
    var version by remember { mutableStateOf(existingSkill?.version ?: "1.0.0") }
    var description by remember { mutableStateOf(existingSkill?.description.orEmpty()) }
    var matchedTypes by remember { mutableStateOf(existingSkill?.matchedProjectTypes.orEmpty()) }
    var keywords by remember { mutableStateOf(existingSkill?.keywords.orEmpty()) }

    var role by remember { mutableStateOf(existingSkill?.roleAndExpertise.orEmpty()) }
    var tech by remember { mutableStateOf(existingSkill?.technologyKnowledge.orEmpty()) }
    var arch by remember { mutableStateOf(existingSkill?.architectureGuidelines.orEmpty()) }
    var workflow by remember { mutableStateOf(existingSkill?.developmentWorkflow.orEmpty()) }
    var standards by remember { mutableStateOf(existingSkill?.codingStandards.orEmpty()) }
    var bestPractices by remember { mutableStateOf(existingSkill?.bestPractices.orEmpty()) }
    var testing by remember { mutableStateOf(existingSkill?.testingProcedures.orEmpty()) }
    var debugging by remember { mutableStateOf(existingSkill?.debuggingProcedures.orEmpty()) }
    var mistakes by remember { mutableStateOf(existingSkill?.commonMistakes.orEmpty()) }
    var checklist by remember { mutableStateOf(existingSkill?.qualityChecklist.orEmpty()) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = ObsidianVoid,
        unfocusedContainerColor = ObsidianVoid,
        focusedBorderColor = CyberCyan,
        unfocusedBorderColor = HairlineBorder,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    val canSave = name.isNotBlank() && (
        role.isNotBlank() || arch.isNotBlank() || bestPractices.isNotBlank() || existingSkill?.instructions?.isNotBlank() == true
        )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isEditing) "Edit Developer Skill" else "Create Structured Skill",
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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Skill name") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("skill_name_input"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text("Version") }, singleLine = true, colors = fieldColors, modifier = Modifier.width(96.dp))
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Short description") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = matchedTypes,
                    onValueChange = { matchedTypes = it },
                    label = { Text("Auto-load Project Types (comma-sep)") },
                    placeholder = { Text("ANDROID_APP,WEB_APP,BACKEND_SYSTEM") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text("Trigger Keywords (comma-sep)") },
                    placeholder = { Text("kotlin,compose,performance,auth") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(4.dp))
                Text("10-SECTION STRUCTURED SPECIFICATION", style = MaterialTheme.typography.labelSmall, color = CyberCyan)

                SkillSectionField("1. Role and Expertise", role, { role = it }, fieldColors)
                SkillSectionField("2. Technology Knowledge", tech, { tech = it }, fieldColors)
                SkillSectionField("3. Architecture Guidelines", arch, { arch = it }, fieldColors)
                SkillSectionField("4. Development Workflow", workflow, { workflow = it }, fieldColors)
                SkillSectionField("5. Coding Standards", standards, { standards = it }, fieldColors)
                SkillSectionField("6. Best Practices", bestPractices, { bestPractices = it }, fieldColors)
                SkillSectionField("7. Testing Procedures", testing, { testing = it }, fieldColors)
                SkillSectionField("8. Debugging Procedures", debugging, { debugging = it }, fieldColors)
                SkillSectionField("9. Common Mistakes", mistakes, { mistakes = it }, fieldColors)
                SkillSectionField("10. Quality Checklist", checklist, { checklist = it }, fieldColors)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val summary = listOf(role, arch, bestPractices)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .take(1950)
                        .ifBlank { existingSkill?.instructions.orEmpty().ifBlank { "Custom instructions for ${name.trim()}." } }
                    val updated = SkillEntity(
                        id = existingSkill?.id ?: "skill_custom_${UUID.randomUUID().toString().take(8)}",
                        name = name.trim(),
                        category = category.trim().ifBlank { "Custom" },
                        description = description.trim().ifBlank { "Custom reusable developer skill." },
                        instructions = summary,
                        isEnabled = existingSkill?.isEnabled ?: true,
                        isBuiltIn = existingSkill?.isBuiltIn ?: false,
                        updatedAt = System.currentTimeMillis(),
                        roleAndExpertise = role.trim(),
                        technologyKnowledge = tech.trim(),
                        architectureGuidelines = arch.trim(),
                        developmentWorkflow = workflow.trim(),
                        codingStandards = standards.trim(),
                        bestPractices = bestPractices.trim(),
                        testingProcedures = testing.trim(),
                        debuggingProcedures = debugging.trim(),
                        commonMistakes = mistakes.trim(),
                        qualityChecklist = checklist.trim(),
                        matchedProjectTypes = matchedTypes.trim(),
                        keywords = keywords.trim(),
                        version = version.trim().ifBlank { "1.0.0" }
                    )
                    onSave(updated)
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                modifier = Modifier.testTag("save_skill_button")
            ) {
                Text(if (isEditing) "Save Changes" else "Create Skill")
            }
        }
    )
}

@Composable
private fun SkillSectionField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    colors: androidx.compose.material3.TextFieldColors
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        minLines = 2,
        maxLines = 5,
        colors = colors,
        modifier = Modifier.fillMaxWidth()
    )
}
