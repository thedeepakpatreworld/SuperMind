package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AgentRole
import com.example.domain.model.ProjectType
import com.example.domain.model.ProviderType
import com.example.ui.components.AgentBadge
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.IdeCard
import com.example.ui.components.ProviderPill
import com.example.ui.components.QuickActionTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTile
import com.example.ui.components.StatusPill
import com.example.ui.components.TagBadge
import com.example.ui.components.agentRoleColor
import com.example.ui.components.projectTypeAccent
import com.example.ui.components.projectTypeIcon
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AppRoute
import com.example.ui.viewmodel.DevMindUiState
import com.example.ui.viewmodel.WorkspaceTab
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun DashboardScreen(
    state: DevMindUiState,
    onNavigate: (AppRoute) -> Unit,
    onOpenProject: (String, WorkspaceTab) -> Unit,
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val user = com.example.core.firebase.FirebaseAvailability.currentUserOrNull()
    val displayName = state.cloudProfile?.displayName?.ifBlank { null }
        ?: user?.displayName?.substringBefore(" ")
        ?: "Engineer"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting Header with Avatar & Active Model
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_devmind_avatar_1798496224308)
                } else null
                AsyncImage(
                    model = user?.photoUrl ?: R.drawable.img_devmind_avatar_1798496224308,
                    contentDescription = "User profile avatar",
                    placeholder = previewPainter,
                    error = painterResource(R.drawable.img_devmind_avatar_1798496224308),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, CyberCyan.copy(alpha = 0.55f), CircleShape)
                        .clickable { onNavigate(AppRoute.UserProfile) }
                        .testTag("dashboard_avatar_button")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome back, $displayName",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${state.skills.count { it.isEnabled }} skills active · ${state.cloudProjects.size} cloud · ${if (state.isOnline) "Online" else "Offline"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                state.activeModelConfig?.let { cfg ->
                    ProviderPill(
                        providerType = ProviderType.fromName(cfg.providerType),
                        modelLabel = cfg.modelName.substringAfterLast('/').take(12),
                        onClick = { onNavigate(AppRoute.AiModelSettings) },
                        modifier = Modifier.testTag("dashboard_provider_pill")
                    )
                }
            }
        }

        // Hero Banner: Create New Project + AI Chat
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_devmind_hero_1798495562023)
                } else null
                AsyncImage(
                    model = R.drawable.img_devmind_hero_1798495562023,
                    contentDescription = "DevMind AI hero banner",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 8.5f)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    ObsidianVoid.copy(alpha = 0.95f),
                                    ObsidianVoid.copy(alpha = 0.78f),
                                    ObsidianVoid.copy(alpha = 0.35f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier.matchParentSize().padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    TagBadge("AUTONOMOUS WORKSPACE", CyberCyan, CyberCyanDim.copy(alpha = 0.85f))
                    Column {
                        Text("Build software with AI agents", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "14 platform blueprints, hybrid Ollama + Gemini Cloud AI, live preview & ZIP export.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onNavigate(AppRoute.NewProject()) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("dashboard_create_project_button")
                            ) {
                                Icon(Icons.Outlined.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New Project", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onOpenChat,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("dashboard_ai_chat_button")
                            ) {
                                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = CyberCyan)
                                Spacer(Modifier.width(6.dp))
                                Text("AI Chat", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // Live Universal Builder Banner (shown when active)
        if (state.universalBuilder.buildStatus.isActive()) {
            item {
                val ub = state.universalBuilder
                IdeCard(
                    borderColor = CyberCyan.copy(alpha = 0.6f),
                    onClick = { onNavigate(AppRoute.AgentActivity) },
                    modifier = Modifier.testTag("dashboard_universal_live_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ub.projectName.ifBlank { "Universal Builder Active" },
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusPill(text = ub.buildStatus.label.uppercase(), dotColor = CyberCyan)
                        }
                        Text(
                            text = ub.currentStage?.let { "Stage ${it.order}/14 · ${it.label}" } ?: ub.statusMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LinearProgressIndicator(
                            progress = { ub.stageFraction },
                            color = CyberCyan,
                            trackColor = HairlineBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }

        // Project Statistics Grid (Real DB telemetry)
        item {
            SectionHeader("Project Statistics", "Live workspace metrics across local & cloud stores")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile(
                        label = "Projects",
                        value = state.projects.size.toString(),
                        accent = CyberCyan,
                        icon = Icons.Outlined.FolderOpen,
                        onClick = { onNavigate(AppRoute.MyProjects) },
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Source Files",
                        value = state.allFiles.size.toString(),
                        accent = EmeraldPulse,
                        icon = Icons.Outlined.Code,
                        onClick = {
                            if (state.activeProject != null) onOpenProject(state.activeProject.id, WorkspaceTab.FILES)
                            else onNavigate(AppRoute.NewProject())
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile(
                        label = "Lines of Code",
                        value = state.totalLinesAcrossProjects.toString(),
                        accent = ElectricIndigo,
                        icon = Icons.Outlined.Terminal,
                        onClick = {
                            if (state.activeProject != null) onOpenProject(state.activeProject.id, WorkspaceTab.CODE)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "AI Messages",
                        value = state.totalMessageCount.toString(),
                        accent = AmberSignal,
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = onOpenChat,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions Grid
        item {
            SectionHeader("Quick Actions", "Jump directly to core IDE & connection tools")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickActionTile("Local PC", Icons.Outlined.Computer, EmeraldPulse, { onNavigate(AppRoute.LocalPcConnection) }, Modifier.weight(1f), "qa_local_pc")
                    QuickActionTile("Cloud Sync", Icons.Outlined.Cloud, CyberCyan, { onNavigate(AppRoute.CloudSettings) }, Modifier.weight(1f), "qa_cloud")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickActionTile("Skills", Icons.Outlined.Psychology, ElectricIndigo, { onNavigate(AppRoute.SkillsLibrary) }, Modifier.weight(1f), "qa_skills")
                    QuickActionTile("History", Icons.Outlined.History, AmberSignal, { onNavigate(AppRoute.ProjectHistory) }, Modifier.weight(1f), "qa_history")
                }
            }
        }

        // Active Agents Carousel
        item {
            SectionHeader(
                title = "Active Agents",
                subtitle = if (state.isAutonomousBuilding) state.activeBuildStatus else "5 specialized roles ready",
                trailing = {
                    TextButton(onClick = { onNavigate(AppRoute.AgentActivity) }) {
                        Text("Activity", color = CyberCyan)
                    }
                }
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AgentRole.entries.forEach { role ->
                    val accent = agentRoleColor(role)
                    val activeStep = state.autonomousSteps.firstOrNull { it.role == role }
                    IdeCard(
                        borderColor = if (activeStep?.state?.name == "RUNNING") accent.copy(alpha = 0.8f) else HairlineBorder,
                        onClick = { onNavigate(AppRoute.AgentActivity) },
                        modifier = Modifier.width(152.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AgentBadge(role)
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (activeStep?.state?.name == "RUNNING") accent else EmeraldPulse.copy(alpha = 0.7f))
                                )
                            }
                            Text(role.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                text = activeStep?.detail?.ifBlank { role.description } ?: role.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Recent Projects
        item {
            SectionHeader(
                title = "Recent Projects",
                subtitle = "${state.projects.size} local workspace(s)",
                trailing = {
                    TextButton(onClick = { onNavigate(AppRoute.MyProjects) }) {
                        Text("See All", color = CyberCyan)
                    }
                }
            )
        }

        if (state.projects.isEmpty()) {
            item {
                IdeCard {
                    EmptyPanelState(
                        icon = Icons.Outlined.Add,
                        title = "No Projects Created",
                        subtitle = "Tap New Project above to pick from 14 target platforms and launch autonomous generation."
                    )
                }
            }
        } else {
            items(state.projects.take(3), key = { it.id }) { proj ->
                val type = ProjectType.fromName(proj.type)
                val accent = projectTypeAccent(type)
                val filesCount = state.fileCountByProject[proj.id] ?: 0
                IdeCard(
                    onClick = { onOpenProject(proj.id, WorkspaceTab.CODE) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(projectTypeIcon(type), contentDescription = type.displayName, tint = accent, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(proj.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${type.shortLabel} · $filesCount files · ${proj.stack}", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Open", tint = CyberCyan, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
