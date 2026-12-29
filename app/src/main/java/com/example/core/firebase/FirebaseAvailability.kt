package com.example.core.firebase

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val TAG = "FirebaseAvailability"

/**
 * Safe access helpers preventing startup crashes when an APK is built without
 * google-services.json (for example on CI builds where the file is omitted).
 */
object FirebaseAvailability {

    fun isInitialized(context: Context? = null): Boolean = try {
        if (context != null) {
            FirebaseApp.getApps(context.applicationContext).isNotEmpty()
        } else {
            FirebaseApp.getInstance()
            true
        }
    } catch (_: Throwable) {
        false
    }

    fun authOrNull(): FirebaseAuth? = try {
        if (!isInitialized()) null else Firebase.auth
    } catch (e: Throwable) {
        Log.w(TAG, "FirebaseAuth unavailable: ${e.message}")
        null
    }

    fun currentUserOrNull(): FirebaseUser? = authOrNull()?.currentUser

    fun firestoreOrNull(databaseId: String): FirebaseFirestore? = try {
        if (!isInitialized() || databaseId.isBlank()) null
        else FirebaseFirestore.getInstance(databaseId)
    } catch (e: Throwable) {
        Log.w(TAG, "FirebaseFirestore unavailable: ${e.message}")
        null
    }
}
