package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserCloudProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val bio: String = "",
    val preferredRole: String = "ARCHITECT",
    val editorFontSizeSp: Int = 13,
    val showLineNumbers: Boolean = true,
    val autoAnalyzeOnSave: Boolean = true,
    val streamResponses: Boolean = true,
    val autoScrollTerminal: Boolean = true,
    val cloudAutoSync: Boolean = true,
    val compactCards: Boolean = false,
    val localPcHostLabel: String = "Workstation PC",
    val enabledAgentRoles: String = "ARCHITECT,CODER,DEBUGGER,TESTER,REVIEWER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectCloudDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectKey: String = "",
    val name: String = "",
    val description: String = "",
    val projectType: String = "ANDROID_APP",
    val stack: String = "",
    val architectureSummary: String = "",
    val fileCount: Int = 0,
    val versionCount: Int = 0,
    val offlineCached: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationCloudDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val title: String = "",
    val defaultAgentRole: String = "ARCHITECT",
    val messageCount: Int = 0,
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageCloudDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val projectId: String = "",
    val role: String = "user",
    val agentRole: String = "ARCHITECT",
    val providerUsed: String = "",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgentTaskCloudDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val agentRole: String = "ARCHITECT",
    val title: String = "",
    val status: String = "PENDING",
    val detail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SkillCloudDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "General",
    val description: String = "",
    val instructions: String = "",
    val enabled: Boolean = false,
    val builtIn: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModelSettingCloudDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val providerType: String = "FIREBASE_GEMINI",
    val displayName: String = "",
    val endpointUrl: String = "",
    val modelName: String = "",
    val active: Boolean = false,
    val lastStatus: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectVersionCloudDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val versionNumber: Int = 1,
    val summary: String = "",
    val fileCount: Int = 0,
    val changeSource: String = "Manual",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SyncSummary(
    val pushed: Int = 0,
    val pulled: Int = 0,
    val failed: Int = 0,
    val timestampMs: Long = System.currentTimeMillis()
)
