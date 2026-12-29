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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.IdeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingsNavRow
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CarbonSurface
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
fun AppSettingsScreen(
    state: DevMindUiState,
    onOpenUserProfile: () -> Unit,
    onOpenAiModels: () -> Unit,
    onOpenLocalPc: () -> Unit,
    onOpenCloudSettings: () -> Unit,
    onOpenSkillsLibrary: () -> Unit,
    onOpenMemoryVault: () -> Unit,
    onOpenHistory: () -> Unit,
    onUpdateFontSize: (Int) -> Unit,
    onToggleShowLineNumbers: (Boolean) -> Unit,
    onToggleAutoAnalyze: (Boolean) -> Unit,
    onToggleStreamResponses: (Boolean) -> Unit,
    onToggleAutoScrollTerminal: (Boolean) -> Unit,
    onToggleCloudAutoSync: (Boolean) -> Unit,
    onToggleCompactCards: (Boolean) -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = state.preferences

    Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text(
                text = "Hybrid AI engines, IDE editor, cloud sync & profile",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        HorizontalDivider(color = HairlineBorder)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { SectionHeader("Account & Workspace") }

            item {
                SettingsNavRow(
                    icon = Icons.Outlined.Person,
                    title = "User Profile",
                    subtitle = state.cloudProfile?.displayName?.ifBlank { "Google Account" } ?: "Manage identity & agent defaults",
                    accent = CyberCyan,
                    onClick = onOpenUserProfile,
                    testTag = "settings_nav_profile"
                )
            }
            item {
                SettingsNavRow(
                    icon = Icons.Outlined.Tune,
                    title = "AI Model Settings",
                    subtitle = state.activeModelConfig?.displayName ?: "Choose Cloud or Local model",
                    accent = CyberCyan,
                    badge = state.activeModelConfig?.modelName?.take(14),
                    onClick = onOpenAiModels,
                    testTag = "settings_nav_models"
                )
            }
            item {
                SettingsNavRow(
                    icon = Icons.Outlined.Computer,
                    title = "Local PC Connection",
                    subtitle = "${prefs.localPcHostLabel} · Ollama bridge",
                    accent = EmeraldPulse,
                    onClick = onOpenLocalPc,
                    testTag = "settings_nav_local_pc"
                )
            }
            item {
                SettingsNavRow(
                    icon = Icons.Outlined.CloudSync,
                    title = "Cloud Settings",
                    subtitle = if (state.isOnline) "Online · ${state.pendingSyncCount} queued" else "Offline cache active · ${state.pendingSyncCount} queued",
                    accent = ElectricIndigo,
                    badge = "${state.cloudProjects.size} SYNC",
                    onClick = onOpenCloudSettings,
                    testTag = "settings_nav_cloud"
                )
            }

            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader("Intelligence & History")
            }
            item {
                SettingsNavRow(
                    icon = Icons.Outlined.Extension,
                    title = "Skills Library",
                    subtitle = "${state.skills.count { it.isEnabled }} active instruction packs",
                    accent = ElectricIndigo,
                    onClick = onOpenSkillsLibrary,
                    testTag = "settings_nav_skills"
                )
            }
            item {
                SettingsNavRow(
                    icon = Icons.Outlined.Memory,
                    title = "Project Memory Vault",
                    subtitle = "${state.memories.count { it.isPinned }} pinned constraints for active project",
                    accent = AmberSignal,
                    onClick = onOpenMemoryVault,
                    testTag = "settings_nav_memory"
                )
            }
            item {
                SettingsNavRow(
                    icon = Icons.Outlined.History,
                    title = "Project History",
                    subtitle = "${state.recentAllLogs.size} total events recorded",
                    accent = CyberCyan,
                    onClick = onOpenHistory,
                    testTag = "settings_nav_history"
                )
            }

            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader("IDE Preferences")
            }

            item {
                IdeCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Font size stepper
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Code Editor Font Size", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("Live JetBrains Mono scale", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onUpdateFontSize(prefs.editorFontSizeSp - 1) },
                                    enabled = prefs.editorFontSizeSp > 10,
                                    modifier = Modifier.testTag("settings_font_minus")
                                ) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "Decrease font size", tint = CyberCyan)
                                }
                                Text(
                                    text = "${prefs.editorFontSizeSp}sp",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = TextPrimary
                                )
                                IconButton(
                                    onClick = { onUpdateFontSize(prefs.editorFontSizeSp + 1) },
                                    enabled = prefs.editorFontSizeSp < 20,
                                    modifier = Modifier.testTag("settings_font_plus")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Increase font size", tint = CyberCyan)
                                }
                            }
                        }

                        HorizontalDivider(color = HairlineBorder)
                        PreferenceToggleRow(
                            title = "Show Line Numbers",
                            subtitle = "Display gutter index in Code Editor",
                            checked = prefs.showLineNumbers,
                            onCheckedChange = onToggleShowLineNumbers
                        )
                        HorizontalDivider(color = HairlineBorder)
                        PreferenceToggleRow(
                            title = "Auto-Analyze on Save",
                            subtitle = "Run static bug & secret scanner after saving",
                            checked = prefs.autoAnalyzeOnSave,
                            onCheckedChange = onToggleAutoAnalyze
                        )
                        HorizontalDivider(color = HairlineBorder)
                        PreferenceToggleRow(
                            title = "Stream AI Responses",
                            subtitle = "Show incremental tokens as agents respond",
                            checked = prefs.streamResponses,
                            onCheckedChange = onToggleStreamResponses
                        )
                        HorizontalDivider(color = HairlineBorder)
                        PreferenceToggleRow(
                            title = "Auto-Scroll Terminal",
                            subtitle = "Follow latest execution logs automatically",
                            checked = prefs.autoScrollTerminal,
                            onCheckedChange = onToggleAutoScrollTerminal
                        )
                        HorizontalDivider(color = HairlineBorder)
                        PreferenceToggleRow(
                            title = "Cloud Auto-Sync",
                            subtitle = "Back up project snapshots to Firestore",
                            checked = prefs.cloudAutoSync,
                            onCheckedChange = onToggleCloudAutoSync
                        )
                        HorizontalDivider(color = HairlineBorder)
                        PreferenceToggleRow(
                            title = "Compact Project Cards",
                            subtitle = "Denser layout for large repositories",
                            checked = prefs.compactCards,
                            onCheckedChange = onToggleCompactCards
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onReplayOnboarding,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth().testTag("settings_replay_onboarding_button")
                ) {
                    Icon(Icons.Outlined.Replay, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Replay Onboarding Tour", color = TextPrimary)
                }
            }

            item {
                Text(
                    text = "DevMind AI v1.0 · Hybrid Autonomous IDE",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = TextMuted,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = CyberCyan
            )
        )
    }
}
