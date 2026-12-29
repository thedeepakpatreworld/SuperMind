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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.LogLevel
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.IdeCard
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TagBadge
import com.example.ui.components.logLevelColor
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectHistoryScreen(
    state: DevMindUiState,
    onBack: () -> Unit,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf<LogLevel?>(null) }
    val projectNames = remember(state.projects) { state.projects.associate { it.id to it.name } }
    val dateFormat = remember { SimpleDateFormat("MMM d · HH:mm:ss", Locale.US) }

    val filtered = remember(state.recentAllLogs, selectedFilter) {
        if (selectedFilter == null) state.recentAllLogs
        else state.recentAllLogs.filter { LogLevel.fromName(it.level) == selectedFilter }
    }

    Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
        SubScreenTopBar(
            title = "Project History",
            subtitle = "${filtered.size} event(s) logged across workspaces",
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { selectedFilter = null },
                label = { Text("All", style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CyberCyanDim,
                    selectedLabelColor = CyberCyan,
                    containerColor = SlateElevated,
                    labelColor = TextSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedFilter == null,
                    borderColor = HairlineBorder,
                    selectedBorderColor = CyberCyan.copy(alpha = 0.6f)
                )
            )
            LogLevel.entries.forEach { lvl ->
                val selected = selectedFilter == lvl
                val accent = logLevelColor(lvl)
                FilterChip(
                    selected = selected,
                    onClick = { selectedFilter = if (selected) null else lvl },
                    label = { Text(lvl.prefix, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.18f),
                        selectedLabelColor = accent,
                        containerColor = SlateElevated,
                        labelColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = HairlineBorder,
                        selectedBorderColor = accent.copy(alpha = 0.6f)
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyPanelState(
                icon = Icons.Outlined.History,
                title = "No Events Recorded",
                subtitle = "Project actions, agent runs, saves, and static scans appear here automatically."
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { log ->
                    val level = LogLevel.fromName(log.level)
                    val color = logLevelColor(level)
                    val projName = projectNames[log.projectId]
                    IdeCard(
                        onClick = if (projName != null) ({ onOpenProject(log.projectId) }) else null
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    TagBadge(level.prefix, color, color.copy(alpha = 0.14f))
                                    Text(
                                        text = log.source,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary
                                    )
                                    if (projName != null) {
                                        Text(
                                            text = "· $projName",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyberCyan
                                        )
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = dateFormat.format(Date(log.timestamp)),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = TextMuted
                                )
                            }
                            Text(
                                text = log.message,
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
}
