package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.core.auth.attemptSilentGoogleSignIn
import com.example.core.auth.findActivity
import com.example.core.auth.launchInteractiveGoogleSignIn
import com.example.core.firebase.FirebaseAvailability
import com.example.ui.components.IdeCard
import com.example.ui.components.TagBadge
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonDim
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Job

@Composable
fun LoginScreen(onAuthSuccess: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        CredentialManager.create(context.findActivity() ?: context.applicationContext)
    }

    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var silentSignInJob by remember { mutableStateOf<Job?>(null) }
    var interactiveSignInJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            silentSignInJob?.cancel()
            interactiveSignInJob?.cancel()
        }
    }

    // Silent auto sign-in check on startup (uses separate single-option GetGoogleIdOption request)
    LaunchedEffect(Unit) {
        silentSignInJob = attemptSilentGoogleSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onCredentialSelected = {
                isLoading = true
                statusMessage = "Signing in to Firebase..."
                errorMsg = null
            },
            onSuccess = { user ->
                isLoading = false
                statusMessage = null
                onAuthSuccess(user.uid)
            },
            onUnauthenticated = {
                isLoading = false
                statusMessage = null
            },
            onError = { msg ->
                isLoading = false
                statusMessage = null
                errorMsg = msg
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ElectricIndigo.copy(alpha = 0.14f),
                        ObsidianVoid,
                        ObsidianVoid
                    )
                )
            )
            .safeDrawingPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
            ) {
                Spacer(Modifier.height(8.dp))
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.ic_devmind_foreground_1798495562132)
                } else null

                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(ObsidianVoid)
                        .border(1.dp, CyberCyan.copy(alpha = 0.5f), RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = R.drawable.ic_devmind_foreground_1798495562132,
                        contentDescription = "DevMind AI logo",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(80.dp).clip(RoundedCornerShape(18.dp))
                    )
                }

                TagBadge("SECURE DEVELOPER ACCESS", CyberCyan, CyberCyanDim)
                Text(
                    text = "Sign in to DevMind AI",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Sync projects, developer profile, and hybrid AI settings securely with Google Sign-In.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                IdeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Security, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(20.dp))
                            Text("Zero hardcoded API keys — App Check secured", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
                            Text("Private per-user Cloud Firestore isolation", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val firebaseReady = remember { FirebaseAvailability.isInitialized(context) }
                if (!firebaseReady && errorMsg == null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CrimsonDim,
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().testTag("firebase_missing_notice")
                    ) {
                        Text(
                            text = "Firebase config (google-services.json) is missing in this APK build. Add your Firebase config or download the APK from Google AI Studio to enable Google Sign-In and Cloud Sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAlert,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                errorMsg?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CrimsonDim,
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().testTag("google_sign_in_error")
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAlert,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isLoading) return@Button
                        // Cancel any pending silent bottom-sheet request so CredentialManager calls never race.
                        silentSignInJob?.cancel()
                        silentSignInJob = null
                        interactiveSignInJob?.cancel()

                        isLoading = true
                        statusMessage = "Waiting for Google account..."
                        errorMsg = null
                        interactiveSignInJob = launchInteractiveGoogleSignIn(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope,
                            onCredentialSelected = {
                                statusMessage = "Signing in to Firebase..."
                            },
                            onSuccess = { user ->
                                isLoading = false
                                statusMessage = null
                                onAuthSuccess(user.uid)
                            },
                            onCancelled = {
                                isLoading = false
                                statusMessage = null
                            },
                            onError = { msg ->
                                isLoading = false
                                statusMessage = null
                                errorMsg = msg
                            }
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianVoid),
                    contentPadding = PaddingValues(vertical = 15.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ObsidianVoid, strokeWidth = 2.dp)
                        if (!statusMessage.isNullOrBlank()) {
                            Spacer(Modifier.width(10.dp))
                            Text(statusMessage.orEmpty(), style = MaterialTheme.typography.titleSmall)
                        }
                    } else {
                        Icon(Icons.Outlined.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Sign in with Google", style = MaterialTheme.typography.titleSmall)
                    }
                }

                Text(
                    text = "Authenticated exclusively via Jetpack Credential Manager.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
