package com.example.core.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.MutableContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.core.firebase.FirebaseAvailability
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Resolves the Google Web OAuth Client ID generated from google-services.json without
 * hardcoding a compile-time R.string reference, so CI builds missing google-services.json
 * still compile cleanly.
 */
fun resolveDefaultWebClientId(context: Context): String? {
    val packages = listOf(context.packageName, context.applicationContext.packageName).distinct()
    for (pkg in packages) {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", pkg)
        if (resId != 0) {
            val value = try {
                context.getString(resId).trim()
            } catch (_: Exception) {
                ""
            }
            if (value.isNotBlank()) return value
        }
    }
    return null
}

/**
 * Distinguishes genuine user dismissal from Play Services configuration/auth failures
 * that Credential Manager reports as [GetCredentialCancellationException]
 * (for example "[16] Account reauth failed." or "[28436] Cannot find a matching credential.").
 */
internal fun isUserInitiatedCancellation(error: GetCredentialCancellationException): Boolean {
    val message = error.message?.trim().orEmpty().lowercase()
    if (message.isEmpty()) return true

    val failureIndicators = listOf(
        "[16]",
        "[28436]",
        "[10]",
        "reauth",
        "cannot find a matching",
        "developer",
        "not configured",
        "misconfigured",
        "sha",
        "fingerprint",
        "oauth",
        "client id",
        "invalid",
        "network",
        "failed",
        "error",
        "unable to",
        "package",
        "signature"
    )
    if (failureIndicators.any { message.contains(it) }) {
        return false
    }

    val userCancelPhrases = listOf(
        "cancelled by the user",
        "canceled by the user",
        "cancelled by user",
        "canceled by user",
        "user cancelled",
        "user canceled",
        "dismissed"
    )
    return userCancelPhrases.any { message.contains(it) }
}

/**
 * Maps Credential Manager, Google ID token parsing, and Firebase Auth exceptions
 * into clear, actionable user-facing error messages.
 */
internal fun mapGoogleSignInError(error: Throwable): String {
    if (error is GetCredentialCancellationException) {
        val raw = error.message?.trim().orEmpty()
        return when {
            raw.contains("28436") || raw.contains("sha", ignoreCase = true) ||
                raw.contains("fingerprint", ignoreCase = true) ||
                raw.contains("developer", ignoreCase = true) ||
                raw.contains("[10]") ->
                "Google Sign-In rejected this app's signing certificate (SHA-1) or OAuth client configuration. Verify google-services.json and use the matching debug/release keystore."
            raw.contains("[16]") || raw.contains("reauth", ignoreCase = true) ->
                "Google account verification failed ($raw). Confirm this account is signed in on the device and that the APK's SHA-1 fingerprint matches Firebase."
            raw.isNotBlank() ->
                "Google Sign-In could not complete ($raw). Please try again or check your Firebase OAuth & SHA-1 configuration."
            else ->
                "Google Sign-In was interrupted. Please try again."
        }
    }

    if (error is NoCredentialException) {
        return "No usable Google account was found. Add or re-authenticate a Google account in device Settings and ensure 'Sign in with Google' prompts are enabled."
    }

    if (error is GetCredentialInterruptedException) {
        return "Google Sign-In was interrupted. Please tap 'Sign in with Google' to retry."
    }

    if (error is GetCredentialUnsupportedException) {
        return "Google Sign-In (Credential Manager) is not supported on this device or requires a Google Play Services update."
    }

    if (error is GetCredentialProviderConfigurationException) {
        return "Google Play Services Credential Manager provider is unavailable. Update Google Play Services and retry."
    }

    if (error is GoogleIdTokenParsingException) {
        return "Received an invalid Google ID token response. Please retry or update Google Play Services."
    }

    if (error is GetCredentialCustomException) {
        val detail = error.message?.takeIf { it.isNotBlank() } ?: error.type
        return "Google Sign-In failed ($detail)."
    }

    if (error is GetCredentialException) {
        val detail = error.message?.takeIf { it.isNotBlank() } ?: error.type
        return "Google Sign-In failed ($detail)."
    }

    if (error is FirebaseAuthException) {
        return when (error.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Google Sign-In is disabled in Firebase Authentication. Enable the Google provider in Firebase Console."
            "ERROR_INVALID_CREDENTIAL" ->
                "Firebase rejected the Google credential (${error.errorCode}). Check the Web Client ID and SHA-1 fingerprint in Firebase."
            "ERROR_USER_DISABLED" ->
                "This Google account has been disabled in Firebase Authentication."
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                "An account already exists with this email using a different sign-in provider."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network error while signing in to Firebase. Check your internet connection and retry."
            else ->
                "Firebase sign-in failed (${error.errorCode}): ${error.localizedMessage ?: "Please retry."}"
        }
    }

    if (error is FirebaseNetworkException || error is UnknownHostException || error is SocketTimeoutException) {
        return "Unable to reach Google/Firebase servers. Check your internet connection and try again."
    }

    val rawMsg = error.localizedMessage?.trim().orEmpty()
    if (rawMsg.contains("attestation", ignoreCase = true) ||
        rawMsg.contains("app check", ignoreCase = true) ||
        rawMsg.contains("recaptcha", ignoreCase = true)
    ) {
        return "Firebase App Check blocked authentication. Register this build's debug token in Firebase Console or install the official build."
    }

    return rawMsg.ifBlank { "Google Sign-In failed. Please retry." }
}

