package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.core.firebase.FirebaseAvailability
import com.example.data.cloud.CloudSyncRepository
import com.example.di.AppContainer
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StartupSafetyTest {

    @Test
    fun appContainerAndCloudSync_doNotCrashWhenFirebaseIsUninitialized() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        // Clear any existing FirebaseApp instance to simulate a GitHub Actions APK without google-services.json
        FirebaseApp.getApps(context).toList().forEach { it.delete() }

        assertFalse(FirebaseAvailability.isInitialized(context))
        assertNull(FirebaseAvailability.authOrNull())
        assertNull(FirebaseAvailability.currentUserOrNull())
        assertNull(FirebaseAvailability.firestoreOrNull("test-db"))

        // Previously threw IllegalStateException: Default FirebaseApp is not initialized
        val container = AppContainer(context)
        val cloudSync = CloudSyncRepository(context)

        assertTrue(container.cloudSyncRepository != null)
        val syncResult = cloudSync.upsertProfile("Dev", "dev@example.com", "Bio", "ARCHITECT")
        assertTrue(syncResult.isFailure)
        assertTrue(syncResult.exceptionOrNull()?.message?.contains("Sign in") == true ||
            syncResult.exceptionOrNull()?.message?.contains("Firebase") == true)
    }
}
