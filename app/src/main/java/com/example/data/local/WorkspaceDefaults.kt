package com.example.data.local

import com.example.domain.model.ProviderType

object WorkspaceDefaults {
    val builtInSkills: List<SkillEntity> =
        DeveloperSkillsPart1.skills + DeveloperSkillsPart2.skills

    val defaultModelConfigs: List<ModelConfigEntity> = listOf(
        ModelConfigEntity(
            id = "cfg_firebase_hydrogen",
            providerType = ProviderType.FIREBASE_GEMINI.name,
            displayName = "Gemini 4 Hydrogen (Firebase)",
            endpointUrl = "",
            modelName = "gemini-4-hydrogen",
            isActive = true,
            lastStatus = "Ready (App Check secured)",
            category = "CLOUD_AI",
            adapter = "FIREBASE_GEMINI",
            contextWindowTokens = 1_048_576,
            supportsVision = true,
            supportsCoding = true,
            supportsStreaming = true,
            isFreeTier = true,
            isOpenWeight = false,
            isBuiltIn = true,
            requiresAuth = false,
            availabilityState = "READY"
        ),
        ModelConfigEntity(
            id = "cfg_firebase_flash_lite",
            providerType = ProviderType.FIREBASE_GEMINI.name,
            displayName = "Gemini 3.5 Flash-Lite (Fast)",
            endpointUrl = "",
            modelName = "gemini-3.5-flash-lite",
            isActive = false,
            lastStatus = "Ready (Low-latency free cloud)",
            category = "CLOUD_AI",
            adapter = "FIREBASE_GEMINI",
            contextWindowTokens = 1_048_576,
            supportsVision = true,
            supportsCoding = true,
            supportsStreaming = true,
            isFreeTier = true,
            isOpenWeight = false,
            isBuiltIn = true,
            requiresAuth = false,
            availabilityState = "READY"
        ),
        ModelConfigEntity(
            id = "cfg_ollama_local",
            providerType = ProviderType.OLLAMA_LOCAL.name,
            displayName = "Ollama Local Runtime",
            endpointUrl = "http://10.0.2.2:11434",
            modelName = "qwen2.5-coder:7b",
            isActive = false,
            lastStatus = "Not tested",
            category = "LOCAL_OLLAMA",
            adapter = "OLLAMA_LOCAL",
            contextWindowTokens = 32_768,
            supportsVision = false,
            supportsCoding = true,
            supportsStreaming = false,
            isFreeTier = true,
            isOpenWeight = true,
            isBuiltIn = true,
            requiresAuth = false,
            availabilityState = "NOT_TESTED"
        ),
        ModelConfigEntity(
            id = "cfg_openrouter_qwen_free",
            providerType = ProviderType.CUSTOM_BACKEND.name,
            displayName = "OpenRouter Qwen 2.5 Coder (Free)",
            endpointUrl = "https://openrouter.ai/api/v1",
            modelName = "qwen/qwen-2.5-coder-32b-instruct:free",
            isActive = false,
            lastStatus = "Add free API key in Keystore to enable",
            category = "OPEN_WEIGHT",
            adapter = "OPENAI_COMPATIBLE",
            contextWindowTokens = 32_768,
            supportsVision = false,
            supportsCoding = true,
            supportsStreaming = false,
            isFreeTier = true,
            isOpenWeight = true,
            isBuiltIn = false,
            requiresAuth = true,
            availabilityState = "NEEDS_AUTH"
        ),
        ModelConfigEntity(
            id = "cfg_custom_backend",
            providerType = ProviderType.CUSTOM_BACKEND.name,
            displayName = "DevMind Backend API",
            endpointUrl = "https://your-devmind-server.example.com",
            modelName = "default",
            isActive = false,
            lastStatus = "Configure endpoint URL",
            category = "FUTURE_CUSTOM",
            adapter = "CUSTOM_BACKEND",
            contextWindowTokens = 32_768,
            supportsVision = false,
            supportsCoding = true,
            supportsStreaming = false,
            isFreeTier = false,
            isOpenWeight = false,
            isBuiltIn = true,
            requiresAuth = false,
            availabilityState = "NOT_TESTED"
        )
    )
}
