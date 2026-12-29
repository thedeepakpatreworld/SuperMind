package com.example.domain.model

import com.example.data.local.ModelConfigEntity

/**
 * The 4 supported model categories in DevMind AI Model Management System.
 */
enum class ModelCategory(val displayName: String, val badge: String) {
    CLOUD_AI("Cloud AI Model", "CLOUD"),
    OPEN_WEIGHT("Open-Weight Model", "OPEN"),
    LOCAL_OLLAMA("Local Ollama Model", "LOCAL"),
    FUTURE_CUSTOM("Custom / Future Model", "CUSTOM");

    companion object {
        fun fromName(raw: String): ModelCategory =
            entries.firstOrNull { it.name == raw } ?: CLOUD_AI
    }
}

/**
 * Concrete network adapter protocol used to communicate with a model endpoint.
 */
enum class ProviderAdapter(
    val displayName: String,
    val wireProviderType: ProviderType,
    val defaultEndpoint: String,
    val supportsLocalHttp: Boolean
) {
    FIREBASE_GEMINI(
        displayName = "Firebase AI Logic (Gemini)",
        wireProviderType = ProviderType.FIREBASE_GEMINI,
        defaultEndpoint = "",
        supportsLocalHttp = false
    ),
    OLLAMA_LOCAL(
        displayName = "Ollama REST API",
        wireProviderType = ProviderType.OLLAMA_LOCAL,
        defaultEndpoint = "http://10.0.2.2:11434",
        supportsLocalHttp = true
    ),
    OPENAI_COMPATIBLE(
        displayName = "OpenAI-Compatible API (OpenRouter / Groq / vLLM / LM Studio)",
        wireProviderType = ProviderType.CUSTOM_BACKEND,
        defaultEndpoint = "https://openrouter.ai/api/v1",
        supportsLocalHttp = true
    ),
    CUSTOM_BACKEND(
        displayName = "Custom DevMind Backend",
        wireProviderType = ProviderType.CUSTOM_BACKEND,
        defaultEndpoint = "",
        supportsLocalHttp = true
    );

    companion object {
        fun fromName(raw: String): ProviderAdapter =
            entries.firstOrNull { it.name == raw } ?: CUSTOM_BACKEND
    }
}

enum class ModelAvailabilityState(val label: String) {
    READY("READY"),
    ONLINE("ONLINE"),
    OFFLINE("OFFLINE"),
    UNAVAILABLE("UNAVAILABLE"),
    NEEDS_AUTH("AUTH REQ"),
    NOT_TESTED("UNTESTED");

    fun isUsable(): Boolean = this == READY || this == ONLINE || this == NOT_TESTED

    companion object {
        fun fromName(raw: String): ModelAvailabilityState =
            entries.firstOrNull { it.name == raw } ?: NOT_TESTED
    }
}

enum class RoutingPolicy(val displayName: String, val description: String) {
    FREE_FIRST(
        displayName = "Free-First",
        description = "Prioritize open-weight, local, and free-tier models before any paid options."
    ),
    BALANCED(
        displayName = "Balanced",
        description = "Balance speed, coding quality, cost, and live availability."
    ),
    LOCAL_FIRST(
        displayName = "Local-First",
        description = "Prefer on-PC Ollama models when reachable, falling back to free cloud."
    ),
    MAX_CAPABILITY(
        displayName = "Max Capability",
        description = "Favor largest context window and strongest coding/architecture models."
    );

    companion object {
        fun fromName(raw: String): RoutingPolicy =
            entries.firstOrNull { it.name == raw } ?: FREE_FIRST
    }
}

enum class TaskComplexity(val label: String, val minContextRecommended: Int) {
    LIGHT("Quick Q&A", 4_096),
    STANDARD("Standard Coding", 16_384),
    COMPLEX("Architecture / Multi-File", 32_768)
}