private fun extractGoogleIdToken(credential: Credential): String {
    return when {
        credential is GoogleIdTokenCredential -> credential.idToken
        credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ->
            GoogleIdTokenCredential.createFrom(credential.data).idToken
        else -> throw IllegalStateException("Unexpected credential type returned: ${credential.type}")
    }.also { token ->
        require(token.isNotBlank()) { "Google returned an empty ID token." }
    }
}

private suspend fun exchangeGoogleCredentialWithFirebase(
    credential: Credential,
    firebaseAuth: FirebaseAuth
): FirebaseUser {
    val idToken = extractGoogleIdToken(credential)
    val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
    val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
    return authResult.user
        ?: firebaseAuth.currentUser
        ?: throw IllegalStateException("Firebase authentication completed without an active user session.")
}

/**
 * Attempts silent/authorized-account Google Sign-In on LoginScreen startup.
 * Uses a single-option [GetGoogleIdOption] request per Credential Manager guidance.
 * Returns the launched [Job] so callers can cancel it before starting interactive sign-in.
 */
fun attemptSilentGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onCredentialSelected: () -> Unit = {},
    onSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    onError: (String) -> Unit = {}
): Job? {
    val firebaseAuth = FirebaseAvailability.authOrNull() ?: run {
        onUnauthenticated()
        return null
    }
    firebaseAuth.currentUser?.let { existingUser ->
        Log.d(TAG, "Existing Firebase session restored.")
        onSuccess(existingUser)
        return null
    }
    val activity = context.findActivity() ?: run {
        Log.w(TAG, "Silent sign-in skipped: no Activity context.")
        onUnauthenticated()
        return null
    }
    if (activity.isFinishing || activity.isDestroyed) {
        onUnauthenticated()
        return null
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        Log.w(TAG, "Silent sign-in skipped: default_web_client_id missing.")
        onUnauthenticated()
        return null
    }

    val option = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()

    val appContext = activity.applicationContext
    val uiContext = MutableContextWrapper(activity)

    return scope.launch {
        try {
            Log.d(TAG, "Starting silent Google Sign-In request.")
            val credential = credentialManager.getCredential(uiContext, request).credential
            // Once a credential is returned (user tapped an account or auto-select matched),
            // notify UI and report any subsequent Firebase/token failures visibly.
            onCredentialSelected()
            val user = exchangeGoogleCredentialWithFirebase(credential, firebaseAuth)
            Log.d(TAG, "Silent Google Sign-In succeeded.")
            onSuccess(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d(TAG, "No previously authorized Google account for silent sign-in.")
            onUnauthenticated()
        } catch (e: GetCredentialCancellationException) {
            if (isUserInitiatedCancellation(e)) {
                Log.d(TAG, "Silent Google Sign-In sheet dismissed by user.")
                onUnauthenticated()
            } else {
                Log.w(TAG, "Silent Google Sign-In aborted with error: ${e.message}", e)
                onError(mapGoogleSignInError(e))
            }
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Silent Google Sign-In unavailable (${e.type}): ${e.message}")
            onUnauthenticated()
        } catch (e: Exception) {
            // Token parsing or FirebaseAuth failure after a credential was actually selected
            Log.e(TAG, "Silent Google Sign-In failed during Firebase authentication", e)
            onError(mapGoogleSignInError(e))
        } finally {
            uiContext.baseContext = appContext
        }
    }
}

/**
 * Launches the interactive Google account picker using a single-option
 * [GetSignInWithGoogleOption] request and signs the resulting ID token into Firebase Auth.
 */
fun launchInteractiveGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onCredentialSelected: () -> Unit = {},
    onSuccess: (FirebaseUser) -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit
): Job? {
    val activity = context.findActivity() ?: run {
        onError("Unable to launch Google Sign-In without an Activity context.")
        return null
    }
    if (activity.isFinishing || activity.isDestroyed) {
        onError("Unable to launch Google Sign-In while the screen is closing. Please retry.")
        return null
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onError("Google Sign-In configuration missing (default_web_client_id). Verify google-services.json.")
        return null
    }
    val firebaseAuth = FirebaseAvailability.authOrNull() ?: run {
        onError("Firebase is not configured in this build (missing google-services.json).")
        return null
    }

    val option = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()

    val appContext = activity.applicationContext
    val uiContext = MutableContextWrapper(activity)

    return scope.launch {
        try {
            Log.d(TAG, "Launching interactive Google Sign-In picker.")
            val credential = credentialManager.getCredential(uiContext, request).credential
            Log.d(TAG, "Google credential received (type=${credential.type}); authenticating with Firebase.")
            onCredentialSelected()
            val user = exchangeGoogleCredentialWithFirebase(credential, firebaseAuth)
            Log.d(TAG, "Interactive Google Sign-In succeeded.")
            onSuccess(user)
        } catch (e: GetCredentialCancellationException) {
            if (isUserInitiatedCancellation(e)) {
                Log.w(TAG, "Google Sign-In dismissed by user: ${e.message}")
                onCancelled()
            } else {
                Log.e(TAG, "Google Sign-In rejected/failed inside Credential Manager: ${e.message}", e)
                onError(mapGoogleSignInError(e))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed: ${e.javaClass.simpleName} - ${e.message}", e)
            onError(mapGoogleSignInError(e))
        } finally {
            uiContext.baseContext = appContext
        }
    }
}

fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                FirebaseAvailability.authOrNull()?.signOut()
                onComplete()
            }
        }
    }
}
