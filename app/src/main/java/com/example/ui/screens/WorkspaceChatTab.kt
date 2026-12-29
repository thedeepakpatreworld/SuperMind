package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ChatMessageEntity
import com.example.domain.model.AgentRole
import com.example.domain.model.ChatAttachment
import com.example.domain.model.ChatMode
import com.example.domain.model.GeneratedCodeBlock
import com.example.domain.model.formatAttachmentSize
import com.example.ui.components.AgentBadge
import com.example.ui.components.ChatSessionsBottomSheet
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.TagBadge
import com.example.ui.components.agentRoleColor
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonDim
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState

@Composable
fun WorkspaceChatTab(
    state: DevMindUiState,
    onSelectChatMode: (ChatMode) -> Unit,
    onSelectRole: (AgentRole) -> Unit,
    onCreateSession: () -> Unit,
    onSelectSession: (String) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onAddAttachment: (Uri) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onRetryFailed: () -> Unit,
    onSwitchAlternativeModel: (String) -> Unit,
    onDismissChatError: () -> Unit,
    onRegenerateLast: () -> Unit,
    onStopStreaming: () -> Unit,
    onClearChat: () -> Unit,
    onApplyCodeBlock: (path: String, code: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var pendingApplyBlock by remember { mutableStateOf<GeneratedCodeBlock?>(null) }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    // Zero-permission SAF document & image picker
    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAddAttachment(uri)
        }
    }

    LaunchedEffect(state.messages.size, state.streamingText.length) {
        val total = state.messages.size + if (state.isChatStreaming) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .imePadding()
    ) {
        // Session + Chat Mode + Agent Specialization Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(top = 6.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Active Session Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showSessionsSheet = true },
                    shape = RoundedCornerShape(10.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("open_sessions_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Forum,
                            contentDescription = "Manage chat sessions",
                            tint = CyberCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = state.activeSession?.title ?: "Main Session",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TagBadge(
                            text = "${state.chatSessions.size.coerceAtLeast(1)}",
                            color = CyberCyan,
                            containerColor = CyberCyanDim.copy(alpha = 0.6f)
                        )
                    }
                }

                IconButton(
                    onClick = onCreateSession,
                    modifier = Modifier.testTag("new_chat_session_button")
                ) {
                    Icon(
                        Icons.Outlined.AddComment,
                        contentDescription = "New chat session",
                        tint = CyberCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = { if (state.messages.isNotEmpty()) showClearConfirm = true },
                    enabled = state.messages.isNotEmpty(),
                    modifier = Modifier.testTag("clear_chat_button")
                ) {
                    Icon(
                        Icons.Outlined.DeleteSweep,
                        contentDescription = "Clear conversation",
                        tint = if (state.messages.isNotEmpty()) TextSecondary else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // 6 Chat Modes Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChatMode.entries.forEach { mode ->
                    val selected = state.selectedChatMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectChatMode(mode) },
                        label = {
                            Text(
                                text = mode.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberCyanDim,
                            selectedLabelColor = CyberCyan,
                            containerColor = ObsidianVoid,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = HairlineBorder,
                            selectedBorderColor = CyberCyan.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier.testTag("chat_mode_${mode.name.lowercase()}")
                    )
                }
            }

            // Agent Specialization Chips + Context Window Summary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AgentRole.entries.forEach { role ->
                    val selected = state.selectedAgentRole == role
                    val accent = agentRoleColor(role)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRole(role) },
                        label = {
                            Text(
                                text = role.displayName,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.16f),
                            selectedLabelColor = accent,
                            containerColor = SlateElevated,
                            labelColor = TextMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = HairlineBorder,
                            selectedBorderColor = accent.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.testTag("agent_role_${role.name.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val trimNote = if (state.omittedContextCount > 0) " · ${state.omittedContextCount} old trimmed" else ""
                Text(
                    text = "${state.memories.count { it.isPinned }} mem · ${state.skills.count { it.isEnabled }} skills · ${state.files.size} files$trimNote",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.lastRoutingDecision?.let { "Routed: ${it.selectedModel.displayName.take(20)}" }
                        ?: state.selectedChatMode.displayName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = ElectricIndigo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(color = HairlineBorder)

        // Messages List
        if (state.messages.isEmpty() && !state.isChatStreaming) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                EmptyPanelState(
                    icon = Icons.Outlined.AutoAwesome,
                    title = state.selectedChatMode.displayName,
                    subtitle = state.selectedChatMode.description
                ) {
                    val quickPrompts = remember(state.selectedChatMode, state.selectedAgentRole) {
                        state.selectedChatMode.starterPrompts
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickPrompts.forEach { suggestion ->
                            Surface(
                                onClick = { onSendPrompt(suggestion) },
                                shape = RoundedCornerShape(10.dp),
                                color = SlateElevated,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyberCyan,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(state.messages, key = { _, msg -> msg.id }) { index, message ->
                    val isLastModel = !state.isChatStreaming &&
                        message.role == "model" &&
                        index == state.messages.lastIndex
                    ChatMessageBubble(
                        message = message,
                        showRegenerate = isLastModel,
                        onRegenerate = onRegenerateLast,
                        onApplyCode = { block -> pendingApplyBlock = block },
                        onCodeCopied = { lang ->
                            Toast.makeText(context, "Copied ${lang.uppercase()} snippet", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                if (state.isChatStreaming) {
                    item(key = "streaming_bubble") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CarbonSurface,
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AgentBadge(state.selectedAgentRole)
                                        Text(
                                            text = state.streamingProvider.ifBlank { "Connecting..." },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyberCyan
                                        )
                                    }
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = CyberCyan
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                if (state.streamingText.isEmpty()) {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                        color = CyberCyan,
                                        trackColor = SlateElevated
                                    )
                                } else {
                                    MarkdownMessageContent(
                                        markdown = state.streamingText,
                                        onApplyCode = null,
                                        onCodeCopied = { lang ->
                                            Toast.makeText(context, "Copied ${lang.uppercase()} snippet", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Inline Error & Retry Banner
        AnimatedVisibility(visible = state.chatErrorMessage != null) {
            state.chatErrorMessage?.let { errText ->
                Surface(
                    color = CrimsonDim,
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("chat_error_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.ErrorOutline,
                                contentDescription = "Chat error",
                                tint = CrimsonAlert,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errText,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (state.lastFailedPrompt != null) {
                                TextButton(
                                    onClick = onRetryFailed,
                                    modifier = Modifier.testTag("chat_retry_button")
                                ) {
                                    Text("Retry", color = CyberCyan, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            IconButton(
                                onClick = onDismissChatError,
                                modifier = Modifier.testTag("dismiss_chat_error_button")
                            ) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Dismiss error",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        if (state.chatFallbackAlternatives.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                state.chatFallbackAlternatives.forEach { alt ->
                                    Surface(
                                        onClick = { onSwitchAlternativeModel(alt.id) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = SlateElevated,
                                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("chat_fallback_${alt.id}")
                                    ) {
                                        Text(
                                            text = "Use ${alt.displayName.take(22)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = CyberCyan,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Streaming Stop Bar
        AnimatedVisibility(visible = state.isChatStreaming) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CarbonSurface)
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Streaming live response…",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyberCyan
                )
                TextButton(
                    onClick = onStopStreaming,
                    modifier = Modifier.testTag("stop_streaming_button")
                ) {
                    Icon(
                        Icons.Outlined.StopCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = CrimsonAlert
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Stop", color = CrimsonAlert)
                }
            }
        }

        // Pending Attachments Preview Row
        AnimatedVisibility(visible = state.pendingAttachments.isNotEmpty() || state.isLoadingAttachment) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CarbonSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.isLoadingAttachment) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = CyberCyan
                    )
                }
                state.pendingAttachments.forEach { att ->
                    AttachmentChip(attachment = att, onRemove = { onRemoveAttachment(att.id) })
                }
            }
        }

        HorizontalDivider(color = HairlineBorder)

        // Prompt Composer Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = {
                    attachmentLauncher.launch(
                        arrayOf("image/*", "text/*", "application/json", "application/xml", "application/pdf")
                    )
                },
                enabled = !state.isChatStreaming && !state.isLoadingAttachment,
                modifier = Modifier.testTag("attach_file_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.AttachFile,
                    contentDescription = "Attach code, document, or image",
                    tint = if (!state.isChatStreaming) CyberCyan else TextMuted
                )
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = "Ask ${state.selectedChatMode.shortLabel} (${state.selectedAgentRole.displayName})…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianVoid,
                    unfocusedContainerColor = ObsidianVoid,
                    focusedBorderColor = CyberCyan,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_prompt_input")
            )

            val canSend = !state.isChatStreaming && (inputText.isNotBlank() || state.pendingAttachments.isNotEmpty())
            Surface(
                onClick = {
                    if (canSend) {
                        val toSend = inputText
                        inputText = ""
                        onSendPrompt(toSend)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                color = if (canSend) CyberCyan else SlateElevated,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_send_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send prompt",
                        tint = if (canSend) ObsidianVoid else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showSessionsSheet) {
        ChatSessionsBottomSheet(
            sessions = state.chatSessions,
            activeSessionId = state.activeSessionId,
            onDismiss = { showSessionsSheet = false },
            onSelectSession = onSelectSession,
            onCreateSession = onCreateSession,
            onRenameSession = onRenameSession,
            onDeleteSession = onDeleteSession
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Clear Conversation?", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
            text = {
                Text(
                    "All messages in '${state.activeSession?.title ?: "this session"}' will be cleared. Other chat sessions stay intact.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearChat()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = ObsidianVoid),
                    modifier = Modifier.testTag("confirm_clear_chat_button")
                ) {
                    Text("Clear")
                }
            }
        )
    }

    pendingApplyBlock?.let { block ->
        ApplyCodeBlockDialog(
            block = block,
            onDismiss = { pendingApplyBlock = null },
            onApply = { targetPath ->
                pendingApplyBlock = null
                onApplyCodeBlock(targetPath, block.code)
            }
        )
    }
}

@Composable
private fun AttachmentChip(
    attachment: ChatAttachment,
    onRemove: () -> Unit
) {
    val icon = when {
        attachment.isImage -> Icons.Outlined.Image
        attachment.isPdf -> Icons.Outlined.PictureAsPdf
        else -> Icons.Outlined.Description
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(15.dp))
            Column {
                Text(
                    text = attachment.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatAttachmentSize(attachment.sizeBytes),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextMuted
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("remove_attachment_${attachment.id}")
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Remove ${attachment.displayName}",
                    tint = TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessageEntity,
    showRegenerate: Boolean,
    onRegenerate: () -> Unit,
    onApplyCode: (GeneratedCodeBlock) -> Unit,
    onCodeCopied: (String) -> Unit
) {
    val isUser = message.role == "user"
    val role = remember(message.agentRole) { AgentRole.fromName(message.agentRole) }
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isUser) CyberCyanDim.copy(alpha = 0.55f) else CarbonSurface,
            border = BorderStroke(
                width = 1.dp,
                color = if (isUser) CyberCyan.copy(alpha = 0.45f) else HairlineBorder
            ),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.88f else 1f)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AgentBadge(role)
                        Text(
                            text = message.providerUsed,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                } else if (message.attachmentSummary.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(13.dp))
                        Text(
                            text = message.attachmentSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                        color = TextPrimary
                    )
                } else {
                    MarkdownMessageContent(
                        markdown = message.content,
                        onApplyCode = onApplyCode,
                        onCodeCopied = onCodeCopied
                    )

                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                clipboard.setText(AnnotatedString(message.content))
                                Toast.makeText(context, "Response copied", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(6.dp),
                            color = SlateElevated,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("copy_message_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy response", tint = TextSecondary, modifier = Modifier.size(13.dp))
                                Text("Copy", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }

                        if (showRegenerate) {
                            Surface(
                                onClick = onRegenerate,
                                shape = RoundedCornerShape(6.dp),
                                color = SlateElevated,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("regenerate_response_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate response", tint = CyberCyan, modifier = Modifier.size(13.dp))
                                    Text("Regenerate", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApplyCodeBlockDialog(
    block: GeneratedCodeBlock,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    var path by remember { mutableStateOf(block.suggestedPath) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Apply Code to Workspace", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TagBadge(text = block.language.uppercase(), color = CyberCyan, containerColor = CyberCyanDim)
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("Target file path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${block.code.lines().size} lines will be saved into this project file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } },
        confirmButton = {
            Button(
                onClick = { if (path.isNotBlank()) onApply(path.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid)
            ) {
                Text("Save to File")
            }
        }
    )
}