data class RoutingTaskProfile(
    val complexity: TaskComplexity,
    val requiresCoding: Boolean,
    val requiresVision: Boolean,
    val estimatedContextTokens: Int,
    val policy: RoutingPolicy
)

data class DeviceHardwareProfile(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val cpuCores: Int,
    val isLowMemory: Boolean
) {
    val totalRamGb: Double get() = totalRamMb / 1024.0
    val availableRamGb: Double get() = availableRamMb / 1024.0

    fun tierLabel(): String = when {
        totalRamMb >= 10_000 -> "High RAM"
        totalRamMb >= 6_000 -> "Mid RAM"
        else -> "Compact RAM"
    }
}

data class ModelRoutingDecision(
    val selectedModel: ModelConfigEntity,
    val reason: String,
    val score: Int,
    val alternatives: List<ModelConfigEntity>
)

data class ProviderPreset(
    val id: String,
    val displayName: String,
    val category: ModelCategory,
    val adapter: ProviderAdapter,
    val endpointUrl: String,
    val modelName: String,
    val contextWindowTokens: Int,
    val isFreeTier: Boolean,
    val isOpenWeight: Boolean,
    val supportsVision: Boolean,
    val supportsCoding: Boolean,
    val requiresAuth: Boolean,
    val note: String
)

val builtInProviderPresets: List<ProviderPreset> = listOf(
    ProviderPreset(
        id = "preset_openrouter_free",
        displayName = "OpenRouter Free (Open-Weight)",
        category = ModelCategory.OPEN_WEIGHT,
        adapter = ProviderAdapter.OPENAI_COMPATIBLE,
        endpointUrl = "https://openrouter.ai/api/v1",
        modelName = "qwen/qwen-2.5-coder-32b-instruct:free",
        contextWindowTokens = 32_768,
        isFreeTier = true,
        isOpenWeight = true,
        supportsVision = false,
        supportsCoding = true,
        requiresAuth = true,
        note = "Free open-weight coding route via OpenRouter API key stored in Keystore."
    ),
    ProviderPreset(
        id = "preset_groq_free",
        displayName = "Groq Free Tier (Llama 3.3)",
        category = ModelCategory.OPEN_WEIGHT,
        adapter = ProviderAdapter.OPENAI_COMPATIBLE,
        endpointUrl = "https://api.groq.com/openai/v1",
        modelName = "llama-3.3-70b-versatile",
        contextWindowTokens = 131_072,
        isFreeTier = true,
        isOpenWeight = true,
        supportsVision = false,
        supportsCoding = true,
        requiresAuth = true,
        note = "High-speed open-weight inference via OpenAI-compatible HTTPS API."
    ),
    ProviderPreset(
        id = "preset_ollama_pc",
        displayName = "Ollama Workstation (Local)",
        category = ModelCategory.LOCAL_OLLAMA,
        adapter = ProviderAdapter.OLLAMA_LOCAL,
        endpointUrl = "http://10.0.2.2:11434",
        modelName = "qwen2.5-coder:7b",
        contextWindowTokens = 32_768,
        isFreeTier = true,
        isOpenWeight = true,
        supportsVision = false,
        supportsCoding = true,
        requiresAuth = false,
        note = "Runs locally on your PC. Keep bound to loopback or use an authenticated HTTPS tunnel."
    ),
    ProviderPreset(
        id = "preset_lmstudio_local",
        displayName = "LM Studio / vLLM (OpenAI-Compat)",
        category = ModelCategory.LOCAL_OLLAMA,
        adapter = ProviderAdapter.OPENAI_COMPATIBLE,
        endpointUrl = "http://10.0.2.2:1234/v1",
        modelName = "local-model",
        contextWindowTokens = 16_384,
        isFreeTier = true,
        isOpenWeight = true,
        supportsVision = false,
        supportsCoding = true,
        requiresAuth = false,
        note = "Connects to any OpenAI-compatible local inference server on your workstation."
    ),
    ProviderPreset(
        id = "preset_custom_future",
        displayName = "Custom Future Model Endpoint",
        category = ModelCategory.FUTURE_CUSTOM,
        adapter = ProviderAdapter.OPENAI_COMPATIBLE,
        endpointUrl = "https://your-inference-host.example.com/v1",
        modelName = "custom-model",
        contextWindowTokens = 32_768,
        isFreeTier = false,
        isOpenWeight = false,
        supportsVision = false,
        supportsCoding = true,
        requiresAuth = true,
        note = "Extensible adapter for future proprietary, self-hosted, or research model APIs."
    )
)

