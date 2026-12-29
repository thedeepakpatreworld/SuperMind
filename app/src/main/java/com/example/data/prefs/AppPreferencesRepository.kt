package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.devMindDataStore: DataStore<Preferences> by preferencesDataStore(name = "devmind_settings")

data class AppPreferences(
    val onboardingCompleted: Boolean = false,
    val editorFontSizeSp: Int = 13,
    val autoAnalyzeOnSave: Boolean = true,
    val streamResponses: Boolean = true,
    val autoScrollTerminal: Boolean = true,
    val cloudAutoSync: Boolean = true,
    val showLineNumbers: Boolean = true,
    val compactCards: Boolean = false,
    val localPcHostLabel: String = "Workstation PC",
    val autoRouteModels: Boolean = true,
    val routingPolicy: String = "FREE_FIRST",
    val autoLoadSkills: Boolean = true,
    val sandboxRunnerUrl: String = "",
    val sandboxCpuLimit: Int = 1,
    val sandboxMemoryMb: Int = 512,
    val sandboxTimeoutSec: Int = 30,
    val sandboxAllowNetwork: Boolean = false,
    val pcAgentUrl: String = "",
    val pcAgentDeviceId: String = ""
)

class AppPreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val FONT_SIZE = intPreferencesKey("editor_font_size")
        val AUTO_ANALYZE = booleanPreferencesKey("auto_analyze_on_save")
        val STREAM_RESPONSES = booleanPreferencesKey("stream_responses")
        val AUTO_SCROLL_TERM = booleanPreferencesKey("auto_scroll_terminal")
        val CLOUD_AUTO_SYNC = booleanPreferencesKey("cloud_auto_sync")
        val SHOW_LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val COMPACT_CARDS = booleanPreferencesKey("compact_cards")
        val LOCAL_PC_LABEL = stringPreferencesKey("local_pc_host_label")
        val AUTO_ROUTE_MODELS = booleanPreferencesKey("auto_route_models")
        val ROUTING_POLICY = stringPreferencesKey("routing_policy")
        val AUTO_LOAD_SKILLS = booleanPreferencesKey("auto_load_skills")
        val SANDBOX_RUNNER_URL = stringPreferencesKey("sandbox_runner_url")
        val SANDBOX_CPU_LIMIT = intPreferencesKey("sandbox_cpu_limit")
        val SANDBOX_MEMORY_MB = intPreferencesKey("sandbox_memory_mb")
        val SANDBOX_TIMEOUT_SEC = intPreferencesKey("sandbox_timeout_sec")
        val SANDBOX_ALLOW_NETWORK = booleanPreferencesKey("sandbox_allow_network")
        val PC_AGENT_URL = stringPreferencesKey("pc_agent_url")
        val PC_AGENT_DEVICE_ID = stringPreferencesKey("pc_agent_device_id")
    }

    val preferences: Flow<AppPreferences> = context.devMindDataStore.data.map { p ->
        AppPreferences(
            onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
            editorFontSizeSp = p[Keys.FONT_SIZE] ?: 13,
            autoAnalyzeOnSave = p[Keys.AUTO_ANALYZE] ?: true,
            streamResponses = p[Keys.STREAM_RESPONSES] ?: true,
            autoScrollTerminal = p[Keys.AUTO_SCROLL_TERM] ?: true,
            cloudAutoSync = p[Keys.CLOUD_AUTO_SYNC] ?: true,
            showLineNumbers = p[Keys.SHOW_LINE_NUMBERS] ?: true,
            compactCards = p[Keys.COMPACT_CARDS] ?: false,
            localPcHostLabel = p[Keys.LOCAL_PC_LABEL] ?: "Workstation PC",
            autoRouteModels = p[Keys.AUTO_ROUTE_MODELS] ?: true,
            routingPolicy = p[Keys.ROUTING_POLICY] ?: "FREE_FIRST",
            autoLoadSkills = p[Keys.AUTO_LOAD_SKILLS] ?: true,
            sandboxRunnerUrl = p[Keys.SANDBOX_RUNNER_URL] ?: "",
            sandboxCpuLimit = (p[Keys.SANDBOX_CPU_LIMIT] ?: 1).coerceIn(1, 8),
            sandboxMemoryMb = (p[Keys.SANDBOX_MEMORY_MB] ?: 512).coerceIn(64, 16384),
            sandboxTimeoutSec = (p[Keys.SANDBOX_TIMEOUT_SEC] ?: 30).coerceIn(5, 1800),
            sandboxAllowNetwork = p[Keys.SANDBOX_ALLOW_NETWORK] ?: false,
            pcAgentUrl = p[Keys.PC_AGENT_URL] ?: "",
            pcAgentDeviceId = p[Keys.PC_AGENT_DEVICE_ID] ?: ""
        )
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.devMindDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setEditorFontSize(sizeSp: Int) {
        context.devMindDataStore.edit { it[Keys.FONT_SIZE] = sizeSp.coerceIn(10, 20) }
    }

    suspend fun setAutoAnalyzeOnSave(enabled: Boolean) {
        context.devMindDataStore.edit { it[Keys.AUTO_ANALYZE] = enabled }
    }

    suspend fun setStreamResponses(enabled: Boolean) {
        context.devMindDataStore.edit { it[Keys.STREAM_RESPONSES] = enabled }
    }

    suspend fun setAutoScrollTerminal(enabled: Boolean) {
        context.devMindDataStore.edit { it[Keys.AUTO_SCROLL_TERM] = enabled }
    }

    suspend fun setCloudAutoSync(enabled: Boolean) {
        context.devMindDataStore.edit { it[Keys.CLOUD_AUTO_SYNC] = enabled }
    }

    suspend fun setShowLineNumbers(enabled: Boolean) {
        context.devMindDataStore.edit { it[Keys.SHOW_LINE_NUMBERS] = enabled }
    }

    suspend fun setCompactCards(enabled: Boolean) {
        context.devMindDataStore.edit { it[Keys.COMPACT_CARDS] = enabled }
    }

    suspend fun setLocalPcHostLabel(label: String) {
        context.devMindDataStore.edit { it[Keys.LOCAL_PC_LABEL] = label.trim().ifEmpty { "Workstation PC" } }
    }

    suspend fun setAutoRouteModels(enabled: Boolean) {
        context.devMindDataStore.edit { it[Keys.AUTO_ROUTE_MODELS] = enabled }
    }

    suspend fun setRoutingPolicy(policyName: String) {
        context.devMindDataStore.edit { it[Keys.ROUTING_POLICY] = policyName.trim().ifBlank { "FREE_FIRST" } }
    }

    suspend fun setAutoLoadSkills(enabled: Boolean) {
        context.devMindDataStore.edit { it[Keys.AUTO_LOAD_SKILLS] = enabled }
    }

    suspend fun setSandboxRunnerUrl(url: String) {
        context.devMindDataStore.edit { it[Keys.SANDBOX_RUNNER_URL] = url.trim() }
    }

    suspend fun setSandboxLimits(cpuCores: Int, memoryMb: Int, timeoutSec: Int, allowNetwork: Boolean) {
        context.devMindDataStore.edit {
            it[Keys.SANDBOX_CPU_LIMIT] = cpuCores.coerceIn(1, 8)
            it[Keys.SANDBOX_MEMORY_MB] = memoryMb.coerceIn(64, 16384)
            it[Keys.SANDBOX_TIMEOUT_SEC] = timeoutSec.coerceIn(5, 1800)
            it[Keys.SANDBOX_ALLOW_NETWORK] = allowNetwork
        }
    }

    suspend fun setPcAgentUrl(url: String) {
        context.devMindDataStore.edit { it[Keys.PC_AGENT_URL] = url.trim() }
    }

    suspend fun setPcAgentDeviceId(deviceId: String) {
        context.devMindDataStore.edit { it[Keys.PC_AGENT_DEVICE_ID] = deviceId.trim() }
    }

    suspend fun applyRemotePreferences(
        fontSizeSp: Int,
        showLineNumbers: Boolean,
        autoAnalyzeOnSave: Boolean,
        streamResponses: Boolean,
        autoScrollTerminal: Boolean,
        cloudAutoSync: Boolean,
        compactCards: Boolean,
        localPcHostLabel: String
    ) {
        context.devMindDataStore.edit { p ->
            p[Keys.FONT_SIZE] = fontSizeSp.coerceIn(10, 20)
            p[Keys.SHOW_LINE_NUMBERS] = showLineNumbers
            p[Keys.AUTO_ANALYZE] = autoAnalyzeOnSave
            p[Keys.STREAM_RESPONSES] = streamResponses
            p[Keys.AUTO_SCROLL_TERM] = autoScrollTerminal
            p[Keys.CLOUD_AUTO_SYNC] = cloudAutoSync
            p[Keys.COMPACT_CARDS] = compactCards
            p[Keys.LOCAL_PC_LABEL] = localPcHostLabel.trim().ifEmpty { "Workstation PC" }
        }
    }
}
