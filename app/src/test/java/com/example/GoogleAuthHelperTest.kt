package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.example.core.auth.findActivity
import com.example.core.auth.isUserInitiatedCancellation
import com.example.core.auth.mapGoogleSignInError
import com.example.core.auth.resolveDefaultWebClientId
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuthException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GoogleAuthHelperTest {

    @Test
    fun resolveDefaultWebClientId_returnsWebOAuthClientFromGoogleServices() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clientId = resolveDefaultWebClientId(context)
        assertNotNull(clientId)
        assertEquals(
            "451497870165-7s20otirj9lpub7p37pvnqi3ehlccrpn.apps.googleusercontent.com",
            clientId
        )
        // Must NOT be the Android OAuth client ID (client_type 1)
        assertFalse(clientId!!.contains("iu5fcdr4lc9nlammpr4pks6hkh17b6j7"))
    }

    @Test
    fun findActivity_unwrapsNestedContextWrappersAndReturnsNullForApplication() {
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        assertNull(appContext.findActivity())

        val activity = Robolectric.buildActivity(Activity::class.java).get()
        val wrapped = ContextWrapper(ContextWrapper(activity))
        assertEquals(activity, wrapped.findActivity())
    }

    @Test
    fun isUserInitiatedCancellation_distinguishesDismissalFromConfigurationFailures() {
        assertTrue(isUserInitiatedCancellation(GetCredentialCancellationException("activity is cancelled by the user.")))
        assertTrue(isUserInitiatedCancellation(GetCredentialCancellationException("")))
        assertTrue(isUserInitiatedCancellation(GetCredentialCancellationException(null)))

        assertFalse(isUserInitiatedCancellation(GetCredentialCancellationException("[28436] Cannot find a matching credential.")))
        assertFalse(isUserInitiatedCancellation(GetCredentialCancellationException("[16] Account reauth failed.")))
        assertFalse(isUserInitiatedCancellation(GetCredentialCancellationException("Developer console is not set up correctly.")))
        assertFalse(isUserInitiatedCancellation(GetCredentialCancellationException("Invalid OAuth client ID.")))
    }

    @Test
    fun mapGoogleSignInError_returnsActionableMessagesForAllFailureTypes() {
        val shaError = mapGoogleSignInError(
            GetCredentialCancellationException("[28436] Cannot find a matching credential.")
        )
        assertTrue(shaError.contains("SHA-1"))

        val reauthError = mapGoogleSignInError(
            GetCredentialCancellationException("[16] Account reauth failed.")
        )
        assertTrue(reauthError.contains("SHA-1") || reauthError.contains("verification failed"))

        val noCredMsg = mapGoogleSignInError(NoCredentialException("No credentials available"))
        assertTrue(noCredMsg.contains("Google account"))

        val interruptedMsg = mapGoogleSignInError(GetCredentialInterruptedException("Interrupted"))
        assertTrue(interruptedMsg.contains("interrupted"))

        val unsupportedMsg = mapGoogleSignInError(GetCredentialUnsupportedException("Unsupported"))
        assertTrue(unsupportedMsg.contains("not supported"))

        val providerMsg = mapGoogleSignInError(GetCredentialProviderConfigurationException("No provider"))
        assertTrue(providerMsg.contains("Play Services"))

        val parseMsg = mapGoogleSignInError(GoogleIdTokenParsingException(IllegalArgumentException("bad bundle")))
        assertTrue(parseMsg.contains("invalid Google ID token"))

        val authDisabledMsg = mapGoogleSignInError(
            FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "Sign-in provider disabled")
        )
        assertTrue(authDisabledMsg.contains("disabled"))

        val invalidCredMsg = mapGoogleSignInError(
            FirebaseAuthException("ERROR_INVALID_CREDENTIAL", "Malformed credential")
        )
        assertTrue(invalidCredMsg.contains("ERROR_INVALID_CREDENTIAL"))

        val appCheckMsg = mapGoogleSignInError(
            IllegalStateException("Firebase App Check attestation failed")
        )
        assertTrue(appCheckMsg.contains("App Check"))
    }
}