/**
 * Estimates prompt context tokens conservatively (~4 chars per token).
 */
fun estimateContextTokens(textChars: Int, historyCount: Int): Int =
    (textChars / 4) + (historyCount * 64) + 512

/**
 * Detects whether a local/private network URL is being accessed over unencrypted HTTP.
 */
fun isPublicUnencryptedHttp(url: String): Boolean {
    val clean = url.trim().lowercase()
    if (!clean.startsWith("http://")) return false
    val host = clean.removePrefix("http://").substringBefore('/').substringBefore(':')
    return host !in setOf("localhost", "127.0.0.1", "10.0.2.2", "10.0.3.2")
}

/**
 * Formats context window sizes cleanly (e.g., 32768 -> "32K", 1048576 -> "1M").
 */
fun formatContextWindow(tokens: Int): String = when {
    tokens >= 1_000_000 -> "${tokens / 1_000_000}M"
    tokens >= 1_000 -> "${tokens / 1_000}K"
    else -> "$tokens"
}

/**
 * Intelligent free-first Model Router that ranks configured providers according to:
 * - task complexity & coding needs
 * - vision/multimodal requirements
 * - available context window length
 * - live availability state
 * - device hardware headroom
 * - user routing policy (Free-First, Balanced, Local-First, Max Capability)
 */
object SmartModelRouter {

