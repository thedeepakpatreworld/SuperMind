package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.Web
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AgentRole
import com.example.domain.model.IssueSeverity
import com.example.domain.model.LogLevel
import com.example.domain.model.ProjectType
import com.example.domain.model.ProviderType
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonDim
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.ElectricIndigoDim
import com.example.ui.theme.EmeraldDim
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

fun projectTypeIcon(type: ProjectType): ImageVector = when (type) {
    ProjectType.ANDROID_APP -> Icons.Outlined.Android
    ProjectType.WEBSITE -> Icons.Outlined.Language
    ProjectType.WEB_APP -> Icons.Outlined.Web
    ProjectType.GAME_2D -> Icons.Outlined.SportsEsports
    ProjectType.GAME_3D -> Icons.Outlined.ViewInAr
    ProjectType.UNITY -> Icons.Outlined.Widgets
    ProjectType.UNREAL -> Icons.Outlined.Memory
    ProjectType.AI_APP -> Icons.Outlined.AutoAwesome
    ProjectType.AI_AGENT -> Icons.Outlined.SmartToy
    ProjectType.DESKTOP_APP -> Icons.Outlined.DesktopWindows
    ProjectType.VR_AR -> Icons.Outlined.ViewInAr
    ProjectType.BACKEND_SYSTEM -> Icons.Outlined.Cloud
    ProjectType.API_SERVICE -> Icons.Outlined.Api
    ProjectType.AUTOMATION_TOOL -> Icons.Outlined.Build
}

fun projectTypeAccent(type: ProjectType): Color = when (type.category) {
    "Mobile" -> EmeraldPulse
    "Web" -> CyberCyan
    "Games" -> ElectricIndigo
    "AI" -> CyberCyan
    "Spatial" -> ElectricIndigo
    "Cloud" -> AmberSignal
    "Native" -> TextSecondary
    else -> AmberSignal
}

fun agentRoleColor(role: AgentRole): Color = when (role) {
    AgentRole.ARCHITECT -> CyberCyan
    AgentRole.CODER -> EmeraldPulse
    AgentRole.DEBUGGER -> CrimsonAlert
    AgentRole.TESTER -> AmberSignal
    AgentRole.REVIEWER -> ElectricIndigo
}

fun logLevelColor(level: LogLevel): Color = when (level) {
    LogLevel.INFO -> TextSecondary
    LogLevel.SUCCESS -> EmeraldPulse
    LogLevel.WARN -> AmberSignal
    LogLevel.ERROR -> CrimsonAlert
    LogLevel.AGENT -> CyberCyan
    LogLevel.CMD -> ElectricIndigo
}

fun severityColors(severity: IssueSeverity): Pair<Color, Color> = when (severity) {
    IssueSeverity.ERROR -> CrimsonAlert to CrimsonDim
    IssueSeverity.WARNING -> AmberSignal to AmberDim
    IssueSeverity.INFO -> CyberCyan to CyberCyanDim
}

@Composable
fun IdeCard(
    modifier: Modifier = Modifier,
    borderColor: Color = HairlineBorder,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .then(
                if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        content = content
    )
}

@Composable
fun StatusPill(
    text: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    backgroundColor: Color = SlateElevated,
    borderColor: Color = HairlineBorder
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TagBadge(
    text: String,
    color: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun ProviderPill(
    providerType: ProviderType,
    modelLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dot = when (providerType) {
        ProviderType.FIREBASE_GEMINI -> CyberCyan
        ProviderType.OLLAMA_LOCAL -> EmeraldPulse
        ProviderType.CUSTOM_BACKEND -> ElectricIndigo
    }
    StatusPill(
        text = "${providerType.badge} · $modelLabel",
        dotColor = dot,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    )
}

@Composable
fun EmptyPanelState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(CyberCyanDim.copy(alpha = 0.45f))
                .border(1.dp, CyberCyan.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CyberCyan,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}

@Composable
fun AgentBadge(role: AgentRole, modifier: Modifier = Modifier) {
    val accent = agentRoleColor(role)
    val bg = when (role) {
        AgentRole.ARCHITECT -> CyberCyanDim
        AgentRole.CODER -> EmeraldDim
        AgentRole.DEBUGGER -> CrimsonDim
        AgentRole.TESTER -> AmberDim
        AgentRole.REVIEWER -> ElectricIndigoDim
    }
    TagBadge(text = role.badge, color = accent, containerColor = bg, modifier = modifier)
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}
