package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.auth.signOutGoogle
import com.example.core.firebase.configureAppCheck
import com.example.data.prefs.AppPreferences
import com.example.di.AppContainer
import com.example.ui.navigation.DevMindApp
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.DevMindTheme
import com.example.ui.viewmodel.DevMindViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModel creation.
        configureAppCheck(this, intent)

        // STEP 2: Enable full-bleed edge-to-edge display.
        enableEdgeToEdge()

        // STEP 3: Render DevMind AI with Splash -> Onboarding -> Google Sign-In -> Authenticated IDE Shell.
        setContent {
            val container = remember { AppContainer(applicationContext) }
            val prefs by container.preferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = AppPreferences()
            )
            val credentialManager = remember { CredentialManager.create(applicationContext) }
            val scope = rememberCoroutineScope()

            var showSplash by rememberSaveable { mutableStateOf(true) }
            var currentUserId by remember { mutableStateOf(Firebase.auth.currentUser?.uid) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUserId = auth.currentUser?.uid
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            DevMindTheme {
                when {
                    showSplash -> SplashScreen(onFinished = { showSplash = false })
                    !prefs.onboardingCompleted -> OnboardingScreen(
                        onComplete = {
                            scope.launch { container.preferencesRepository.setOnboardingCompleted(true) }
                        }
                    )
                    currentUserId == null -> LoginScreen(
                        onAuthSuccess = {
                            currentUserId = Firebase.auth.currentUser?.uid
                        }
                    )
                    else -> {
                        val uid = currentUserId!!
                        key(uid) {
                            val viewModel: DevMindViewModel = viewModel(
                                key = uid,
                                factory = container.createViewModelFactory(uid)
                            )
                            DevMindApp(
                                viewModel = viewModel,
                                onSignOut = {
                                    signOutGoogle(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onComplete = { currentUserId = null }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