    fun route(
        configs: List<ModelConfigEntity>,
        task: RoutingTaskProfile,
        hardware: DeviceHardwareProfile,
        hasCredentialFor: (String) -> Boolean = { true }
    ): ModelRoutingDecision? {
        if (configs.isEmpty()) return null

        val scored = configs.map { cfg ->
            val state = ModelAvailabilityState.fromName(cfg.availabilityState)
            val category = ModelCategory.fromName(cfg.category)
            var score = 0
            val reasons = mutableListOf<String>()

            // Availability weighting
            when (state) {
                ModelAvailabilityState.ONLINE, ModelAvailabilityState.READY -> {
                    score += 45
                    reasons.add("available")
                }
                ModelAvailabilityState.NOT_TESTED -> {
                    score += 12
                }
                ModelAvailabilityState.NEEDS_AUTH -> {
                    if (cfg.requiresAuth && !hasCredentialFor(cfg.id)) {
                        score -= 90
                        reasons.add("needs API key")
                    } else {
                        score += 10
                    }
                }
                ModelAvailabilityState.OFFLINE, ModelAvailabilityState.UNAVAILABLE -> {
                    score -= 100
                    reasons.add("currently unavailable")
                }
            }

            // Missing credential hard penalty
            if (cfg.requiresAuth && !hasCredentialFor(cfg.id)) {
                score -= 80
            }

            // Vision hard requirement
            if (task.requiresVision) {
                if (cfg.supportsVision) {
                    score += 60
                    reasons.add("vision-capable")
                } else {
                    score -= 120
                }
            }

            // Coding capability
            if (task.requiresCoding) {
                if (cfg.supportsCoding) {
                    score += 25
                    reasons.add("coding-tuned")
                } else {
                    score -= 15
                }
            }

            // Context length fit
            val requiredCtx = maxOf(task.estimatedContextTokens, task.complexity.minContextRecommended)
            if (cfg.contextWindowTokens >= requiredCtx) {
                score += 22
                reasons.add("${formatContextWindow(cfg.contextWindowTokens)} ctx")
            } else if (cfg.contextWindowTokens >= requiredCtx / 2) {
                score += 5
            } else {
                score -= 25
            }

            // Free-first & open-weight scoring
            when (task.policy) {
                RoutingPolicy.FREE_FIRST -> {
                    if (cfg.isFreeTier) {
                        score += 36
                        reasons.add("free tier")
                    }
                    if (cfg.isOpenWeight) score += 14
                    if (category == ModelCategory.LOCAL_OLLAMA && state == ModelAvailabilityState.ONLINE) {
                        score += 18
                    }
                }
                RoutingPolicy.LOCAL_FIRST -> {
                    if (category == ModelCategory.LOCAL_OLLAMA) {
                        score += 48
                        reasons.add("local PC")
                    }
                    if (cfg.isFreeTier) score += 20
                }
                RoutingPolicy.BALANCED -> {
                    if (cfg.isFreeTier) score += 15
                    if (task.complexity == TaskComplexity.COMPLEX && cfg.contextWindowTokens >= 64_000) {
                        score += 24
                    }
                    if (task.complexity == TaskComplexity.LIGHT && cfg.lastLatencyMs in 1..600) {
                        score += 15
                    }
                }
                RoutingPolicy.MAX_CAPABILITY -> {
                    score += (cfg.contextWindowTokens / 16_384).coerceAtMost(35)
                    if (task.complexity == TaskComplexity.COMPLEX) {
                        if (cfg.modelName.contains("hydrogen", ignoreCase = true) ||
                            cfg.modelName.contains("70b", ignoreCase = true) ||
                            cfg.modelName.contains("32b", ignoreCase = true)
                        ) {
                            score += 28
                            reasons.add("high capability")
                        }
                    }
                }
            }

            // Hardware resource awareness
            if (hardware.isLowMemory && category == ModelCategory.LOCAL_OLLAMA) {
                score -= 6 // Keep tiny preference for cloud to save device RAM on low-memory devices
            }

            // Slight preference for user's explicitly selected active model on ties
            if (cfg.isActive) score += 8

            Triple(cfg, score, reasons.distinct().take(3).joinToString(" · "))
        }.sortedByDescending { it.second }

        val best = scored.first()
        val alternatives = scored.drop(1).map { it.first }
            .filter { candidate ->
                val st = ModelAvailabilityState.fromName(candidate.availabilityState)
                st.isUsable() && (!candidate.requiresAuth || hasCredentialFor(candidate.id))
            }
            .take(3)

        val reasonText = best.third.ifBlank { "best overall match for ${task.policy.displayName}" }
        return ModelRoutingDecision(
            selectedModel = best.first,
            reason = reasonText,
            score = best.second,
            alternatives = alternatives
        )
    }

    fun suggestAlternatives(
        failedConfigId: String,
        configs: List<ModelConfigEntity>,
        requiresVision: Boolean = false,
        hasCredentialFor: (String) -> Boolean = { true }
    ): List<ModelConfigEntity> {
        return configs
            .filter { it.id != failedConfigId }
            .filter { cfg ->
                val st = ModelAvailabilityState.fromName(cfg.availabilityState)
                st != ModelAvailabilityState.OFFLINE &&
                    st != ModelAvailabilityState.UNAVAILABLE &&
                    (!requiresVision || cfg.supportsVision) &&
                    (!cfg.requiresAuth || hasCredentialFor(cfg.id))
            }
            .sortedWith(
                compareByDescending<ModelConfigEntity> { it.isFreeTier }
                    .thenByDescending { ModelAvailabilityState.fromName(it.availabilityState) == ModelAvailabilityState.ONLINE || ModelAvailabilityState.fromName(it.availabilityState) == ModelAvailabilityState.READY }
                    .thenByDescending { it.isOpenWeight }
                    .thenByDescending { it.contextWindowTokens }
            )
            .take(3)
    }
}
