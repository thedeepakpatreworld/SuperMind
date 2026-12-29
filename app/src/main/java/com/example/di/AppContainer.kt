package com.example.di

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.core.hardware.DeviceHardwareProbe
import com.example.core.network.NetworkMonitor
import com.example.core.security.SecureCredentialVault
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.OfflineSyncManager
import com.example.data.local.DevMindDatabase
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.remote.CustomBackendApiService
import com.example.data.remote.FirebaseGeminiService
import com.example.data.remote.HybridAiRouter
import com.example.data.remote.OllamaApiService
import com.example.data.remote.OpenAiCompatibleApiService
import com.example.data.repository.DevMindRepository
import com.example.data.workspace.WorkspaceFilesystem
import com.example.ui.viewmodel.DevMindViewModel
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database: DevMindDatabase = DevMindDatabase.getInstance(appContext)
    val credentialVault: SecureCredentialVault = SecureCredentialVault(appContext)
    private val firebaseGeminiService = FirebaseGeminiService()
    private val ollamaApiService = OllamaApiService()
    private val customBackendApiService = CustomBackendApiService()
    private val openAiCompatibleApiService = OpenAiCompatibleApiService()
    private val aiRouter = HybridAiRouter(
        firebaseGemini = firebaseGeminiService,
        ollamaApi = ollamaApiService,
        customBackendApi = customBackendApiService,
        openAiCompatibleApi = openAiCompatibleApiService,
        credentialVault = credentialVault
    )
    val workspaceFilesystem: WorkspaceFilesystem = WorkspaceFilesystem(File(appContext.filesDir, "workspaces"))
    val repository: DevMindRepository = DevMindRepository(database, aiRouter, workspaceFilesystem)
    val cloudSyncRepository: CloudSyncRepository = CloudSyncRepository(appContext)
    val preferencesRepository: AppPreferencesRepository = AppPreferencesRepository(appContext)
    val networkMonitor: NetworkMonitor = NetworkMonitor(appContext)
    val hardwareProfile = DeviceHardwareProbe.inspect(appContext)
    val offlineSyncManager: OfflineSyncManager = OfflineSyncManager(
        database = database,
        cloudSync = cloudSyncRepository,
        prefsRepo = preferencesRepository
    )

    fun createViewModelFactory(currentUserId: String): ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(DevMindViewModel::class.java)) {
                    return DevMindViewModel(
                        repository = repository,
                        cloudSync = cloudSyncRepository,
                        syncManager = offlineSyncManager,
                        prefsRepo = preferencesRepository,
                        networkMonitor = networkMonitor,
                        credentialVault = credentialVault,
                        hardwareProfile = hardwareProfile,
                        currentUserId = currentUserId
                    ) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
}
