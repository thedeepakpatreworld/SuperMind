package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.validation.DevMindInputValidator
import com.example.data.local.AgentTaskEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ModelConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.SkillEntity
import com.example.data.prefs.AppPreferences
import com.example.domain.model.ProviderType
import com.example.domain.model.toCloudCompactInstructions
import com.example.core.firebase.FirebaseAvailability
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = FirebaseAvailability.currentUserOrNull()
    val providers = currentUser?.providerData?.map { p ->
        JSONObject().apply {
            put("providerId", p.providerId)
            put("email", p.email)
        }
    } ?: emptyList()

    val authInfo = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providers))
    }

    val payload = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfo)
    }.toString()

    Log.e("FirestoreError", "Firestore Error: $payload")
    return payload
}

/**
 * Cloud Firestore repository enforcing named database binding, per-user isolation,
 * client-side validation matching firestore.rules, and zero credential exposure.
 */
class CloudSyncRepository(
    private val dbProvider: () -> FirebaseFirestore?
) {
    constructor(db: FirebaseFirestore) : this({ db })

    constructor(context: Context) : this({
        FirebaseAvailability.firestoreOrNull(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    })

    private val auth: FirebaseAuth?
        get() = FirebaseAvailability.authOrNull()

    private fun requireDb(): FirebaseFirestore =
        dbProvider()
            ?: throw IllegalStateException("Firebase is not configured in this build (missing google-services.json).")

    private fun requireUserId(): String =
        auth?.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google to use cloud sync.")

    private fun userDoc(uid: String) = requireDb().collection("users").document(uid)

    // --- Observers ---

    fun observeProfile(): Flow<UserCloudProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap -> snap.toObject(UserCloudProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> unwrapFlowError(uid, OperationType.GET, path, error) }
        )
    }

    fun observeProjects(): Flow<List<ProjectCloudDoc>> = observeSubcollection(
        collectionName = "projects",
        clazz = ProjectCloudDoc::class.java
    )

    fun observeAgentTasks(): Flow<List<AgentTaskCloudDoc>> = observeSubcollection(
        collectionName = "agent_tasks",
        clazz = AgentTaskCloudDoc::class.java
    )

    fun observeProjectVersions(): Flow<List<ProjectVersionCloudDoc>> = observeSubcollection(
        collectionName = "project_versions",
        clazz = ProjectVersionCloudDoc::class.java
    )

    private fun <T> observeSubcollection(collectionName: String, clazz: Class<T>): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName).snapshots()
                .map { snap -> snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> unwrapFlowError(uid, OperationType.LIST, path, error) }
        )
    }

    private fun unwrapFlowError(uid: String, op: OperationType, path: String, error: Throwable) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        if (auth?.currentUser?.uid == uid) {
            handleFirestoreError(fsError ?: error, op, path)
        }
        throw error
    }

    // --- 1. users (profile + preferences + agent config defaults) ---

    suspend fun upsertProfile(
        displayName: String,
        email: String,
        bio: String,
        preferredRole: String,
        prefs: AppPreferences? = null,
        enabledAgentRoles: String = "ARCHITECT,CODER,DEBUGGER,TESTER,REVIEWER"
    ): Result<Unit> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = DevMindInputValidator.validateDisplayName(displayName).getOrThrow()
            val cleanBio = DevMindInputValidator.validateBio(bio).getOrThrow()
            val cleanEmail = email.trim().take(160)
            val cleanRole = preferredRole.trim().ifBlank { "ARCHITECT" }.take(32)
            val ref = userDoc(uid)
            path = ref.path
            val existing = ref.get().await()

            val payload = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "email" to cleanEmail,
                "bio" to cleanBio,
                "preferredRole" to cleanRole,
                "enabledAgentRoles" to enabledAgentRoles.take(240),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (prefs != null) {
                payload["editorFontSizeSp"] = DevMindInputValidator.validateFontSize(prefs.editorFontSizeSp)
                payload["showLineNumbers"] = prefs.showLineNumbers
                payload["autoAnalyzeOnSave"] = prefs.autoAnalyzeOnSave
                payload["streamResponses"] = prefs.streamResponses
                payload["autoScrollTerminal"] = prefs.autoScrollTerminal
                payload["cloudAutoSync"] = prefs.cloudAutoSync
                payload["compactCards"] = prefs.compactCards
                payload["localPcHostLabel"] = prefs.localPcHostLabel.trim().ifBlank { "Workstation PC" }.take(80)
            }

            if (existing.exists()) {
                ref.update(payload).await()
            } else {
                payload["userId"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncPreferencesOnly(prefs: AppPreferences, enabledAgentRoles: String): Result<Unit> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val user = auth?.currentUser
            val ref = userDoc(uid)
            path = ref.path
            val existing = ref.get().await()
            val payload = mutableMapOf<String, Any>(
                "editorFontSizeSp" to DevMindInputValidator.validateFontSize(prefs.editorFontSizeSp),
                "showLineNumbers" to prefs.showLineNumbers,
                "autoAnalyzeOnSave" to prefs.autoAnalyzeOnSave,
                "streamResponses" to prefs.streamResponses,
                "autoScrollTerminal" to prefs.autoScrollTerminal,
                "cloudAutoSync" to prefs.cloudAutoSync,
                "compactCards" to prefs.compactCards,
                "localPcHostLabel" to prefs.localPcHostLabel.trim().ifBlank { "Workstation PC" }.take(80),
                "enabledAgentRoles" to enabledAgentRoles.take(240),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                ref.update(payload).await()
            } else {
                payload["userId"] = uid
                payload["displayName"] = (user?.displayName ?: "Developer").trim().ifBlank { "Developer" }.take(80)
                payload["email"] = user?.email.orEmpty().take(160)
                payload["bio"] = "Autonomous Software Engineer"
                payload["preferredRole"] = "ARCHITECT"
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 2. projects ---

    suspend fun upsertProject(project: ProjectEntity, fileCount: Int, versionCount: Int): Result<Unit> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val cleanName = DevMindInputValidator.validateProjectName(project.name).getOrThrow()
            val safeId = DevMindInputValidator.sanitizeId(project.id)
            val ref = userDoc(uid).collection("projects").document(safeId)
            path = ref.path
            val existing = ref.get().await()
            val fields = mutableMapOf<String, Any>(
                "name" to cleanName,
                "description" to project.description.trim().take(1000),
                "projectType" to project.type.trim().ifBlank { "ANDROID_APP" }.take(40),
                "stack" to project.stack.trim().ifBlank { "Custom Stack" }.take(160),
                "architectureSummary" to project.architectureSummary.take(4000),
                "fileCount" to fileCount.coerceIn(0, 5000),
                "versionCount" to versionCount.coerceIn(0, 10000),
                "offlineCached" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                ref.update(fields).await()
            } else {
                fields["userId"] = uid
                fields["projectKey"] = safeId
                fields["createdAt"] = FieldValue.serverTimestamp()
                ref.set(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> =
        deleteSubdoc("projects", DevMindInputValidator.sanitizeId(projectId))

    // --- 3. conversations ---

    suspend fun upsertConversation(
        projectId: String,
        title: String,
        defaultAgentRole: String,
        messageCount: Int,
        lastMessagePreview: String,
        conversationId: String = ""
    ): Result<Unit> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/conversations"
        return try {
            val uid = requireUserId()
            val safeProjId = DevMindInputValidator.sanitizeId(projectId)
            val safeConvId = if (conversationId.isNotBlank()) {
                DevMindInputValidator.sanitizeId(conversationId).take(128)
            } else {
                "conv_$safeProjId".take(128)
            }
            val ref = userDoc(uid).collection("conversations").document(safeConvId)
            path = ref.path
            val existing = ref.get().await()
            val fields = mutableMapOf<String, Any>(
                "title" to title.trim().ifBlank { "Workspace Chat" }.take(160),
                "defaultAgentRole" to defaultAgentRole.trim().ifBlank { "ARCHITECT" }.take(32),
                "messageCount" to messageCount.coerceIn(0, 50000),
                "lastMessagePreview" to lastMessagePreview.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                ref.update(fields).await()
            } else {
                fields["userId"] = uid
                fields["projectId"] = safeProjId
                fields["createdAt"] = FieldValue.serverTimestamp()
                ref.set(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 4. messages (immutable create-only history) ---

    suspend fun createMessage(message: ChatMessageEntity): Result<Unit> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/messages"
        return try {
            val uid = requireUserId()
            val cleanContent = DevMindInputValidator.validateMessageContent(message.content).getOrThrow()
            val safeId = DevMindInputValidator.sanitizeId(message.id)
            val safeProjId = DevMindInputValidator.sanitizeId(message.projectId)
            val safeConvId = if (message.sessionId.isNotBlank()) {
                DevMindInputValidator.sanitizeId(message.sessionId).take(128)
            } else {
                "conv_$safeProjId".take(128)
            }
            val ref = userDoc(uid).collection("messages").document(safeId)
            path = ref.path
            if (ref.get().await().exists()) return Result.success(Unit)
            val normalizedRole = if (message.role in setOf("user", "model", "system")) message.role else "user"
            ref.set(
                mapOf(
                    "userId" to uid,
                    "conversationId" to safeConvId,
                    "projectId" to safeProjId,
                    "role" to normalizedRole,
                    "agentRole" to message.agentRole.trim().ifBlank { "ARCHITECT" }.take(32),
                    "providerUsed" to message.providerUsed.trim().take(120),
                    "content" to cleanContent,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 5. agent_tasks ---

    suspend fun upsertAgentTask(task: AgentTaskEntity): Result<Unit> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/agent_tasks"
        return try {
            val uid = requireUserId()
            val safeId = DevMindInputValidator.sanitizeId(task.id)
            val safeProjId = DevMindInputValidator.sanitizeId(task.projectId)
            val ref = userDoc(uid).collection("agent_tasks").document(safeId)
            path = ref.path
            val status = DevMindInputValidator.validateTaskStatus(task.status)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "title" to task.title.trim().ifBlank { "Agent Task" }.take(160),
                        "status" to status,
                        "detail" to task.detail.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "projectId" to safeProjId,
                        "agentRole" to task.agentRole.trim().ifBlank { "ARCHITECT" }.take(32),
                        "title" to task.title.trim().ifBlank { "Agent Task" }.take(160),
                        "status" to status,
                        "detail" to task.detail.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 6. skills ---

    suspend fun upsertSkill(skill: SkillEntity): Result<Unit> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/skills"
        return try {
            val uid = requireUserId()
            val (name, category, instructions) = DevMindInputValidator.validateSkill(
                skill.name,
                skill.category,
                skill.toCloudCompactInstructions()
            ).getOrThrow()
            val safeId = DevMindInputValidator.sanitizeId(skill.id)
            val ref = userDoc(uid).collection("skills").document(safeId)
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "name" to name,
                        "category" to category,
                        "description" to skill.description.trim().take(300),
                        "instructions" to instructions,
                        "enabled" to skill.isEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "category" to category,
                        "description" to skill.description.trim().take(300),
                        "instructions" to instructions,
                        "enabled" to skill.isEnabled,
                        "builtIn" to skill.isBuiltIn,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSkill(skillId: String): Result<Unit> =
        deleteSubdoc("skills", DevMindInputValidator.sanitizeId(skillId))

    // --- 7. model_settings (zero secrets / API keys) ---

    suspend fun upsertModelSetting(config: ModelConfigEntity): Result<Unit> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/model_settings"
        return try {
            val uid = requireUserId()
            val allowLocal = ProviderType.fromName(config.providerType) == ProviderType.OLLAMA_LOCAL
            val safeUrl = DevMindInputValidator.validateEndpointUrl(config.endpointUrl, allowLocal).getOrThrow()
            val safeId = DevMindInputValidator.sanitizeId(config.id)
            val ref = userDoc(uid).collection("model_settings").document(safeId)
            path = ref.path
            val existing = ref.get().await()
            val fields = mutableMapOf<String, Any>(
                "providerType" to config.providerType,
                "displayName" to config.displayName.trim().ifBlank { config.id }.take(100),
                "endpointUrl" to safeUrl,
                "modelName" to config.modelName.trim().ifBlank { "default" }.take(120),
                "active" to config.isActive,
                "lastStatus" to config.lastStatus.trim().take(240),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                ref.update(fields).await()
            } else {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                ref.set(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 8. project_versions (immutable history checkpoints) ---

    suspend fun createProjectVersion(version: ProjectVersionEntity): Result<Unit> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/project_versions"
        return try {
            val uid = requireUserId()
            val safeId = DevMindInputValidator.sanitizeId(version.id)
            val safeProjId = DevMindInputValidator.sanitizeId(version.projectId)
            val ref = userDoc(uid).collection("project_versions").document(safeId)
            path = ref.path
            if (ref.get().await().exists()) return Result.success(Unit)
            ref.set(
                mapOf(
                    "userId" to uid,
                    "projectId" to safeProjId,
                    "versionNumber" to version.versionNumber.coerceIn(1, 10000),
                    "summary" to version.summary.trim().ifBlank { "Checkpoint" }.take(1000),
                    "fileCount" to version.fileCount.coerceIn(0, 5000),
                    "changeSource" to version.changeSource.trim().ifBlank { "Manual" }.take(64),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- One-shot fetch helpers for offline cache hydration ---

    suspend fun fetchProfile(): Result<UserCloudProfile?> = fetchDoc("users/${auth?.currentUser?.uid ?: ""}") {
        userDoc(requireUserId()).get().await()
            .toObject(UserCloudProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }

    suspend fun fetchAllProjects(): Result<List<ProjectCloudDoc>> = fetchCollection("projects", ProjectCloudDoc::class.java)
    suspend fun fetchAllMessages(): Result<List<ChatMessageCloudDoc>> = fetchCollection("messages", ChatMessageCloudDoc::class.java)
    suspend fun fetchAllAgentTasks(): Result<List<AgentTaskCloudDoc>> = fetchCollection("agent_tasks", AgentTaskCloudDoc::class.java)
    suspend fun fetchAllSkills(): Result<List<SkillCloudDoc>> = fetchCollection("skills", SkillCloudDoc::class.java)
    suspend fun fetchAllModelSettings(): Result<List<ModelSettingCloudDoc>> = fetchCollection("model_settings", ModelSettingCloudDoc::class.java)
    suspend fun fetchAllProjectVersions(): Result<List<ProjectVersionCloudDoc>> = fetchCollection("project_versions", ProjectVersionCloudDoc::class.java)

    private suspend fun <T> fetchDoc(path: String, block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, path)
        Result.failure(e)
    }

    private suspend fun <T> fetchCollection(collectionName: String, clazz: Class<T>): Result<List<T>> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/$collectionName"
        return try {
            val uid = requireUserId()
            path = "users/$uid/$collectionName"
            val snap = userDoc(uid).collection(collectionName).get().await()
            Result.success(snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteSubdoc(collectionName: String, docId: String): Result<Unit> {
        var path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/$collectionName/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection(collectionName).document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
