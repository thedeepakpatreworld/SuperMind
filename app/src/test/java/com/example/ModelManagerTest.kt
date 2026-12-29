package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.validation.DevMindInputValidator
import com.example.data.local.DevMindDatabase
import com.example.data.local.ModelConfigEntity
import com.example.domain.model.DeviceHardwareProfile
import com.example.domain.model.ModelAvailabilityState
import com.example.domain.model.ModelCategory
import com.example.domain.model.ProviderAdapter
import com.example.domain.model.RoutingPolicy
import com.example.domain.model.RoutingTaskProfile
import com.example.domain.model.SmartModelRouter
import com.example.domain.model.TaskComplexity
import com.example.domain.model.formatContextWindow
import com.example.domain.model.isPublicUnencryptedHttp
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ModelManagerTest {

    private lateinit var context: Context
    private lateinit var db: DevMindDatabase

    private val midHardware = DeviceHardwareProfile(
        totalRamMb = 8192,
        availableRamMb = 4096,
        cpuCores = 8,
        isLowMemory = false
    )

    private val lowHardware = DeviceHardwareProfile(
        totalRamMb = 3072,
        availableRamMb = 512,
        cpuCores = 4,
        isLowMemory = true
    )

    private val geminiFree = ModelConfigEntity(
        id = "gemini_free",
        providerType = "FIREBASE_GEMINI",
        displayName = "Gemini Flash-Lite",
        endpointUrl = "",
        modelName = "gemini-3.5-flash-lite",
        isActive = false,
        category = ModelCategory.CLOUD_AI.name,
        adapter = ProviderAdapter.FIREBASE_GEMINI.name,
        contextWindowTokens = 1_000_000,
        supportsVision = true,
        supportsCoding = true,
        isFreeTier = true,
        isOpenWeight = false,
        requiresAuth = false,
        availabilityState = ModelAvailabilityState.READY.name
    )

    private val ollamaLocal = ModelConfigEntity(
        id = "ollama_local",
        providerType = "OLLAMA_LOCAL",
        displayName = "Ollama Qwen Coder",
        endpointUrl = "http://10.0.2.2:11434",
        modelName = "qwen2.5-coder:7b",
        isActive = false,
        category = ModelCategory.LOCAL_OLLAMA.name,
        adapter = ProviderAdapter.OLLAMA_LOCAL.name,
        contextWindowTokens = 32_768,
        supportsVision = false,
        supportsCoding = true,
        isFreeTier = true,
        isOpenWeight = true,
        requiresAuth = false,
        availabilityState = ModelAvailabilityState.ONLINE.name
    )

    private val paidCustom = ModelConfigEntity(
        id = "paid_custom",
        providerType = "CUSTOM_BACKEND",
        displayName = "Paid Custom Model",
        endpointUrl = "https://api.example.com/v1",
        modelName = "pro-coder-70b",
        isActive = false,
        category = ModelCategory.FUTURE_CUSTOM.name,
        adapter = ProviderAdapter.OPENAI_COMPATIBLE.name,
        contextWindowTokens = 131_072,
        supportsVision = false,
        supportsCoding = true,
        isFreeTier = false,
        isOpenWeight = false,
        requiresAuth = true,
        availabilityState = ModelAvailabilityState.ONLINE.name
    )

    private val openRouterNeedsKey = ModelConfigEntity(
        id = "openrouter_keyless",
        providerType = "CUSTOM_BACKEND",
        displayName = "OpenRouter Qwen Free",
        endpointUrl = "https://openrouter.ai/api/v1",
        modelName = "qwen/qwen-2.5-coder-32b-instruct:free",
        isActive = false,
        category = ModelCategory.OPEN_WEIGHT.name,
        adapter = ProviderAdapter.OPENAI_COMPATIBLE.name,
        contextWindowTokens = 32_768,
        supportsVision = false,
        supportsCoding = true,
        isFreeTier = true,
        isOpenWeight = true,
        requiresAuth = true,
        availabilityState = ModelAvailabilityState.NEEDS_AUTH.name
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, DevMindDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `free first router prefers free online model over paid model`() {
        val task = RoutingTaskProfile(
            complexity = TaskComplexity.STANDARD,
            requiresCoding = true,
            requiresVision = false,
            estimatedContextTokens = 8_000,
            policy = RoutingPolicy.FREE_FIRST
        )
        val decision = SmartModelRouter.route(
            configs = listOf(paidCustom, geminiFree, openRouterNeedsKey),
            task = task,
            hardware = midHardware,
            hasCredentialFor = { it == "paid_custom" }
        )
        assertNotNull(decision)
        assertEquals("gemini_free", decision!!.selectedModel.id)
    }

    @Test
    fun `local first router picks reachable ollama pc model`() {
        val task = RoutingTaskProfile(
            complexity = TaskComplexity.STANDARD,
            requiresCoding = true,
            requiresVision = false,
            estimatedContextTokens = 8_000,
            policy = RoutingPolicy.LOCAL_FIRST
        )
        val decision = SmartModelRouter.route(
            configs = listOf(geminiFree, ollamaLocal, paidCustom),
            task = task,
            hardware = midHardware,
            hasCredentialFor = { true }
        )
        assertNotNull(decision)
        assertEquals("ollama_local", decision!!.selectedModel.id)
    }

    @Test
    fun `vision requirement routes strictly to vision capable model`() {
        val task = RoutingTaskProfile(
            complexity = TaskComplexity.STANDARD,
            requiresCoding = false,
            requiresVision = true,
            estimatedContextTokens = 6_000,
            policy = RoutingPolicy.LOCAL_FIRST
        )
        val decision = SmartModelRouter.route(
            configs = listOf(ollamaLocal, geminiFree),
            task = task,
            hardware = midHardware,
            hasCredentialFor = { true }
        )
        assertNotNull(decision)
        assertEquals("gemini_free", decision!!.selectedModel.id)
    }

    @Test
    fun `max capability selects high capability model for complex task`() {
        val task = RoutingTaskProfile(
            complexity = TaskComplexity.COMPLEX,
            requiresCoding = true,
            requiresVision = false,
            estimatedContextTokens = 60_000,
            policy = RoutingPolicy.MAX_CAPABILITY
        )
        val decision = SmartModelRouter.route(
            configs = listOf(ollamaLocal, paidCustom),
            task = task,
            hardware = midHardware,
            hasCredentialFor = { true }
        )
        assertNotNull(decision)
        assertEquals("paid_custom", decision!!.selectedModel.id)
    }

    @Test
    fun `low memory hardware favors cloud over local on close tie`() {
        val task = RoutingTaskProfile(
            complexity = TaskComplexity.STANDARD,
            requiresCoding = true,
            requiresVision = false,
            estimatedContextTokens = 8_000,
            policy = RoutingPolicy.BALANCED
        )
        val decision = SmartModelRouter.route(
            configs = listOf(ollamaLocal, geminiFree),
            task = task,
            hardware = lowHardware,
            hasCredentialFor = { true }
        )
        assertNotNull(decision)
        assertEquals("gemini_free", decision!!.selectedModel.id)
    }

    @Test
    fun `suggest alternatives skips failed offline and unauthenticated models`() {
        val offlineModel = paidCustom.copy(
            id = "offline_1",
            availabilityState = ModelAvailabilityState.OFFLINE.name
        )
        val alternatives = SmartModelRouter.suggestAlternatives(
            failedConfigId = "ollama_local",
            configs = listOf(ollamaLocal, offlineModel, openRouterNeedsKey, geminiFree, paidCustom),
            requiresVision = false,
            hasCredentialFor = { it == "paid_custom" }
        )
        assertEquals(2, alternatives.size)
        assertEquals("gemini_free", alternatives.first().id)
        assertTrue(alternatives.none { it.id == "ollama_local" })
        assertTrue(alternatives.none { it.id == "offline_1" })
        assertTrue(alternatives.none { it.id == "openrouter_keyless" })
    }

    @Test
    fun `public unencrypted http detection protects non local endpoints`() {
        assertTrue(isPublicUnencryptedHttp("http://my-server.example.com:11434"))
        assertTrue(isPublicUnencryptedHttp("http://203.0.113.10:8080/v1"))
        assertFalse(isPublicUnencryptedHttp("http://localhost:11434"))
        assertFalse(isPublicUnencryptedHttp("http://127.0.0.1:11434"))
        assertFalse(isPublicUnencryptedHttp("http://10.0.2.2:11434"))
        assertFalse(isPublicUnencryptedHttp("http://10.0.3.2:11434"))
        assertFalse(isPublicUnencryptedHttp("https://openrouter.ai/api/v1"))
    }

    @Test
    fun `endpoint validator blocks secret query parameters and remote http`() {
        assertTrue(DevMindInputValidator.validateEndpointUrl("https://api.example.com?api_key=123", true).isFailure)
        assertTrue(DevMindInputValidator.validateEndpointUrl("http://remote-host.io/v1", true).isFailure)
        assertTrue(DevMindInputValidator.validateEndpointUrl("https://openrouter.ai/api/v1", true).isSuccess)
        assertTrue(DevMindInputValidator.validateEndpointUrl("http://10.0.2.2:11434", true).isSuccess)
    }

    @Test
    fun `format context window displays compact units`() {
        assertEquals("1M", formatContextWindow(1_048_576))
        assertEquals("32K", formatContextWindow(32_768))
        assertEquals("512", formatContextWindow(512))
    }

    @Test
    fun `room v4 model config dao supports add update activate and remove`() = runTest {
        val dao = db.modelConfigDao()
        dao.upsert(geminiFree)
        dao.upsert(ollamaLocal)
        dao.setActive(ollamaLocal.id)

        val fetched = dao.getById(ollamaLocal.id)
        assertNotNull(fetched)
        assertTrue(fetched!!.isActive)
        assertEquals(ModelCategory.LOCAL_OLLAMA.name, fetched.category)

        dao.update(fetched.copy(lastLatencyMs = 142L, availabilityState = ModelAvailabilityState.ONLINE.name))
        assertEquals(142L, dao.getById(ollamaLocal.id)?.lastLatencyMs)

        dao.deleteById(ollamaLocal.id)
        assertNull(dao.getById(ollamaLocal.id))
        assertEquals(1, dao.getAll().size)
    }
}
